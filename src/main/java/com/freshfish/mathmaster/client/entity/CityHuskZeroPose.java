package com.freshfish.mathmaster.client.entity;

import net.minecraft.util.Mth;
import org.joml.Matrix4f;

/** All distances here are in the rest mesh's units, before MODEL_SCALE. */
record CityHuskZeroPose(CityHuskLeg.Angles planted, float drop, float bow, float tremor,
                        float knee, float brace, float reach, float fight, float gasp, float pull) {
    static CityHuskZeroPose at(float age, CityHuskLeg left) {
        float bow = ease(age, 0, 15) * (1 - ease(age, 47, 58));
        float tremor = Mth.sin(age * 2.25F) * ease(age, 0, 4) * (1 - ease(age, 90, 96));
        float knee = ease(age, 51, 65);
        float reach = ease(age, 50, 61);
        float fight = Mth.sin((age - 58) * .48F) * reach * (1 - ease(age, 80, 88));
        float gasp = ease(age, 81, 90) * (1 - ease(age, 92, 98));
        float pull = ease(age, 90, 97);
        float drop = .62F * knee + .41F * ease(age, 67, 81) + .36F * ease(age, 81, 90)
                + 1.48F * pull + 1.18F * ease(age, 101, 106);
        return new CityHuskZeroPose(left.pose(0, .53F * knee, .62F * knee), drop,
                bow, tremor, knee, ease(age, 64, 80), reach, fight, gasp, pull);
    }

    void rotate(String joint, Matrix4f pose) {
        switch (joint) {
            case "Pelvis" -> pose.translate(tremor * .008F, -drop, 0);
            case "Torso" -> pose.rotateZ(-.13F * knee + fight * .055F + .009F * tremor)
                    .rotateX(.14F * bow + .32F * knee - .33F * gasp + .07F * fight)
                    .rotateY(.15F * reach + .17F * fight);
            case "Head" -> pose.rotateX(.44F * bow - .17F * knee - .39F * gasp + tremor * .036F)
                    .rotateY(-.24F * reach + fight * .15F);
            case "Lintel.L" -> pose.rotateZ(.014F * tremor + .07F * fight);
            case "Thigh.L" -> pose.rotateX(planted.hip());
            case "Shin.L" -> pose.rotateX(planted.knee());
            case "Foot.L" -> pose.rotateX(planted.ankle());
            case "Thigh.R" -> pose.rotateX(-.17F * knee);
            case "Shin.R" -> pose.rotateX(1.56F * knee);
            case "Foot.R" -> pose.rotateX(-.31F * knee);
            // Plant the large left hand as the opposite knee hits the ground.
            case "UpperArm.L" -> pose.rotateX(-.31F * knee - .11F * bow - .16F * brace);
            case "Forearm.L" -> pose.rotateX(-.09F * knee - .19F * brace);
            case "Hand.L" -> pose.rotateX(-.27F * knee - .17F * brace);
            // Keep the lifted wrist above the lintel until the final pull.
            case "UpperArm.R" -> pose.rotateX(-2.63F * reach - .09F * bow + .15F * fight + .19F * gasp)
                    .rotateZ(-.22F * reach + .22F * pull);
            case "Forearm.R" -> pose.rotateX(-.48F * reach - .43F * fight);
            case "Hand.R" -> pose.rotateX(-.25F * reach + .35F * fight + .08F * tremor);
            default -> { }
        }
    }

    static float ease(float age, float start, float end) {
        float t = Mth.clamp((age - start) / (end - start), 0, 1);
        return t * t * (3 - 2 * t);
    }
}
