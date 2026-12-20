package com.freshfish.mathmaster.client.entity;

import com.freshfish.mathmaster.entity.StevePhaseTransition;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

final class SteveBlackHoleVisuals {
    static final Vec3 CENTER = new Vec3(0, 9.0, 0);
    static final double CORE_RADIUS = 5.6;
    private static final double TAU = Math.PI * 2;
    private static final int SEGMENTS = 112;
    private static final Vec3 UP = new Vec3(0, 1, 0);

    private SteveBlackHoleVisuals() {}

    static void render(PoseStack stack, MultiBufferSource buffers, Vec3 view, float age) {
        float open = StevePhaseTransition.ease((age - StevePhaseTransition.PORTAL_OPEN) / 24F);
        if (open < .001F) {
            return;
        }
        float collapse = StevePhaseTransition.ease((age - StevePhaseTransition.SWORD_DROP)
                / (StevePhaseTransition.IMPACT - StevePhaseTransition.SWORD_DROP));
        double scale = open * (1 - .065 * collapse);
        Vec3 side = UP.cross(view).normalize();
        if (side.lengthSqr() < .01) {
            side = new Vec3(1, 0, 0);
        }
        Vec3 screenUp = view.cross(side).normalize();
        var pose = stack.last().pose();

        // The far side of the rotating disk passes behind the black silhouette. Its nearer side crosses in front.
        disk(buffers.getBuffer(Material.FAR_LIGHT), pose, view, age, scale, open, false);
        horizon(buffers.getBuffer(Material.SHADOW), pose, side, screenUp, age, scale, open);
        var front = buffers.getBuffer(Material.NEAR_LIGHT);
        disk(front, pose, view, age, scale, open, true);
        lens(front, pose, side, screenUp, view, age, scale, open);
        foregroundStream(front, pose, side, screenUp, view, age, scale, open);
    }

    private static void horizon(VertexConsumer out, Matrix4f pose, Vec3 side, Vec3 up, float age,
                                double scale, float open) {
        for (int i = 0; i < SEGMENTS; i++) {
            double a = i * TAU / SEGMENTS, b = (i + 1) * TAU / SEGMENTS;
            Vec3 edgeA = shadowEdge(side, up, a, age, scale);
            Vec3 edgeB = shadowEdge(side, up, b, age, scale);
            Vec3 coreA = CENTER.add(edgeA.scale(.89)), coreB = CENTER.add(edgeB.scale(.89));
            int ink = (int) (254 * open);
            StevePhaseTransitionVisuals.quad(out, pose, CENTER, coreA, coreB, CENTER, 0x040208, ink, ink, ink, ink);
            StevePhaseTransitionVisuals.quad(out, pose, coreA, coreB, CENTER.add(edgeB), CENTER.add(edgeA),
                    0x08030C, ink, ink, (int) (181 * open), (int) (181 * open));
            StevePhaseTransitionVisuals.quad(out, pose, CENTER.add(edgeA), CENTER.add(edgeB),
                    CENTER.add(edgeB.scale(1.17)), CENTER.add(edgeA.scale(1.17)),
                    0x210715, (int) (181 * open), (int) (181 * open), 0, 0);
        }
    }

    private static Vec3 shadowEdge(Vec3 side, Vec3 up, double angle, double age, double scale) {
        double r = scale * CORE_RADIUS * (1 + .031 * Math.sin(angle * 3 - age * .047)
                + .019 * Math.cos(angle * 7 + age * .073) + .013 * Math.sin(angle * 13 - age * .10));
        return side.scale(r * Math.cos(angle)).add(up.scale(r * .92 * Math.sin(angle)));
    }

    private static void disk(VertexConsumer out, Matrix4f pose, Vec3 view, float age, double scale,
                             float open, boolean near) {
        for (int i = 0; i < SEGMENTS; i++) {
            double a = i * TAU / SEGMENTS, b = (i + 1) * TAU / SEGMENTS;
            double mid = (a + b) * .5;
            if ((diskPoint(mid, 6.3, age, scale).subtract(CENTER).dot(view) >= 0) != near) {
                continue;
            }
            var start = profile(a, age, open);
            var end = profile(b, age, open);
            band(out, pose, diskEdge(start, 4.75, start.split, 0, 165, age, scale),
                    diskEdge(end, 4.75, end.split, 0, 165, age, scale), 0x7B0C29);
            band(out, pose, diskEdge(start, start.split, start.split + .83, 147, 55, age, scale),
                    diskEdge(end, end.split, end.split + .83, 147, 55, age, scale), 0xCF2748);
            band(out, pose, diskEdge(start, start.split + .83, start.outer, 74, 0, age, scale),
                    diskEdge(end, end.split + .83, end.outer, 74, 0, age, scale), 0x8B1747);

            // The brighter strands travel at different angular speeds through the wider gas layer.
            for (int strand = 0; strand < 3; strand++) {
                var from = strandAt(start, strand, age);
                var to = strandAt(end, strand, age);
                band(out, pose, diskEdge(start, from.radius - from.width, from.radius, 0, from.alpha, age, scale),
                        diskEdge(end, to.radius - to.width, to.radius, 0, to.alpha, age, scale),
                        strand == 0 ? 0xFF725D : 0xEC3C55);
                band(out, pose, diskEdge(start, from.radius, from.radius + from.width * 1.45, from.alpha, 0, age, scale),
                        diskEdge(end, to.radius, to.radius + to.width * 1.45, to.alpha, 0, age, scale),
                        strand == 0 ? 0xFF594E : 0xD52150);
            }
        }
    }

    private static DiskProfile profile(double angle, float age, float open) {
        double split = 6.04 + .37 * Math.sin(angle * 5 - age * .080) + .22 * Math.sin(angle * 9 + age * .031);
        double outer = split + 2.14 + .42 * Math.sin(angle * 4 + age * .024);
        double sweep = .50 + .50 * Math.cos(angle * 2 + Math.sin(angle * 2 - age * .023) - age * .054);
        double turbulence = .48 + .29 * Math.cos(angle * 5 + age * .051) + .23 * Math.sin(angle * 11 - age * .116);
        double light = open * (.19 + .81 * sweep * (.40 + .60 * turbulence));
        return new DiskProfile(angle, split, outer, light);
    }

    private static Strand strandAt(DiskProfile profile, int strand, float age) {
        double speed = .059 + strand * .029;
        double flow = .5 + .5 * Math.sin(profile.angle * (6 + strand * 2) - age * speed * 6 + strand * 1.53);
        double radius = 5.63 + strand * .38 + .34 * Math.sin(profile.angle * (3 + strand) - age * speed + strand);
        return new Strand(radius, .22 + .17 * flow, (int) (205 * Math.pow(flow, 2.9)));
    }

    private static BandEdge diskEdge(DiskProfile profile, double inner, double outer, int a, int b, float age, double scale) {
        return new BandEdge(diskPoint(profile.angle, inner, age, scale), diskPoint(profile.angle, outer, age, scale),
                (int) (a * profile.light), (int) (b * profile.light));
    }

    private static Vec3 diskPoint(double angle, double radius, double age, double scale) {
        double x = Math.cos(angle) * radius * scale, z = Math.sin(angle) * radius * scale;
        double y = .16 * x - .11 * z
                + scale * (.23 * Math.sin(angle * 3 + radius * .43 - age * .052)
                + .16 * Math.sin(angle * 7 - radius * .81 + age * .074));
        return CENTER.add(x, y, z);
    }

    private static void lens(VertexConsumer out, Matrix4f pose, Vec3 side, Vec3 up, Vec3 view, float age,
                             double scale, float open) {
        Vec3 lifted = CENTER.add(view.scale(.30 * scale));
        // Warped light travels around the two poles, with continuity across the angular seams.
        for (int arc = 0; arc < 2; arc++) {
            var previous = lensProfile(side, up, 0, arc, age, scale, open);
            for (int i = 1; i <= SEGMENTS; i++) {
                var next = lensProfile(side, up, i * TAU / SEGMENTS, arc, age, scale, open);
                band(out, pose, lensEdge(lifted, previous, -.075, 0, 0, previous.heat),
                        lensEdge(lifted, next, -.075, 0, 0, next.heat), 0xC62D4A);
                band(out, pose, lensEdge(lifted, previous, 0, previous.width, previous.heat, 0),
                        lensEdge(lifted, next, 0, next.width, next.heat, 0), 0xF85855);
                band(out, pose, lensEdge(lifted, previous, .02, previous.width * 2.5, previous.heat / 4, 0),
                        lensEdge(lifted, next, .02, next.width * 2.5, next.heat / 4, 0), 0x711034);
                previous = next;
            }
        }
    }

    private static LensProfile lensProfile(Vec3 side, Vec3 up, double angle, int arc, float age, double scale, float open) {
        double sweep = .5 + .5 * Math.cos(angle - (arc == 0 ? 1.22 : 4.11) - Math.sin(age * .021 + arc) * .44);
        double cells = .45 + .55 * (.5 + .5 * Math.sin(angle * 9 - age * (.15 + .02 * arc)));
        int heat = (int) ((arc == 0 ? 196 : 137) * open * Math.pow(sweep, 6) * cells);
        double radius = 1.018 + arc * .07 + .036 * Math.sin(angle * 6 - age * .073 + arc);
        double width = .094 + .075 * Math.sin(angle * 5 + age * .083 + arc);
        return new LensProfile(shadowEdge(side, up, angle, age, scale), radius, width, heat);
    }

    private static BandEdge lensEdge(Vec3 center, LensProfile profile, double inner, double outer, int a, int b) {
        return new BandEdge(center.add(profile.edge.scale(profile.radius + inner)),
                center.add(profile.edge.scale(profile.radius + outer)), a, b);
    }

    private static void foregroundStream(VertexConsumer out, Matrix4f pose, Vec3 side, Vec3 up, Vec3 view, float age,
                                         double scale, float open) {
        // An inclined foreground stream crosses the dark center. Its width and brightness dissolve at either end.
        var previous = foregroundPoint(side, up, view, 0, age, scale, open);
        for (int i = 1; i <= 66; i++) {
            var current = foregroundPoint(side, up, view, i * Math.PI / 66, age, scale, open);
            Vec3 left = up.scale(previous.width);
            Vec3 right = up.scale(current.width);
            band(out, pose, new BandEdge(previous.center, previous.center.add(left), previous.heat, 0),
                    new BandEdge(current.center, current.center.add(right), current.heat, 0), 0xBE1A3D);
            band(out, pose, new BandEdge(previous.center.subtract(left.scale(.83)), previous.center, 0, previous.heat),
                    new BandEdge(current.center.subtract(right.scale(.83)), current.center, 0, current.heat), 0xAD193C);
            band(out, pose, new BandEdge(previous.center.subtract(left.scale(.13)), previous.center, 0, previous.heat),
                    new BandEdge(current.center.subtract(right.scale(.13)), current.center, 0, current.heat), 0xFF624F);
            band(out, pose, new BandEdge(previous.center, previous.center.add(left.scale(.23)), previous.heat, 0),
                    new BandEdge(current.center, current.center.add(right.scale(.23)), current.heat, 0), 0xF95850);
            previous = current;
        }
    }

    private static StreamProfile foregroundPoint(Vec3 side, Vec3 up, Vec3 view, double a, float age, double scale,
                                                  float open) {
        double envelope = Math.pow(Math.max(0, Math.sin(a)), .67);
        double surge = .54 + .28 * Math.sin(a * 5 + age * .092) + .18 * Math.sin(a * 13 + age * .14);
        double sway = .17 * Math.sin(a * 6 - age * .045) + .09 * Math.sin(a * 11 + age * .060);
        Vec3 point = CENTER.add(side.scale(6.82 * Math.cos(a) * scale))
                .add(up.scale((.44 * Math.cos(a) - 1.66 * Math.sin(a) + sway) * scale))
                .add(view.scale((.50 + 5.85 * Math.sin(a)) * scale));
        return new StreamProfile(point, (.28 + .59 * envelope + .21 * surge) * scale,
                (int) (165 * open * (.26 + .74 * surge) * envelope));
    }

    private static void band(VertexConsumer out, Matrix4f pose, BandEdge a, BandEdge b, int color) {
        StevePhaseTransitionVisuals.quad(out, pose, a.inner, b.inner, b.outer, a.outer,
                color, a.innerAlpha, b.innerAlpha, b.outerAlpha, a.outerAlpha);
    }

    private record DiskProfile(double angle, double split, double outer, double light) {}

    private record Strand(double radius, double width, int alpha) {}

    private record LensProfile(Vec3 edge, double radius, double width, int heat) {}

    private record StreamProfile(Vec3 center, double width, int heat) {}

    private record BandEdge(Vec3 inner, Vec3 outer, int innerAlpha, int outerAlpha) {}

    private static final class Material extends RenderType {
        static final RenderType FAR_LIGHT = layer("back", LIGHTNING_TRANSPARENCY);
        static final RenderType SHADOW = layer("shadow", TRANSLUCENT_TRANSPARENCY);
        static final RenderType NEAR_LIGHT = layer("front", LIGHTNING_TRANSPARENCY);

        private static RenderType layer(String part, TransparencyStateShard blend) {
            // The eclipse is a sky apparition. Render it over canopy cover without modifying world geometry.
            return create("mathmaster_steve_eclipse_" + part, DefaultVertexFormat.POSITION_COLOR,
                    VertexFormat.Mode.QUADS, 32768, false, false, CompositeState.builder()
                            .setShaderState(POSITION_COLOR_SHADER).setTransparencyState(blend)
                            .setCullState(NO_CULL).setDepthTestState(NO_DEPTH_TEST).setWriteMaskState(COLOR_WRITE)
                            .createCompositeState(false));
        }

        private Material() {
            super("mathmaster_steve_eclipse", DefaultVertexFormat.POSITION_COLOR, VertexFormat.Mode.QUADS,
                    32768, false, false, () -> {}, () -> {});
        }
    }
}
