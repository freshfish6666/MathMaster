package com.freshfish.mathmaster.client.entity;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;

/** The flower's full-sized music box and the waist curio share the same brass mechanism. */
final class MusicBoxModel {
    static final ResourceLocation WHITE = ResourceLocation.withDefaultNamespace("textures/misc/white.png");
    private static final RenderType SOLID = RenderType.entityCutoutNoCull(WHITE);
    private static final RenderType GLOW = RenderType.entityTranslucentEmissive(WHITE, false);
    private static final int WOOD = 0xFF633733, DARK_WOOD = 0xFF38252B, BRASS = 0xFFBC8750, TRIM = 0xFFE8B976;
    private static final int[] INLAYS = {0xFFC8EA96, 0xFFF2B766, 0xFFBD9CF4};

    private MusicBoxModel() {}

    static void draw(PoseStack poses, MultiBufferSource buffers, int light, int overlay,
                     int voice, boolean playing, float age, float impulse) {
        int inlay = INLAYS[voice];
        cabinet(poses, buffers.getBuffer(SOLID), light, overlay, inlay, age, impulse, playing);
        if (playing) {
            block(buffers.getBuffer(GLOW), poses.last(), -.094F, .29F, .469F, .094F, .41F, .476F,
                    (int) (150 + 100 * impulse) << 24 | inlay & 0xFFFFFF, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY);
        }
    }

    private static void cabinet(PoseStack poses, VertexConsumer out, int light, int overlay, int inset,
                                float age, float impulse, boolean playing) {
        var pose = poses.last();
        for (int x = -1; x <= 1; x += 2) for (int z = -1; z <= 1; z += 2) {
            block(out, pose, x * .33F - .07F, .03F, z * .31F - .065F, x * .33F + .07F, .14F, z * .31F + .065F,
                    BRASS, light, overlay);
        }
        block(out, pose, -.47F, .13F, -.45F, .47F, .21F, .45F, DARK_WOOD, light, overlay);
        block(out, pose, -.44F, .21F, -.42F, .44F, .47F, .42F, WOOD, light, overlay);
        block(out, pose, -.46F, .46F, -.44F, .46F, .49F, .44F, BRASS, light, overlay);
        block(out, pose, -.40F, .488F, -.37F, .40F, .507F, .37F, DARK_WOOD, light, overlay);
        block(out, pose, -.34F, .26F, .42F, .34F, .435F, .443F, DARK_WOOD, light, overlay);
        block(out, pose, -.116F, .275F, .443F, .116F, .425F, .469F, BRASS, light, overlay);
        block(out, pose, -.10F, .288F, .469F, .10F, .414F, .473F, inset, light, overlay);
        if (!playing) {
            // Closed lid spans the entire cabinet. Skip the hidden comb and barrel.
            block(out, pose, -.455F, .49F, -.438F, .455F, .557F, .438F, WOOD, light, overlay);
            block(out, pose, -.455F, .505F, .428F, .455F, .55F, .45F, BRASS, light, overlay);
            block(out, pose, -.17F, .557F, -.12F, .17F, .574F, .12F, BRASS, light, overlay);
            block(out, pose, -.137F, .574F, -.094F, .137F, .59F, .094F, inset, light, overlay);
            return;
        }
        for (int i = -2; i <= 2; i++) {
            float x = i * .12F;
            block(out, pose, x - .025F, .507F, .11F, x + .025F, .526F + .014F * (i + 2),
                    .327F, i % 2 == 0 ? TRIM : BRASS, light, overlay);
        }

        poses.pushPose();
        poses.translate(0, .59, -.09);
        poses.mulPose(Axis.XP.rotationDegrees((age * 9) % 360));
        var barrel = poses.last();
        for (int face = 0; face < 6; face++) {
            poses.pushPose();
            poses.mulPose(Axis.XP.rotationDegrees(face * 60));
            block(out, poses.last(), -.29F, .038F, -.054F, .29F, .087F, .054F, face % 2 == 0 ? TRIM : BRASS, light, overlay);
            block(out, poses.last(), face * .078F - .21F, .086F, -.02F, face * .078F - .16F, .106F, .025F,
                    DARK_WOOD, light, overlay);
            poses.popPose();
        }
        block(out, barrel, -.335F, -.055F, -.055F, -.27F, .055F, .055F, BRASS, light, overlay);
        block(out, barrel, .27F, -.055F, -.055F, .335F, .055F, .055F, BRASS, light, overlay);
        poses.popPose();

        poses.pushPose();
        poses.translate(0, .49, -.42);
        poses.mulPose(Axis.XN.rotationDegrees(62 + impulse * 4));
        var lid = poses.last();
        block(out, lid, -.455F, 0, 0, .455F, .057F, .54F, WOOD, light, overlay);
        block(out, lid, -.455F, .005F, .50F, .455F, .048F, .54F, BRASS, light, overlay);
        block(out, lid, -.42F, -.015F, .038F, .42F, 0, .485F, DARK_WOOD, light, overlay);
        block(out, lid, -.143F, -.03F, .174F, .143F, -.014F, .342F, BRASS, light, overlay);
        block(out, lid, -.115F, -.04F, .198F, .115F, -.026F, .318F, inset, light, overlay);
        poses.popPose();
    }

    private static void block(VertexConsumer out, PoseStack.Pose pose, float a, float b, float c, float x, float y, float z,
                              int color, int light, int overlay) {
        face(out, pose, color, light, overlay, 0, 0, 1, a,b,z, x,b,z, x,y,z, a,y,z);
        face(out, pose, color, light, overlay, 0, 0,-1, x,b,c, a,b,c, a,y,c, x,y,c);
        face(out, pose, color, light, overlay, 1, 0, 0, x,b,z, x,b,c, x,y,c, x,y,z);
        face(out, pose, color, light, overlay,-1, 0, 0, a,b,c, a,b,z, a,y,z, a,y,c);
        face(out, pose, color, light, overlay, 0, 1, 0, a,y,z, x,y,z, x,y,c, a,y,c);
        face(out, pose, color, light, overlay, 0,-1, 0, a,b,c, x,b,c, x,b,z, a,b,z);
    }

    private static void face(VertexConsumer out, PoseStack.Pose pose, int color, int light, int overlay,
                             float nx, float ny, float nz, float ax, float ay, float az, float bx, float by,
                             float bz, float cx, float cy, float cz, float dx, float dy, float dz) {
        vertex(out, pose, ax, ay, az, color, light, overlay, nx, ny, nz);
        vertex(out, pose, bx, by, bz, color, light, overlay, nx, ny, nz);
        vertex(out, pose, cx, cy, cz, color, light, overlay, nx, ny, nz);
        vertex(out, pose, dx, dy, dz, color, light, overlay, nx, ny, nz);
    }

    private static void vertex(VertexConsumer out, PoseStack.Pose pose, float x, float y, float z, int color, int light,
                               int overlay, float nx, float ny, float nz) {
        out.addVertex(pose, x, y, z).setColor(color).setUv(.5F, .5F).setOverlay(overlay).setLight(light)
                .setNormal(pose, nx, ny, nz);
    }
}
