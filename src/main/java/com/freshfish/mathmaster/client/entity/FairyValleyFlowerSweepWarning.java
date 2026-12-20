package com.freshfish.mathmaster.client.entity;

import com.freshfish.mathmaster.entity.FairyValleyFlower;
import com.freshfish.mathmaster.entity.FairyValleyFlowerSweep;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.WeakHashMap;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

final class FairyValleyFlowerSweepWarning {
    private static final RenderType SURFACE = RenderType.entityTranslucentEmissive(
            ResourceLocation.withDefaultNamespace("textures/misc/white.png"), false);
    private static final int REACH = (int) FairyValleyFlowerSweep.RADIUS;
    private static final int DIAMETER = REACH * 2 + 1;
    private static final int SEGMENTS = 40;
    private static final int BANDS = REACH * 2;
    private final WeakHashMap<FairyValleyFlower, Terrain> samples = new WeakHashMap<>();

    void render(FairyValleyFlower flower, PoseStack.Pose pose, MultiBufferSource buffers, float age) {
        var terrain = samples.get(flower);
        if (terrain == null || terrain.sweepStart != flower.sweepStarted() || flower.tickCount - terrain.sampledAt >= 8) {
            terrain = sample(flower);
            samples.put(flower, terrain);
        }
        var out = buffers.getBuffer(SURFACE);
        float left = flower.sweepYaw() - FairyValleyFlowerSweep.HALF_ANGLE;
        float step = FairyValleyFlowerSweep.HALF_ANGLE * 2 / SEGMENTS;
        int start = flower.sweepReversed() ? SEGMENTS - 1 : 0;
        int fill = age < FairyValleyFlowerSweep.LOCK_AGE ? 0x52611727 : 0x77892127;
        int edge = age < FairyValleyFlowerSweep.LOCK_AGE ? 0xB5EC643B : 0xE9FF7948;
        for (int i = 0; i < SEGMENTS; i++) {
            float a = (left + step * i) * Mth.DEG_TO_RAD;
            float b = a + step * Mth.DEG_TO_RAD;
            float ax = -Mth.sin(a), az = Mth.cos(a);
            float bx = -Mth.sin(b), bz = Mth.cos(b);
            for (int band = 0; band < BANDS; band++) {
                float inner = band * .5F, outer = inner + .5F;
                float middle = (inner + outer) * .25F;
                int x = Mth.floor(flower.getX() + (ax + bx) * middle) - flower.getBlockX() + REACH;
                int z = Mth.floor(flower.getZ() + (az + bz) * middle) - flower.getBlockZ() + REACH;
                if (x < 0 || z < 0 || x >= DIAMETER || z >= DIAMETER) continue;
                float y = terrain.heights[x * DIAMETER + z];
                if (!Float.isFinite(y)) continue;
                int color = i == start ? 0xF5FFB065 : band == BANDS - 1 || i == 0 || i == SEGMENTS - 1 ? edge : fill;
                point(out, pose, ax * inner, y, az * inner, color);
                point(out, pose, ax * outer, y, az * outer, color);
                point(out, pose, bx * outer, y, bz * outer, color);
                point(out, pose, bx * inner, y, bz * inner, color);
            }
        }
    }

    private static Terrain sample(FairyValleyFlower flower) {
        var heights = new float[DIAMETER * DIAMETER];
        var origin = flower.position();
        for (int x = 0; x < DIAMETER; x++) {
            for (int z = 0; z < DIAMETER; z++) {
                double ground = FairyValleyFlowerSweep.groundHeight(flower.level(), origin,
                        flower.getBlockX() + x - REACH, flower.getBlockZ() + z - REACH);
                heights[x * DIAMETER + z] = (float) (ground - origin.y + .032);
            }
        }
        return new Terrain(flower.sweepStarted(), flower.tickCount, heights);
    }

    private static void point(VertexConsumer out, PoseStack.Pose pose, float x, float y, float z, int color) {
        out.addVertex(pose, x, y, z).setColor(color).setUv(.5F, .5F).setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(LightTexture.FULL_BRIGHT).setNormal(pose, 0, 1, 0);
    }

    private record Terrain(long sweepStart, int sampledAt, float[] heights) {}
}
