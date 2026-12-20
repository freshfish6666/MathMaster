package com.freshfish.mathmaster.entity;

import com.freshfish.mathmaster.MathMaster;
import com.freshfish.mathmaster.init.ModEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.EventHooks;

/** Straight visible projectile. Clip every step to the remaining path budget before collision. */
public final class PrimeBulletEntity extends Projectile {
    public static final double RANGE = 12, SPEED = 1.5;
    public static final ResourceKey<DamageType> DAMAGE = ResourceKey.create(Registries.DAMAGE_TYPE,
            ResourceLocation.fromNamespaceAndPath(MathMaster.MODID, "prime_bullet"));
    private float damage;
    private double travelled;
    private int age;
    public double visualTrailLength() { return Math.min(.8,travelled); }

    public PrimeBulletEntity(EntityType<? extends PrimeBulletEntity> type, Level level) {
        super(type, level); setNoGravity(true);
    }
    public static PrimeBulletEntity shot(ServerPlayer player, float damage, float yaw, float pitch) {
        var bullet = new PrimeBulletEntity(ModEntities.PRIME_BULLET.get(), player.level());
        bullet.setOwner(player);
        bullet.damage = Math.clamp(damage, 0, 100);
        bullet.setPos(player.getEyePosition().add(0, -.12, 0));
        Vec3 direction = Vec3.directionFromRotation(pitch, yaw);
        bullet.shoot(direction.x, direction.y, direction.z, (float)SPEED, 0);
        return bullet;
    }
    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) {}
    @Override protected boolean canHitEntity(Entity target) {
        return target != getOwner() && super.canHitEntity(target);
    }
    @Override public void tick() {
        if (isRemoved()) return;
        Vec3 velocity = getDeltaMovement();
        double remaining = RANGE - travelled;
        if (!level().isClientSide && (age++ >= 40 || remaining <= 1.0E-7
                || !Double.isFinite(velocity.lengthSqr()) || velocity.lengthSqr() < 1.0E-10
                || getOwner() == null || getOwner().isRemoved() || getOwner().level() != level())) {
            discard(); return;
        }
        Vec3 step = velocity.normalize().scale(Math.min(Math.min(velocity.length(), SPEED), Math.max(0, remaining)));
        Vec3 start = position(), end = start.add(step);
        if (!level().isClientSide && (!level().hasChunksAt(BlockPos.containing(start), BlockPos.containing(end))
                || !level().getWorldBorder().isWithinBounds(BlockPos.containing(end))
                || end.y < level().getMinBuildHeight() || end.y >= level().getMaxBuildHeight())) { discard(); return; }
        super.tick();
        setDeltaMovement(velocity);
        if (!level().isClientSide) {
            HitResult hit = level().clip(new ClipContext(start, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
            Vec3 clippedEnd = hit.getType() == HitResult.Type.MISS ? end : hit.getLocation();
            var entityHit = ProjectileUtil.getEntityHitResult(this, start, clippedEnd,
                    getBoundingBox().expandTowards(step).inflate(.5), this::canHitEntity, Math.nextUp(start.distanceToSqr(clippedEnd)));
            if (entityHit != null) hit = entityHit;
            if (hit.getType() != HitResult.Type.MISS && !EventHooks.onProjectileImpact(this, hit)) {
                setPos(hit.getLocation());
                hitTargetOrDeflectSelf(hit);
                if (isRemoved()) return;
            }
        }
        setPos(end);
        travelled += step.length();
        updateRotation();
        if (!level().isClientSide && travelled >= RANGE - 1.0E-7) discard();
    }
    @Override protected void onHit(HitResult result) {
        if (!level().isClientSide) {
            if (result instanceof EntityHitResult entityHit) {
                DamageSource source = new DamageSource(registryAccess().registryOrThrow(Registries.DAMAGE_TYPE)
                        .getHolderOrThrow(DAMAGE), this, getOwner());
                entityHit.getEntity().hurt(source, damage);
            }
            discard(); // Single impact, including native immunity, shield blocks and cancelled damage.
        }
    }
    @Override protected void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag); tag.putFloat("PrimeDamage", damage); tag.putDouble("PrimeTravelled", travelled);
    }
    @Override protected void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        damage = Float.isFinite(tag.getFloat("PrimeDamage")) ? Math.clamp(tag.getFloat("PrimeDamage"), 0, 100) : 0;
        travelled = Double.isFinite(tag.getDouble("PrimeTravelled")) ? Math.clamp(tag.getDouble("PrimeTravelled"), 0, RANGE) : RANGE;
    }
}
