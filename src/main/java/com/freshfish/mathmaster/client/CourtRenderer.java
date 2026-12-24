package com.freshfish.mathmaster.client;

import com.freshfish.mathmaster.dimension.CourtPuzzle;
import com.freshfish.mathmaster.dimension.CourtPuzzle.Station;
import com.freshfish.mathmaster.dimension.CourtShow;
import com.freshfish.mathmaster.network.CourtStatePayload;
import com.freshfish.mathmaster.worldgen.CourtLayout;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.blaze3d.vertex.VertexSorting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

/** Three physically separated arcs project onto one circle at the current viewpoint. */
final class CourtRenderer {
    private static final Vec3 X = new Vec3(1, 0, 0), Y = new Vec3(0, 1, 0), Z = new Vec3(0, 0, 1);
    private static final double TAU = 2 * Math.PI;
    private static final RenderType GLOW = PrismBeamRenderType.BEAM;
    // The reflection always samples the vanilla resources, independently of the awakened sky.
    private static final RenderType SUN = RenderType.eyes(ResourceLocation.withDefaultNamespace("textures/environment/sun.png"));
    private static final RenderType MOON = RenderType.eyes(ResourceLocation.withDefaultNamespace("textures/environment/moon_phases.png"));
    private static ByteBufferBuilder storage;
    private static MultiBufferSource.BufferSource local;

    private CourtRenderer() {}

    // Iris can coalesce the ink, glow and celestial sprites even when no pack is selected.
    // The show's endBatch(type) boundaries must flush immediately and in authoring order.
    private static MultiBufferSource.BufferSource buffers() {
        if (!ShaderCompat.installed()) return Minecraft.getInstance().renderBuffers().bufferSource();
        if (local == null) {
            storage = new ByteBufferBuilder(64 * 1024);
            local = MultiBufferSource.immediate(storage);
        }
        return local;
    }

    static void releaseBuffers() {
        if (storage != null) storage.close();
        storage = null;
        local = null;
    }

    static void draw(RenderLevelStageEvent event, ClientLevel level, CourtStatePayload state, double time,
                     double searchAge, double showAge, double side, float partial, boolean resonance) {
        var camera = event.getCamera().getPosition();
        if (state.solved() == CourtPuzzle.ALL && showAge < 0
                && CourtPuzzle.center(state.court().orElseThrow()).distanceToSqr(camera) >= 36 * 36) return;
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_LEVEL) {
            submit(event.getPoseStack(), camera, level, state, time, searchAge, showAge, side, partial, resonance);
            return;
        }
        // Iris has finished compositing into the main target. Its world depth is still present.
        // AFTER_LEVEL has an empty pose and the world view has already been popped.
        if (!PostWorldPass.canDraw(event)) return;
        var pose = new PoseStack();
        pose.mulPose(event.getModelViewMatrix());
        try (var pass = new PostWorldPass()) {
            RenderSystem.setProjectionMatrix(event.getProjectionMatrix(), VertexSorting.DISTANCE_TO_ORIGIN);
            // Vanilla eyes and lightning both sample fog. The pack has already applied it.
            RenderSystem.setShaderFogStart(10000);
            RenderSystem.setShaderFogEnd(10001);
            submit(pose, camera, level, state, time, searchAge, showAge, side, partial, resonance);
        }
    }

    private static void submit(PoseStack pose, Vec3 camera, ClientLevel level, CourtStatePayload state, double time,
                               double searchAge, double showAge, double side, float partial, boolean resonance) {
        var court = state.court().orElseThrow();
        Vec3 center = CourtPuzzle.center(court);
        var buffers = buffers();
        // Subtract camera coordinates in doubles before submitting float vertices at distant courts.
        var frame = new Frame(pose, buffers, camera);
        if (state.solved() == CourtPuzzle.ALL) {
            // The seal replaces the last station flash. Never draw two sets of arcs.
            if (showAge >= 0) {
                CourtShowRenderer.draw(pose, buffers, MirrorSurface.TYPE, court, camera,
                        level, partial, showAge, side, resonance);
            }
            if ((showAge < 0 || showAge >= 180) && center.distanceToSqr(camera) < 36 * 36) {
                frame.mirror(level, court, center, time, showAge < 0 ? 1 : CourtShow.ease(180, 205, showAge));
            }
            return;
        }
        Station station = CourtPuzzle.station(state.station());
        if (station == null) return;
        Vec3 feet = station.feet(court);
        double progress = state.ticks() / (double) CourtPuzzle.HOLD_TICKS;
        // Perspective is fixed to the solution until the server confirms a valid hold.
        Vec3 eye = feet.add(0, 1.62, 0);
        if (progress > 0 && Minecraft.getInstance().options.getCameraType().isFirstPerson()
                && feet.distanceToSqr(camera) < 25) {
            eye = eye.lerp(camera, CourtShow.ease(0, 1, progress));
        }
        CourtShowRenderer.arcs(pose, buffers, MirrorSurface.TYPE, court, camera, eye, time, progress);
        if (CourtPuzzle.hintVisible(state.solved(), (long)searchAge)) {
            double fade = CourtShow.ease(0, 14, searchAge - CourtPuzzle.hintDelay(state.solved()));
            frame.marker(feet, station.color, time, fade);
        }
        buffers.endBatch(GLOW);
    }

    private record Frame(PoseStack pose, MultiBufferSource.BufferSource buffers, Vec3 camera) {
        void marker(Vec3 feet, int rgb, double time, double alpha) {
            var light = buffers.getBuffer(GLOW);
            Vec3 base = feet.add(0, .045, 0);
            arc(light, base, X, Z, 1.28, .09, 0, TAU, 48, color(rgb, .75 * alpha));
            for (int i = 0; i < 4; i++) {
                double a = i * TAU / 4 + time * .012;
                arc(light, base, X, Z, 1.55, .12, a, a + .85, 8, color(rgb, alpha));
            }
            double near = Mth.clamp((camera.distanceTo(feet) - 2.8) / 4, 0, 1);
            if (near <= 0) return;
            Vec3 sign = feet.add(0, 2.45 + .14 * Math.sin(time * .08), 0);
            Vec3 across = Y.cross(camera.subtract(sign)).normalize();
            arc(light, sign, across, Y, .66, .10, 0, TAU, 4, color(rgb, near * alpha));
            arc(light, sign, across, Y, .35, .07, .45, TAU - .45, 24, color(0xFFFAE8, near * alpha));
            arc(light, sign, across, Y, .5, .46, 0, TAU, 24, color(rgb, .16 * near * alpha));
        }

        void mirror(ClientLevel level, CourtLayout court, Vec3 center, double time, double fade) {
            double alpha = fade * Mth.clamp((36 - camera.distanceTo(center)) / 13, 0, 1);
            Vec3 right = Vec3.atCenterOf(court.at(71, 45, 82)).subtract(center);
            if (right.cross(Y).dot(camera.subtract(center)) < 0) right = right.reverse();
            // Keep both sides of the stone rim visible, including from oblique angles.
            var surface = buffers.getBuffer(MirrorSurface.TYPE);
            arc(surface, center, right, Y, 5.30, 10.60, 0, TAU, 96, color(0x101E38, alpha * .72));
            buffers.endBatch(MirrorSurface.TYPE);
            boolean day = Math.floorMod(level.getDayTime(), 24000) < 12000;
            int rgb = day ? 0xFFD277 : 0x86D6FF;
            var light = buffers.getBuffer(GLOW);
            arc(light, center, right, Y, 9.52, .12, 0, TAU, 96, color(rgb, alpha * .85));
            for (int i = 0; i < 12; i++) {
                double a = TAU * i / 12 + time * .0015;
                arc(light, center, right, Y, 8.95, .065, a, a + .39, 8, color(rgb, alpha * .58));
            }
            buffers.endBatch(GLOW);
            int phase = level.getMoonPhase();
            float u = day ? 0 : (phase % 4) * .25F, v = day ? 0 : (phase / 4) * .5F;
            float u1 = u + (day ? 1 : .25F), v1 = v + (day ? 1 : .5F);
            RenderType texture = day ? SUN : MOON;
            var sink = buffers.getBuffer(texture);
            Vec3 side = right.scale(6.6), top = Y.scale(6.6);
            // The sky textures have black margins. Additive sampling keeps them transparent.
            float value = (float) (alpha * (.86 + .06 * Math.sin(time * .06)));
            celestial(sink, center.subtract(side).subtract(top), u, v, value);
            celestial(sink, center.add(side).subtract(top), u1, v, value);
            celestial(sink, center.add(side).add(top), u1, v1, value);
            celestial(sink, center.subtract(side).add(top), u, v1, value);
            buffers.endBatch(texture);
        }

        void celestial(VertexConsumer sink, Vec3 p, float u, float v, float value) {
            vertex(sink, p).setColor(value, value, value, value).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY)
                    .setLight(LightTexture.FULL_BRIGHT).setNormal(0, 0, 1);
        }

        void arc(VertexConsumer sink, Vec3 center, Vec3 right, Vec3 up, double r, double width,
                 double a, double b, int segments, int color) {
            Vec3 prevInner = null, prevOuter = null;
            for (int i = 0; i <= segments; i++) {
                double angle = a + (b - a) * i / segments;
                Vec3 radial = right.scale(Math.cos(angle)).add(up.scale(Math.sin(angle)));
                Vec3 inner = center.add(radial.scale(r - width * .5));
                Vec3 outer = center.add(radial.scale(r + width * .5));
                if (i != 0) {
                    vertex(sink, prevInner).setColor(color);
                    vertex(sink, prevOuter).setColor(color);
                    vertex(sink, outer).setColor(color);
                    vertex(sink, inner).setColor(color);
                }
                prevInner = inner;
                prevOuter = outer;
            }
        }

        VertexConsumer vertex(VertexConsumer sink, Vec3 p) {
            return sink.addVertex(pose.last().pose(), (float)(p.x - camera.x),
                    (float)(p.y - camera.y), (float)(p.z - camera.z));
        }
    }

    private static int color(int rgb, double alpha) { return (int)(alpha * 255) << 24 | rgb; }

    private static final class MirrorSurface extends RenderType {
        static final RenderType TYPE = create("mathmaster_court_mirror", DefaultVertexFormat.POSITION_COLOR,
                VertexFormat.Mode.QUADS, 4096, false, false, CompositeState.builder()
                        .setShaderState(RENDERTYPE_LIGHTNING_SHADER).setCullState(NO_CULL)
                        .setTransparencyState(TRANSLUCENT_TRANSPARENCY).setWriteMaskState(COLOR_WRITE)
                        .createCompositeState(false));

        private MirrorSurface() {
            super("mathmaster_court_mirror", DefaultVertexFormat.POSITION_COLOR, VertexFormat.Mode.QUADS,
                    4096, false, false, () -> {}, () -> {});
        }
    }
}
