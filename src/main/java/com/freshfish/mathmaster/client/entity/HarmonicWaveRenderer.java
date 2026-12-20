package com.freshfish.mathmaster.client.entity;

import com.freshfish.mathmaster.entity.HarmonicWaveEntity;
import com.freshfish.mathmaster.entity.HarmonicWaveShape;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

public final class HarmonicWaveRenderer extends EntityRenderer<HarmonicWaveEntity> {
    private static final int SEGMENTS = 28;
    private static final ResourceLocation TEXTURE =
            ResourceLocation.fromNamespaceAndPath("mathmaster", "textures/item/harmonic_sword.png");

    public HarmonicWaveRenderer(EntityRendererProvider.Context context) { super(context); }

    @Override
    public void render(HarmonicWaveEntity wave, float yaw, float partialTick, PoseStack pose,
                       MultiBufferSource buffers, int light) {
        var glow = buffers.getBuffer(WaveRenderType.BLADE);
        var matrix = pose.last().pose();
        Vec3 forward = wave.forward(), right = wave.bladeRight(), up = right.cross(forward);
        boolean strong = wave.empowered();
        double width = wave.halfWidth();
        double age = wave.tickCount + partialTick;
        float alpha = (float) Math.clamp((wave.flightTicks() - age) * .45, .28, 1);
        Vec3 previous = HarmonicWaveShape.offset(forward, right, up, wave.spectrum(), strong, width, -1);
        double previousTaper = 0;
        for (int i = 1; i <= SEGMENTS; i++) {
            double t = 2.0 * i / SEGMENTS - 1;
            Vec3 next = HarmonicWaveShape.offset(forward, right, up, wave.spectrum(), strong, width, t);
            double taper = Math.sqrt(Math.max(0, 1 - t * t));
            double tail = strong ? -.66 : -.35;
            ribbon(glow, matrix, previous, next, forward.scale(tail * (.12 + .88 * previousTaper)),
                    forward.scale(tail * (.12 + .88 * taper)), strong ? 0xAF79FF : 0x3B8EDB, 140 * alpha);
            double edge = strong ? .095 : .059;
            ribbon(glow, matrix, previous, next, up.scale(edge * (.2 + .8 * previousTaper)),
                    up.scale(edge * (.2 + .8 * taper)), strong ? 0xFFF2C2 : 0xD7FBFF, 230 * alpha);
            if (strong) {
                Vec3 echo = forward.scale(-.24);
                ribbon(glow, matrix, previous.add(up.scale(.13 * previousTaper)),
                        next.add(up.scale(.13 * taper)), echo, echo, 0x70ECFF, 100 * alpha);
            }
            previous = next;
            previousTaper = taper;
        }
        super.render(wave, yaw, partialTick, pose, buffers, light);
    }

    private static void ribbon(VertexConsumer buffer, Matrix4f pose, Vec3 from, Vec3 to,
                               Vec3 fromEdge, Vec3 toEdge, int color, float alpha) {
        vertex(buffer, pose, from, color, (int) alpha);
        vertex(buffer, pose, to, color, (int) alpha);
        vertex(buffer, pose, to.add(toEdge), color, 0);
        vertex(buffer, pose, from.add(fromEdge), color, 0);
    }

    private static void vertex(VertexConsumer buffer, Matrix4f pose, Vec3 point, int color, int alpha) {
        buffer.addVertex(pose, (float) point.x, (float) point.y, (float) point.z).setColor(color | (alpha << 24));
    }

    @Override
    public ResourceLocation getTextureLocation(HarmonicWaveEntity wave) { return TEXTURE; }

    private static final class WaveRenderType extends RenderType {
        static final RenderType BLADE = create("mathmaster_harmonic_wave", DefaultVertexFormat.POSITION_COLOR,
                VertexFormat.Mode.QUADS, 4096, false, false, CompositeState.builder()
                        .setShaderState(POSITION_COLOR_SHADER).setTransparencyState(LIGHTNING_TRANSPARENCY)
                        .setCullState(NO_CULL).setDepthTestState(LEQUAL_DEPTH_TEST).setWriteMaskState(COLOR_WRITE)
                        .createCompositeState(false));

        private WaveRenderType() {
            super("mathmaster_harmonic_wave", DefaultVertexFormat.POSITION_COLOR, VertexFormat.Mode.QUADS,
                    4096, false, false, () -> {}, () -> {});
        }
    }
}
