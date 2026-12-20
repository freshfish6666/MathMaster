package com.freshfish.mathmaster.entity;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.neoforged.neoforge.event.EventHooks;

/** One-block player-counterable fireball; monsters never receive its blast or environmental fire. */
public final class AlgebraOrbitFireballEntity extends Projectile {
    public static final float SIZE = 1F;
    public static final double SPEED = .6, EXPLOSION_SIZE = 2;
    public static final int FLYING_LIFETIME = 200;
    private static final EntityDataAccessor<Integer> BOSS_ID = SynchedEntityData.defineId(AlgebraOrbitFireballEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> SLOT = SynchedEntityData.defineId(AlgebraOrbitFireballEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Long> ORBIT_START = SynchedEntityData.defineId(AlgebraOrbitFireballEntity.class, EntityDataSerializers.LONG);
    private static final EntityDataAccessor<Boolean> FLYING = SynchedEntityData.defineId(AlgebraOrbitFireballEntity.class, EntityDataSerializers.BOOLEAN);
    private int flyingAge;

    public AlgebraOrbitFireballEntity(EntityType<? extends AlgebraOrbitFireballEntity> type, Level level) {
        super(type, level); setNoGravity(true);
    }
    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(BOSS_ID, -1); builder.define(SLOT, 0);
        builder.define(ORBIT_START, Long.MIN_VALUE); builder.define(FLYING, false);
    }
    public boolean isFlying() { return entityData.get(FLYING); }
    public int orbitSlot() { return entityData.get(SLOT); }
    public long orbitStart() { return entityData.get(ORBIT_START); }
    public AlgebraCondemnedEntity orbitBoss() {
        if (getOwner() instanceof AlgebraCondemnedEntity boss) return boss;
        return level().getEntity(entityData.get(BOSS_ID)) instanceof AlgebraCondemnedEntity boss ? boss : null;
    }
    void beginOrbit(AlgebraCondemnedEntity boss, int slot, long start) {
        setOwner(boss); entityData.set(BOSS_ID, boss.getId()); entityData.set(SLOT, slot);
        entityData.set(ORBIT_START, start); entityData.set(FLYING, false);
        setPos(AlgebraCondemnedOrbitFireballs.orbitCenter(boss.position(), 0, slot).subtract(0, SIZE / 2, 0));
        setDeltaMovement(Vec3.ZERO);
    }
    @Override public boolean isPickable() { return !isRemoved(); }
    @Override public float getPickRadius() { return 0; }

    boolean loadedAndInside(AABB box) {
        return box.minY >= level().getMinBuildHeight() && box.maxY <= level().getMaxBuildHeight()
                && level().getWorldBorder().isWithinBounds(box)
                && level().hasChunksAt(BlockPos.containing(box.minX, box.minY, box.minZ),
                        BlockPos.containing(box.maxX, box.maxY, box.maxZ));
    }

    void orbitTo(Vec3 center) {
        if (isRemoved() || isFlying() || level().isClientSide) return;
        moveCenter(center, false);
        setDeltaMovement(Vec3.ZERO);
    }
    boolean launchAt(Player player) {
        if (isRemoved() || isFlying() || level().isClientSide) return false;
        Vec3 direction = player.getBoundingBox().getCenter().subtract(getBoundingBox().getCenter()).normalize();
        if (direction.lengthSqr() < .99 || !Double.isFinite(direction.lengthSqr())) return false;
        entityData.set(FLYING, true); flyingAge = 0;
        setDeltaMovement(direction.scale(SPEED)); hasImpulse = true;
        AlgebraCondemnedAudio.Cue.ORBIT_RELEASE.play(this, getBoundingBox().getCenter());
        return true;
    }

    @Override public void tick() {
        if (isRemoved()) return;
        Vec3 movement = getDeltaMovement();
        var boss = orbitBoss();
        if (!level().isClientSide && (boss == null || boss.isRemoved() || boss.level() != level()
                || !loadedAndInside(getBoundingBox())
                || !isFlying() && (!boss.isAlive() || boss.isNoAi() || boss.isPassenger() || !boss.isNoGravity())
                || isFlying() && (flyingAge++ >= FLYING_LIFETIME || !Double.isFinite(movement.lengthSqr()) || movement.lengthSqr() > 64))) {
            discard(); return;
        }
        super.tick();
        if (isFlying()) {
            setDeltaMovement(movement); // Ignore fluid drag/pushing after the direction is committed.
            if (!level().isClientSide) moveCenter(getBoundingBox().getCenter().add(movement), true);
            else setPos(position().add(movement));
        } else if (!level().isClientSide) {
            // Also catches a player walking into a stationary orb, regardless of entity tick order.
            moveCenter(getBoundingBox().getCenter(), false);
            setDeltaMovement(Vec3.ZERO);
        } else if (boss != null && orbitStart() != Long.MIN_VALUE) {
            setPos(AlgebraCondemnedOrbitFireballs.orbitCenter(boss.position(), level().getGameTime() - orbitStart(), orbitSlot()).subtract(0, SIZE / 2, 0));
        }
        if (level().isClientSide && !isRemoved()) {
            Vec3 center = getBoundingBox().getCenter();
            level().addParticle(ParticleTypes.SMALL_FLAME, center.x, center.y, center.z, 0, .005, 0);
        }
    }

    private void moveCenter(Vec3 destination, boolean hitBlocks) {
        Vec3 start = getBoundingBox().getCenter(), delta = destination.subtract(start);
        AABB swept = getBoundingBox().expandTowards(delta);
        if (!loadedAndInside(swept)) { discard(); return; }
        HitResult nearest = null; double distance = Double.POSITIVE_INFINITY;
        if (hitBlocks) for (BlockPos pos : BlockPos.betweenClosed(BlockPos.containing(swept.minX, swept.minY, swept.minZ), BlockPos.containing(swept.maxX, swept.maxY, swept.maxZ))) {
            for (AABB shape : level().getBlockState(pos).getCollisionShape(level(), pos, CollisionContext.empty()).toAabbs()) {
                AABB expanded = shape.move(pos).inflate(SIZE / 2);
                Vec3 point = expanded.contains(start) ? start : expanded.clip(start, destination).orElse(null);
                if (point != null && start.distanceToSqr(point) < distance) {
                    distance = start.distanceToSqr(point);
                    nearest = new BlockHitResult(point, Direction.getNearest(-delta.x, -delta.y, -delta.z), pos.immutable(), expanded.contains(start));
                }
            }
        }
        for (Player player : level().getEntitiesOfClass(Player.class, swept, p -> p.isAlive() && !p.isCreative() && !p.isSpectator())) {
            AABB expanded = player.getBoundingBox().inflate(SIZE / 2);
            Vec3 point = expanded.contains(start) ? start : expanded.clip(start, destination).orElse(null);
            if (point != null && start.distanceToSqr(point) < distance) {
                distance = start.distanceToSqr(point); nearest = new EntityHitResult(player, point);
            }
        }
        if (nearest != null && !EventHooks.onProjectileImpact(this, nearest)) {
            setPos(nearest.getLocation().subtract(0, SIZE / 2, 0)); explode(); return;
        }
        setPos(destination.subtract(0, SIZE / 2, 0));
    }

    @Override public boolean hurt(DamageSource source, float amount) {
        if (isRemoved() || amount <= 0 || isInvulnerableTo(source) || !(source.getEntity() instanceof Player)) return false;
        if (!level().isClientSide) explode();
        return true;
    }
    public AABB explosionBounds() { return AABB.ofSize(getBoundingBox().getCenter(), EXPLOSION_SIZE, EXPLOSION_SIZE, EXPLOSION_SIZE); }

    private void explode() {
        if (isRemoved() || !(level() instanceof ServerLevel level)) return;
        Vec3 center = getBoundingBox().getCenter(); AABB bounds = explosionBounds();
        discard(); // Arrow/contact callbacks in the same tick cannot explode it twice.
        var nativeSource = damageSources().explosion(this, getOwner());
        DamageSource source = new DamageSource(nativeSource.typeHolder(), this, getOwner(), center) {
            @Override public boolean scalesWithDifficulty() { return false; }
            @Override public boolean is(TagKey<DamageType> tag) {
                return tag.equals(DamageTypeTags.NO_KNOCKBACK) || super.is(tag);
            }
        };
        for (Player player : level.getEntitiesOfClass(Player.class, bounds, p -> p.isAlive() && !p.isCreative() && !p.isSpectator()))
            if (player.hurt(source, AlgebraCondemnedDamage.ORBIT_FIREBALL)) AlgebraFireballEffects.knockback(player, center);
        AlgebraFireballEffects.destroyBlocks(level, this, bounds);
        level.sendParticles(ParticleTypes.EXPLOSION, center.x, center.y, center.z, 1, 0, 0, 0, 0);
        level.sendParticles(ParticleTypes.SMALL_FLAME, center.x, center.y, center.z, 12, .25, .25, .25, .015);
        AlgebraCondemnedAudio.Cue.ORBIT_EXPLODE.play(this, center);
        level.gameEvent(GameEvent.EXPLODE, center, GameEvent.Context.of(this));
    }

    @Override protected void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("OrbitBossId", entityData.get(BOSS_ID)); tag.putInt("OrbitSlot", orbitSlot());
        tag.putLong("OrbitStart", orbitStart()); tag.putBoolean("OrbitFlying", isFlying());
    }
    @Override protected void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        entityData.set(BOSS_ID, tag.contains("OrbitBossId") ? tag.getInt("OrbitBossId") : -1);
        entityData.set(SLOT, Math.floorMod(tag.getInt("OrbitSlot"), 4));
        entityData.set(ORBIT_START, tag.contains("OrbitStart") ? tag.getLong("OrbitStart") : Long.MIN_VALUE);
        entityData.set(FLYING, tag.getBoolean("OrbitFlying"));
    }
}
