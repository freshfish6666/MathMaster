package com.freshfish.mathmaster.dimension;

import com.freshfish.mathmaster.advancement.MathAdvancements;
import com.freshfish.mathmaster.worldgen.CourtAwakening;
import com.freshfish.mathmaster.worldgen.CourtLayout;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.IntArrayTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.saveddata.SavedData;

/** The sky belongs to the level, but each court has its own puzzle, construction and loot. */
public final class CourtProgress extends SavedData {
    private static final Factory<CourtProgress> FACTORY = new Factory<>(CourtProgress::new, CourtProgress::load);
    private final Map<BlockPos, Entry> courts = new HashMap<>();
    private final Map<BlockPos, Show> running = new HashMap<>();
    private boolean skyAwakened;
    private boolean skyChanged;

    private record Show(CourtLayout layout, long start) {}

    private static final class Entry {
        int solved, built, rewards;
        final Set<UUID> contributors = new HashSet<>();
        Boolean dialMoon;
        int[] order;
        int[] growth;
        long nextBuild, nextReward;
    }

    public static CourtProgress get(ServerLevel level) {
        if (!DigitalDimension.LEVEL.equals(level.dimension())) throw new IllegalArgumentException("Wrong court dimension");
        return level.getDataStorage().computeIfAbsent(FACTORY, "mathmaster_returning_courts");
    }

    public boolean skyAwakened() { return skyAwakened; }

    public boolean showing() { return !running.isEmpty(); }

    public int solved(CourtLayout court) {
        Entry entry = courts.get(court.origin());
        return entry == null ? 0 : entry.solved;
    }

    int rewards(CourtLayout court) {
        Entry entry = courts.get(court.origin());
        return entry == null ? 0 : entry.rewards;
    }

    long showStart(CourtLayout court) {
        Show show = running.get(court.origin());
        return show == null ? -1 : show.start;
    }

    CourtPuzzle.Station target(CourtLayout court) {
        Entry entry = courts.get(court.origin());
        if (entry == null) {
            entry = new Entry();
            entry.order = CourtPuzzle.draw(0);
            courts.put(court.origin(), entry);
            setDirty();
        }
        return entry.solved == CourtPuzzle.ALL ? null
                : CourtPuzzle.station(entry.order[Integer.bitCount(entry.solved)]);
    }

    boolean solve(CourtLayout court, CourtPuzzle.Station station, ServerPlayer player) {
        if (player.isSpectator() || !solve(court, station, player.serverLevel().getGameTime())) return false;
        Entry entry = courts.get(court.origin());
        boolean opening = entry.solved == CourtPuzzle.ALL;
        if (!player.isFakePlayer()) {
            entry.contributors.add(player.getUUID());
            // A player's first successful observation can also be the one that starts the cinematic.
            if (opening) MathAdvancements.afterScene(player.server, player.getUUID(), "digital/circle", CourtShow.DURATION);
            else MathAdvancements.award(player, "digital/circle");
        }
        if (opening) {
            for (UUID owner : entry.contributors) {
                MathAdvancements.afterScene(player.server, owner, "digital/zenith", CourtShow.DURATION);
            }
            entry.contributors.clear();
        }
        return true;
    }

    boolean solve(CourtLayout court, CourtPuzzle.Station station, long now) {
        if (station == null || target(court) != station) return false;
        Entry entry = courts.get(court.origin());
        entry.solved |= 1 << Integer.bitCount(entry.solved);
        if (entry.solved == CourtPuzzle.ALL) running.put(court.origin(), new Show(court, now));
        setDirty();
        return true;
    }

    /** Finish active shows even after the last observer leaves. Completed courts are never polled. */
    boolean tick(ServerLevel level) {
        if (!running.isEmpty()) {
            // An expired show removes itself. Unloaded slices can wait for the next visit.
            for (Show show : List.copyOf(running.values())) advance(level, show.layout);
        }
        boolean changed = skyChanged;
        skyChanged = false;
        return changed;
    }

    void advance(ServerLevel level, CourtLayout court) {
        Entry entry = courts.get(court.origin());
        if (entry == null || entry.solved != CourtPuzzle.ALL) return;
        long now = level.getGameTime();
        Show show = running.get(court.origin());
        int age = CourtShow.DURATION;
        if (show != null) {
            // A start in the future can only come from a mismatched backup. Never replay it.
            if (now >= show.start) age = Math.clamp(now - show.start, 0, CourtShow.DURATION);
            if (!skyAwakened && age >= CourtShow.SKY) {
                skyAwakened = true;
                skyChanged = true;
                setDirty();
            }
            if (age >= CourtShow.DURATION) {
                running.remove(court.origin());
                setDirty();
            }
        }

        // Lock the camera subject even when no one is watching or the reward chunks are unloaded.
        // Pre-dial saves keep any existing loot and may award the dial only in an unplaced chest.
        if (age >= CourtShow.LOCK_SUBJECT && entry.dialMoon == null && entry.rewards != CourtRewards.ALL) {
            entry.dialMoon = CourtRewards.chooseMoon(entry.rewards, CourtShow.followMoon(level.getTimeOfDay(0)));
            setDirty();
        }

        // Multiple observers and the level tick share the same construction budget.
        if (age >= 1 && entry.built != CourtAwakening.ALL && now >= entry.nextBuild) {
            entry.nextBuild = now + 1;
            if (entry.growth == null) entry.growth = new int[CourtShow.SLICES];
            var step = CourtAwakening.advance(level, court, entry.built, entry.growth, age);
            if (step.changed()) {
                entry.built = step.built();
                if (entry.built == CourtAwakening.ALL) entry.growth = null;
                setDirty();
            }
        }
        if (age >= CourtShow.REWARD && entry.rewards != CourtRewards.ALL && now >= entry.nextReward
                && (entry.built & CourtAwakening.RING) == CourtAwakening.RING) {
            int rewards = CourtRewards.place(level, court, entry.rewards, entry.dialMoon);
            if (entry.rewards != rewards) {
                entry.rewards = rewards;
                setDirty();
            }
            entry.nextReward = now + 20;
        }
    }

    static CourtProgress load(CompoundTag tag, HolderLookup.Provider provider) {
        var data = new CourtProgress();
        data.skyAwakened = tag.getBoolean("sky_awakened");
        for (Tag item : tag.getList("courts", Tag.TAG_COMPOUND)) {
            var nbt = (CompoundTag) item;
            if (!nbt.contains("origin", Tag.TAG_LONG)) continue;
            BlockPos origin = BlockPos.of(nbt.getLong("origin"));
            var entry = new Entry();
            int mask = nbt.getInt("solved") & CourtPuzzle.ALL;
            int[] order = nbt.getIntArray("order").clone();
            // 0b111 used to finish a court. It now means three of five, even after a reload.
            boolean legacy = nbt.getInt("rounds") < CourtPuzzle.ROUNDS && order.length != CourtPuzzle.ROUNDS;
            entry.solved = legacy && mask == 7 ? CourtPuzzle.ALL : (1 << Integer.bitCount(mask)) - 1;
            if (legacy || entry.solved != mask) data.setDirty();
            if (entry.solved != CourtPuzzle.ALL) {
                entry.order = CourtPuzzle.restoreOrder(order, mask);
                if (entry.order != order) data.setDirty();
                for (Tag contributor : nbt.getList("contributors", Tag.TAG_INT_ARRAY)) {
                    if (entry.contributors.size() >= Integer.bitCount(entry.solved)) break;
                    if (contributor instanceof IntArrayTag id && id.size() == 4) {
                        entry.contributors.add(NbtUtils.loadUUID(id));
                    }
                }
            }
            if (entry.solved == CourtPuzzle.ALL) {
                entry.built = nbt.getInt("built") & CourtAwakening.ALL;
                int[] cursors = nbt.getIntArray("growth");
                if (entry.built != CourtAwakening.ALL && cursors.length == CourtShow.SLICES) {
                    entry.growth = cursors.clone();
                }
                entry.rewards = nbt.getInt("rewards") & CourtRewards.ALL;
                if (nbt.contains("dial_moon", Tag.TAG_BYTE)) entry.dialMoon = nbt.getBoolean("dial_moon");
                // P1 saves have no timeline. They already own the new sky and must never replay.
                Rotation rotation = readRotation(nbt.getString("rotation"));
                if (rotation != null && nbt.contains("show_start", Tag.TAG_LONG) && nbt.getLong("show_start") >= 0) {
                    data.running.put(origin, new Show(new CourtLayout(origin, rotation), nbt.getLong("show_start")));
                } else {
                    data.skyAwakened = true;
                }
            }
            data.courts.put(origin, entry);
        }
        return data;
    }

    private static Rotation readRotation(String name) {
        // If damaged, wait for a visitor to rediscover the layout before any more block writes.
        for (Rotation candidate : Rotation.values()) if (candidate.name().equals(name)) return candidate;
        return null;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider provider) {
        tag.putBoolean("sky_awakened", skyAwakened);
        ListTag list = new ListTag();
        courts.forEach((origin, entry) -> {
            var nbt = new CompoundTag();
            nbt.putLong("origin", origin.asLong());
            nbt.putInt("rounds", CourtPuzzle.ROUNDS);
            nbt.putInt("solved", entry.solved);
            if (entry.solved != CourtPuzzle.ALL) nbt.putIntArray("order", entry.order.clone());
            if (!entry.contributors.isEmpty()) {
                var players = new ListTag();
                for (UUID owner : entry.contributors) players.add(NbtUtils.createUUID(owner));
                nbt.put("contributors", players);
            }
            nbt.putInt("built", entry.built);
            if (entry.growth != null && java.util.Arrays.stream(entry.growth).anyMatch(count -> count > 0)) {
                nbt.putIntArray("growth", entry.growth.clone());
            }
            nbt.putInt("rewards", entry.rewards);
            if (entry.dialMoon != null) nbt.putBoolean("dial_moon", entry.dialMoon);
            Show show = running.get(origin);
            if (show != null) {
                nbt.putLong("show_start", show.start);
                nbt.putString("rotation", show.layout.rotation().name());
            }
            list.add(nbt);
        });
        tag.put("courts", list);
        return tag;
    }
}
