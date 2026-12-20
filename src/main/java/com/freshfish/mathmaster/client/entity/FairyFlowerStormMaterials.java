package com.freshfish.mathmaster.client.entity;

import com.freshfish.mathmaster.MathMaster;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

final class FairyFlowerStormMaterials extends RenderType {
    static final RenderType CLOUD = material("cloud", "storm_cloud", TRANSLUCENT_TRANSPARENCY, true);
    static final RenderType SHADOW = material("shadow", "storm_glow", TRANSLUCENT_TRANSPARENCY, false);
    static final RenderType LIGHT = material("light", "storm_light", LIGHTNING_TRANSPARENCY, false);
    static final RenderType GLOW = material("glow", "storm_glow", LIGHTNING_TRANSPARENCY, false);

    private FairyFlowerStormMaterials() {
        super("mathmaster_flower_storm", DefaultVertexFormat.POSITION_TEX_COLOR, VertexFormat.Mode.QUADS,
                256, false, false, () -> {}, () -> {});
    }

    private static RenderType material(String name, String asset, TransparencyStateShard transparency, boolean sort) {
        ResourceLocation texture = ResourceLocation.fromNamespaceAndPath(MathMaster.MODID,
                "textures/effect/fairy_flower/" + asset + ".png");
        return create("mathmaster_flower_storm_" + name, DefaultVertexFormat.POSITION_TEX_COLOR,
                VertexFormat.Mode.QUADS, 49152, false, sort, CompositeState.builder()
                        .setShaderState(new ShaderStateShard(GameRenderer::getPositionTexColorShader))
                        .setTextureState(new TextureStateShard(texture, true, false))
                        .setTransparencyState(transparency).setCullState(NO_CULL)
                        .setDepthTestState(LEQUAL_DEPTH_TEST).setWriteMaskState(COLOR_WRITE)
                        .createCompositeState(false));
    }

    static void ribbon(VertexConsumer out, Matrix4f pose, Vec3 a, Vec3 b, Vec3 c, Vec3 d,
                       float start, float end, int nearColor, int farColor) {
        point(out, pose, a, 0, start, nearColor);
        point(out, pose, b, 1, start, nearColor);
        point(out, pose, c, 1, end, farColor);
        point(out, pose, d, 0, end, farColor);
    }

    static void halo(VertexConsumer out, Matrix4f pose, Vec3 p, Vec3 right, Vec3 up, int color) {
        ribbon(out, pose, p.subtract(right).subtract(up), p.add(right).subtract(up),
                p.add(right).add(up), p.subtract(right).add(up), 0, 1, color, color);
    }

    static void coloredWidth(VertexConsumer out, Matrix4f pose, Vec3 leftStart, Vec3 rightStart, Vec3 rightEnd,
                             Vec3 leftEnd, float start, float end, int left, int right) {
        point(out, pose, leftStart, 0, start, left);
        point(out, pose, rightStart, 1, start, right);
        point(out, pose, rightEnd, 1, end, right);
        point(out, pose, leftEnd, 0, end, left);
    }

    static int tint(int rgb, float alpha) {
        return Mth.clamp((int) (255 * alpha), 0, 255) << 24 | rgb;
    }

    private static void point(VertexConsumer out, Matrix4f pose, Vec3 p, float u, float v, int color) {
        out.addVertex(pose, (float) p.x, (float) p.y, (float) p.z).setUv(u, v).setColor(color);
    }
}
