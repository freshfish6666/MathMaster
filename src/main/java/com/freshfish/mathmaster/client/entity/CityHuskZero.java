package com.freshfish.mathmaster.client.entity;

import static com.freshfish.mathmaster.client.entity.CityHuskZeroPose.ease;

import com.freshfish.mathmaster.entity.CityHusk;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.ParticleStatus;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.client.model.data.ModelData;
import org.joml.Vector3f;

/** The same scene runs in the street and in the detached camera, even outside entity tracking range. */
public final class CityHuskZero {
    private static final RenderType SOLID = RenderType.entityCutoutNoCull(
            ResourceLocation.withDefaultNamespace("textures/misc/white.png"));
    // The three broken rows of the Lo Shu square still sum to fifteen.
    private static final String[] FRAGMENTS = {"4 +", "9 +", "2=15", "3 +", "5 +", "7=15", "8 +", "1 +", "6=15"};
    private static CityHuskMesh mesh;

    private CityHuskZero() {}

    // Rebind the detached view to the renderer's mesh on every resource reload.
    static CityHuskMesh loadMesh(ResourceManager resources) {
        return mesh = new CityHuskMesh(resources);
    }

    /** Feet at (0, 0, 0), facing +Z. Age is in server ticks including interpolation. */
    public static void render(PoseStack poses, MultiBufferSource buffers, float age, int light) {
        if (mesh == null || age < 0 || age >= CityHusk.ZERO_TICKS) return;
        if (age < 106) {
            poses.pushPose();
            poses.scale(CityHusk.MODEL_SCALE, CityHusk.MODEL_SCALE, CityHusk.MODEL_SCALE);
            mesh.drawZero(age, poses, buffers.getBuffer(RenderType.entityCutoutNoCull(CityHuskRenderer.TEXTURE)),
                    light, OverlayTexture.NO_OVERLAY);
            poses.popPose();
        }
        float aperture = ease(age, 0, 17) * (1 - ease(age, 103, 111));
        if (aperture > 0) {
            var out = buffers.getBuffer(SOLID);
            vortex(poses.last(), out, age, aperture);
            if (age > 20 && age < 106) CityHuskZeroCoils.draw(mesh, poses.last(), out, age);
            if (age > 50 && age < 105) debris(poses, buffers, age, light);
            equations(poses, buffers, age, aperture);
        }
        if (age > 106) {
            float fade = 1 - ease(age, 113, CityHusk.ZERO_TICKS);
            if (fade > .02F) {
                poses.pushPose();
                poses.translate(0, .53F + .32F * ease(age, 106, 119), 0);
                poses.mulPose(Axis.XP.rotation(-.58F));
                glyph(poses, buffers, "0", .14F * ease(age, 106, 110), (int) (255 * fade) << 24 | 0xFFFFFF);
                poses.popPose();
            }
        }
    }

    private static void vortex(PoseStack.Pose pose, VertexConsumer out, float age, float aperture) {
        float spin = age * .038F + 1.8F * ease(age, 95, 112);
        // Black, depth-writing opening, narrow mineral rim and nine interrupted inward spirals.
        for (int i = 0; i < 108; i++) {
            float a = spin + i * Mth.TWO_PI / 108;
            float b = a + Mth.TWO_PI / 108;
            strip(pose, out, a, b, 0, 0, 2.5F * aperture, .024F, 0xFF000000);
            strip(pose, out, a, b, 2.44F * aperture, 2.44F * aperture, .072F * aperture, .032F,
                    i % 12 < 2 ? 0xFFDED7EF : 0xFF645A75);
        }
        for (int i = 0; i < 9; i++) {
            float start = spin + i * Mth.TWO_PI / 9;
            for (int j = 0; j < 15; j++) {
                float a = start + j * .066F;
                float r = 2.4F - .102F * j;
                strip(pose, out, a, a + .066F, r * aperture, (r - .102F) * aperture,
                        .006F * (15 - j) * aperture, .038F, j < 6 ? 0xFF40394E : 0xFF231E2D);
            }
        }
    }

    private static void strip(PoseStack.Pose pose, VertexConsumer out, float a, float b, float ra, float rb,
                              float width, float y, int color) {
        float ax = Mth.sin(a), az = Mth.cos(a), bx = Mth.sin(b), bz = Mth.cos(b);
        vertex(pose, out, ax * ra, y, az * ra, color);
        vertex(pose, out, bx * rb, y, bz * rb, color);
        vertex(pose, out, bx * (rb + width), y, bz * (rb + width), color);
        vertex(pose, out, ax * (ra + width), y, az * (ra + width), color);
    }

    static void vertex(PoseStack.Pose pose, VertexConsumer out, float x, float y, float z, int color) {
        out.addVertex(pose, x, y, z).setColor(color).setUv(.5F, .5F).setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(LightTexture.FULL_BRIGHT).setNormal(pose, 0, 1, 0);
    }

    private static void equations(PoseStack poses, MultiBufferSource buffers, float age, float aperture) {
        float collapse = ease(age, 95, 111);
        for (int i = 0; i < FRAGMENTS.length; i++) {
            float a = i * Mth.TWO_PI / 9 + age * .038F + 1.8F * collapse;
            poses.pushPose();
            poses.mulPose(Axis.YP.rotation(a));
            poses.translate(0, .18F * aperture, 2.13F * aperture);
            poses.mulPose(Axis.XP.rotation(-1.12F));
            glyph(poses, buffers, FRAGMENTS[i], .051F * aperture, 0xFFE7E6EC);
            poses.popPose();
            // A second, faster current carries individual digits into the opening.
            float t = (i * .357F + age / 26) % 1;
            poses.pushPose();
            poses.mulPose(Axis.YP.rotation(a + 1.9F * t));
            poses.translate(0, .12F * aperture, (1.83F - t * 1.51F) * aperture);
            poses.mulPose(Axis.XP.rotation(-1.12F));
            glyph(poses, buffers, Integer.toString(i + 1), .041F * aperture * Mth.sin(t * Mth.PI), 0xFFABA4BB);
            poses.popPose();
        }
    }

    private static void glyph(PoseStack poses, MultiBufferSource buffers, String text, float scale, int color) {
        if (scale < .001F) return;
        var font = Minecraft.getInstance().font;
        poses.scale(scale, -scale, scale);
        font.drawInBatch(text, -font.width(text) * .5F, -4, color, false, poses.last().pose(), buffers,
                Font.DisplayMode.NORMAL, 0, LightTexture.FULL_BRIGHT);
    }

    private static void debris(PoseStack poses, MultiBufferSource buffers, float age, int light) {
        var mc = Minecraft.getInstance();
        var particles = mc.options.particles().get();
        int count = particles == ParticleStatus.ALL ? 54 : particles == ParticleStatus.DECREASED ? 27 : 14;
        var point = new Vector3f();
        for (int i = 0; i < count; i++) {
            int seed = Mth.murmurHash3Mixer(i + 199);
            float t = (age - 50 - i * 33F / count) / (15 + (seed & 7));
            if (t <= 0 || t >= 1) continue;
            float start = Mth.TWO_PI * (seed >>> 8 & 255) / 256;
            mesh.transform("Torso").transformPosition(.48F * Mth.sin(start), 1.65F + .05F * (seed >>> 16 & 15),
                    .44F * Mth.cos(start), point).mul(CityHusk.MODEL_SCALE);
            float radius = (1.38F + .06F * (seed >>> 20 & 7)) * (1 - t * t);
            float angle = start + 3.75F * t * t;
            float orbit = ease(t, 0, .32F);
            float size = (.09F + .019F * (seed >>> 24 & 7)) * Math.min(1, Math.min(t * 7, (1 - t) * 5));
            poses.pushPose();
            poses.translate(Mth.lerp(orbit, point.x, radius * Mth.sin(angle)),
                    Math.max(.04F, point.y * (1 - t)) + .61F * Mth.sin(Mth.PI * t),
                    Mth.lerp(orbit, point.z, radius * Mth.cos(angle)));
            poses.mulPose(Axis.YP.rotation(angle));
            poses.mulPose(Axis.ZP.rotation(start + t * 7));
            boolean steel = i % 5 == 0;
            if (steel) poses.scale(size * .25F, size * 3.9F, size * .25F);
            else poses.scale(size, size * .83F, size * .72F);
            poses.translate(-.5, -.5, -.5);
            var block = steel ? Blocks.IRON_BLOCK : (seed & 8) == 0 ? Blocks.GRAVEL : Blocks.GRAY_CONCRETE;
            mc.getBlockRenderer().renderSingleBlock(block.defaultBlockState(), poses, buffers, light,
                    OverlayTexture.NO_OVERLAY, ModelData.EMPTY, null);
            poses.popPose();
        }
    }
}
