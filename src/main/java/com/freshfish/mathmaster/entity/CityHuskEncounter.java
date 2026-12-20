package com.freshfish.mathmaster.entity;

import com.freshfish.mathmaster.advancement.MathAdvancements;
import com.freshfish.mathmaster.dimension.DigitalDimension;
import com.freshfish.mathmaster.init.ModEntities;
import com.freshfish.mathmaster.network.CityHuntStatePayload;
import com.freshfish.mathmaster.network.CityHuskCuePayload;
import com.freshfish.mathmaster.network.CityHuskFinalePayload;
import com.freshfish.mathmaster.worldgen.FractalCityLayout;
import com.freshfish.mathmaster.worldgen.FractalCityRewards;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.IntArrayTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** One shared encounter per four-district city, stored alongside the resident index. */
public final class CityHuskEncounter {
    private static final int THRESHOLD = 9;
    private static final int HUNT = 19;
    private static final int SLEEP_DELAY = 60 * 20;
    private static final TicketType<BlockPos> CENTRE = TicketType.create("mathmaster_husk_centre", BlockPos::compareTo, 40);

    private final BlockPos city;
    private final BlockPos center;
    private final Set<BlockPos> opened = new HashSet<>();
    private final Set<UUID> contributors = new HashSet<>();
    private boolean defeated;
    private UUID resident;
    private float health = CityHusk.HEALTH;
    private long emptySince = -1;
    private UUID focus, latest;
    private long lockedUntil;
    private long retryAt;
    private CityHuntStatePayload snapshot;

    CityHuskEncounter(BlockPos city) {
        this.city = city;
        int half = FractalCityLayout.DISTRICT_CHUNKS * 16;
        center = new BlockPos(city.getX() + half, FractalCityLayout.STREET_Y, city.getZ() + half);
    }

    public static void opened(ServerPlayer player, BlockPos pos) {
        ServerLevel level = player.serverLevel();
        if (!level.dimension().equals(DigitalDimension.LEVEL) || !FractalCityRewards.isFixedChest(pos)) return;
        var city = FractalCityLayout.cityOrigin(new ChunkPos(pos));
        if (!CityHuskResidents.eligible(player, city)) return;
        var index = CityHuskResidents.get(level);
        var encounter = index.encounter(city);
        if (!encounter.opened.add(pos.immutable())) return;
        index.setDirty();
        int count = encounter.opened.size();
        if (count >= HUNT) encounter.snapshot = null;
        if (encounter.defeated) return;
        encounter.contributors.add(player.getUUID());
        if (count == 3 || count == 6 || count == 8) encounter.signal(level, count);
        if (count == HUNT) {
            encounter.focus = player.getUUID();
            encounter.latest = null;
            encounter.lockedUntil = 0;
            if (encounter.resident != null && level.getEntity(encounter.resident) instanceof CityHusk husk) {
                husk.startHunt();
            }
            encounter.signal(level, HUNT);
        }
        if (count > HUNT) encounter.latest = player.getUUID();
        if (count >= THRESHOLD) index.activate(encounter);
    }

    /** Only a real lock or a successful flash on this city's active resident counts. */
    static void assist(CityHusk husk, ServerPlayer player) {
        if (!husk.citySummoned() || !husk.eligible(player)) return;
        var index = CityHuskResidents.get(player.serverLevel());
        var encounter = index.encounter(husk.homeCity());
        if (encounter.owns(husk) && encounter.contributors.add(player.getUUID())) index.setDirty();
    }

    /** The successful table transaction belongs to this city, regardless of the negatives' origin. */
    public static void developed(ServerPlayer player, BlockPos table) {
        ServerLevel level = player.serverLevel();
        if (!DigitalDimension.LEVEL.equals(level.dimension())) return;
        var city = FractalCityLayout.cityOrigin(new ChunkPos(table));
        if (!FractalCityLayout.containsCity(city, table) || !CityHuskResidents.eligible(player, city)) return;
        var index = CityHuskResidents.get(level);
        var encounter = index.encounter(city);
        if (!encounter.available()) return;
        UUID id = encounter.resident;
        var participants = level.players().stream()
                .filter(p -> p == player || encounter.contributors.contains(p.getUUID()) && CityHuskResidents.eligible(p, city))
                .toList();
        // Commit before broadcasting. An unloaded resident will fail its ownership check on return.
        encounter.resolve(index);
        long start = level.getGameTime() + CityHuskFinalePayload.DELAY;
        Vec3 origin = Vec3.atLowerCornerOf(encounter.center);
        float yaw = 0;
        if (id != null) {
            if (level.getEntity(id) instanceof CityHusk husk && husk.isAlive()) {
                origin = husk.position();
                yaw = husk.yBodyRot;
                husk.beginZero(start);
                index.retire(husk, start + CityHusk.ZERO_TICKS);
            }
            index.forget(level, id);
        }
        CityHuskFinale.begin(level, new CityHuskFinalePayload(city, origin, yaw, start));
        for (var participant : participants) {
            MathAdvancements.afterScene(participant, "digital/zero", CityHuskFinalePayload.DELAY + CityHusk.ZERO_TICKS);
        }
    }

    boolean hunting() {
        return !defeated && opened.size() >= HUNT;
    }

    CityHuntStatePayload snapshot() {
        if (snapshot == null) {
            // A resolved encounter still reveals the remaining chests at the same threshold.
            List<BlockPos> gold = opened.size() < HUNT ? List.of() : FractalCityRewards.fixedChests(city)
                    .stream().filter(pos -> !opened.contains(pos)).toList();
            snapshot = new CityHuntStatePayload(city, hunting(), gold);
        }
        return snapshot;
    }

    void signal(ServerLevel level, int stage) {
        for (ServerPlayer player : level.players()) {
            if (CityHuskResidents.eligible(player, city)) CityHuskCuePayload.send(player, center, stage);
        }
    }

    boolean owns(CityHusk husk) {
        return husk.getUUID().equals(resident);
    }

    void rememberHealth(CityHuskResidents index, CityHusk husk) {
        if (owns(husk) && husk.isAlive() && husk.getHealth() != health) {
            health = husk.getHealth();
            index.setDirty();
        }
    }

    void defeated(CityHuskResidents index, CityHusk husk) {
        if (owns(husk)) resolve(index);
    }

    private void resolve(CityHuskResidents index) {
        defeated = true;
        contributors.clear();
        focus = latest = resident = null;
        lockedUntil = 0;
        snapshot = null;
        index.setDirty();
    }

    /** Select only at a safe action boundary. Losing the old player can cut a lock short. */
    ServerPlayer target(ServerLevel level, CityHusk husk, ServerPlayer current) {
        long now = level.getGameTime();
        if (current != null && (now < lockedUntil || latest == null)) return current;
        // Further openings during the roar cannot displace the nineteenth opener.
        ServerPlayer chosen = current == null ? find(level, focus) : null;
        if (chosen == null) {
            chosen = find(level, latest);
            if (latest != null) {
                latest = null;
                CityHuskResidents.get(level).setDirty();
            }
        }
        if (chosen == null) chosen = current;
        if (chosen == null) {
            chosen = level.players().stream().filter(husk::eligible)
                    .min(Comparator.comparingDouble(player -> husk.distanceToSqr(player))).orElse(null);
        }
        UUID next = chosen == null ? null : chosen.getUUID();
        if (!java.util.Objects.equals(focus, next) || chosen != null && lockedUntil == 0) {
            focus = next;
            lockedUntil = chosen == null ? 0 : now + CityHusk.LOCK_TICKS;
            CityHuskResidents.get(level).setDirty();
        }
        return chosen;
    }

    private ServerPlayer find(ServerLevel level, UUID id) {
        if (id == null) return null;
        for (var player : level.players()) {
            if (id.equals(player.getUUID()) && CityHuskResidents.eligible(player, city)) return player;
        }
        return null;
    }

    boolean available() {
        return !defeated && opened.size() >= THRESHOLD;
    }

    boolean hasResident() {
        return resident != null;
    }

    /** Only live, assembling or recently vacated cities are polled. No chunk is kept awake for sleep. */
    boolean update(ServerLevel level, CityHuskResidents index, Set<BlockPos> occupied) {
        if (!available()) return false;
        long now = level.getGameTime();
        if (emptySince >= 0 && now - emptySince >= SLEEP_DELAY) {
            if (resident != null) {
                if (level.getEntity(resident) instanceof CityHusk husk) {
                    rememberHealth(index, husk);
                    CityHuskReassembly.scatterForSleep(level, husk);
                    husk.discard();
                }
                // An unloaded incarnation will be rejected by UUID when its chunk comes back.
                index.forget(level, resident);
            }
            focus = latest = resident = null;
            lockedUntil = retryAt = 0;
            emptySince = -1;
            index.setDirty();
        }
        if (!occupied.contains(city)) {
            if (emptySince < 0) {
                emptySince = now;
                focus = latest = null;
                lockedUntil = 0;
                index.setDirty();
            }
            return hasResident();
        }
        if (emptySince >= 0) {
            emptySince = -1;
            index.setDirty();
        }
        if (resident != null && index.tracked(resident)) return true;
        if (now < retryAt) return true;
        retryAt = now + 10;

        // The ninth chest can be well outside simulation distance from the plaza.
        var chunk = new ChunkPos(center);
        // Short-lived loading only. The resident owns the movable ticking ticket once spawned.
        level.getChunkSource().addRegionTicket(CENTRE, chunk, 3, city);
        for (int x = chunk.x - 1; x <= chunk.x; x++) {
            for (int z = chunk.z - 1; z <= chunk.z; z++) {
                if (!level.hasChunk(x, z) || !level.areEntitiesLoaded(ChunkPos.asLong(x, z))) return true;
            }
        }
        var husk = ModEntities.CITY_HUSK.get().create(level);
        if (husk == null) return true;
        Vec3 spawn = findSpawn(level, husk);
        if (spawn == null) return true;
        husk.moveTo(spawn.x, spawn.y, spawn.z, 0, 0);
        husk.awaken(city, health);
        resident = husk.getUUID();
        if (!level.addFreshEntity(husk)) {
            resident = null;
            return true;
        }
        index.setDirty();
        signal(level, THRESHOLD);
        return true;
    }

    private Vec3 findSpawn(ServerLevel level, CityHusk husk) {
        // The city center is the intersection of four blocks. Search outward only if occupied or modified.
        for (var pos : BlockPos.withinManhattan(center, 8, 0, 8)) {
            var feet = new Vec3(pos.getX(), pos.getY(), pos.getZ());
            AABB body = husk.getDimensions(husk.getPose()).makeBoundingBox(feet);
            AABB floor = new AABB(feet.x - .25, feet.y - .15, feet.z - .25, feet.x + .25, feet.y, feet.z + .25);
            if (level.getWorldBorder().isWithinBounds(body) && !level.noBlockCollision(husk, floor)
                    && level.noCollision(husk, body) && !level.containsAnyLiquid(body)
                    && level.getEntities(husk, body, e -> e instanceof LivingEntity && e.isAlive()).isEmpty()) return feet;
        }
        return null;
    }

    CompoundTag save() {
        var tag = new CompoundTag();
        tag.putLong("City", city.asLong());
        tag.putLongArray("Opened", opened.stream().mapToLong(BlockPos::asLong).sorted().toArray());
        if (!contributors.isEmpty()) {
            var players = new ListTag();
            for (UUID id : contributors) players.add(NbtUtils.createUUID(id));
            tag.put("Contributors", players);
        }
        tag.putBoolean("Defeated", defeated);
        tag.putFloat("Health", health);
        tag.putLong("EmptySince", emptySince);
        if (resident != null) tag.putUUID("Resident", resident);
        if (focus != null) tag.putUUID("Focus", focus);
        if (latest != null) tag.putUUID("Latest", latest);
        tag.putLong("LockedUntil", lockedUntil);
        return tag;
    }

    static CityHuskEncounter load(BlockPos city, CompoundTag tag) {
        var state = new CityHuskEncounter(city);
        for (long key : tag.getLongArray("Opened")) {
            BlockPos pos = BlockPos.of(key);
            if (FractalCityLayout.containsCity(city, pos) && FractalCityRewards.isFixedChest(pos)) state.opened.add(pos);
        }
        state.defeated = tag.getBoolean("Defeated");
        if (!state.defeated) {
            for (Tag id : tag.getList("Contributors", Tag.TAG_INT_ARRAY)) {
                if (id instanceof IntArrayTag array && array.size() == 4) state.contributors.add(NbtUtils.loadUUID(id));
            }
        }
        float health = tag.getFloat("Health");
        if (Float.isFinite(health) && health > 0) state.health = Mth.clamp(health, .001F, CityHusk.HEALTH);
        if (state.available()) {
            if (tag.hasUUID("Resident")) state.resident = tag.getUUID("Resident");
            if (state.hunting()) {
                if (tag.hasUUID("Focus")) state.focus = tag.getUUID("Focus");
                if (tag.hasUUID("Latest")) state.latest = tag.getUUID("Latest");
                state.lockedUntil = tag.getLong("LockedUntil");
            }
            if (tag.contains("EmptySince")) state.emptySince = tag.getLong("EmptySince");
        }
        return state;
    }
}
