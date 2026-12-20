package com.freshfish.mathmaster.client.entity;

import com.freshfish.mathmaster.entity.FourAerial;
import com.freshfish.mathmaster.entity.FourEntity;
import com.freshfish.mathmaster.entity.FourRailgun;
import com.freshfish.mathmaster.entity.FourSoulPalm;
import com.freshfish.mathmaster.entity.FourSummon;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.ParticleStatus;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.util.FastColor;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;

final class FourFxRenderer {
    private static final int TRACE = 0, SPARK = 1, FLARE = 2, ARC = 3, RING = 4, RING_FIRST = 5, SHARDS = 13;
    private static final int GLOW_STRIP = 14, GLINT = 15;
    private static final int JUMP_TRAIL_TICKS = 10;
    private static final int WALK_TRAIL_TICKS = 7;
    private static final int MAX_TRAIL_POINTS = JUMP_TRAIL_TICKS;
    private static final int RING_FRAMES = 8;
    private static final int[] ROSE = {0xFF5FAD, 0xC88CFF, 0xFFD38D};
    private static final int[] SILVER = {0x86E8FF, 0xAA95FF, 0xFFF1BB};
    private static final double TAU = 2 * Math.PI;
    private static final double DETAIL_RANGE_SQ = 24 * 24;
    static final double EFFECT_RANGE_SQ = 36 * 36;
    private final Map<FourEntity, Movement> movement = new WeakHashMap<>();

    void render(FourEntity entity, FourModel model, float partial, PoseStack pose, MultiBufferSource buffers) {
        if (entity.isInvisible()) return;
        var client = Minecraft.getInstance();
        var camera = client.gameRenderer.getMainCamera();
        Vec3 position = entity.getPosition(partial);
        Vec3 cameraLocal = camera.getPosition().subtract(position);
        double distanceSq = cameraLocal.lengthSqr();
        ParticleStatus quality = client.options.particles().get();
        boolean moveFx = distanceSq <= EFFECT_RANGE_SQ && quality != ParticleStatus.MINIMAL;
        boolean detail = distanceSq <= DETAIL_RANGE_SQ && quality == ParticleStatus.ALL;
        boolean aura = moveFx && distanceSq <= DETAIL_RANGE_SQ && entity.isAlive();
        float summonAge = entity.summonVisualAge(partial);
        boolean rings = !entity.isArmedForm() && summonAge >= 0 && summonAge < FourEntity.SUMMON_VISUAL_TICKS;
        float clap = entity.summonFrame() - 1 + partial - FourSummon.FIRST_CLAP;
        boolean clapFlash = !entity.isArmedForm() && detail && clap >= 0 && clap < 4;
        float railgun = entity.railgunFrame() - 1 + partial;
        var gunTiming = FourRailgun.timing(entity.isArmedForm());
        boolean gun = entity.railgunFrame() > 0 && railgun < gunTiming.fire() + 4;
        boolean soul = entity.soulPalmFrame() > 0 && distanceSq <= EFFECT_RANGE_SQ && !entity.isArmedForm();
        boolean walking = moveFx && entity.onGround() && !entity.isResting()
                && (entity.isDuelWalking() || entity.getMotionPose(1).stride() > .24F);
        boolean leaping = entity.isDuelLeaping();
        Movement track = movement.get(entity);
        if (moveFx && (track != null || walking || leaping)) {
            if (track == null) {
                track = new Movement();
                movement.put(entity, track);
            }
            track.sample(entity, walking, leaping);
            if (!walking && !leaping && track.count == 0 && !track.hasFootfall(entity.tickCount)) {
                movement.remove(entity);
                track = null;
            }
        } else if (!moveFx && track != null) {
            movement.remove(entity);
            track = null;
        }
        float now = entity.tickCount + partial;
        boolean trail = track != null && track.count > 1;
        boolean step = track != null && track.hasFootfall(now);
        if (!trail && !step && !rings && !clapFlash && !gun && !soul && !aura) return;

        var rotation = camera.rotation();
        var view = new View(buffers.getBuffer(FourFxRenderType.GLOW), pose.last().pose(), cameraLocal,
                from(rotation.transform(new Vector3f(1, 0, 0))), from(rotation.transform(new Vector3f(0, 1, 0))));
        float yaw = Mth.rotLerp(partial, entity.yBodyRotO, entity.yBodyRot);
        int[] palette = entity.isArmedForm() ? SILVER : ROSE;
        if (trail) {
            boolean air = track.jumpTrail;
            ribbon(view, track, position, now, air ? 1.17 : .34, air ? .37 : .16, palette, 0,
                    air ? 224 : 144, GLOW_STRIP);
            if (detail) ribbon(view, track, position, now, air ? 1.53 : .49, air ? .23 : .085, palette, 1.8,
                    air ? 200 : 115, TRACE);
        }
        if (step) footfall(view, track, position, now, palette, detail);
        if (aura) bodyGlow(view, model, yaw, now, palette, walking || leaping, detail, gun ? .52 : 1,
                trimLights(entity.getHealth(), entity.getMaxHealth()));
        if (gun) railgun(view, entity, model, position, partial, railgun, gunTiming, detail);
        if (soul) soulPalm(view, model, entity.soulPalmFrame() - 1 + partial, yaw, detail);
        if (clapFlash) {
            Vec3 hands = model.clapCenter().yRot(-yaw * Mth.DEG_TO_RAD);
            float fade = 1 - clap / 4;
            view.sprite(FLARE, hands, .35 + .19 * clap, .11 + .035 * clap, .2, 0xFFD5AA, 194 * fade);
            view.sprite(GLINT, hands, .19 + .09 * clap, .23 + .10 * clap, -.2, 0xFFF0BC, 225 * fade);
            for (int i = 0; i < 3; i++) {
                double angle = i * TAU / 3 + .4;
                Vec3 fleck = hands.add(view.right().scale(Math.cos(angle) * clap * .14))
                        .add(view.up().scale(Math.sin(angle) * clap * .10));
                view.sprite(GLINT, fleck, .095, .12, angle, iridescent(ROSE, angle), 190 * fade);
            }
        }
        if (rings) for (Vec3 site : entity.summonVisualSites()) {
            Vec3 local = site.subtract(position);
            if (local.distanceToSqr(cameraLocal) <= EFFECT_RANGE_SQ) summonRing(view, local, summonAge, detail);
        }
    }

    private static void soulPalm(View view, FourModel model, float elapsed, float yaw, boolean detail) {
        Vec3 forward = Vec3.directionFromRotation(0, yaw);
        Vec3 side = forward.cross(new Vec3(0, 1, 0));
        Vec3 palm = model.rightPalm().yRot(-yaw * Mth.DEG_TO_RAD);
        if (elapsed < FourSoulPalm.STRIKE) {
            float charge = Mth.clamp(elapsed / FourSoulPalm.STRIKE, 0, 1);
            float fadeIn = Math.min(1, elapsed / 6);
            view.sprite(FLARE, palm, .24 + .28 * charge, .21 + .18 * charge,
                    elapsed * .19, 0xB972FF, 188 * fadeIn);
            view.sprite(GLINT, palm, .12 + .15 * charge, .14 + .22 * charge,
                    elapsed * -.12, 0xF4E7FF, (120 + 126 * charge) * fadeIn);
            int streams = detail ? 7 : 4;
            for (int i = 0; i < streams; i++) {
                double phase = (elapsed * .060 + i / (double) streams) % 1;
                double angle = i * TAU / streams + phase * 2 + elapsed * .08;
                double radius = (1.02 - .52 * charge) * (1 - phase);
                Vec3 point = palm.add(side.scale(Math.cos(angle) * radius))
                        .add(forward.scale(Math.sin(angle) * radius * .78)).add(0, .64 * (1 - phase), 0);
                view.sprite(ARC, point, .21 + .09 * charge, .095, angle,
                        i % 2 == 0 ? 0xB77CFF : 0xF1C9FF, 175 * fadeIn * Math.sin(phase * Math.PI));
            }
        } else if (elapsed < FourSoulPalm.STRIKE + 6) {
            double t = (elapsed - FourSoulPalm.STRIKE) / 6;
            Vec3 center = palm.add(forward.scale(.22 + .60 * t));
            view.oriented(RING, center, side.scale(.19 + .51 * t), new Vec3(0, .24 + .44 * t, 0),
                    0xE2BCFF, 225 * (1 - t));
            view.sprite(FLARE, palm, .55, .43, -.3, 0xEFE0FF, 235 * (1 - t));
        } else if (elapsed >= FourSoulPalm.BLINK && elapsed < FourSoulPalm.BLINK + 6) {
            double t = (elapsed - FourSoulPalm.BLINK) / 6;
            view.sprite(FLARE, new Vec3(0, 1.5, 0), .64 + .2 * t, 1.43, .02, 0xC48BFF, 234 * (1 - t));
            groundRing(view, Vec3.ZERO, .50 + .70 * t, 0xB275FF, 180 * (1 - t));
        } else if (elapsed >= FourSoulPalm.KICK && elapsed < FourSoulPalm.KICK + 6) {
            double t = (elapsed - FourSoulPalm.KICK) / 6;
            Vec3 foot = model.kickFoot().yRot(-yaw * Mth.DEG_TO_RAD);
            view.sprite(ARC, foot.add(forward.scale(.45 * t)), .39 + .48 * t, .22 + .27 * t,
                    -1.1, 0xC791FF, 229 * (1 - t));
            view.sprite(FLARE, foot, .44, .30, .4, 0xF3D5FF, 215 * (1 - t));
        }
    }

    private static void railgun(View view, FourEntity entity, FourModel model, Vec3 position, float partial,
                                float elapsed, FourRailgun.Timing timing, boolean detail) {
        if (elapsed >= timing.fire()) {
            float age = elapsed - timing.fire();
            if (age >= 4) return;
            var shot = entity.railgunPath();
            if (shot.size() < 2) return;
            float fade = 1 - age / 4;
            Vec3 start = shot.getFirst().subtract(position);
            view.sprite(FLARE, start, .42 + .12 * age, .30 + .085 * age, age * .28, 0xFFD093, 230 * fade);
            if (detail) {
                var visible = FourRailgunRenderer.remainingPath(shot, age);
                for (int i = 1; i < visible.size() - 1; i++) {
                    view.sprite(FLARE, visible.get(i).subtract(position), .49, .25, i * 1.9, 0xFF9B55, 178 * fade);
                }
            }
            return;
        }
        float strength = FourRailgun.poseStrength(elapsed, timing);
        if (strength < .08F) return;
        float pitch = entity.getViewXRot(partial);
        float yaw = Mth.rotLerp(partial, entity.yHeadRotO, entity.getYHeadRot());
        float body = Mth.rotLerp(partial, entity.yBodyRotO, entity.yBodyRot);
        Vec3 palm = FourRailgunRenderer.chargeOrigin(entity, model, body, yaw, pitch, strength);
        float progress = Mth.clamp(elapsed / timing.track(), 0, 1);
        Vec3 forward = Vec3.directionFromRotation(pitch, yaw);
        Vec3 right = Vec3.directionFromRotation(0, yaw + 90);
        Vec3 up = right.cross(forward).normalize();
        if (elapsed >= timing.track()) {
            float lock = (elapsed - timing.track()) / (timing.fire() - timing.track());
            double radius = .52 - .21 * lock;
            view.oriented(RING, palm.add(forward.scale(.08)), right.scale(radius), up.scale(radius),
                    0xFFBE74, 170 + 60 * lock);
        }
        if (!detail || view.camera().distanceToSqr(palm) < .65) return;
        view.sprite(ARC, palm, .72 - .31 * progress, .72 - .31 * progress,
                elapsed * .32, 0xFF713C, strength * (113 + 55 * progress));
        if (elapsed >= timing.track()) return;
        for (int i = 0; i < 7; i++) {
            double life = (elapsed * .083 + i / 7D) % 1;
            double radius = (.80 - .39 * progress) * (1 - life) + .07;
            double angle = i * TAU / 7 + elapsed * .17 + life * 2.1;
            Vec3 point = palm.add(right.scale(Math.cos(angle) * radius))
                    .add(up.scale(Math.sin(angle) * radius)).add(forward.scale(radius * .47));
            view.sprite(SPARK, point, .14, .14, -angle, 0xFFAB59,
                    210 * strength * Math.sin(Math.PI * life));
        }
    }

    private static void ribbon(View view, Movement track, Vec3 position, float now, double height,
                               double width, int[] palette, double offset, int alpha, int texture) {
        int life = track.trailLifetime();
        for (int i = 1; i < track.count; i++) {
            Vec3 from = track.points[i - 1].subtract(position).add(0, height, 0);
            boolean atHead = i == track.count - 1 && track.ticks[i] == track.sampled;
            Vec3 to = atHead ? new Vec3(0, height, 0) : track.points[i].subtract(position).add(0, height, 0);
            if (from.distanceToSqr(to) < .0001) continue;
            Vec3 side = to.subtract(from).cross(view.camera().subtract(from)).normalize();
            if (side.lengthSqr() < .5) side = view.up();
            float a = Mth.clamp(1 - (now - track.ticks[i - 1]) / life, 0, 1);
            float b = Mth.clamp(1 - (now - track.ticks[i]) / life, 0, 1);
            Vec3 left = side.scale(width * (.25 + .75 * a));
            Vec3 right = side.scale(width * (.25 + .75 * b));
            double hue = .16 * now + offset + .35 * i;
            view.quad(texture, from.subtract(left), to.subtract(right), to.add(right), from.add(left),
                    (i - 1F) / (track.count - 1), i / (float) (track.count - 1),
                    color(iridescent(palette, hue - .35), alpha * a),
                    color(iridescent(palette, hue), alpha * b));
        }
    }

    private static void footfall(View view, Movement track, Vec3 position, float now, int[] palette, boolean detail) {
        boolean impact = track.footfall != Footfall.STEP;
        boolean heavy = track.footfall == Footfall.HEAVY_TAKEOFF || track.footfall == Footfall.HEAVY_LAND;
        float age = (now - track.stepTick) / track.footfall.ticks;
        float fade = 1 - age;
        Vec3 local = track.step.subtract(position);
        double radius = switch (track.footfall) {
            case STEP -> .15 + .46 * age;
            case TAKEOFF -> .34 + .88 * age;
            case LAND -> .39 + 1.14 * age;
            case HEAVY_TAKEOFF -> .62 + 2.05 * age;
            case HEAVY_LAND -> .55 + 1.55 * age;
        };
        int tint = iridescent(palette, track.stepTick * .23);
        groundRing(view, local, radius, tint, (impact ? 235 : 148) * fade);
        if (!detail) return;
        if (impact) groundRing(view, local, radius * .66, palette[2], 208 * fade * fade);
        if (heavy) groundRing(view, local, radius * .43, 0xFFF0BB, 240 * fade);
        Vec3 across = new Vec3(.38 + radius * .22, 0, 0).yRot(track.stepYaw);
        Vec3 along = new Vec3(0, 0, .16 + radius * .17).yRot(track.stepYaw);
        view.oriented(FLARE, local.add(0, .052, 0), across, along, tint, 177 * fade);
        int sparks = heavy ? 12 : impact ? 7 : 3;
        for (int i = 0; i < sparks; i++) {
            double angle = i * TAU / sparks + track.stepYaw + .3;
            double r = radius * (.65 + .32 * (i % 2));
            Vec3 spark = local.add(Math.cos(angle) * r, .09 + (heavy ? 1.12 : impact ? .62 : .28) * age,
                    Math.sin(angle) * r);
            double size = (impact ? .16 : .10) * (.45 + fade * .55);
            view.sprite(GLINT, spark, size, size * (i % 2 == 0 ? 1.5 : .9), angle,
                    iridescent(palette, angle + age * 2), 222 * fade);
        }
    }

    private static void groundRing(View view, Vec3 position, double radius, int tint, double alpha) {
        view.oriented(RING, position.add(0, .042, 0), new Vec3(radius, 0, 0),
                new Vec3(0, 0, radius), tint, alpha);
    }

    private static void bodyGlow(View view, FourModel model, float yaw, float time, int[] palette,
                                 boolean moving, boolean detail, double opacity, int lit) {
        float angle = time * .095F;
        double strength = (moving ? 1 : .71) * opacity;
        orbit(view, angle, 1.38, .74, .30, .12, palette, strength);
        if (detail) orbit(view, -angle * .84 + 2.6, 1.86, .66, .21, .083, palette, strength * .82);
        for (int i = 0; i < lit; i++) {
            double twinkle = .54 + .46 * Math.sin(angle * 2.4 + i * 2.1);
            Vec3 trim = model.trimGlow(i).yRot(-yaw * Mth.DEG_TO_RAD);
            double size = .12 + .105 * twinkle;
            int tint = iridescent(palette, angle + i * 2.0);
            view.sprite(GLINT, trim, size, size * 1.32, i * .8 + .22, tint,
                    (110 + 122 * twinkle) * strength);
            if (detail) view.sprite(FLARE, trim, size * 1.34, size * .66, i * .8 + .22, tint, 110 * strength);
        }
    }

    static int trimLights(float health, float maximum) {
        if (health <= 0) return 0;
        if (health <= maximum / 3F) return 1;
        return health <= maximum * (2F / 3F) ? 2 : 3;
    }

    private static void orbit(View view, double angle, double y, double radius, double rise,
                              double width, int[] palette, double strength) {
        final int segments = 7;
        Vec3 start = orbitPoint(angle, 0, y, radius, rise);
        for (int i = 1; i <= segments; i++) {
            double p = (i - 1D) / segments, q = i / (double) segments;
            Vec3 end = orbitPoint(angle, q, y, radius, rise);
            double a = Math.sin(Math.PI * p), b = Math.sin(Math.PI * q);
            Vec3 fromEdge = new Vec3(0, width * (.24 + .76 * a), 0);
            Vec3 toEdge = new Vec3(0, width * (.24 + .76 * b), 0);
            view.quad(GLOW_STRIP, start.subtract(fromEdge), end.subtract(toEdge), end.add(toEdge), start.add(fromEdge),
                    (float) p, (float) q, color(iridescent(palette, angle + p * 3.8), strength * 170 * a),
                    color(iridescent(palette, angle + q * 3.8), strength * 170 * b));
            start = end;
        }
    }

    private static Vec3 orbitPoint(double angle, double t, double y, double radius, double rise) {
        double heading = angle + t * 2.65;
        return new Vec3(radius * Math.cos(heading), y + rise * (t - .5) + .09 * Math.sin(heading * 1.8),
                radius * Math.sin(heading));
    }

    private static void summonRing(View view, Vec3 local, float age, boolean detail) {
        float progress = age / FourEntity.SUMMON_VISUAL_TICKS;
        int frame = Math.min(RING_FRAMES - 1, (int) (progress * RING_FRAMES));
        double fade = 1 - progress * progress;
        double radius = 1.16 + progress * .16;
        view.oriented(RING_FIRST + frame, local.add(0, .045, 0), new Vec3(radius, 0, 0),
                new Vec3(0, 0, radius), 0xFFA4A0, 230 * fade);
        if (detail && progress < .68F) {
            groundRing(view, local, .30 + 1.40 * progress, 0xF8B987, 181 * fade);
            view.sprite(SHARDS, local.add(0, .15 + progress * 1.4, 0),
                    .27 + progress * .2, .37, progress * 3, 0xFFE2AE, 126 * fade);
            for (int i = 0; i < 3; i++) {
                double angle = i * TAU / 3 + age * .13;
                Vec3 fleck = local.add(Math.cos(angle) * progress * 1.35, .14 + progress * (.68 + i * .29),
                        Math.sin(angle) * progress * 1.35);
                view.sprite(GLINT, fleck, .13, .22, angle, iridescent(ROSE, angle), 205 * fade);
            }
        }
    }

    private record View(VertexConsumer out, Matrix4f matrix, Vec3 camera, Vec3 right, Vec3 up) {
        void sprite(int slot, Vec3 center, double width, double height, double angle, int rgb, double alpha) {
            // Keep close-up flashes from filling the screen with translucent pixels.
            double limit = camera.distanceTo(center) * .9;
            width = Math.min(width, limit);
            height = Math.min(height, limit);
            double cos = Math.cos(angle), sin = Math.sin(angle);
            oriented(slot, center, right.scale(cos * width).add(up.scale(sin * width)),
                    up.scale(cos * height).subtract(right.scale(sin * height)), rgb, alpha);
        }

        void oriented(int slot, Vec3 center, Vec3 x, Vec3 y, int rgb, double alpha) {
            int color = color(rgb, alpha);
            quad(slot, center.subtract(x).add(y), center.add(x).add(y),
                    center.add(x).subtract(y), center.subtract(x).subtract(y), 0, 1, color, color);
        }

        void quad(int slot, Vec3 a, Vec3 b, Vec3 c, Vec3 d, float start, float end, int from, int to) {
            float u = ((slot % 4) * 64 + .5F) / 256, v = ((slot / 4) * 64 + .5F) / 256;
            float size = 63F / 256;
            vertex(a, u + size * start, v, from);
            vertex(b, u + size * end, v, to);
            vertex(c, u + size * end, v + size, to);
            vertex(d, u + size * start, v + size, from);
        }

        private void vertex(Vec3 p, float u, float v, int color) {
            out.addVertex(matrix, (float) p.x, (float) p.y, (float) p.z).setUv(u, v).setColor(color);
        }
    }

    private enum Footfall {
        STEP(8), TAKEOFF(11), LAND(13), HEAVY_TAKEOFF(17), HEAVY_LAND(15);

        final int ticks;

        Footfall(int ticks) {
            this.ticks = ticks;
        }
    }

    private static final class Movement {
        final Vec3[] points = new Vec3[MAX_TRAIL_POINTS];
        final int[] ticks = new int[MAX_TRAIL_POINTS];
        int count;
        int sampled = -1;
        int contact = -1;
        Vec3 step;
        int stepTick;
        float stepYaw;
        Footfall footfall;
        boolean leaping;
        boolean jumpTrail;
        boolean heavyJump;

        void sample(FourEntity entity, boolean walking, boolean jumping) {
            int tick = entity.tickCount;
            if (tick == sampled) return;
            if (tick - sampled > 1) {
                count = 0;
                step = null;
                leaping = false;
                jumpTrail = false;
                heavyJump = false;
                contact = -1;
            }
            sampled = tick;
            while (count > 0 && tick - ticks[0] >= trailLifetime()) discardOldest();
            Vec3 position = entity.position();
            if (jumping && !leaping) {
                count = 0;
                jumpTrail = true;
                heavyJump = entity.aerialStage() == FourAerial.RISE;
                recordStep(entity.getPosition(0), entity.yBodyRot, -.15, tick,
                        heavyJump ? Footfall.HEAVY_TAKEOFF : Footfall.TAKEOFF);
                append(entity.getPosition(0), tick);
            } else if (leaping && !jumping && entity.onGround()) {
                recordStep(position, entity.yBodyRot, 0, tick, heavyJump ? Footfall.HEAVY_LAND : Footfall.LAND);
            }
            if (!jumping && count == 0) jumpTrail = false;
            if (jumping || (walking && !jumpTrail)) {
                if (count > 0 && position.distanceToSqr(points[count - 1]) > 1.44) count = 0;
                double minimum = jumping ? .0064 : .0012;
                if (count == 0 || position.distanceToSqr(points[count - 1]) > minimum) append(position, tick);
            }
            leaping = jumping;
            var motion = entity.getMotionPose(1);
            int stance = (int) ((motion.phase() % 1) * 2);
            if (!leaping && walking && motion.stride() > .30F && contact != -1 && contact != stance
                    && (!hasFootfall(tick) || footfall == Footfall.STEP && tick - stepTick >= 6)) {
                recordStep(position, entity.yBodyRot, stance == 0 ? -.15 : .15, tick, Footfall.STEP);
            }
            contact = stance;
        }

        boolean hasFootfall(float now) {
            return step != null && now - stepTick < footfall.ticks;
        }

        int trailLifetime() {
            return jumpTrail ? JUMP_TRAIL_TICKS : WALK_TRAIL_TICKS;
        }

        private void recordStep(Vec3 origin, float yaw, double side, int tick, Footfall kind) {
            stepYaw = -yaw * Mth.DEG_TO_RAD;
            step = origin.add(new Vec3(side, 0, .10).yRot(stepYaw));
            stepTick = tick;
            footfall = kind;
        }

        private void append(Vec3 position, int tick) {
            if (count == points.length) discardOldest();
            points[count] = position;
            ticks[count++] = tick;
        }

        private void discardOldest() {
            count--;
            System.arraycopy(points, 1, points, 0, count);
            System.arraycopy(ticks, 1, ticks, 0, count);
            points[count] = null;
        }
    }

    private static int iridescent(int[] palette, double angle) {
        double cycle = angle / TAU;
        double band = (cycle - Math.floor(cycle)) * palette.length;
        int index = (int) band;
        return FastColor.ARGB32.lerp((float) (band - index), palette[index], palette[(index + 1) % palette.length]);
    }

    private static int color(int rgb, double alpha) {
        return ((int) Math.clamp(alpha, 0, 255) << 24) | rgb;
    }

    private static Vec3 from(Vector3f v) {
        return new Vec3(v.x, v.y, v.z);
    }
}
