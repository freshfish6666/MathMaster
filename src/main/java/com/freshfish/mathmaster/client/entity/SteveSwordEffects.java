package com.freshfish.mathmaster.client.entity;

import com.freshfish.mathmaster.entity.SteveEntity;
import com.freshfish.mathmaster.entity.SteveSwordAttack;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.math.Axis;
import java.util.ArrayDeque;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.ClientHooks;
import org.joml.Matrix4f;
import org.joml.Vector3f;

final class SteveSwordEffects {
    private static final float FADE_TICKS = 3.6F;
    private static final int MAX_SAMPLES = 36;

    private final Map<SteveEntity, Trail> trails = new WeakHashMap<>();
    private Frame frame;

    void begin(SteveEntity steve, float partialTick, PoseStack root) {
        frame = null;
        if (steve.isInvisible() || !steve.isAlive()) {
            trails.remove(steve);
            return;
        }
        var motion = SteveModel.Motion.sample(steve, partialTick);
        float age = motion.age();
        Stroke stroke = strokeAt(motion.attack(), age, motion.abortAge());
        if (stroke == Stroke.ROLL_CUT && steve.isPhaseTwo()) {
            stroke = Stroke.ROLL_CUT_RED;
        }
        Trail trail = stroke == null ? trails.get(steve) : trails.computeIfAbsent(steve, ignored -> new Trail());
        if (trail == null) {
            return;
        }
        // Keep game time precise even in old worlds. Sample in world coordinates so camera movement leaves no streak.
        double time = steve.level().getGameTime() + (double) partialTick;
        Vec3 origin = steve.getPosition(partialTick);
        long start = steve.swordAnimationStart();
        if (!trail.samples.isEmpty() && (time < trail.samples.getLast().time
                || trail.origin.distanceToSqr(origin) > 2.25 || start >= 0 && start != trail.start)) {
            trail.samples.clear();
        }
        trail.origin = origin;
        trail.start = start;
        while (!trail.samples.isEmpty() && time - trail.samples.getFirst().time >= FADE_TICKS) {
            trail.samples.removeFirst();
        }
        if (stroke == null && trail.samples.isEmpty()) {
            trails.remove(steve);
            return;
        }
        frame = new Frame(trail, origin, stroke, age, time, new Matrix4f(root.last().pose()).invert());
    }

    void capture(SteveModel model, SteveEntity steve, ItemStack item, HumanoidArm arm, ItemDisplayContext display,
                 PoseStack stack, ItemRenderer items) {
        if (frame == null || frame.stroke == null) {
            return;
        }
        Trail trail = frame.trail;
        Sample previous = trail.samples.peekLast();
        stack.pushPose();
        model.translateToHand(arm, stack);
        boolean left = arm == HumanoidArm.LEFT;
        stack.mulPose(Axis.XP.rotationDegrees(-90));
        stack.mulPose(Axis.YP.rotationDegrees(180));
        stack.translate((left ? -1 : 1) / 16.0F, .125F, -.625F);
        // Use the same hand and baked model transforms as the visible sword.
        var baked = items.getModel(item, steve.level(), steve, steve.getId() + display.ordinal());
        ClientHooks.handleCameraTransforms(stack, baked, display, left);
        stack.translate(-.5F, -.5F, -.5F);
        Matrix4f pose = new Matrix4f(frame.inverseRoot).mul(stack.last().pose());
        Sample sample = new Sample(bladePoint(pose, .34F), bladePoint(pose, .93F), frame.stroke, frame.time);
        stack.popPose();
        if (previous == null || previous.stroke != sample.stroke || sample.time - previous.time >= .12) {
            trail.samples.addLast(sample);
            if (trail.samples.size() > MAX_SAMPLES) {
                trail.samples.removeFirst();
            }
        }
        frame.liveBlade = sample;
    }

    private Vec3 bladePoint(Matrix4f matrix, float along) {
        Vector3f point = matrix.transformPosition(new Vector3f(along, along, .5F));
        return frame.origin.add(point.x, point.y, point.z);
    }

    void render(PoseStack poseStack, MultiBufferSource buffers) {
        Frame current = frame;
        frame = null;
        if (current == null || current.trail.samples.isEmpty()) {
            return;
        }
        var buffer = buffers.getBuffer(TrailRenderType.GLOW);
        var pose = poseStack.last().pose();
        Sample from = null;
        for (Sample to : current.trail.samples) {
            if (from != null && from.stroke == to.stroke && to.time - from.time <= 1.75) {
                drawTrail(buffer, pose, current, from, to);
            }
            from = to;
        }
        Sample blade = current.liveBlade;
        if (blade != null) {
            if (from != null && from.stroke == blade.stroke && blade.time > from.time) {
                drawTrail(buffer, pose, current, from, blade);
            }
            drawFlash(buffer, pose, current);
        }
    }

    private static void drawTrail(VertexConsumer buffer, Matrix4f pose, Frame frame, Sample from, Sample to) {
        Stroke stroke = to.stroke;
        float a = opacity(frame.time - from.time), b = opacity(frame.time - to.time);
        band(buffer, pose, frame.origin, from, to, .20 + .56 * (1 - a), .20 + .56 * (1 - b),
                .99, stroke.color, 0, 0, (int) (stroke.strength * b), (int) (stroke.strength * a));
        band(buffer, pose, frame.origin, from, to, .99, .99, 1.04 + stroke.halo,
                stroke.color, (int) (106 * a), (int) (106 * b), 0, 0);
        band(buffer, pose, frame.origin, from, to, .89 + .085 * (1 - a), .89 + .085 * (1 - b),
                1.015, stroke.edge, 0, 0, (int) (185 * b), (int) (185 * a));
    }

    private static float opacity(double elapsed) {
        float remaining = 1 - Mth.clamp((float) (elapsed / FADE_TICKS), 0, 1);
        return remaining * remaining;
    }

    private static void band(VertexConsumer buffer, Matrix4f pose, Vec3 origin, Sample from, Sample to,
                             double innerFrom, double innerTo, double outer, int color,
                             int innerAlphaFrom, int innerAlphaTo, int outerAlphaTo, int outerAlphaFrom) {
        vertex(buffer, pose, from.point(innerFrom).subtract(origin), color, innerAlphaFrom);
        vertex(buffer, pose, to.point(innerTo).subtract(origin), color, innerAlphaTo);
        vertex(buffer, pose, to.point(outer).subtract(origin), color, outerAlphaTo);
        vertex(buffer, pose, from.point(outer).subtract(origin), color, outerAlphaFrom);
    }

    private static void drawFlash(VertexConsumer buffer, Matrix4f pose, Frame frame) {
        Sample blade = frame.liveBlade;
        Stroke stroke = blade.stroke;
        float peak = 1 - Mth.clamp(Math.abs(frame.age - stroke.flashTick) / 1.45F, 0, 1);
        if ((stroke == Stroke.ROLL_CUT || stroke == Stroke.ROLL_CUT_RED) && frame.age < stroke.flashTick) {
            float charge = (frame.age - SteveSwordAttack.ROLL_LOCK_TICK)
                    / (stroke.flashTick - SteveSwordAttack.ROLL_LOCK_TICK);
            peak = Math.max(peak, .30F + .42F * charge);
        }
        if (peak <= 0) {
            return;
        }
        Vec3 direction = blade.tip.subtract(blade.base).normalize();
        Vec3 across = direction.cross(Math.abs(direction.y) < .9 ? new Vec3(0, 1, 0) : new Vec3(1, 0, 0)).normalize();
        Vec3 center = blade.tip.subtract(frame.origin);
        Vec3 length = direction.scale(.17 + .24 * peak);
        double width = (.055 + stroke.halo * .45) * peak;
        flare(buffer, pose, center, length, across.scale(width), stroke.color, (int) (185 * peak));
        flare(buffer, pose, center, length.scale(.75), direction.cross(across).scale(width * .64),
                stroke.edge, (int) (240 * peak));
    }

    private static void flare(VertexConsumer buffer, Matrix4f pose, Vec3 center, Vec3 length, Vec3 width,
                              int color, int alpha) {
        Vec3[] corners = {center.add(length), center.add(width), center.subtract(length), center.subtract(width)};
        for (int i = 0; i < corners.length; i++) {
            vertex(buffer, pose, center, color, alpha);
            vertex(buffer, pose, corners[i], color, 0);
            vertex(buffer, pose, corners[(i + 1) % corners.length], color, 0);
            vertex(buffer, pose, center, color, alpha);
        }
    }

    private static void vertex(VertexConsumer buffer, Matrix4f pose, Vec3 point, int color, int alpha) {
        buffer.addVertex(pose, (float) point.x, (float) point.y, (float) point.z).setColor(color | alpha << 24);
    }

    static Stroke strokeAt(SteveSwordAttack attack, float age, int abortAge) {
        if (age < 0 || (abortAge >= 0 && age > abortAge)) {
            return null;
        }
        return switch (attack) {
            case SINGLE -> in(age, 2.5F, attack.followThroughTick() + .6F, Stroke.CUT);
            case DOUBLE -> age < SteveSwordAttack.RETURN_DRAW_TICK - .5F
                    ? in(age, 2.5F, SteveSwordAttack.FIRST_FOLLOW_THROUGH_TICK + .6F, Stroke.CUT)
                    : in(age, SteveSwordAttack.RETURN_DRAW_TICK - .5F, attack.followThroughTick() + .6F, Stroke.RETURN);
            case SIDE_STEP -> in(age, 4.4F, attack.followThroughTick() + .8F, Stroke.SIDE);
            case AXE_CHOP, PEARL_THROW, MACE_SMASH, ROD_CAST, ROD_REEL, DISPENSER_VOLLEY -> null;
            case LIFT_SWEEP -> age < 14.5F ? in(age, 3.5F, 8.6F, Stroke.LIFT)
                    : in(age, 14.5F, attack.followThroughTick(), Stroke.SWEEP);
            case ROLL_SLASH -> in(age, SteveSwordAttack.ROLL_LOCK_TICK, attack.followThroughTick() + .3F,
                    Stroke.ROLL_CUT);
            case GUARD -> in(age, 0, SteveSwordAttack.GUARD_RAISED_TICK + .6F, Stroke.GUARD);
            case SPIN -> age < SteveSwordAttack.SPIN_START_TICK ? Stroke.PARRY
                    : in(age, SteveSwordAttack.SPIN_START_TICK, SteveSwordAttack.SPIN_END_TICK, Stroke.SPIN);
            case SLAM -> age <= 4.6F ? Stroke.RAISE
                    : in(age, SteveSwordAttack.SLAM_HOLD_TICKS + 1.5F, attack.followThroughTick(), Stroke.SLAM);
        };
    }

    private static Stroke in(float age, float first, float last, Stroke stroke) {
        return age >= first && age <= last ? stroke : null;
    }

    enum Stroke {
        CUT(0x3EDCFF, 0xE5F9FF, 159, .13, SteveSwordAttack.SINGLE.contactTick()),
        RETURN(0xAE72FF, 0xEDDFFF, 184, .19, SteveSwordAttack.RETURN_CONTACT_TICK),
        SIDE(0x5589FF, 0xD6F4FF, 175, .17, SteveSwordAttack.SIDE_STEP.contactTick()),
        GUARD(0x75BDFF, 0xD4F2FF, 91, .045, SteveSwordAttack.GUARD_RAISED_TICK),
        PARRY(0xFFBD77, 0xFFF1C4, 144, .10, .5F),
        SPIN(0x925BFF, 0xC0F8FF, 139, .20, SteveSwordAttack.SPIN.contactTick()),
        RAISE(0xCE78ED, 0xF4D7FF, 126, .07, 3),
        SLAM(0xFC4C93, 0xFFE5CA, 218, .28, SteveSwordAttack.SLAM.contactTick()),
        LIFT(0x4DECCE, 0xD6FFF1, 176, .13, SteveSwordAttack.LIFT_SWEEP.contactTick()),
        SWEEP(0xB47FFF, 0xF1E6FF, 192, .18, SteveSwordAttack.SWEEP_CONTACT_TICK),
        ROLL_CUT(0x52BFFF, 0xE8FAFF, 205, .20, SteveSwordAttack.ROLL_SLASH.contactTick()),
        ROLL_CUT_RED(0xFF453F, 0xFFF0D9, 225, .26, SteveSwordAttack.ROLL_SLASH.contactTick());

        final int color;
        final int edge;
        final int strength;
        final double halo;
        final float flashTick;

        Stroke(int color, int edge, int strength, double halo, float flashTick) {
            this.color = color;
            this.edge = edge;
            this.strength = strength;
            this.halo = halo;
            this.flashTick = flashTick;
        }
    }

    private record Sample(Vec3 base, Vec3 tip, Stroke stroke, double time) {
        Vec3 point(double along) {
            return base.lerp(tip, along);
        }
    }

    private static final class Trail {
        final ArrayDeque<Sample> samples = new ArrayDeque<>();
        Vec3 origin = Vec3.ZERO;
        long start = -1;
    }

    private static final class Frame {
        final Trail trail;
        final Vec3 origin;
        final Stroke stroke;
        final float age;
        final double time;
        final Matrix4f inverseRoot;
        Sample liveBlade;

        Frame(Trail trail, Vec3 origin, Stroke stroke, float age, double time, Matrix4f inverseRoot) {
            this.trail = trail;
            this.origin = origin;
            this.stroke = stroke;
            this.age = age;
            this.time = time;
            this.inverseRoot = inverseRoot;
        }
    }

    private static final class TrailRenderType extends RenderType {
        static final RenderType GLOW = create("mathmaster_steve_sword", DefaultVertexFormat.POSITION_COLOR,
                VertexFormat.Mode.QUADS, 4096, false, false, CompositeState.builder()
                        .setShaderState(POSITION_COLOR_SHADER).setTransparencyState(LIGHTNING_TRANSPARENCY)
                        .setCullState(NO_CULL).setDepthTestState(LEQUAL_DEPTH_TEST).setWriteMaskState(COLOR_WRITE)
                        .createCompositeState(false));

        private TrailRenderType() {
            super("mathmaster_steve_sword", DefaultVertexFormat.POSITION_COLOR, VertexFormat.Mode.QUADS,
                    4096, false, false, () -> {}, () -> {});
        }
    }
}
