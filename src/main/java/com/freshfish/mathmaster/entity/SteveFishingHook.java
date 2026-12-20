package com.freshfish.mathmaster.entity;

import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.EventHooks;

public final class SteveFishingHook extends Projectile {
    static final double GRAVITY = .03;
    private static final double MAX_LINE_LENGTH = 14;
    private static final int MAX_FLIGHT_TICKS = 16;
    private static final EntityDataAccessor<Integer> HOOKED_PLAYER =
            SynchedEntityData.defineId(SteveFishingHook.class, EntityDataSerializers.INT);

    private double flown;
    private boolean latched;
    @Nullable private Vec3 nextClientPosition;

    public SteveFishingHook(EntityType<? extends SteveFishingHook> type, Level level) {
        super(type, level);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(HOOKED_PLAYER, -1);
    }

    @Override
    public boolean canUsePortal(boolean allowPassengers) {
        return false;
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        return distance < 64 * 64;
    }

    @Override
    public void lerpTo(double x, double y, double z, float yaw, float pitch, int steps) {
        if (level().isClientSide) {
            nextClientPosition = new Vec3(x, y, z);
        } else {
            super.lerpTo(x, y, z, yaw, pitch, steps);
        }
    }

    @Override
    public void tick() {
        super.tick();
        if (!(level() instanceof ServerLevel level)) {
            if (nextClientPosition != null) {
                setPos(nextClientPosition);
                nextClientPosition = null;
            }
            return;
        }
        if (!(getOwner() instanceof SteveEntity steve) || !steve.isAlive() || steve.isNoAi()
                || !steve.isPhaseTwo() || steve.level() != level || !steve.fishingRod().owns(this)) {
            discard();
            return;
        }
        if (latched) {
            return;
        }

        Vec3 velocity = getDeltaMovement();
        double distance = Math.min(velocity.length(), MAX_LINE_LENGTH - flown);
        if (distance <= 1.0E-5 || tickCount > MAX_FLIGHT_TICKS) {
            discard();
            return;
        }
        Vec3 step = velocity.normalize().scale(distance);
        Vec3 end = position().add(step);
        if (!level.isInWorldBounds(BlockPos.containing(end))
                || !StevePearlTrajectory.loadedBetween(level, position(), end)) {
            discard();
            return;
        }

        setDeltaMovement(step);
        HitResult hit = ProjectileUtil.getHitResultOnMoveVector(this,
                entity -> steve.fishingRod().canHook(entity) && canHitEntity(entity));
        if (hit.getType() != HitResult.Type.MISS) {
            if (!EventHooks.onProjectileImpact(this, hit) && !isRemoved()) {
                steve.fishingRod().latch(level, this, hit);
            }
            if (!latched) {
                discard();
            }
            return;
        }

        setPos(end);
        setDeltaMovement(velocity.add(0, -GRAVITY, 0));
        flown += distance;
    }

    void stick(Vec3 point) {
        latched = true;
        setDeltaMovement(Vec3.ZERO);
        setPos(point);
    }

    void hookPlayer(Player player) {
        entityData.set(HOOKED_PLAYER, player.getId());
        stick(playerAnchor(player, player.position()));
    }

    void follow(Player player) {
        setPos(playerAnchor(player, player.position()));
    }

    public Vec3 lineEnd(float partialTick) {
        if (level().getEntity(entityData.get(HOOKED_PLAYER)) instanceof Player player) {
            return playerAnchor(player, player.getPosition(partialTick));
        }
        return getPosition(partialTick);
    }

    static boolean withinLineLength(Vec3 from, Vec3 to) {
        return from.distanceToSqr(to) <= MAX_LINE_LENGTH * MAX_LINE_LENGTH;
    }

    static Vec3 playerAnchor(Player player, Vec3 feet) {
        return feet.add(0, player.getBbHeight() * .60, 0);
    }
}
