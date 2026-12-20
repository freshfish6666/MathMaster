package com.freshfish.mathmaster.client;

import com.freshfish.mathmaster.client.entity.CityHuskZero;
import com.freshfish.mathmaster.network.CityHuskFinalePayload;
import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexSorting;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.util.FastColor;
import net.minecraft.util.Mth;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.client.model.data.ModelData;
import org.joml.Matrix4f;

/** An isolated perspective pass. A viewer inside a shop or outside entity tracking range
 * sees the same street, without moving the real camera through walls or loading remote chunks. */
final class CityHuskShot {
    private CityHuskShot() {}

    static void render(GuiGraphics gui, float age, CityHuskFinalePayload session) {
        var window = Minecraft.getInstance().getWindow();
        float aspect = window.getWidth() / (float) Math.max(1, window.getHeight());
        if (aspect <= 0) return;
        float exposure = 1 - ease(age, 99, 111);
        // Match the horizon to the far fog, including the extra space on ultrawide displays.
        int horizon = FastColor.ARGB32.lerp(exposure, 0xff000000, 0xff524d5c);
        gui.fill(0, 0, gui.guiWidth(), gui.guiHeight(), horizon);
        gui.flush();
        var projection = RenderSystem.getProjectionMatrix();
        var sorting = RenderSystem.getVertexSorting();
        var stack = RenderSystem.getModelViewStack();
        float near = RenderSystem.getShaderFogStart(), far = RenderSystem.getShaderFogEnd();
        float[] fog = RenderSystem.getShaderFogColor().clone();
        float[] color = RenderSystem.getShaderColor().clone();
        stack.pushMatrix();
        try {
            RenderSystem.depthMask(true);
            RenderSystem.clear(256, Minecraft.ON_OSX);
            stack.identity();
            RenderSystem.applyModelViewMatrix();
            float fov = 2 * (float) Math.atan(.40 * Math.max(1, 1.04 / aspect));
            RenderSystem.setProjectionMatrix(new Matrix4f().perspective(fov, aspect, .05F, 100),
                    VertexSorting.DISTANCE_TO_ORIGIN);
            Lighting.setupLevel();
            RenderSystem.setShaderFogStart(11);
            RenderSystem.setShaderFogEnd(34);
            RenderSystem.setShaderFogColor(FastColor.ARGB32.red(horizon) / 255F,
                    FastColor.ARGB32.green(horizon) / 255F, FastColor.ARGB32.blue(horizon) / 255F);
            var poses = camera(age);
            var buffers = gui.bufferSource();
            RenderSystem.setShaderColor(exposure, exposure, exposure, 1);
            street(poses.last(), buffers.getBuffer(RenderType.entityCutoutNoCull(InventoryMenu.BLOCK_ATLAS)), session);
            // GuiGraphics.flush disables depth testing while drawing. Flush the 3D batches directly.
            buffers.endBatch();
            RenderSystem.setShaderColor(1, 1, 1, 1);
            CityHuskZero.render(poses, buffers, age, LightTexture.FULL_BRIGHT);
            buffers.endBatch();
        } finally {
            stack.popMatrix();
            RenderSystem.applyModelViewMatrix();
            RenderSystem.setProjectionMatrix(projection, sorting);
            RenderSystem.setShaderFogStart(near);
            RenderSystem.setShaderFogEnd(far);
            RenderSystem.setShaderFogColor(fog[0], fog[1], fog[2], fog[3]);
            RenderSystem.setShaderColor(color[0], color[1], color[2], color[3]);
            Lighting.setupFor3DItems();
            RenderSystem.depthMask(true);
            RenderSystem.enableDepthTest();
            RenderSystem.clear(256, Minecraft.ON_OSX);
        }
    }

    private static PoseStack camera(float age) {
        float orbit = ease(age, 0, 93);
        float sink = ease(age, 59, 99);
        float iris = ease(age, 101, 116);
        // Keep the nine coils and raised hand in view, then follow the last hand down into the zero.
        var poses = new PoseStack();
        poses.translate(0, 0, -9.8F + 1.6F * sink + 4.2F * iris);
        poses.mulPose(Axis.XP.rotationDegrees(10 + 12 * orbit + 17 * sink));
        poses.mulPose(Axis.YP.rotationDegrees(20 - 30 * orbit + 10 * iris));
        float reach = ease(age, 59, 78) * (1 - ease(age, 89, 99));
        poses.translate(.35F * sink * (1 - iris), -1.77F + 1.44F * sink - .47F * iris - .3F * reach, 0);
        return poses;
    }

    private static float ease(float age, float start, float end) {
        float t = Mth.clamp((age - start) / (end - start), 0, 1);
        return t * t * (3 - 2 * t);
    }

    /** Match the city's andesite paving, asphalt, calcite road markings and terracotta galleries.
     * Only visible faces are submitted, in one atlas batch. Window lights stay fixed across viewers. */
    private static void street(PoseStack.Pose pose, VertexConsumer out, CityHuskFinalePayload session) {
        var paving = sprite(Blocks.POLISHED_ANDESITE);
        var road = sprite(Blocks.GRAY_CONCRETE);
        var stripe = sprite(Blocks.CALCITE);
        var concrete = sprite(Blocks.LIGHT_GRAY_CONCRETE);
        var glass = sprite(Blocks.CYAN_TERRACOTTA);
        var lamp = sprite(Blocks.SEA_LANTERN);
        int seed = Mth.floor(session.origin().x() + session.origin().z()) + Mth.floor(session.yaw() / 90);
        for (int x = -32; x < 32; x++) {
            for (int z = -17; z < 9; z++) {
                boolean lane = z == -7 && ((x + seed) & 3) < 2;
                var tile = (x & 7) == 0 || (z & 7) == 0 ? concrete : paving;
                if (z < -4 && z > -10) tile = lane ? stripe : road;
                float r2 = (x + .5F) * (x + .5F) + (z + .5F) * (z + .5F);
                int tint = FastColor.ARGB32.lerp(ease(r2, 0, 48), 0xffc8bfd4, 0xff7f7992);
                quad(pose, out, tile, x, 0, z, 1, 0, 1, tint);
            }
            int bay = Math.floorDiv(x, 8);
            float z = -14 + ((bay + seed) & 3);
            quad(pose, out, glass, x, 0, -15, 1, 15, 0, 0xff504862);
            for (int y = 0; y < 15; y++) {
                boolean pane = (x & 3) < 2 && (y & 3) >= 2;
                boolean lit = pane && Math.floorMod(7 * (x >> 2) + (y >> 2) + seed, 11) < 2;
                var tile = lit ? lamp : pane ? glass : concrete;
                quad(pose, out, tile, x, y, z, 1, 1, 0, lit ? 0xfffbbe83 : 0xff827589);
                if ((x & 7) == 3) quad(pose, out, glass, x, y, -10, 1, 1, 0, 0xff615e77);
            }
            // The sunken outer galleries throw a second silhouette in front of the windows.
            for (int y = 4; y < 15; y += 4) {
                quad(pose, out, concrete, x, y, -9, 1, .8F, 0, 0xff786d78);
                quad(pose, out, glass, x, y, -14, 1, 0, 5, 0xff5b546e);
            }
        }
    }

    private static TextureAtlasSprite sprite(Block block) {
        return Minecraft.getInstance().getBlockRenderer().getBlockModel(block.defaultBlockState())
                .getParticleIcon(ModelData.EMPTY);
    }

    private static void quad(PoseStack.Pose pose, VertexConsumer out, TextureAtlasSprite tile,
                             float x, float y, float z, float dx, float dy, float dz, int tint) {
        vertex(pose, out, x, y, z, tile.getU0(), tile.getV1(), tint);
        vertex(pose, out, x + dx, y, z, tile.getU1(), tile.getV1(), tint);
        vertex(pose, out, x + dx, y + dy, z + dz, tile.getU1(), tile.getV0(), tint);
        vertex(pose, out, x, y + dy, z + dz, tile.getU0(), tile.getV0(), tint);
    }

    private static void vertex(PoseStack.Pose pose, VertexConsumer out, float x, float y, float z,
                               float u, float v, int tint) {
        out.addVertex(pose, x, y, z).setColor(tint).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(LightTexture.FULL_BRIGHT).setNormal(0, 1, 0);
    }
}
