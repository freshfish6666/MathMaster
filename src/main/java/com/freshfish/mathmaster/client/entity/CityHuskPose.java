package com.freshfish.mathmaster.client.entity;

import com.freshfish.mathmaster.entity.CityHusk;
import com.freshfish.mathmaster.entity.CityHuskGait;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;

record CityHuskPose(CityHuskLeg.Angles leftLeg, CityHuskLeg.Angles rightLeg, float hipDrop,
                    float bodySwing, float gait, float windup, float impact, float roar, CityHuskCombatPose combat) {
    static CityHuskPose at(CityHusk husk, float partialTick, CityHuskLeg left, CityHuskLeg right) {
        float travelled = husk.walkingDistance(partialTick);
        float phase = CityHuskGait.phase(travelled);
        boolean leftSupports = CityHuskGait.leftSupports(travelled);
        float gait = husk.walkingMotion(partialTick);
        float strideLeft = CityHuskGait.forwardOffset(phase, leftSupports) / CityHusk.MODEL_SCALE;
        float strideRight = CityHuskGait.forwardOffset(phase, !leftSupports) / CityHusk.MODEL_SCALE;
        float lift = Mth.sin(phase * Mth.PI);
        lift *= lift * gait * (husk.isAggressive() ? .24F : .20F);
        float liftLeft = leftSupports ? 0 : lift;
        float liftRight = leftSupports ? lift : 0;
        float drop = Math.max(left.dropToReach(liftLeft, strideLeft), right.dropToReach(liftRight, strideRight));
        drop += gait * (.025F + (1 - Math.abs(phase * 2 - 1)) * .015F);
        float bodySwing = Mth.cos(phase * Mth.PI) * (leftSupports ? gait : -gait);
        float windup = 0, impact = 0;
        long start = husk.attackStart();
        if (start >= 0) {
            float attack = husk.level().getGameTime() - start + partialTick;
            if (attack <= CityHusk.WINDUP_TICKS - 3) {
                windup = smooth(attack / (CityHusk.WINDUP_TICKS - 3));
            } else if (attack <= CityHusk.WINDUP_TICKS) {
                impact = smooth((attack - CityHusk.WINDUP_TICKS + 3) / 3);
                windup = 1 - impact;
            } else {
                impact = 1 - smooth((attack - CityHusk.WINDUP_TICKS)
                        / (CityHusk.ATTACK_TICKS - CityHusk.WINDUP_TICKS));
            }
        }
        int roaring = husk.huntRoarTicks();
        float roar = roaring < 0 ? 0 : smooth((roaring + partialTick) / 5)
                * smooth((20 - roaring - partialTick) / 11);
        var combat = CityHuskCombatPose.at(husk.move(), husk.level().getGameTime() - husk.moveStart() + partialTick);
        // Apply the extra weight before solving the knees so both planted feet stay on the floor.
        drop += combat.drop();
        return new CityHuskPose(left.pose(liftLeft, strideLeft, drop), right.pose(liftRight, strideRight, drop),
                drop, bodySwing, gait, windup, impact, roar, combat);
    }

    void rotate(String joint, Matrix4f pose) {
        switch (joint) {
            case "Pelvis" -> pose.translate(0, -hipDrop, 0);
            case "Torso" -> pose.rotateY(bodySwing * .11F - windup * .16F + impact * .16F)
                    .rotateX(gait * .045F - windup * .12F + impact * .24F + roar * .39F).rotateZ(bodySwing * .035F);
            case "Thigh.L" -> pose.rotateX(leftLeg.hip());
            case "Thigh.R" -> pose.rotateX(rightLeg.hip());
            case "Shin.L" -> pose.rotateX(leftLeg.knee());
            case "Shin.R" -> pose.rotateX(rightLeg.knee());
            case "Foot.L" -> pose.rotateX(leftLeg.ankle());
            case "Foot.R" -> pose.rotateX(rightLeg.ankle());
            case "UpperArm.L" -> pose.rotateX(.27F * bodySwing + windup * .19F + impact * .22F - roar * .23F)
                    .rotateZ(roar * .15F);
            case "UpperArm.R" -> pose.rotateX(-.31F * bodySwing - windup * 1.41F - impact * .76F)
                    .rotateZ(windup * .18F - impact * .16F - roar * .15F);
            case "Forearm.R" -> pose.rotateX(-.13F * Math.max(-bodySwing, 0) - .29F * windup - .16F * impact);
            case "Head" -> pose.rotateY(-bodySwing * .055F + windup * .10F - impact * .12F)
                    .rotateX(-roar * .49F);
            default -> { }
        }
        combat.rotate(joint, pose);
    }

    private static float smooth(float value) {
        float t = Mth.clamp(value, 0, 1);
        return t * t * (3 - 2 * t);
    }
}
