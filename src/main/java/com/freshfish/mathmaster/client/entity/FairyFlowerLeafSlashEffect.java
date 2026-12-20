package com.freshfish.mathmaster.client.entity;

import com.freshfish.mathmaster.entity.FairyFlowerLeafSlash;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

final class FairyFlowerLeafSlashEffect {
    private FairyFlowerLeafSlashEffect() {}

    static void render(PoseStack.Pose pose, MultiBufferSource buffers, Vec3 eye, float yawRadians, float age, int first) {
        var matrix = pose.pose();
        var light = buffers.getBuffer(FairyFlowerStormMaterials.LIGHT);
        for (int side = -1; side <= 1; side += 2) {
            double time = age - FairyFlowerLeafSlash.strikeAt(side, first);
            float power = edgePower(age, time, side == first);
            if (power <= .005F) continue;
            var blade = FairyFlowerLeafSlash.blade(side, first, age);
            Vec3 inner = blade.inner().add(0, .035, 0), tip = blade.tip().add(0, .035, 0);
            int amber = FairyFlowerStormMaterials.tint(0xE9C65F, power * .83F);
            int ivory = FairyFlowerStormMaterials.tint(0xFFF1BB, power);
            float scroll = age * .064F - side * .22F;
            FairyFlowerStormVisuals.segment(light, matrix, eye, inner, tip, .08, .13, scroll, scroll + .84F, amber, ivory);
            FairyFlowerStormVisuals.segment(light, matrix, eye, inner, tip, .025, .037, 0, 1, ivory, ivory);

            if (time < 0 || time >= FairyFlowerLeafSlash.SWING + 2.4) continue;
            float strike = FairyFlowerLeafSlash.strikeAt(side, first);
            float trailFrom = Math.max(strike, age - 2.4F);
            float trailTo = Math.min(strike + FairyFlowerLeafSlash.SWING, age);
            var old = FairyFlowerLeafSlash.blade(side, first, trailFrom);
            for (int i = 1; i <= 9; i++) {
                var next = FairyFlowerLeafSlash.blade(side, first, Mth.lerp(i / 9F, trailFrom, trailTo));
                float fade = (float) (i / 9F * (1 - Mth.clamp((time - FairyFlowerLeafSlash.SWING) / 2.4, 0, 1)));
                int shadow = FairyFlowerStormMaterials.tint(0xAA8430, fade * .51F);
                int rim = FairyFlowerStormMaterials.tint(0xFFE89F, fade * .83F);
                FairyFlowerStormMaterials.coloredWidth(light, matrix,
                        old.inner().add(0, .025, 0), old.tip().add(0, .035, 0),
                        next.tip().add(0, .035, 0), next.inner().add(0, .025, 0),
                        (i - 1) / 9F, i / 9F, shadow, rim);
                old = next;
            }
        }

        var glow = buffers.getBuffer(FairyFlowerStormMaterials.GLOW);
        var camera = Minecraft.getInstance().gameRenderer.getMainCamera();
        Vec3 right = FairyFlowerStormVisuals.cameraAxis(camera, 1, 0, 0).yRot(yawRadians);
        Vec3 up = FairyFlowerStormVisuals.cameraAxis(camera, 0, 1, 0).yRot(yawRadians);
        for (int side = -1; side <= 1; side += 2) {
            float time = age - FairyFlowerLeafSlash.strikeAt(side, first);
            float flare = 1 - Mth.clamp(Math.abs(time + 3) / 5, 0, 1);
            if (flare <= .005F) continue;
            Vec3 tip = FairyFlowerLeafSlash.blade(side, first, age).tip();
            FairyFlowerStormMaterials.halo(glow, matrix, tip, right.scale(.29), up.scale(.20),
                    FairyFlowerStormMaterials.tint(0xFFC972, flare * .82F));
        }
    }

    private static float edgePower(float age, double time, boolean first) {
        if (time < 0) {
            float start = first ? 1 : FairyFlowerLeafSlash.WINDUP - 6;
            float pressure = FairyFlowerStormVisuals.smooth((age - start) / (first ? 6 : 12));
            return pressure * (.56F + .36F * FairyFlowerStormVisuals.smooth((float) (1 + time / 14)));
        }
        return 1 - Mth.clamp((float) ((time - FairyFlowerLeafSlash.SWING) / 3), 0, 1);
    }
}
