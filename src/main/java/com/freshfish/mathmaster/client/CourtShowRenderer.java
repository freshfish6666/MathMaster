package com.freshfish.mathmaster.client;

import com.freshfish.mathmaster.MathMaster;
import com.freshfish.mathmaster.client.CourtMotion.Pass;
import com.freshfish.mathmaster.client.CourtMotion.V;
import com.freshfish.mathmaster.worldgen.CourtLayout;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

/** Stream runs of quads without flushing unrelated entity render types. */
final class CourtShowRenderer implements CourtMotion.Sink {
    private final Matrix4f pose;
    private final MultiBufferSource.BufferSource buffers;
    private final RenderType ink;
    private final V eye;
    private final double xx, xz;
    private final int phase;
    private RenderType current;
    private VertexConsumer vertices;

    static void arcs(PoseStack pose, MultiBufferSource.BufferSource buffers, RenderType ink, CourtLayout court,
                     Vec3 camera, Vec3 solution, double time, double progress) {
        var frame = new CourtShowRenderer(pose, buffers, ink, court, camera, 0);
        Vec3 delta = solution.subtract(camera);
        V point = frame.eye.plus(frame.local(delta.x, delta.y, delta.z));
        CourtArcs.draw(frame, point, CourtMotion.RING, time, progress);
        if (frame.current != null) buffers.endBatch(frame.current);
    }

    static void draw(PoseStack pose, MultiBufferSource.BufferSource buffers, RenderType ink, CourtLayout court,
                     Vec3 camera, ClientLevel level, float partial, double age, double side, boolean resonance) {
        var frame = new CourtShowRenderer(pose, buffers, ink, court, camera, level.getMoonPhase());
        double angle = level.getTimeOfDay(partial) * (2 * Math.PI);
        // Vanilla sky rotates +Y around X by the day angle, then around Y by -90 degrees.
        V sun = frame.local(-Math.sin(angle), Math.cos(angle), 0);
        new CourtMotion(frame, age, frame.eye, sun, side, frame.local(0, 0, 1), resonance).draw();
        if (frame.current != null) buffers.endBatch(frame.current);
    }

    private CourtShowRenderer(PoseStack pose, MultiBufferSource.BufferSource buffers, RenderType ink,
                              CourtLayout court, Vec3 camera, int phase) {
        this.pose = pose.last().pose();
        this.buffers = buffers;
        this.ink = ink;
        this.phase = phase;
        var zero = court.at(0, 0, 0);
        var axis = court.at(1, 0, 0).subtract(zero);
        xx = axis.getX();
        xz = axis.getZ();
        Vec3 delta = camera.subtract(Vec3.atCenterOf(zero));
        eye = local(delta.x, delta.y, delta.z).plus(new V(.5, .5, .5));
    }

    private V local(double x, double y, double z) {
        return new V(xx*x + xz*z, y, xx*z - xz*x);
    }

    @Override public void quad(Pass pass, int color, V a, V b, V c, V d) {
        RenderType type = switch (pass) {
            case INK -> ink;
            case GLOW -> PrismBeamRenderType.BEAM;
            case SUN -> Celestial.SUN;
            case MOON -> Celestial.MOON;
        };
        if (type != current) {
            if (current != null) buffers.endBatch(current);
            current = type;
            vertices = buffers.getBuffer(type);
        }
        if (pass == Pass.SUN || pass == Pass.MOON) {
            boolean moon = pass == Pass.MOON;
            float u = moon ? (phase % 4) * .25F : 0, v = moon ? (phase / 4) * .5F : 0;
            float u1 = u + (moon ? .25F : 1), v1 = v + (moon ? .5F : 1);
            sprite(a, color, u, v);
            sprite(b, color, u1, v);
            sprite(c, color, u1, v1);
            sprite(d, color, u, v1);
        } else {
            point(a, color);
            point(b, color);
            point(c, color);
            point(d, color);
        }
    }

    private VertexConsumer point(V p, int color) {
        double x = p.x() - eye.x(), z = p.z() - eye.z();
        return vertices.addVertex(pose, (float)(xx*x - xz*z), (float)(p.y() - eye.y()),
                (float)(xz*x + xx*z)).setColor(color);
    }

    private void sprite(V p, int color, float u, float v) {
        point(p, color).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(LightTexture.FULL_BRIGHT).setNormal(0, 0, 1);
    }

    private static final class Celestial extends RenderType {
        static final RenderType SUN = texture("zenith_sun"), MOON = texture("zenith_moon_phases");

        private static RenderType texture(String id) {
            var asset = ResourceLocation.fromNamespaceAndPath(MathMaster.MODID, "textures/environment/" + id + ".png");
            return create("mathmaster_" + id, DefaultVertexFormat.NEW_ENTITY, VertexFormat.Mode.QUADS, 1536,
                    false, false, CompositeState.builder().setShaderState(RENDERTYPE_EYES_SHADER)
                            .setTextureState(new TextureStateShard(asset, false, false)).setCullState(NO_CULL)
                            .setTransparencyState(LIGHTNING_TRANSPARENCY).setWriteMaskState(COLOR_WRITE)
                            .createCompositeState(false));
        }

        private Celestial() {
            super("mathmaster_celestial", DefaultVertexFormat.NEW_ENTITY, VertexFormat.Mode.QUADS,
                    1536, false, false, () -> {}, () -> {});
        }
    }
}
