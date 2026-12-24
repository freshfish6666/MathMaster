package com.freshfish.mathmaster.entity;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.TagKey;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.neoforge.common.util.BlockSnapshot;

/** Original phase-sized fireball: direct player impact, then a separate cubic explosion. */
public final class AlgebraFireballEntity extends Projectile {
    public static final float SIZE = 2F;
    public static final float SECOND_PHASE_SIZE = 3F;
    public static final double SPEED = .6, EXPLOSION_SIZE = 3;
    public static final double SECOND_PHASE_EXPLOSION_SIZE = 4;
    public static final int LIFETIME = 200;
    public static final int BURN_SECONDS = 5;
    // Append to this projectile's previously empty data list; existing entity indices are unchanged.
    private static final EntityDataAccessor<Boolean> SECOND_PHASE = SynchedEntityData.defineId(
            AlgebraFireballEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDimensions SECOND_PHASE_DIMENSIONS = EntityDimensions.fixed(SECOND_PHASE_SIZE, SECOND_PHASE_SIZE);
    private int age;
    // Vanilla getOwner() drops removed owners; retain only runtime identity for orphan cleanup.
    private Entity lastKnownOwner;

    public AlgebraFireballEntity(EntityType<? extends AlgebraFireballEntity> type, Level level) {
        super(type, level);
        setNoGravity(true);
    }

    @Override public void setOwner(Entity owner) {
        super.setOwner(owner);
        if (owner != null) lastKnownOwner = owner;
    }

    private boolean ownerRemoved() {
        Entity owner = getOwner();
        if (owner != null) lastKnownOwner = owner;
        return lastKnownOwner != null && (lastKnownOwner.isRemoved() || lastKnownOwner.level() != level());
    }

    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) { builder.define(SECOND_PHASE, false); }
    public boolean isSecondPhase() { return entityData.get(SECOND_PHASE); }
    void setSecondPhase(boolean secondPhase) { entityData.set(SECOND_PHASE, secondPhase); }
    public float cubeSize() { return isSecondPhase() ? SECOND_PHASE_SIZE : SIZE; }
    public double explosionSize() { return isSecondPhase() ? SECOND_PHASE_EXPLOSION_SIZE : EXPLOSION_SIZE; }
    @Override public EntityDimensions getDimensions(Pose pose) {
        return isSecondPhase() ? SECOND_PHASE_DIMENSIONS : super.getDimensions(pose);
    }
    @Override public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (SECOND_PHASE.equals(key)) refreshDimensions();
    }
    @Override public boolean isPickable() { return !isRemoved(); }
    @Override public float getPickRadius() { return 0; }

    boolean loadedAndInside(AABB box) {
        return box.minY >= level().getMinBuildHeight() && box.maxY <= level().getMaxBuildHeight()
                && level().getWorldBorder().isWithinBounds(box)
                && level().hasChunksAt(BlockPos.containing(box.minX, box.minY, box.minZ),
                        BlockPos.containing(box.maxX, box.maxY, box.maxZ));
    }

    @Override public void tick() {
        if (isRemoved()) return;
        Vec3 movement = getDeltaMovement();
        if (!level().isClientSide && (age++ >= LIFETIME || !Double.isFinite(movement.lengthSqr())
                || movement.lengthSqr() > 64 || ownerRemoved()
                || !loadedAndInside(getBoundingBox().expandTowards(movement)))) { discard(); return; }
        super.tick(); // Retain vanilla owner UUID, projectile-shoot event and entity bookkeeping.
        setDeltaMovement(movement); // Fluid pushing must not turn this into a homing/dragged projectile.
        Vec3 start = getBoundingBox().getCenter(), end = start.add(movement);
        if (!level().isClientSide) {
            HitResult hit = firstImpact(start, end);
            if (hit != null && !EventHooks.onProjectileImpact(this, hit)) {
                setPos(hit.getLocation().subtract(0, cubeSize() / 2, 0));
                explode(hit instanceof EntityHitResult entityHit && entityHit.getEntity() instanceof Player player
                        ? player : null);
                return;
            }
        } else {
            // Original three-dimensional geometry is drawn by AlgebraFireballRenderer.
            for (int i = 0; i < 8; i++) {
                Vec3 offset = new Vec3(random.nextGaussian(), random.nextGaussian(), random.nextGaussian()).normalize().scale(cubeSize() * .45);
                Vec3 point = start.add(offset);
                level().addParticle(ParticleTypes.FLAME, point.x, point.y, point.z,
                        -movement.x * .05, -movement.y * .05, -movement.z * .05);
            }
            level().addParticle(ParticleTypes.SMOKE, start.x, start.y, start.z, 0, .01, 0);
        }
        setPos(position().add(movement));
    }

    private HitResult firstImpact(Vec3 start, Vec3 end) {
        AABB swept = getBoundingBox().expandTowards(getDeltaMovement());
        HitResult nearest = null;
        double distance = Double.POSITIVE_INFINITY;
        // Minkowski expansion tests the whole phase-sized body, including off-center wall hits.
        for (BlockPos pos : BlockPos.betweenClosed(BlockPos.containing(swept.minX, swept.minY, swept.minZ),
                BlockPos.containing(swept.maxX, swept.maxY, swept.maxZ))) {
            for (AABB local : level().getBlockState(pos).getCollisionShape(level(), pos, CollisionContext.empty()).toAabbs()) {
                AABB expanded = local.move(pos).inflate(cubeSize() / 2);
                Vec3 point = expanded.contains(start) ? start : expanded.clip(start, end).orElse(null);
                if (point != null && start.distanceToSqr(point) < distance) {
                    distance = start.distanceToSqr(point);
                    nearest = new BlockHitResult(point, Direction.getNearest(-getDeltaMovement().x,
                            -getDeltaMovement().y, -getDeltaMovement().z), pos.immutable(), expanded.contains(start));
                }
            }
        }
        for (Player player : level().getEntitiesOfClass(Player.class, swept, player -> player.isAlive()
                && !player.isCreative() && !player.isSpectator())) {
            AABB expanded = player.getBoundingBox().inflate(cubeSize() / 2);
            Vec3 point = expanded.contains(start) ? start : expanded.clip(start, end).orElse(null);
            if (point != null && start.distanceToSqr(point) < distance) {
                distance = start.distanceToSqr(point);
                nearest = new EntityHitResult(player, point);
            }
        }
        return nearest;
    }

    @Override public boolean hurt(DamageSource source, float amount) {
        // An attack can arrive before this projectile's next tick after its shooter unloads.
        if (!level().isClientSide && ownerRemoved()) { discard(); return false; }
        if (isRemoved() || isInvulnerableTo(source) || amount <= 0
                || source.getEntity() instanceof AlgebraCondemnedEntity
                || source.getEntity() instanceof SkeletonDemonEntity) return false;
        if (!level().isClientSide) explode(null);
        return true;
    }

    public AABB explosionBounds() {
        double size = explosionSize();
        return AABB.ofSize(getBoundingBox().getCenter(), size, size, size);
    }

    private void explode(Player directVictim) {
        if (isRemoved() || !(level() instanceof ServerLevel level)) return;
        Vec3 center = getBoundingBox().getCenter();
        AABB bounds = explosionBounds();
        // Remove first: a later hit/attack in this tick must not deliver a second explosion.
        discard();
        boolean mayPair = directVictim != null && directVictim.invulnerableTime <= 10;
        boolean directAccepted = directVictim != null && hurtAndIgnite(directVictim,
                new FireballSource(new DamageSource(registryAccess().registryOrThrow(Registries.DAMAGE_TYPE)
                        .getHolderOrThrow(DamageTypes.FIREBALL), this, getOwner()), center, false), AlgebraCondemnedDamage.FIREBALL_DIRECT);
        DamageSource source = new FireballSource(damageSources().explosion(this, getOwner()), center, false);
        for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, bounds, entity -> entity.isAlive()
                && !(entity instanceof AlgebraCondemnedEntity) && !(entity instanceof SkeletonDemonEntity)
                && !entity.isSpectator() && (!(entity instanceof Player player) || !player.isCreative()))) {
            DamageSource explosionSource = mayPair && directAccepted && victim == directVictim
                    ? new FireballSource(source, center, true) : source;
            if (hurtAndIgnite(victim, explosionSource, AlgebraCondemnedDamage.FIREBALL_EXPLOSION))
                AlgebraFireballEffects.knockback(victim, center);
        }
        AlgebraFireballEffects.destroyBlocks(level, this, bounds);
        igniteBlocks(level, bounds);
        // Cubic damage is authoritative; visual bursts use that same box instead of a large emitter.
        level.sendParticles(ParticleTypes.EXPLOSION, center.x, center.y, center.z, 1, 0, 0, 0, 0);
        double spread = explosionSize() * .15;
        level.sendParticles(ParticleTypes.FLAME, center.x, center.y, center.z, 35, spread, spread, spread, .04);
        AlgebraCondemnedAudio.Cue.FIREBALL_EXPLODE.play(this, center);
        level.gameEvent(GameEvent.EXPLODE, center, GameEvent.Context.of(this));
    }

    private boolean hurtAndIgnite(LivingEntity victim, DamageSource source, float damage) {
        boolean accepted = victim.hurt(source, damage);
        if (accepted && !victim.fireImmune()) victim.igniteForSeconds(BURN_SECONDS);
        return accepted;
    }

    private static final class FireballSource extends DamageSource {
        private final boolean afterOwnDirectHit;
        FireballSource(DamageSource original, Vec3 center, boolean afterOwnDirectHit) {
            super(original.typeHolder(), original.getDirectEntity(), original.getEntity(), center);
            this.afterOwnDirectHit = afterOwnDirectHit;
        }
        @Override public boolean scalesWithDifficulty() { return false; }
        @Override public boolean is(TagKey<DamageType> tag) {
            // Only the directly hit victim's explosion bypasses the cooldown just created by this ball.
            // Existing invulnerability, armor, shields and damage events still run; no entity fields reset.
            return tag.equals(DamageTypeTags.NO_KNOCKBACK)
                    || afterOwnDirectHit && tag.equals(DamageTypeTags.BYPASSES_COOLDOWN) || super.is(tag);
        }
    }

    private void igniteBlocks(ServerLevel level, AABB bounds) {
        if (getOwner() == null || !EventHooks.canEntityGrief(level, getOwner())) return;
        for (BlockPos cursor : BlockPos.betweenClosed(BlockPos.containing(bounds.minX, bounds.minY, bounds.minZ),
                BlockPos.containing(bounds.maxX, bounds.maxY, bounds.maxZ))) {
            BlockPos pos = cursor.immutable();
            if (!bounds.contains(Vec3.atCenterOf(pos)) || !level.isInWorldBounds(pos)
                    || !level.getWorldBorder().isWithinBounds(pos)
                    || !level.hasChunksAt(pos.offset(-1, -1, -1), pos.offset(1, 1, 1))
                    || !level.isEmptyBlock(pos) || !TerrainProtection.allows(level, pos, true)) continue;
            var fire = BaseFireBlock.getState(level, pos);
            // Use native fire survival and check placement protection before changing the block.
            if (fire.canSurvive(level, pos) && !EventHooks.onBlockPlace(this,
                    BlockSnapshot.create(level.dimension(), level, pos), Direction.UP) && level.isEmptyBlock(pos))
                level.setBlockAndUpdate(pos, fire);
        }
    }

    @Override protected void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putBoolean("AlgebraFireballSecondPhase", isSecondPhase());
    }
    @Override protected void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        setSecondPhase(tag.getBoolean("AlgebraFireballSecondPhase"));
    }
}
