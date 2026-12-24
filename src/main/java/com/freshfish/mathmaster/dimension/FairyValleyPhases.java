package com.freshfish.mathmaster.dimension;

import com.freshfish.mathmaster.MathMaster;
import com.freshfish.mathmaster.advancement.MathAdvancements;
import com.freshfish.mathmaster.entity.FairyValleyFlower;
import com.freshfish.mathmaster.network.FairyValleyPhasePayload;
import com.freshfish.mathmaster.network.FairyValleyRecoveryPayload;
import com.freshfish.mathmaster.network.FairyValleyRegionsPayload;
import com.freshfish.mathmaster.worldgen.FairyValleyLayout;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

@EventBusSubscriber(modid = MathMaster.MODID)
public final class FairyValleyPhases extends SavedData {
    private static final Factory<FairyValleyPhases> FACTORY = new Factory<>(FairyValleyPhases::new, FairyValleyPhases::load);
    private static final int SURFACE_USE_Y = 88;
    private static final String SEEN_VALLEYS = "mathmaster:valley_views";
    private static final int VIEW_REGION_RADIUS = 2;
    public static final int BOOKMARK_COOLDOWN_TICKS = 4;
    public static final int RESTORATION_TICKS = 6 * 20;
    private static final int FIRST_EMPTY_ROLL = 20 * 20;
    private static final int EMPTY_ROLL_INTERVAL = 10 * 20;
    private static final int CHANCE_STEP = 5;
    private static final int BOSS_LIMIT = 2;
    private static final int AWAKENING_RANGE = 24;

    private final Map<Long, Boolean> regions = new HashMap<>();
    private final Map<Long, Set<UUID>> flowerLocks = new HashMap<>();
    private final Map<Long, Set<UUID>> missedFlowerHits = new HashMap<>();
    private final Map<Long, Set<FairyValleyFlower>> loadedFlowers = new HashMap<>();
    // Only old saves can have a defeated region waiting for its previous flower census.
    private final Set<Long> playerDefeated = new HashSet<>();
    private final Map<Long, EmptyRoll> emptyRolls = new HashMap<>();
    private final Map<Long, Long> restoringUntil = new HashMap<>();
    // Only active bookmark flips share this short-lived, per-valley cooldown.
    private final Map<Long, Long> bookmarkCooldowns = new HashMap<>();
    private final Map<ServerPlayer, PlayerView> presentation = new WeakHashMap<>();
    private long revision;

    public static FairyValleyPhases get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(FACTORY, "mathmaster_fairy_valley_phases");
    }

    public static boolean isInValley(ServerPlayer player) {
        return isInValley(player.serverLevel(), player.blockPosition());
    }

    public static boolean isInValley(ServerLevel level, BlockPos pos) {
        return DigitalDimension.LEVEL.equals(level.dimension()) && pos.getY() >= SURFACE_USE_Y
                && level.getBiome(pos).is(FairyValleyLayout.BIOME);
    }

    public boolean unveiled(long region) {
        return flowerLocks.containsKey(region) || regions.getOrDefault(region, false);
    }

    public boolean tryStartBookmarkCooldown(ServerLevel level, long region) {
        long now = level.getGameTime();
        if (now < bookmarkCooldowns.getOrDefault(region, 0L)) return false;
        bookmarkCooldowns.put(region, now + BOOKMARK_COOLDOWN_TICKS);
        return true;
    }

    public boolean toggle(ServerLevel level, BlockPos origin) {
        return toggle(level, origin, null);
    }

    public boolean toggle(ServerLevel level, BlockPos origin, ServerPlayer player) {
        long region = FairyValleyLayout.region(origin.getX(), origin.getZ());
        if (isFlowerLocked(region) || isRestoring(region)) return true;
        if (unveiled(region)) {
            restore(level, region);
            return false;
        }
        unveil(level, region, player, null);
        return true;
    }

    public boolean isFlowerLocked(long region) {
        return flowerLocks.containsKey(region);
    }

    public boolean isRestoring(long region) { return restoringUntil.containsKey(region); }

    public boolean rollFlowerHit(ServerLevel level, long region, UUID flower) {
        if (missedFlowerHits.getOrDefault(region, Set.of()).contains(flower) || level.random.nextInt(100) < 50) return true;
        missedFlowerHits.computeIfAbsent(region, ignored -> new HashSet<>()).add(flower);
        setDirty();
        return false;
    }

    public void unveil(ServerLevel level, long region, ServerPlayer player, FairyValleyFlower preferred) {
        if (unveiled(region)) return;
        regions.put(region, true);
        missedFlowerHits.remove(region);
        awakenNearbyFlowers(level, region, player, preferred);
        watchEmpty(region, level.getGameTime());
        phaseChanged(level);
    }

    private void awakenNearbyFlowers(ServerLevel level, long region, ServerPlayer player, FairyValleyFlower preferred) {
        if (player == null) return;
        var candidates = loadedFlowers.getOrDefault(region, Set.of()).stream()
                .filter(flower -> flower.isAlive() && !flower.isBossForm() && flower.distanceToSqr(player) <= AWAKENING_RANGE * AWAKENING_RANGE)
                .sorted(Comparator.<FairyValleyFlower>comparingInt(flower -> flower == preferred ? 0 : 1)
                        .thenComparingDouble(flower -> flower.distanceToSqr(player)).thenComparing(FairyValleyFlower::getUUID))
                .toList();
        for (var flower : candidates) {
            if (!canAwaken(region)) return;
            flower.awakenForValley(level, region, player);
        }
    }

    public boolean hasBoss(long region, UUID id) { return flowerLocks.getOrDefault(region, Set.of()).contains(id); }

    public boolean canAwaken(long region) {
        return !isRestoring(region) && flowerLocks.getOrDefault(region, Set.of()).size() < BOSS_LIMIT;
    }

    public void lockForFlower(ServerLevel level, long region, UUID flower, ServerPlayer awakener) {
        boolean alreadyUnveiled = unveiled(region);
        var bosses = flowerLocks.computeIfAbsent(region, ignored -> new HashSet<>());
        if (!bosses.add(flower)) return;
        emptyRolls.remove(region);
        playerDefeated.remove(region);
        setDirty();
        if (!alreadyUnveiled) {
            regions.put(region, true);
            missedFlowerHits.remove(region);
            awakenNearbyFlowers(level, region, awakener, null);
            phaseChanged(level);
        }
    }

    public void trackFlower(long region, FairyValleyFlower flower) {
        loadedFlowers.computeIfAbsent(region, ignored -> new HashSet<>()).add(flower);
    }

    public void untrackFlower(ServerLevel level, long region, FairyValleyFlower flower, boolean removed, boolean playerKilled) {
        removeMember(loadedFlowers, region, flower);
        if (!removed) return;
        if (removeMember(missedFlowerHits, region, flower.getUUID())) setDirty();
        if (!removeMember(flowerLocks, region, flower.getUUID())) return;
        setDirty();
        if (playerKilled && !isFlowerLocked(region)) beginRestoration(level, region);
        else watchEmpty(region, level.getGameTime());
    }

    private static <T> boolean removeMember(Map<Long, Set<T>> groups, long region, T member) {
        var set = groups.get(region);
        if (set == null || !set.remove(member)) return false;
        if (set.isEmpty()) groups.remove(region);
        return true;
    }

    private void watchEmpty(long region, long now) {
        if (unveiled(region) && !isFlowerLocked(region)
                && !isRestoring(region) && !playerDefeated.contains(region) && !emptyRolls.containsKey(region)) {
            emptyRolls.put(region, new EmptyRoll(now + FIRST_EMPTY_ROLL, 0));
            setDirty();
        }
    }

    private void beginRestoration(ServerLevel level, long region) {
        emptyRolls.remove(region);
        playerDefeated.remove(region);
        restoringUntil.put(region, level.getGameTime() + RESTORATION_TICKS);
        phaseChanged(level);
    }

    private void restore(ServerLevel level, long region) {
        regions.put(region, false);
        missedFlowerHits.remove(region);
        emptyRolls.remove(region);
        playerDefeated.remove(region);
        restoringUntil.remove(region);
        phaseChanged(level);
    }

    private void tickRecovery(ServerLevel level) {
        long now = level.getGameTime();
        if (!bookmarkCooldowns.isEmpty()) bookmarkCooldowns.values().removeIf(end -> end <= now);
        for (var entry : regions.entrySet()) {
            if (!entry.getValue()) continue;
            long region = entry.getKey();
            if (isFlowerLocked(region)) continue;
            Long end = restoringUntil.get(region);
            if (end != null) {
                if (now >= end) restore(level, region);
            } else if (playerDefeated.contains(region)) {
                beginRestoration(level, region);
            } else {
                watchEmpty(region, now);
                var roll = emptyRolls.get(region);
                if (roll.tick() <= now) {
                    int chance = Math.min(100, (roll.failures() + 1) * CHANCE_STEP);
                    if (level.random.nextInt(100) < chance) beginRestoration(level, region);
                    else {
                        emptyRolls.put(region, new EmptyRoll(now + EMPTY_ROLL_INTERVAL, roll.failures() + 1));
                        setDirty();
                    }
                }
            }
        }
    }

    public void unlockForFlower(long region, UUID flower) {
        if (removeMember(flowerLocks, region, flower)) setDirty();
    }

    private void phaseChanged(ServerLevel level) {
        revision++;
        setDirty();
        syncPlayers(level);
    }

    public List<Long> nearbyUnveiled(long region) {
        var center = new ChunkPos(region);
        var visible = new ArrayList<Long>();
        for (int z = center.z - VIEW_REGION_RADIUS; z <= center.z + VIEW_REGION_RADIUS; z++) {
            for (int x = center.x - VIEW_REGION_RADIUS; x <= center.x + VIEW_REGION_RADIUS; x++) {
                long key = ChunkPos.asLong(x, z);
                if (unveiled(key)) visible.add(key);
            }
        }
        return List.copyOf(visible);
    }

    @SubscribeEvent
    public static void onPlayerChangedDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && event.getTo().equals(DigitalDimension.LEVEL))
            get(player.serverLevel()).presentation.remove(player);
    }

    @SubscribeEvent
    public static void tick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level) || !level.dimension().equals(DigitalDimension.LEVEL)) return;
        var phases = get(level);
        phases.tickRecovery(level);
        if (level.getGameTime() % 6 == 0) phases.syncPlayers(level);
    }

    private void syncPlayers(ServerLevel level) {
        for (var player : level.players()) {
            if (player.isFakePlayer() || player.connection == null) continue;
            var pos = player.blockPosition();
            long region = FairyValleyLayout.region(pos.getX(), pos.getZ());
            int phase = isInValley(player) ? (unveiled(region) ? 2 : 1) : 0;
            long recoveryEnd = phase == 2 ? restoringUntil.getOrDefault(region, 0L) : 0;
            var previous = presentation.get(player);
            boolean refresh = previous == null || previous.region != region || previous.revision != revision;
            if (!refresh && previous.phase == phase && previous.recoveryEnd == recoveryEnd) continue;
            if (phase != 0) observeValley(player, region, phase);
            var visible = refresh ? nearbyUnveiled(region) : previous.visible;
            presentation.put(player, new PlayerView(region, revision, phase, visible, recoveryEnd));
            if (previous == null || previous.phase != phase || !previous.visible.equals(visible)) {
                if (player.connection.hasChannel(FairyValleyRegionsPayload.TYPE)) {
                    PacketDistributor.sendToPlayer(player, new FairyValleyRegionsPayload(phase, visible));
                } else if (player.connection.hasChannel(FairyValleyPhasePayload.TYPE)) {
                    PacketDistributor.sendToPlayer(player, new FairyValleyPhasePayload(phase));
                }
            }
            if ((previous == null || previous.recoveryEnd != recoveryEnd)
                    && player.connection.hasChannel(FairyValleyRecoveryPayload.TYPE)) {
                int remaining = (int) Math.clamp(recoveryEnd - level.getGameTime(), 0, RESTORATION_TICKS);
                PacketDistributor.sendToPlayer(player, new FairyValleyRecoveryPayload(remaining));
            }
        }
    }

    // Keep the first face per valley until one of those exact valleys is seen from both sides.
    static void observeValley(ServerPlayer player, long region, int phase) {
        if (player.isFakePlayer() || player.isSpectator() || MathAdvancements.completed(player, "digital/valley")) return;
        CompoundTag root = player.getPersistentData();
        CompoundTag persisted = root.getCompound(Player.PERSISTED_NBT_TAG);
        CompoundTag views = persisted.getCompound(SEEN_VALLEYS);
        String key = Long.toString(region);
        int previous = views.getByte(key);
        if (previous == phase) return;
        if (previous == 0) {
            views.putByte(key, (byte) phase);
            persisted.put(SEEN_VALLEYS, views);
            root.put(Player.PERSISTED_NBT_TAG, persisted);
        } else {
            MathAdvancements.award(player, "digital/valley");
            persisted.remove(SEEN_VALLEYS);
        }
    }

    private static FairyValleyPhases load(CompoundTag tag, HolderLookup.Provider registries) {
        var phases = new FairyValleyPhases();
        for (long key : tag.getLongArray("restored")) phases.regions.put(key, false);
        for (long key : tag.getLongArray("unveiled")) phases.regions.put(key, true);
        readFlowers(tag, "FlowerLocks", phases.flowerLocks);
        phases.flowerLocks.replaceAll((region, ids) -> {
            if (ids.size() <= BOSS_LIMIT) return ids;
            phases.setDirty();
            return new HashSet<>(ids.stream().sorted().limit(BOSS_LIMIT).toList());
        });
        readFlowers(tag, "MissedFlowerHits", phases.missedFlowerHits);
        for (long defeated : tag.getLongArray("PlayerDefeatedRegions")) phases.playerDefeated.add(defeated);
        for (Tag item : tag.getList("EmptyValleyRolls", Tag.TAG_COMPOUND)) {
            if (item instanceof CompoundTag roll) phases.emptyRolls.put(roll.getLong("Region"),
                    new EmptyRoll(roll.getLong("NextRoll"), Math.clamp(roll.getInt("Failures"), 0, 19)));
        }
        for (Tag item : tag.getList("RestoringValleys", Tag.TAG_COMPOUND)) {
            if (item instanceof CompoundTag restore) phases.restoringUntil.put(restore.getLong("Region"), restore.getLong("EndsAt"));
        }
        return phases;
    }

    private static void readFlowers(CompoundTag tag, String key, Map<Long, Set<UUID>> groups) {
        for (Tag item : tag.getList(key, Tag.TAG_COMPOUND)) {
            if (item instanceof CompoundTag entry && entry.hasUUID("Flower")) {
                groups.computeIfAbsent(entry.getLong("Region"), ignored -> new HashSet<>()).add(entry.getUUID("Flower"));
            }
        }
    }

    private static ListTag saveFlowers(Map<Long, Set<UUID>> groups) {
        var list = new ListTag();
        groups.forEach((region, residents) -> residents.forEach(flower -> {
            var record = new CompoundTag();
            record.putLong("Region", region);
            record.putUUID("Flower", flower);
            list.add(record);
        }));
        return list;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.putLongArray("restored", regions.entrySet().stream().filter(entry -> !entry.getValue())
                .mapToLong(Map.Entry::getKey).toArray());
        tag.putLongArray("unveiled", regions.entrySet().stream().filter(Map.Entry::getValue)
                .mapToLong(Map.Entry::getKey).toArray());
        tag.put("FlowerLocks", saveFlowers(flowerLocks));
        tag.put("MissedFlowerHits", saveFlowers(missedFlowerHits));
        tag.putLongArray("PlayerDefeatedRegions", playerDefeated.stream().mapToLong(Long::longValue).toArray());
        var rolls = new ListTag();
        emptyRolls.forEach((region, roll) -> {
            var record = new CompoundTag();
            record.putLong("Region", region);
            record.putLong("NextRoll", roll.tick());
            record.putInt("Failures", roll.failures());
            rolls.add(record);
        });
        tag.put("EmptyValleyRolls", rolls);
        var recoveries = new ListTag();
        restoringUntil.forEach((region, end) -> {
            var record = new CompoundTag();
            record.putLong("Region", region);
            record.putLong("EndsAt", end);
            recoveries.add(record);
        });
        tag.put("RestoringValleys", recoveries);
        return tag;
    }

    private record EmptyRoll(long tick, int failures) {}
    private record PlayerView(long region, long revision, int phase, List<Long> visible, long recoveryEnd) {}
}
