package com.freshfish.mathmaster.entity;

import net.minecraft.core.BlockPos;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.EventHooks;

public final class FourStormBolt extends Projectile {
    static final int LIFE_TICKS = 27;
    static final double SPEED = 1.36;
    private FourDamage.HitLimit stormHits;

    public FourStormBolt(EntityType<? extends FourStormBolt> type, Level level) {
        super(type, level);
    }

    void launch(FourEntity owner, Vec3 origin, Vec3 direction, FourDamage.HitLimit stormHits) {
        this.stormHits = stormHits;
        setOwner(owner);
        setPos(origin);
        setDeltaMovement(direction.scale(SPEED));
        updateRotation();
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {}

    @Override
    protected boolean canHitEntity(Entity entity) {
        return entity instanceof Player player && !player.isCreative() && !player.isSpectator()
                && getOwner() instanceof FourEntity four && four.canAttack(player) && super.canHitEntity(player);
    }

    @Override
    public void tick() {
        if (!level().isClientSide && (tickCount >= LIFE_TICKS
                || !(getOwner() instanceof FourEntity four) || !four.isAlive() || four.isChangingForm() || four.isArmedForm())) {
            discard();
            return;
        }
        super.tick();
        Vec3 start = position();
        Vec3 step = getDeltaMovement();
        Vec3 end = start.add(step);
        if (!level().isClientSide) {
            BlockPos endBlock = BlockPos.containing(end);
            if (!level().hasChunksAt(blockPosition(), endBlock) || !level().getWorldBorder().isWithinBounds(endBlock)
                    || level().isOutsideBuildHeight(endBlock)) {
                discard();
                return;
            }
            HitResult hit = level().clip(new ClipContext(start, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
            Vec3 limit = hit.getType() == HitResult.Type.MISS ? end : hit.getLocation();
            var player = ProjectileUtil.getEntityHitResult(this, start, limit,
                    getBoundingBox().expandTowards(step).inflate(.3), this::canHitEntity,
                    Math.nextUp(start.distanceToSqr(limit)));
            if (player != null) hit = player;
            if (hit.getType() != HitResult.Type.MISS && !EventHooks.onProjectileImpact(this, hit)) {
                if (hit instanceof EntityHitResult entityHit && entityHit.getEntity() instanceof Player target
                        && getOwner() instanceof FourEntity four && stormHits != null
                        && stormHits.available(target, FourDamage.STORM_HITS)
                        && FourArcMark.hurtEnergy(four, target, damageSources().mobProjectile(this, four), FourDamage.STORM_BOLT)) {
                    stormHits.record(target);
                }
                discard();
                return;
            }
        }
        setPos(end);
    }
}
