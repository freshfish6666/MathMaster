package com.freshfish.mathmaster.event;

import com.freshfish.mathmaster.axiom.GeodesicMovement;
import java.util.List;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Shared by local travel and the server's checks. No input or packet state lives here. */
public final class PhotoMotion {
    public static final int DASH_TICKS = 6;
    public static final int COOLDOWN = 20;

    private static final double[] REFERENCE = new double[8];
    static {
        double velocity = .42;
        for (int tick = 0; tick < REFERENCE.length; tick++) {
            if (tick >= 2) velocity += .11;
            REFERENCE[tick] = velocity;
            velocity = (velocity - .08) * .98;
        }
    }

    private PhotoMotion() {}

    /** Zero-based travel tick. A stronger jump or reduced gravity can already beat the reference. */
    public static double lift(int tick, double velocity) {
        return tick >= 2 && tick < REFERENCE.length ? Math.max(velocity, REFERENCE[tick]) : velocity;
    }

    public static double naturalHeight(double launchVelocity, double gravity) {
        return peak(launchVelocity, gravity, false);
    }

    public static double extraHeight(double launchVelocity, double gravity) {
        return peak(launchVelocity, gravity, true) - naturalHeight(launchVelocity, gravity);
    }

    private static double peak(double velocity, double gravity, boolean held) {
        if (!Double.isFinite(velocity) || !Double.isFinite(gravity) || gravity < 0) return 0;
        double height = 0;
        // LivingEntity.aiStep discards tiny velocities before the next travel step.
        for (int tick = 0; velocity >= LivingEntity.MIN_MOVEMENT_DISTANCE; tick++) {
            if (held) velocity = lift(tick, velocity);
            height += velocity;
            velocity = (velocity - gravity) * .98F;
        }
        return height;
    }

    public static Vec3 direction(float yaw) {
        double angle = Math.toRadians(yaw);
        return new Vec3(-Math.sin(angle), 0, Math.cos(angle));
    }

    public static Vec3 sweep(Player player, Vec3 movement) {
        Vec3 flat = new Vec3(movement.x, 0, movement.z);
        Vec3 step = GeodesicMovement.sweepBlocks(player, flat).movement();
        // Vanilla resolves axes separately. At a diagonal corner it can try to slide or
        // step up even when the straight segment is clear. Stop before such a move.
        if (Math.abs(step.x) > 1.e-7 && Math.abs(step.z) > 1.e-7) {
            Vec3 resolved = Entity.collideBoundingBox(player, step, player.getBoundingBox(), player.level(), List.of());
            if (resolved.distanceToSqr(step) > 1.e-14) return Vec3.ZERO;
        }
        return step;
    }

    /** Apply the already clipped horizontal step. The caller owns the suspended fall velocity. */
    public static void dashStep(Player player, Vec3 movement) {
        float fall = player.fallDistance;
        player.setDeltaMovement(movement);
        player.move(MoverType.SELF, movement);
        player.setDeltaMovement(Vec3.ZERO);
        player.fallDistance = fall;
        // Pure horizontal move() clears onGround. Probe only the new footprint, never the old ledge.
        player.setOnGround(supported(player));
    }

    public static boolean supported(Player player) {
        AABB body = player.getBoundingBox();
        AABB feet = new AABB(body.minX, body.minY - 1.e-6, body.minZ, body.maxX, body.minY, body.maxZ);
        return player.level().findSupportingBlock(player, feet).isPresent();
    }
}
