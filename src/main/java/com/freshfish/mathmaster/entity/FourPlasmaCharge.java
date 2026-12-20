package com.freshfish.mathmaster.entity;

import net.minecraft.core.BlockPos;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public final class FourPlasmaCharge extends Projectile {
    public static final double RADIUS = .72;
    private static final double SPEED = .93;
    private FourDamage.HitLimit chargeHits;
    private Player pursuit;
    private double travelled;

    public FourPlasmaCharge(EntityType<? extends FourPlasmaCharge> type, Level level) {
        super(type, level);
    }

    void launch(FourEntity owner, Vec3 origin, Vec3 direction, FourDamage.HitLimit chargeHits) {
        this.chargeHits = chargeHits;
        setOwner(owner);
        setPos(origin);
        setDeltaMovement(direction.scale(SPEED));
    }

    void launchSeeking(FourEntity owner, Vec3 origin, Vec3 direction, FourDamage.HitLimit hits, Player target) {
        launch(owner, origin, direction, hits);
        pursuit = target;
    }

    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) {}

    @Override
    public void tick() {
        super.tick();
        Vec3 start = position();
        Vec3 step = getDeltaMovement();
        if (level().isClientSide) {
            setPos(start.add(step));
            return;
        }
        if (!(getOwner() instanceof FourEntity four) || !four.isAlive() || four.isChangingForm() || four.isArmedForm()
                || tickCount > 32 || step.lengthSqr() < .0001) {
            discard();
            return;
        }
        if (BossCombat.valid(four, pursuit, FourPlasma.RANGE + 8)) {
            Vec3 desired = pursuit.getBoundingBox().getCenter().subtract(start).normalize();
            step = step.normalize().lerp(desired, .16).normalize().scale(SPEED);
            setDeltaMovement(step);
            if (tickCount % 2 == 0) hasImpulse = true;
        }
        double length = Math.min(step.length(), FourPlasma.RANGE - travelled);
        Vec3 end = start.add(step.normalize().scale(length));
        BlockPos cell = BlockPos.containing(end);
        if (level().isOutsideBuildHeight(cell) || !level().getWorldBorder().isWithinBounds(cell)
                || !level().hasChunksAt(blockPosition(), cell)) {
            discard();
            return;
        }
        if (start.distanceToSqr(end) > 1e-6) {
            for (Player player : level().getEntitiesOfClass(Player.class, new AABB(start, end).inflate(RADIUS),
                    p -> BossCombat.valid(four, p, FourPlasma.RANGE + 8))) {
                if (FourRailgunPath.intersectsIgnoringBlocks(start, end, player.getBoundingBox(), RADIUS)) {
                    int limit = pursuit == null ? FourDamage.PLASMA_CHARGES : FourPlasma.SEEKING_WAVES;
                    if (chargeHits != null && chargeHits.available(player, limit)
                            && FourArcMark.hurtEnergy(four, player, damageSources().mobProjectile(this, four), FourDamage.PLASMA_CHARGE)) {
                        chargeHits.record(player);
                    }
                    discard();
                    return;
                }
            }
        }
        travelled += length;
        setPos(end);
        if (travelled >= FourPlasma.RANGE - .001) discard();
    }
}
