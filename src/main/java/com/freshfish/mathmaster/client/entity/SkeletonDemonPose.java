package com.freshfish.mathmaster.client.entity;

import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;

/** Deterministic additive pose, also used by the native mesh inspection tool. */
final class SkeletonDemonPose {
    static void apply(ModelPart root, float age, boolean suspended) {
        ModelPart body = root.getChild("body");
        float flap = Mth.sin(age * .10F);
        ModelPart left = body.getChild("left_wing"), right = body.getChild("right_wing");
        left.zRot = -.06F + flap * .12F;
        right.zRot = -left.zRot;
        left.yRot = .12F + Mth.sin(age * .10F + .5F) * .18F;
        right.yRot = -left.yRot;
        if (suspended) {
            float bob = Mth.sin(age * .09F) * .35F;
            for (String name : new String[]{"head", "hat", "body", "right_arm", "left_arm", "right_leg", "left_leg"})
                root.getChild(name).y += bob;
            ModelPart rightLeg = root.getChild("right_leg"), leftLeg = root.getChild("left_leg");
            rightLeg.xRot = -.18F + Mth.sin(age * .07F) * .035F;
            leftLeg.xRot = -.18F - Mth.sin(age * .07F) * .035F;
            rightLeg.getChild("right_lower_leg").xRot = .46F;
            leftLeg.getChild("left_lower_leg").xRot = .46F;
            rightLeg.zRot = .025F; leftLeg.zRot = -.025F;
        }
    }
    private SkeletonDemonPose() { }
}
