package com.freshfish.mathmaster.client.entity;

import com.freshfish.mathmaster.entity.CityHusk;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;

/** Local +Z is forward, the right hand starts on -X. Time follows the server's committed attack. */
record CityHuskCombatPose(float rush, float brace, float sweep, float across, float raise, float slam,
                          float dazed, float recoil) {
    private static final CityHuskCombatPose REST = new CityHuskCombatPose(0, 0, 0, 0, 0, 0, 0, 0);

    static CityHuskCombatPose at(CityHusk.Move move, float age) {
        if (age < 0 || move == CityHusk.Move.NONE) return REST;
        return switch (move) {
            case RUSH -> {
                float load = ease(age, 0, CityHusk.RUSH_WINDUP - 4);
                float drive = ease(age, CityHusk.RUSH_WINDUP - 3, CityHusk.RUSH_WINDUP);
                yield new CityHuskCombatPose(load, load - drive, 0, 0, 0, 0, 0, 0);
            }
            case SWEEP -> {
                int start = CityHusk.SWEEP_WINDUP;
                float spread = ease(age, 0, start - 4) * (1 - ease(age, start + CityHusk.SWEEP_FRAMES, CityHusk.SWEEP_END));
                // Four equal sectors. The shoulder must not ease through the two outside sectors.
                float turn = Mth.clamp((age - start) / CityHusk.SWEEP_FRAMES, 0, 1);
                yield new CityHuskCombatPose(0, 0, spread, spread * turn, 0, 0, 0, 0);
            }
            case QUAKE -> {
                int hit = CityHusk.QUAKE_WINDUP;
                float fall = ease(age, hit - 5, hit);
                float lift = ease(age, 0, hit - 9) * (1 - fall);
                float plant = fall * (1 - ease(age, hit + CityHusk.QUAKE_RADIUS, CityHusk.QUAKE_END));
                yield new CityHuskCombatPose(0, 0, 0, 0, lift, plant, 0, 0);
            }
            case STAGGER, FLASH, PRECISE_FLASH -> {
                int end = move == CityHusk.Move.PRECISE_FLASH ? CityHusk.PRECISION_TICKS
                        : move == CityHusk.Move.STAGGER ? CityHusk.STAGGER_TICKS : CityHusk.FLASH_TICKS;
                float flinch = ease(age, 0, 2) * (1 - ease(age, 2, 8));
                float slump = ease(age, 2, 9) * (1 - ease(age, end - 9, end));
                yield new CityHuskCombatPose(0, 0, 0, 0, 0, 0, slump, flinch);
            }
            default -> REST;
        };
    }

    float drop() {
        return .15F * brace + .16F * sweep + .508F * slam + .21F * dazed;
    }

    void rotate(String joint, Matrix4f pose) {
        if (this == REST) return;
        switch (joint) {
            case "Torso" -> pose.rotateY(.26F * rush - .49F * sweep + 1.44F * across + across * (sweep - across))
                    .rotateX(.61F * rush - .24F * brace + .34F * sweep - .21F * raise + .76F * slam
                            + .50F * dazed - .28F * recoil)
                    .rotateZ(-.09F * rush + .15F * dazed + .094F * slam);
            case "Head" -> pose.rotateY(.56F * sweep - 1.27F * across - .19F * rush)
                    .rotateX(-.37F * rush + .22F * raise - .30F * slam + .34F * dazed - .28F * recoil);
            case "UpperArm.R" -> pose.rotateY(-.64F * sweep + 1.95F * across)
                    .rotateX(-.92F * rush - .68F * sweep - 2.32F * raise - .45F * slam - .41F * recoil)
                    .rotateZ(-.17F * raise + .09F * slam);
            case "UpperArm.L" -> pose.rotateX(.33F * brace + .22F * sweep - 2.27F * raise - .43F * slam - .41F * recoil)
                    .rotateZ(.18F * raise - .08F * slam);
            case "Forearm.R", "Forearm.L" -> pose.rotateX(-.39F * raise - .11F * slam - .21F * rush);
            default -> { }
        }
    }

    private static float ease(float age, float from, float to) {
        float t = Mth.clamp((age - from) / (to - from), 0, 1);
        return t * t * (3 - 2 * t);
    }
}
