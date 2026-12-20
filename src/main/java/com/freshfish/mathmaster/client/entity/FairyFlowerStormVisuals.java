package com.freshfish.mathmaster.client.entity;

import com.freshfish.mathmaster.MathMaster;
import com.freshfish.mathmaster.entity.FairyValleyFlower;
import com.freshfish.mathmaster.entity.FairyValleyFlowerUltimate;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.List;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.level.material.FogType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import static com.freshfish.mathmaster.client.entity.FairyFlowerStormMaterials.CLOUD;
import static com.freshfish.mathmaster.client.entity.FairyFlowerStormMaterials.GLOW;
import static com.freshfish.mathmaster.client.entity.FairyFlowerStormMaterials.LIGHT;
import static com.freshfish.mathmaster.client.entity.FairyFlowerStormMaterials.SHADOW;
import static com.freshfish.mathmaster.client.entity.FairyFlowerStormMaterials.halo;
import static com.freshfish.mathmaster.client.entity.FairyFlowerStormMaterials.ribbon;
import static com.freshfish.mathmaster.client.entity.FairyFlowerStormMaterials.tint;

@EventBusSubscriber(modid = MathMaster.MODID, value = Dist.CLIENT)
public final class FairyFlowerStormVisuals {
    private static final double RANGE = 104;
    private static final double SKY_Y = 68, SKY_RADIUS = 70;
    private static final int ARMS = 3, SEGMENTS = 86, SHAFTS = 6;
    private static final int[] CLOUD_COLOR = {0x211423, 0x60202F, 0xAA3F44};
    private static ClientLevel cachedLevel;
    private static List<FairyValleyFlower> storms = List.of();
    private static float previousLight, currentLight;

    private FairyFlowerStormVisuals() {}

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        var mc = Minecraft.getInstance();
        if (cachedLevel != mc.level) {
            cachedLevel = mc.level;
            storms = List.of();
            previousLight = currentLight = 0;
        }
        if (cachedLevel == null || mc.isPaused()) return;
        var viewer = mc.getCameraEntity();
        storms = viewer == null ? List.of() : cachedLevel.getEntitiesOfClass(FairyValleyFlower.class,
                new AABB(viewer.position(), viewer.position()).inflate(RANGE, SKY_Y + 12, RANGE),
                flower -> flower.isAlive() && flower.ultimateStarted() >= 0);
        float strength = 0;
        if (viewer != null) {
            for (var flower : storms) {
                float age = age(flower, 0);
                float distance = distanceFade(flower.position(), viewer.position(), 30, RANGE);
                strength = Math.max(strength, cover(age) * distance * (.66F + .34F * gather(age)));
            }
        }
        previousLight = currentLight;
        currentLight = Mth.approach(currentLight, strength, .10F);
    }

    public static float ambient(ClientLevel level, float partial) {
        return cachedLevel == level ? Mth.lerp(partial, previousLight, currentLight) : 0;
    }

    @SubscribeEvent(priority = EventPriority.LOW)
    public static void fog(ViewportEvent.ComputeFogColor event) {
        if (event.getCamera().getFluidInCamera() != FogType.NONE) return;
        float strength = ambient(Minecraft.getInstance().level, (float) event.getPartialTick());
        if (strength <= 0) return;
        event.setRed(Mth.lerp(strength * .36F, event.getRed(), .39F));
        event.setGreen(Mth.lerp(strength * .56F, event.getGreen(), .09F));
        event.setBlue(Mth.lerp(strength * .45F, event.getBlue(), .17F));
    }

    @SubscribeEvent
    public static void render(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES || storms.isEmpty()) return;
        var mc = Minecraft.getInstance();
        if (mc.level != cachedLevel) return;
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        var camera = event.getCamera();
        Vec3 eye = camera.getPosition();
        var poses = event.getPoseStack();
        var buffers = mc.renderBuffers().bufferSource();
        int particleCount = switch (mc.options.particles().get()) {
            case ALL -> 104;
            case DECREASED -> 62;
            case MINIMAL -> 26;
        };
        for (var flower : storms) {
            if (flower.isRemoved() || !flower.isAlive() || flower.ultimateStarted() < 0) continue;
            float age = age(flower, partial);
            float visibility = cover(age) * distanceFade(flower.position(), eye, 42, RANGE);
            if (visibility <= .004F) continue;

            Vec3 base = flower.position();
            poses.pushPose();
            poses.translate(base.x - eye.x, base.y - eye.y, base.z - eye.z);
            Matrix4f pose = poses.last().pose();
            float open = open(age);
            halo(buffers.getBuffer(SHADOW), pose, new Vec3(0, SKY_Y + 3, 0),
                    new Vec3(41 * open + 9, 0, 0), new Vec3(0, 0, 41 * open + 9), tint(0x190D1B, visibility * .96F));
            buffers.endBatch(SHADOW);
            cloudArms(buffers.getBuffer(CLOUD), pose, age, visibility, open);
            buffers.endBatch(CLOUD);

            Vec3 mouth = FairyValleyFlowerUltimate.mouthOffset(flower.ultimateYaw(), age);
            float convergence = gather(age);
            var light = buffers.getBuffer(LIGHT);
            skyEye(light, pose, age, visibility, open, convergence);
            shafts(light, pose, eye.subtract(base), mouth, flower.ultimateYaw(), age, visibility);
            buffers.endBatch(LIGHT);

            var glow = buffers.getBuffer(GLOW);
            motes(glow, pose, camera, mouth, age, visibility, open, particleCount);
            if (convergence > 0) {
                Vec3 right = cameraAxis(camera, 1, 0, 0), up = cameraAxis(camera, 0, 1, 0);
                halo(glow, pose, mouth, right.scale(2.2), up.scale(1.7), tint(0xFF553C, visibility * convergence * .56F));
                halo(glow, pose, mouth, right.scale(.70), up.scale(.64), tint(0xFFF0C6, visibility * convergence * .66F));
            }
            buffers.endBatch(GLOW);
            poses.popPose();
        }
    }

    private static void cloudArms(VertexConsumer out, Matrix4f pose, float age, float opacity, float open) {
        for (int layer = 0; layer < CLOUD_COLOR.length; layer++) {
            for (int arm = 0; arm < ARMS; arm++) {
                CloudEdge before = edge(age, open, arm, layer, 0);
                for (int i = 1; i <= SEGMENTS; i++) {
                    float along = i / (float) SEGMENTS;
                    CloudEdge after = edge(age, open, arm, layer, along);
                    int startColor = tint(CLOUD_COLOR[layer], opacity * before.opacity);
                    int endColor = tint(CLOUD_COLOR[layer], opacity * after.opacity);
                    float v = (along - 1F / SEGMENTS) * 3.8F + arm * .246F + layer * .37F + age * .003F;
                    ribbon(out, pose, before.inside, before.outside, after.outside, after.inside,
                            v, v + 3.8F / SEGMENTS, startColor, endColor);
                    before = after;
                }
            }
        }
    }

    private static CloudEdge edge(float age, float open, int arm, int layer, float t) {
        double angle = spin(age) + arm * Math.TAU / ARMS + t * Math.TAU * 1.19 + layer * .13;
        double wave = Math.sin(angle * 3 + t * 12 + arm) * (1.1 + 2.0 * t);
        double radius = 10 + (SKY_RADIUS - 16) * t * open + wave;
        double cloudWidth = (3.0 + 24 * t) * open * (layer == 0 ? 1 : layer == 1 ? .78 : .43);
        double height = SKY_Y + 6 * (layer - 1) - 25 * t * t + Math.sin(angle * 2 + arm) * (1.4 + 3.4 * t);
        Vec3 inner = polar(radius - cloudWidth * .45 + layer * 1.5, angle, height + cloudWidth * .15);
        Vec3 outer = polar(radius + cloudWidth * .55 + layer * 1.5, angle, height - cloudWidth * .18);
        float alpha = (layer == 0 ? .95F : layer == 1 ? .73F : .51F)
                * smooth(t / .10F) * (1 - smooth((t - .84F) / .16F));
        return new CloudEdge(inner, outer, alpha);
    }

    private static void skyEye(VertexConsumer out, Matrix4f pose, float age, float alpha, float open, float gather) {
        float inhale = smooth((age - FairyValleyFlowerUltimate.DRAW + 8) / 16);
        double width = 9.8 + 3.1 * inhale - 3.5 * gather;
        for (int i = 0; i < 96; i++) {
            double a = i * Math.TAU / 96, b = (i + 1) * Math.TAU / 96;
            double outer = 3 + 2 * gather;
            Vec3 innerA = eyePoint(width, age, a);
            Vec3 innerB = eyePoint(width, age, b);
            int color = tint(0xF44F43, alpha * (.28F + .45F * gather));
            ribbon(out, pose, innerA, eyePoint(width + outer, age, a), eyePoint(width + outer, age, b), innerB,
                    i / 32F, (i + 1) / 32F, color, color);
        }
        float burst = (age - FairyValleyFlowerUltimate.LOCK) / 14F;
        if (burst < 0 || burst >= 1) return;
        double radius = 7 + 55 * smooth(burst) * open;
        int color = tint(0xFF6652, alpha * .60F * (1 - burst));
        for (int i = 0; i < 80; i++) {
            double a = i * Math.TAU / 80, b = (i + 1) * Math.TAU / 80;
            double y = SKY_Y - 9 - 15 * burst;
            ribbon(out, pose, polar(radius - 1.8, a, y), polar(radius + 2.1, a, y),
                    polar(radius + 2.1, b, y), polar(radius - 1.8, b, y), i / 16F, (i + 1) / 16F, color, color);
        }
    }

    private static Vec3 eyePoint(double radius, float age, double angle) {
        double ripple = .8 * Math.sin(angle * 5 - age * .16) + .45 * Math.sin(angle * 9 + age * .07);
        return polar(radius + ripple, angle, SKY_Y - 3 + 1.8 * Math.sin(angle * 3 + age * .055));
    }

    private static void shafts(VertexConsumer out, Matrix4f pose, Vec3 eye, Vec3 mouth, float yaw, float age, float opacity) {
        float converge = gather(age);
        for (int i = 0; i < SHAFTS; i++) {
            float arrival = smooth((age - 17 - i * 4) / 27F);
            float leaving = 1 - smooth((age - FairyValleyFlowerUltimate.END - i * 3) / 23F);
            float active = 1 - .57F * smooth((age - FairyValleyFlowerUltimate.FIRE) / 9F);
            float strength = opacity * arrival * leaving * active * (.68F + .32F * converge);
            if (strength <= .005F) continue;
            double angle = i * Math.TAU / SHAFTS + spin(age) * .52 + Math.sin(i * 7) * .21;
            double radius = 39 + (i % 3) * 7.5 + 5 * Math.sin(age * .043 + i);
            Vec3 source = polar(radius, angle, SKY_Y - 8 - (i % 3) * 4);
            Vec3 hit = polar(1.3 + (i % 3) * .46, angle - yaw * .004, 3.4 + i * 1.12).lerp(mouth, converge);
            Vec3 shoulder = source.lerp(hit, .62).add(Math.sin(angle) * 5, -7, -Math.cos(angle) * 5);
            ShaftEdge previous = shaftEdge(eye, source, shoulder, hit, i, converge, 0, strength);
            for (int segment = 1; segment <= 9; segment++) {
                float t = segment / 9F;
                ShaftEdge next = shaftEdge(eye, source, shoulder, hit, i, converge, t, strength);
                float v = segment / 9F * 2.1F - age * .035F + i * .27F;
                shaftRibbon(out, pose, previous, next, 1, v - 2.1F / 9, v, previous.glow, next.glow);
                shaftRibbon(out, pose, previous, next, .22, v - 2.1F / 9 + .33F, v + .33F, previous.core, next.core);
                previous = next;
            }
        }
    }

    private static ShaftEdge shaftEdge(Vec3 eye, Vec3 top, Vec3 shoulder, Vec3 foot, int index,
                                      float gather, float t, float power) {
        Vec3 start = top.lerp(shoulder, t), end = shoulder.lerp(foot, t);
        Vec3 point = start.lerp(end, t);
        Vec3 side = sideFor(end.subtract(start), eye.subtract(point));
        double width = .34 + (4.2 + index % 2 * 1.3) * (1 - t * .91)
                * (1 + .08 * Math.sin(top.x + t * 13)) * (1 - gather * .24);
        float endFade = 1 - .35F * smooth((t - .92F) / .08F);
        int glow = tint(t > .66F ? 0xFF8C62 : 0xEF3E40, power * smooth(t * 6) * endFade * (.42F + t * .26F));
        int core = tint(0xFFAA83, power * smooth(t * 5) * endFade * (.25F + .16F * t + .15F * gather));
        return new ShaftEdge(point, side.scale(width), glow, core);
    }

    private static void shaftRibbon(VertexConsumer out, Matrix4f pose, ShaftEdge a, ShaftEdge b, double width,
                                    float v0, float v1, int c0, int c1) {
        Vec3 sideA = a.side.scale(width), sideB = b.side.scale(width);
        ribbon(out, pose, a.point.subtract(sideA), a.point.add(sideA),
                b.point.add(sideB), b.point.subtract(sideB), v0, v1, c0, c1);
    }

    static void segment(VertexConsumer out, Matrix4f pose, Vec3 eye, Vec3 a, Vec3 b, double w0, double w1,
                        float u0, float u1, int c0, int c1) {
        Vec3 side = sideFor(b.subtract(a), eye.subtract(a.lerp(b, .5)));
        if (side.lengthSqr() == 0) return;
        Vec3 left = side.scale(w0), right = side.scale(w1);
        ribbon(out, pose, a.subtract(left), a.add(left), b.add(right), b.subtract(right), u0, u1, c0, c1);
    }

    private static Vec3 sideFor(Vec3 direction, Vec3 view) {
        Vec3 side = direction.cross(view);
        if (side.lengthSqr() < 1e-8) side = direction.cross(new Vec3(0, 0, 1));
        return side.normalize();
    }

    private static void motes(VertexConsumer out, Matrix4f pose, Camera camera, Vec3 mouth, float age,
                              float opacity, float open, int count) {
        Vec3 right = cameraAxis(camera, 1, 0, 0), up = cameraAxis(camera, 0, 1, 0);
        for (int i = 0; i < count; i++) {
            double phase = fraction(i * .6180339 - age * (.006 + (i % 7) * .001));
            double angle = phase * Math.TAU * 1.26 + spin(age) + (i % ARMS) * Math.TAU / ARMS + (i % 8) * .05;
            Vec3 p = polar(10 + 53 * phase * open, angle, SKY_Y - 25 * phase * phase + 9 * fraction(i * .547) - 6);
            double size = .30 + .58 * fraction(i * .2872);
            float fade = (float) Math.sin(Math.PI * phase);
            halo(out, pose, p, right.scale(size * .68), up.scale(size), tint(i % 5 == 0 ? 0xFFC59F : 0xFE4E37,
                    opacity * fade * (.45F + .20F * gather(age))));
        }
        float heat = bodyLight(age) * opacity;
        for (int i = 0; i < count / 3; i++) {
            double phase = fraction(i * .717 + age * (.024 + (i % 5) * .005));
            double angle = i * 2.39996 + age * .10 + phase * 5;
            Vec3 p = polar(.9 + (1 - phase) * 6.2, angle, 2.2 + phase * 13.5);
            p = p.lerp(mouth, gather(age) * phase);
            double size = .10 + .28 * fraction(i * .4579);
            float opacityHere = heat * (float) Math.sin(Math.PI * phase);
            halo(out, pose, p, right.scale(size), up.scale(size * (1 + i % 3)), tint(0xFF8C58, opacityHere));
        }
    }

    static Vec3 cameraAxis(Camera camera, float x, float y, float z) {
        var axis = camera.rotation().transform(new Vector3f(x, y, z));
        return new Vec3(axis.x, axis.y, axis.z);
    }

    static double fraction(double value) { return value - Math.floor(value); }

    private static Vec3 polar(double radius, double angle, double y) {
        return new Vec3(Math.cos(angle) * radius, y, Math.sin(angle) * radius);
    }

    private static float distanceFade(Vec3 center, Vec3 position, double full, double limit) {
        double distance = center.subtract(position).horizontalDistance();
        return 1 - smooth((float) ((distance - full) / (limit - full)));
    }

    private static float age(FairyValleyFlower flower, float partial) {
        return flower.level().getGameTime() - flower.ultimateStarted() + partial;
    }

    private static float cover(float age) {
        return smooth(age / 27) * (1 - smooth((age - FairyValleyFlowerUltimate.END) / FairyValleyFlowerUltimate.RECOVERY));
    }

    private static float open(float age) {
        return .22F + .78F * smooth(age / 52) + .13F * smooth((age - FairyValleyFlowerUltimate.END) / 30);
    }

    private static double spin(float age) {
        // Match the winding of the low vortex, with faster rotation during the draw.
        return age * .009 + smooth(age / 106) * 1.12;
    }

    static float gather(float age) {
        return smooth((age - FairyValleyFlowerUltimate.INHALE) / 14)
                * (1 - smooth((age - FairyValleyFlowerUltimate.LOCK - 1) / 11));
    }

    static float bodyLight(float age) {
        float spray = 1 - .44F * smooth((age - FairyValleyFlowerUltimate.FIRE) / 10);
        return cover(age) * smooth((age - 10) / 42) * (.72F + .28F * gather(age)) * spray;
    }

    static float smooth(float value) {
        float t = Mth.clamp(value, 0, 1);
        return t * t * (3 - 2 * t);
    }

    private record CloudEdge(Vec3 inside, Vec3 outside, float opacity) {}
    private record ShaftEdge(Vec3 point, Vec3 side, int glow, int core) {}
}
