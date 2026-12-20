package com.freshfish.mathmaster.entity.ai;

import com.freshfish.mathmaster.entity.AlgebraCondemnedEntity;
import com.freshfish.mathmaster.entity.AlgebraCondemnedTerrain;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.ai.control.MoveControl;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Three-dimensional thrust; never turns the Boss away from its orbit target. */
public final class AlgebraCondemnedMoveControl extends MoveControl {
    private final AlgebraCondemnedEntity boss;
    public AlgebraCondemnedMoveControl(AlgebraCondemnedEntity boss) { super(boss); this.boss = boss; }

    @Override public void tick() {
        if (!boss.canFlyNormally()) {
            operation = Operation.WAIT;
            if (boss.isRoaring()) boss.setDeltaMovement(Vec3.ZERO);
            return;
        }
        Vec3 desired = Vec3.ZERO;
        if (operation == Operation.MOVE_TO) {
            operation = Operation.WAIT;
            Vec3 offset = new Vec3(wantedX, wantedY, wantedZ).subtract(boss.position());
            double distance = offset.length();
            double speed = AlgebraCondemnedEntity.FLIGHT_SPEED * Math.min(1, speedModifier);
            if (distance > .06) desired = offset.scale(Math.min(speed, distance * .3) / distance);
        }
        Vec3 velocity = boss.getDeltaMovement().lerp(desired, .3);
        double speed = velocity.length();
        if (speed > AlgebraCondemnedEntity.FLIGHT_SPEED)
            velocity = velocity.scale(AlgebraCondemnedEntity.FLIGHT_SPEED / speed);
        // Vanilla path search treats missing chunks as empty; never thrust into those nodes.
        // Entity.move still owns solid-block collision and sliding along a blocked axis.
        AABB next = boss.getBoundingBox().expandTowards(velocity);
        if (next.minY < boss.level().getMinBuildHeight() || next.maxY >= boss.level().getMaxBuildHeight()
                || !boss.level().getWorldBorder().isWithinBounds(next)
                || !boss.level().hasChunksAt(BlockPos.containing(next.minX, next.minY, next.minZ),
                        BlockPos.containing(next.maxX, next.maxY, next.maxZ))
                || boss.level().getBlockStates(next).anyMatch(s -> !AlgebraCondemnedTerrain.flightFluidPassable(s.getFluidState()))) velocity = Vec3.ZERO;
        boss.setDeltaMovement(velocity.lengthSqr() < 1e-8 ? Vec3.ZERO : velocity);
        boss.setYya(0); boss.setZza(0); boss.setXxa(0);
    }
}
