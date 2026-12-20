package com.freshfish.mathmaster.entity.ai;

import com.freshfish.mathmaster.entity.SkeletonDemonEntity;
import net.minecraft.world.entity.ai.control.MoveControl;
import net.minecraft.world.phys.Vec3;

/** Smooth three-dimensional thrust for both direct flight and vanilla flying paths. */
public final class SkeletonDemonMoveControl extends MoveControl {
    public SkeletonDemonMoveControl(SkeletonDemonEntity mob) { super(mob); }

    @Override public void tick() {
        Vec3 desired = Vec3.ZERO;
        if (operation == Operation.MOVE_TO && !mob.isPassenger()) {
            operation = Operation.WAIT;
            Vec3 offset = new Vec3(wantedX, wantedY, wantedZ).subtract(mob.position());
            double distance = offset.length();
            double speed = SkeletonDemonEntity.FLIGHT_SPEED * Math.min(1, speedModifier) * (mob.isUsingItem() ? .55 : 1);
            if (distance > .06) desired = offset.scale(Math.min(speed, distance * .3) / distance);
        }
        Vec3 velocity = mob.getDeltaMovement().lerp(desired, .3);
        double speed = velocity.length();
        if (speed > SkeletonDemonEntity.FLIGHT_SPEED) velocity = velocity.scale(SkeletonDemonEntity.FLIGHT_SPEED / speed);
        mob.setDeltaMovement(velocity.lengthSqr() < 1e-8 ? Vec3.ZERO : velocity);
        mob.setYya(0); mob.setZza(0); mob.setXxa(0);
    }
}
