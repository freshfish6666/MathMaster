package com.freshfish.mathmaster.entity;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.neoforged.neoforge.event.EventHooks;

public final class FairyTankShell extends Projectile {
    public static final float SIZE = .6F;
    private static final double HALF_SIZE = SIZE / 2.0;

    public FairyTankShell(EntityType<? extends FairyTankShell> type, Level level) {
        super(type, level);
        setNoGravity(true);
    }

    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) {}
    @Override protected boolean canHitEntity(Entity entity) {
        return entity != getOwner() && super.canHitEntity(entity);
    }

    @Override public void tick() {
        if (isRemoved()) return;
        Vec3 step = getDeltaMovement();
        if (!Double.isFinite(step.lengthSqr()) || step.lengthSqr() > 64) {
            discard();
            return;
        }
        AABB swept = getBoundingBox().expandTowards(step);
        if (!level().isClientSide && (tickCount >= 35 || !(getOwner() instanceof FairyValleyTank tank)
                || !tank.canAttackInValley() || !level().hasChunksAt(BlockPos.containing(swept.minX, swept.minY, swept.minZ),
                BlockPos.containing(swept.maxX, swept.maxY, swept.maxZ)))) {
            discard();
            return;
        }
        super.tick();
        Vec3 center = getBoundingBox().getCenter();
        if (level().isClientSide) {
            Vec3 tail = center.subtract(step.normalize().scale(HALF_SIZE));
            level().addParticle(ParticleTypes.SMOKE, tail.x, tail.y, tail.z, 0, .01, 0);
        } else {
            var hit = firstImpact(center, center.add(step), swept);
            if (hit != null && !EventHooks.onProjectileImpact(this, hit)) {
                setPos(hit.getLocation().subtract(0, HALF_SIZE, 0));
                onHit(hit);
                return;
            }
        }
        setPos(position().add(step));
        updateRotation();
    }

    private HitResult firstImpact(Vec3 start, Vec3 end, AABB swept) {
        HitResult nearest = null;
        double distance = Double.POSITIVE_INFINITY;
        var context = CollisionContext.of(this);
        // Fences and walls can extend into the block above their base.
        for (var pos : BlockPos.betweenClosed(BlockPos.containing(swept.minX, swept.minY - 1, swept.minZ),
                BlockPos.containing(swept.maxX, swept.maxY, swept.maxZ))) {
            var shape = level().getBlockState(pos).getCollisionShape(level(), pos, context);
            if (shape.isEmpty()) continue;
            var expanded = shape.toAabbs().stream().map(box -> box.inflate(HALF_SIZE)).toList();
            Vec3 local = start.subtract(pos.getX(), pos.getY(), pos.getZ());
            if (expanded.stream().anyMatch(box -> box.contains(local))) {
                Vec3 step = start.subtract(end);
                return new BlockHitResult(start, Direction.getNearest(step.x, step.y, step.z), pos.immutable(), true);
            }
            var hit = AABB.clip(expanded, start, end, pos.immutable());
            if (hit != null && start.distanceToSqr(hit.getLocation()) < distance) {
                distance = start.distanceToSqr(hit.getLocation());
                nearest = hit;
            }
        }
        for (var entity : level().getEntities(this, swept, this::canHitEntity)) {
            AABB box = entity.getBoundingBox().inflate(HALF_SIZE);
            Vec3 point = box.contains(start) ? start : box.clip(start, end).orElse(null);
            if (point != null && start.distanceToSqr(point) < distance) {
                distance = start.distanceToSqr(point);
                nearest = new EntityHitResult(entity, point);
            }
        }
        return nearest;
    }

    @Override protected void onHit(HitResult hit) {
        if (!(level() instanceof ServerLevel level) || !(getOwner() instanceof FairyValleyTank tank)
                || !tank.canAttackInValley()) {
            discard();
            return;
        }
        Player direct = hit instanceof EntityHitResult entityHit && entityHit.getEntity() instanceof Player player ? player : null;
        var source = damageSources().mobProjectile(this, tank);
        var center = hit.getLocation();
        if (direct != null && tank.validVictim(direct)) FairyValleyTank.hurtPlayer(direct, source, 20F, 20F, 12F);
        for (var player : level.getEntitiesOfClass(Player.class, getBoundingBox().inflate(2.0), tank::validVictim)) {
            if (player == direct || player.distanceToSqr(center) > 4.0) continue;
            var distance = Math.sqrt(player.distanceToSqr(center));
            player.knockback((2.0 - distance) * .25, center.x - player.getX(), center.z - player.getZ());
        }
        level.sendParticles(ParticleTypes.EXPLOSION, center.x, center.y, center.z, 1, 0, 0, 0, 0);
        playSound(SoundEvents.GENERIC_EXPLODE.value(), .85F, 1.2F);
        discard();
    }
}
