package com.freshfish.mathmaster.entity;

import com.freshfish.mathmaster.init.ModEntities;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;

public final class FairyFlowerSpikes extends Entity {
    public static final int WINDUP = 30, ACTIVE = 60, RETRACT = 10;
    public static final int DURATION = WINDUP + ACTIVE + RETRACT;
    public static final float HEIGHT = 2.85F, RADIUS = .53F;
    private static final int HIT_INTERVAL = 10, SCALE = 256;
    private static final double OCTAGON_EDGE = Math.sqrt(2) - 1;
    private static final float SEED_HEIGHT = .38F, SEED_RADIUS = .23F;
    private static final EntityDataAccessor<CompoundTag> LAYOUT =
            SynchedEntityData.defineId(FairyFlowerSpikes.class, EntityDataSerializers.COMPOUND_TAG);
    private final Map<UUID, Long> nextHit = new HashMap<>();
    private FairyValleyFlower owner;
    private long started = -1;
    private List<Vec3> sites = List.of();
    private boolean burstPlayed;
    private boolean retired;

    public FairyFlowerSpikes(EntityType<? extends FairyFlowerSpikes> type, Level level) {
        super(type, level);
        setNoGravity(true);
    }

    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(LAYOUT, new CompoundTag());
    }

    static FairyFlowerSpikes spawn(FairyValleyFlower flower, ServerLevel level, Variant variant, float yaw) {
        Vec3 origin = flower.position();
        var positions = new ArrayList<Vec3>();
        for (var offset : pattern(variant, yaw)) {
            Vec3 site = findSurface(level, origin.add(offset));
            if (site != null) positions.add(site.subtract(origin));
        }
        if (positions.isEmpty()) return null;
        var spikes = ModEntities.FAIRY_FLOWER_SPIKES.get().create(level);
        if (spikes == null) return null;
        spikes.setPos(origin);
        spikes.owner = flower;
        spikes.setLayout(level.getGameTime(), positions);
        if (!level.addFreshEntity(spikes)) return null;
        spikes.playSound(SoundEvents.ROOTED_DIRT_BREAK, 1.8F, .74F);
        return spikes;
    }

    private static List<Vec3> pattern(Variant variant, float yaw) {
        var positions = new ArrayList<Vec3>();
        double heading = -yaw * Mth.DEG_TO_RAD;
        if (variant == Variant.LINES) {
            for (int arm = 0; arm < 5; arm++) {
                float angle = (float) (heading + arm * Math.TAU / 5);
                for (int i = 0; i <= 16; i++) {
                    double t = i / 16.0;
                    double bend = 2.35 * Math.sin(Math.PI * t) + .28 * t;
                    positions.add(new Vec3(bend, 0, 2.35 + 11.65 * t).yRot(angle));
                }
            }
        } else {
            double halfAngle = Math.toRadians(32);
            for (int row = 0; row < 4; row++) {
                double radius = 4.2 + row * 3.3;
                int steps = Mth.ceil(2 * halfAngle * radius / .78);
                for (int i = 0; i <= steps; i++) {
                    double angle = heading + Mth.lerp(i / (double) steps, -halfAngle, halfAngle);
                    positions.add(new Vec3(radius * Math.sin(angle), 0, radius * Math.cos(angle)));
                }
            }
        }
        return positions;
    }

    private static Vec3 findSurface(ServerLevel level, Vec3 column) {
        if (!level.hasChunkAt(BlockPos.containing(column))) return null;
        Vec3 top = column.add(0, 2.75, 0);
        var hit = level.clip(new ClipContext(top, column.add(0, -4, 0), ClipContext.Block.COLLIDER,
                ClipContext.Fluid.NONE, CollisionContext.empty()));
        if (hit.getType() != HitResult.Type.BLOCK || hit.isInside()
                || level.getBlockState(hit.getBlockPos()).is(BlockTags.LEAVES)) return null;
        Vec3 site = hit.getLocation();
        Vec3 base = site.add(0, .02, 0);
        if (!level.getWorldBorder().isWithinBounds(BlockPos.containing(base))
                || !level.getFluidState(BlockPos.containing(base)).isEmpty()
                || level.clip(new ClipContext(base, site.add(0, HEIGHT, 0), ClipContext.Block.COLLIDER,
                        ClipContext.Fluid.NONE, CollisionContext.empty())).getType() != HitResult.Type.MISS) return null;
        return site;
    }

    private void setLayout(long start, List<Vec3> positions) {
        var layout = new CompoundTag();
        layout.putLong("Start", start);
        int[] coordinates = new int[positions.size() * 3];
        for (int i = 0; i < positions.size(); i++) {
            var p = positions.get(i);
            coordinates[3 * i] = (int) Math.round(p.x * SCALE);
            coordinates[3 * i + 1] = (int) Math.round(p.y * SCALE);
            coordinates[3 * i + 2] = (int) Math.round(p.z * SCALE);
        }
        layout.putIntArray("Sites", coordinates);
        entityData.set(LAYOUT, layout);
    }

    @Override public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (!LAYOUT.equals(key)) return;
        var layout = entityData.get(LAYOUT);
        started = layout.getLong("Start");
        int[] coordinates = layout.getIntArray("Sites");
        var positions = new ArrayList<Vec3>(coordinates.length / 3);
        for (int i = 0; i + 2 < coordinates.length; i += 3) {
            positions.add(new Vec3(coordinates[i] / (double) SCALE, coordinates[i + 1] / (double) SCALE,
                    coordinates[i + 2] / (double) SCALE));
        }
        sites = List.copyOf(positions);
    }

    public List<Vec3> sites() { return sites; }
    public float age(float partial) { return level().getGameTime() - started + partial; }
    void retire() { retired = true; }

    public static float spikeHeight(float age) {
        return Mth.lerp(growth(age), SEED_HEIGHT * Mth.clamp(age / 4, 0, 1), HEIGHT) * retreat(age);
    }

    public static float spikeRadius(float age) {
        return Mth.lerp(growth(age), SEED_RADIUS, RADIUS) * retreat(age);
    }

    private static float growth(float age) {
        return Mth.clamp((age - WINDUP) / 4, 0, 1);
    }

    private static float retreat(float age) {
        return 1 - Mth.clamp((age - WINDUP - ACTIVE) / RETRACT, 0, 1);
    }

    @Override public AABB getBoundingBoxForCulling() {
        return getBoundingBox().inflate(15, 4.5, 15).expandTowards(0, HEIGHT, 0);
    }

    @Override public boolean shouldRenderAtSqrDistance(double distanceSquared) { return distanceSquared < 64 * 64; }

    @Override protected void readAdditionalSaveData(CompoundTag tag) {}
    @Override protected void addAdditionalSaveData(CompoundTag tag) {}

    @Override public void tick() {
        super.tick();
        if (!(level() instanceof ServerLevel level)) return;
        if (retired || owner == null || !owner.isAlive() || owner.isRemoved() || owner.isNoAi()
                || level.getDifficulty() == Difficulty.PEACEFUL || age(0) >= DURATION) {
            discard();
            return;
        }
        float age = age(0);
        if (age < WINDUP || age >= WINDUP + ACTIVE) return;
        if (!burstPlayed) {
            burstPlayed = true;
            playSound(SoundEvents.DRIPSTONE_BLOCK_BREAK, 2F, .63F);
            playSound(SoundEvents.ROOTED_DIRT_BREAK, 1.5F, .91F);
        }
        float height = spikeHeight(age), radius = spikeRadius(age);
        long now = level.getGameTime();
        var source = damageSources().mobAttack(owner);
        var relative = position().scale(-1);
        for (var player : level.players()) {
            if (!player.isAlive() || player.isCreative() || player.isSpectator() || player.distanceToSqr(this) >= 18 * 18) continue;
            if (now < nextHit.getOrDefault(player.getUUID(), Long.MIN_VALUE)) continue;
            if (touches(player.getBoundingBox().move(relative), height, radius)
                    && FairyValleyTank.hurtPlayer(player, source, 20F, 15F, 10F)) {
                nextHit.put(player.getUUID(), now + HIT_INTERVAL);
            }
        }
    }

    private boolean touches(AABB player, float height, float radius) {
        for (var site : sites) {
            if (player.maxY <= site.y || player.minY >= site.y + height) continue;
            double dx = Math.abs(Mth.clamp(site.x, player.minX, player.maxX) - site.x);
            double dz = Math.abs(Mth.clamp(site.z, player.minZ, player.maxZ) - site.z);
            double width = radius * (1 - Math.max(0, player.minY - site.y) / height);
            if (Math.max(dx, dz) + OCTAGON_EDGE * Math.min(dx, dz) < width) return true;
        }
        return false;
    }

    enum Variant { LINES, WAVES }
}
