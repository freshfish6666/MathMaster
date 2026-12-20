package com.freshfish.mathmaster.client.entity;

import com.freshfish.mathmaster.entity.FairyFlowerRedTide;
import com.freshfish.mathmaster.entity.FairyValleyFlower;
import com.freshfish.mathmaster.entity.FairyValleyFlowerPetalSpin;
import com.freshfish.mathmaster.entity.FairyValleyFlowerUltimate;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import java.util.Arrays;
import java.util.WeakHashMap;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.Vec3;

final class FairyFlowerUltimateEffects {
    static final RenderType GLOW = RenderType.entityTranslucentEmissive(
            ResourceLocation.withDefaultNamespace("textures/misc/white.png"), false);
    private static final int BANDS = 8;
    private final WeakHashMap<FairyValleyFlower, Footprint> footprints = new WeakHashMap<>();

    void world(FairyValleyFlower flower, float age, PoseStack poses, MultiBufferSource buffers, int light) {
        if (age < FairyValleyFlowerUltimate.LOCK && age >= FairyValleyFlowerUltimate.DRAW) vortex(flower, age, poses, buffers, light);
        if (age >= FairyValleyFlowerUltimate.LOCK && age < FairyValleyFlowerUltimate.END) {
            var radii = flower.redTideReach();
            if (radii.length != FairyFlowerRedTide.SECTORS + 1) return;
            var area = footprints.get(flower);
            if (area == null || area.start != flower.ultimateStarted() || !Arrays.equals(area.radii, radii)) {
                area = sample(flower, radii);
                footprints.put(flower, area);
            }
            tide(flower, age, poses.last(), buffers.getBuffer(GLOW), area);
            if (age >= FairyValleyFlowerUltimate.FIRE) {
                sprayDetail(flower, age, poses.last(), buffers, area);
            }
        }
    }

    private static Footprint sample(FairyValleyFlower flower, int[] reach) {
        var origin = flower.position();
        var points = new Vec3[FairyFlowerRedTide.SECTORS + 1][BANDS + 1];
        for (int sector = 0; sector < points.length; sector++) {
            float angle = FairyFlowerRedTide.angleAt(sector);
            var dir = Vec3.directionFromRotation(0, flower.ultimateYaw() + angle);
            float end = FairyFlowerRedTide.reachAt(reach, angle);
            for (int step = 0; step <= BANDS; step++) {
                var offset = dir.scale(end * step / BANDS);
                double floor = FairyFlowerRedTide.groundAt(flower.level(), origin, origin.x + offset.x, origin.z + offset.z);
                points[sector][step] = offset.add(0, floor - origin.y + .046, 0);
            }
        }
        return new Footprint(flower.ultimateStarted(), reach, points);
    }

    private static void vortex(FairyValleyFlower flower, float age, PoseStack poses, MultiBufferSource buffers, int light) {
        var base = flower.position();
        var cell = flower.blockPosition();
        var mouth = FairyValleyFlowerUltimate.mouthOffset(flower.ultimateYaw(), age);
        int[] leaves = flower.ultimateLeaves();
        var blockRenderer = Minecraft.getInstance().getBlockRenderer();
        for (int i = 0; i + 3 < leaves.length; i += 4) {
            var start = new Vec3(cell.getX() + leaves[i] + .5 - base.x,
                    cell.getY() + leaves[i + 1] + .5 - base.y, cell.getZ() + leaves[i + 2] + .5 - base.z);
            Vec3 point = FairyValleyFlowerUltimate.orbit(Vec3.ZERO, start, mouth, age, i / 4, false);
            float scale = .50F * (1 - .77F * Mth.clamp((age - FairyValleyFlowerUltimate.INHALE) / 14, 0, 1));
            poses.pushPose();
            poses.translate(point.x, point.y, point.z);
            poses.mulPose(Axis.YP.rotationDegrees(age * 16 + i * 32));
            poses.mulPose(Axis.ZP.rotationDegrees(age * 8 + i * 11));
            poses.scale(scale, scale, scale);
            poses.translate(-.5, -.5, -.5);
            blockRenderer.renderSingleBlock(Block.stateById(leaves[i + 3]), poses, buffers, light, OverlayTexture.NO_OVERLAY);
            poses.popPose();
        }

        float strength = Mth.clamp((age - FairyValleyFlowerUltimate.DRAW) / 16, 0, 1);
        var camera = Minecraft.getInstance().gameRenderer.getMainCamera();
        Vec3 view = camera.getPosition().subtract(base);
        var matrix = poses.last().pose();
        var smoke = buffers.getBuffer(FairyFlowerStormMaterials.CLOUD);
        for (int turn = 0; turn < 3; turn++) {
            for (int segment = 0; segment < 32; segment++) {
                double t = segment / 32.0, next = (segment + 1) / 32.0;
                Vec3 a = funnel(mouth, age, turn, t), b = funnel(mouth, age, turn, next);
                double fade = 1 - .82 * FairyFlowerStormVisuals.gather(age);
                float u = (float) (t * 2.5 - age * .035);
                int dark = FairyFlowerStormMaterials.tint(0x55202B, .62F * strength * (float) Math.sin(Math.PI * t));
                int warm = FairyFlowerStormMaterials.tint(0xC93E38, .76F * strength * (float) Math.sin(Math.PI * next));
                FairyFlowerStormVisuals.segment(smoke, matrix, view, a, b, (.20 + .70 * t) * fade,
                        (.20 + .70 * next) * fade, u, u + .078125F, dark, warm);
            }
        }
        var lightTrails = buffers.getBuffer(FairyFlowerStormMaterials.LIGHT);
        for (int i = 0; i < 24; i++) {
            double t = FairyFlowerStormVisuals.fraction(i * .6185 - age * (.019 + (i % 4) * .004));
            double near = Math.max(0, t - .068);
            Vec3 a = funnel(mouth, age - 1.5F, i % 3, t).add(0, .21 + i % 4 * .15, 0);
            Vec3 b = funnel(mouth, age, i % 3, near).add(0, .21 + i % 4 * .15, 0);
            int hot = FairyFlowerStormMaterials.tint(i % 5 == 0 ? 0xFFBF82 : 0xFC533B,
                    .85F * strength * (float) Math.sin(Math.PI * t));
            FairyFlowerStormVisuals.segment(lightTrails, matrix, view, a, b, .026, .11, 0, 1, 0x00E7322C, hot);
        }
    }

    private static Vec3 funnel(Vec3 mouth, float age, int turn, double t) {
        double angle = age * .18 + turn * Math.TAU / 3 + t * Math.TAU * 1.4;
        double radius = 1.3 + 3.7 * t;
        var spiral = new Vec3(Math.cos(angle) * radius, 11.45 + t * 4.3, Math.sin(angle) * radius);
        float ingest = Mth.clamp((age - FairyValleyFlowerUltimate.INHALE) / 14, 0, 1);
        return spiral.lerp(mouth, ingest * ingest);
    }

    private static void tide(FairyValleyFlower flower, float age, PoseStack.Pose pose, VertexConsumer out, Footprint area) {
        boolean active = age >= FairyValleyFlowerUltimate.FIRE;
        float spray = age - FairyValleyFlowerUltimate.FIRE;
        int debrisCount = 8 + flower.ultimateLoad();
        for (int sector = 0; sector < FairyFlowerRedTide.SECTORS; sector++) {
            for (int band = 0; band < BANDS; band++) {
                Vec3 a = area.points[sector][band], b = area.points[sector + 1][band];
                Vec3 c = area.points[sector + 1][band + 1], d = area.points[sector][band + 1];
                if (c.horizontalDistanceSqr() < .2 && d.horizontalDistanceSqr() < .2) continue;
                int shimmer = (int) (16 + 14 * Math.sin(spray * .7 - band * 1.7 + sector * .15));
                int tone = active ? (86 + shimmer) << 24 | 0xB91623 : 0x59A8292D;
                quad(out, pose, a, b, c, d, tone);
                if (!active && (sector == 0 || sector == FairyFlowerRedTide.SECTORS - 1 || band == BANDS - 1)) {
                    Vec3 start = band == BANDS - 1 ? d : sector == 0 ? a : b;
                    Vec3 end = band == BANDS - 1 ? c : sector == 0 ? d : c;
                    quad(out, pose, start, end, end.add(0, .14, 0), start.add(0, .14, 0), 0xCEFF7550);
                }
            }
            if (active) {
                for (int crest = 0; crest < 4; crest++) {
                    float t = ((spray * .045F + crest * .25F) % 1);
                    Vec3 left = pointAt(area.points[sector], t);
                    Vec3 right = pointAt(area.points[sector + 1], t);
                    double h = FairyFlowerRedTide.height((left.horizontalDistance() + right.horizontalDistance()) * .5);
                    float fade = (float) Math.sin(Math.PI * t);
                    int alpha = (int) (49 * fade);
                    quad(out, pose, left, right, right.add(0, h * .42, 0),
                            left.add(0, h * .42, 0), alpha << 24 | 0xA60B19);
                    quad(out, pose, left.add(0, h * .42, 0), right.add(0, h * .42, 0), right.add(0, h, 0),
                            left.add(0, h, 0), (alpha / 2) << 24 | 0xF23430);
                }
            }
        }
        if (!active) return;

        Vec3 aim = Vec3.directionFromRotation(0, flower.ultimateYaw());
        Vec3 right = new Vec3(aim.z, 0, -aim.x);
        for (int i = 0; i < debrisCount; i++) {
            float t = (spray * (.045F + (i % 3) * .005F) + i * .173F) % 1;
            int lane = (i * 17) % (FairyFlowerRedTide.SECTORS + 1);
            Vec3 path = pointAt(area.points[lane], t);
            double height = FairyFlowerRedTide.height(path.horizontalDistance());
            Vec3 p = path.add(0, height * ((i % 7 + 2) / 10.0), 0);
            Vec3 edge = right.scale(.10 + (i % 3) * .07);
            quad(out, pose, p.subtract(edge), p.add(edge), p.add(edge).subtract(aim.scale(.6)).add(0, .12, 0),
                    p.subtract(edge).subtract(aim.scale(.6)).add(0, .12, 0),
                    i % 4 == 0 ? 0xCE77453A : 0xD3FF6B49);
        }
    }

    private static void sprayDetail(FairyValleyFlower flower, float age, PoseStack.Pose pose,
                                    MultiBufferSource buffers, Footprint area) {
        float elapsed = age - FairyValleyFlowerUltimate.FIRE;
        float flow = FairyFlowerStormVisuals.smooth(elapsed / 3)
                * (1 - FairyFlowerStormVisuals.smooth((age - FairyValleyFlowerUltimate.END + 8) / 8));
        if (flow <= 0) return;
        var camera = Minecraft.getInstance().gameRenderer.getMainCamera();
        Vec3 view = camera.getPosition().subtract(flower.position());
        var matrix = pose.pose();
        var clouds = buffers.getBuffer(FairyFlowerStormMaterials.CLOUD);
        for (int band = 0; band < 4; band++) {
            for (int sector = 0; sector < FairyFlowerRedTide.SECTORS; sector++) {
                // Use the same clipped footprint as the warning, including individually blocked spokes.
                float t = (float) FairyFlowerStormVisuals.fraction(elapsed * .048 + band * .25);
                float trail = Math.max(0, t - .13F);
                Vec3 frontA = pointAt(area.points[sector], t);
                Vec3 frontB = pointAt(area.points[sector + 1], t);
                if (frontA.horizontalDistanceSqr() + frontB.horizontalDistanceSqr() < .55) continue;
                Vec3 backA = pointAt(area.points[sector], trail);
                Vec3 backB = pointAt(area.points[sector + 1], trail);
                double height = FairyFlowerRedTide.height(frontA.horizontalDistance()) * (.39 + band * .13);
                float opacity = flow * (float) Math.sin(Math.PI * t) * (.56F + .13F * Mth.sin(sector * .71F + elapsed * .30F));
                int root = FairyFlowerStormMaterials.tint(0x74151E, opacity * .46F);
                int lip = FairyFlowerStormMaterials.tint(band % 2 == 0 ? 0xE74532 : 0xA61F2B, opacity);
                float v = sector / 9F + band * .33F - elapsed * .02F;
                FairyFlowerStormMaterials.coloredWidth(clouds, matrix, backA.add(0, .17, 0), frontA.add(0, height, 0),
                        frontB.add(0, height, 0), backB.add(0, .17, 0), v, v + 1F / 9, root, lip);
            }
        }

        var lights = buffers.getBuffer(FairyFlowerStormMaterials.LIGHT);
        Vec3 mouth = FairyValleyFlowerUltimate.mouthOffset(flower.ultimateYaw(), age);
        float onset = 1 - FairyFlowerStormVisuals.smooth(elapsed / 13);
        for (int beam = -3; beam <= 3; beam++) {
            Vec3 exit = mouth.add(beam * .078, .035 * Math.abs(beam), 0);
            Vec3 land = pointAt(area.points[FairyFlowerRedTide.SECTORS / 2 + beam * 4], .59F).add(0, .38, 0);
            Vec3 bend = exit.lerp(land, .62).add(0, -1.35, 0);
            float v = elapsed * .08F + beam * .22F;
            int core = FairyFlowerStormMaterials.tint(0xFF7354, flow * (.68F + .21F * onset));
            int edge = FairyFlowerStormMaterials.tint(0xEA262B, flow * .48F);
            int mist = FairyFlowerStormMaterials.tint(0xD5272B, flow * .24F);
            FairyFlowerStormVisuals.segment(lights, matrix, view, exit, bend, .32, .78 + .18 * onset,
                    v, v + .69F, core, edge);
            FairyFlowerStormVisuals.segment(lights, matrix, view, bend, land, .78 + .18 * onset, 1.01,
                    v + .69F, v + 1.5F, edge, mist);
        }

        int count = switch (Minecraft.getInstance().options.particles().get()) {
            case ALL -> 86;
            case DECREASED -> 51;
            case MINIMAL -> 18;
        };
        for (int i = 0; i < count; i++) {
            int lane = (17 * i + 3) % (FairyFlowerRedTide.SECTORS + 1);
            float t = (float) FairyFlowerStormVisuals.fraction(i * .6180339 + elapsed * (.038 + .005 * (i % 6)));
            Vec3 point = alongWave(area.points[lane], t, i);
            if (point.horizontalDistanceSqr() < .55) continue;
            Vec3 tail = alongWave(area.points[lane], Math.max(0, t - .055F - i % 3 * .015F), i);
            float alpha = flow * (float) Math.sin(Math.PI * t);
            int flare = FairyFlowerStormMaterials.tint(i % 5 == 0 ? 0xFFD39A : 0xFF6543, alpha * .75F);
            FairyFlowerStormVisuals.segment(lights, matrix, view, tail, point, .025, .062 + .02 * (i % 4),
                    0, 1, 0x00EB2A26, flare);
        }

        if (onset > 0) {
            var glow = buffers.getBuffer(FairyFlowerStormMaterials.GLOW);
            Vec3 right = FairyFlowerStormVisuals.cameraAxis(camera, 1, 0, 0);
            Vec3 up = FairyFlowerStormVisuals.cameraAxis(camera, 0, 1, 0);
            FairyFlowerStormMaterials.halo(glow, matrix, mouth, right.scale(1.4 + onset), up.scale(1.3 + onset),
                    FairyFlowerStormMaterials.tint(0xFF642D, flow * onset * .84F));
        }
    }

    private static Vec3 alongWave(Vec3[] points, float t, int seed) {
        Vec3 onGround = pointAt(points, t);
        double height = FairyFlowerRedTide.height(onGround.horizontalDistance());
        return onGround.add(0, height * (.12 + .70 * FairyFlowerStormVisuals.fraction(seed * .3927))
                * (.67 + .33 * Math.sin(Math.PI * t)), 0);
    }

    private static Vec3 pointAt(Vec3[] points, float t) {
        float index = Mth.clamp(t, 0, 1) * BANDS;
        int lower = Math.min(Mth.floor(index), BANDS - 1);
        return points[lower].lerp(points[lower + 1], index - lower);
    }

    static void features(float age, PoseStack poses, MultiBufferSource buffers) {
        float power = intensity(age);
        if (power <= 0) return;
        poses.pushPose();
        var head = FairyValleyFlowerPetalSpin.HEAD_PIVOT;
        poses.translate(head.x, head.y, head.z);
        poses.mulPose(Axis.XP.rotationDegrees(FairyValleyFlowerUltimate.pitch(age)));
        poses.translate(-head.x, -head.y, -head.z);
        var out = buffers.getBuffer(GLOW);
        eye(out, poses.last(), .712, 8.627, 2.625, power);
        eye(out, poses.last(), 1.737, 8.409, 2.627, power);

        for (int i = 0; i < 4; i++) {
            float t = ((age + i * 9) % 30) / 30;
            double x = 2.08 - i * .19 - t * .07, y = 8.20 - i * .16 - t * t * .85, z = 2.04 + t * .18;
            double w = .035 + .025 * i / 4;
            int shade = (int) (185 * power * (1 - t)) << 24 | 0xA51C24;
            quad(out, poses.last(), new Vec3(x - w, y, z), new Vec3(x, y - .11, z),
                    new Vec3(x + w, y, z), new Vec3(x + .01, y + .09, z), shade);
        }
        poses.popPose();
    }

    static float intensity(float age) {
        float life = 1 - Mth.clamp((age - FairyValleyFlowerUltimate.END) / 22, 0, 1);
        return Mth.clamp(age / 30, 0, 1) * life * (.89F + .11F * Mth.sin(age * .31F));
    }

    private static void eye(VertexConsumer out, PoseStack.Pose pose, double x, double y, double z, float power) {
        Vec3 center = new Vec3(x, y, z);
        for (int edge = 0; edge < 14; edge++) {
            double a = edge * Math.TAU / 14, b = (edge + 1) * Math.TAU / 14;
            Vec3 innerA = eyeOffset(center, a, .72), innerB = eyeOffset(center, b, .72);
            int hot = (int) (239 * power) << 24 | 0xFF9379;
            int soft = (int) (155 * power) << 24 | 0xE51420;
            quad(out, pose, center, innerA, innerB, innerB, hot);
            quad(out, pose, innerA, eyeOffset(center, a, 1), eyeOffset(center, b, 1), innerB, soft);
        }
    }

    private static Vec3 eyeOffset(Vec3 center, double angle, double scale) {
        double top = .265 * Math.sin(angle) * scale;
        double side = .155 * Math.cos(angle) * scale;
        return center.add(side + top * .38, top, -.035 * scale);
    }

    private static void quad(VertexConsumer out, PoseStack.Pose pose, Vec3 a, Vec3 b, Vec3 c, Vec3 d, int color) {
        vertex(out, pose, a, color);
        vertex(out, pose, b, color);
        vertex(out, pose, c, color);
        vertex(out, pose, d, color);
    }

    private static void vertex(VertexConsumer out, PoseStack.Pose pose, Vec3 p, int color) {
        out.addVertex(pose, (float) p.x, (float) p.y, (float) p.z).setColor(color).setUv(.5F, .5F)
                .setLight(LightTexture.FULL_BRIGHT).setOverlay(OverlayTexture.NO_OVERLAY).setNormal(pose, 0, 1, 0);
    }

    private record Footprint(long start, int[] radii, Vec3[][] points) {}
}
