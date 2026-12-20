package com.freshfish.mathmaster.entity;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** First the near sweep, then the traveling crescent. Both share the locked aim. */
public final class FourTrident {
    public static final int WINDUP = 23, SWEEP_END = 28, RETURN_START = 33, RELEASE = 42, END = 52;
    public static final double SWEEP_REACH = 4, WAVE_RANGE = 10, WAVE_SPEED = .90, WAVE_RADIUS = .24;
    public static final int WAVE_STEPS = 8, IMPACT_TICKS = 6;
    private static final double START_RANGE = 4.7;

    public record Wave(Vec3 origin, float yaw, float limit) {
        public Vec3 forward() { return Vec3.directionFromRotation(0, yaw); }

        public Vec3 point(double travel, double across) {
            Vec3 right = Vec3.directionFromRotation(0, yaw + 90);
            return origin.add(forward().scale(travel + .48 * (1 - across * across)))
                    .add(right.scale(across * 1.52 + .18 * (1 - across * across)))
                    .add(0, across * 1.02 - .32 * (1 - across * across), 0);
        }
    }

    private final FourEntity owner;
    private final Set<UUID> sweepHits = new HashSet<>();
    private final Set<UUID> waveHits = new HashSet<>();
    private Player target;
    private int age = -1, cooldown;
    private float yaw;
    private Wave wave;
    private int waveAge = -1;

    FourTrident(FourEntity owner) { this.owner = owner; }

    float weight(Player player) {
        if (age >= 0 || cooldown != 0 || !owner.isArmedForm() || !owner.hasCombatSupport()
                || owner.isRailgunBracing() || owner.isPortalHandBusy() || owner.thrustFrame() != 0
                || !BossCombat.valid(owner, player, START_RANGE + 1)
                || Math.abs(owner.getY() - player.getY()) > 1.3
                || owner.position().subtract(player.position()).horizontalDistanceSqr() > START_RANGE * START_RANGE) return 0;
        return 9F;
    }

    boolean start(Player player) {
        if (weight(player) == 0 || !owner.canPursue() || !owner.hasLineOfSight(player)) return false;
        target = player;
        yaw = owner.getYRot();
        aim();
        age = 0;
        cooldown = 120;
        sweepHits.clear();
        owner.setTridentCast(age + 1, yaw);
        owner.playSound(SoundEvents.TRIDENT_RIPTIDE_1.value(), .78F, .64F);
        return true;
    }

    boolean tick() {
        if (cooldown > 0) cooldown--;
        if (!owner.canPursue() || !owner.isArmedForm()) {
            cancel();
            return false;
        }
        tickWave();
        if (age < 0) return false;
        if (++age >= END) {
            endCast();
            return false;
        }
        if (age < WINDUP - 3 && BossCombat.valid(owner, target, FourDuel.TARGET_RANGE)) aim();
        face();
        owner.setDeltaMovement(0, owner.getDeltaMovement().y, 0);
        if (age >= WINDUP && age <= SWEEP_END) sweep();
        if (age == WINDUP) {
            owner.playSound(SoundEvents.PLAYER_ATTACK_SWEEP, 1.3F, .72F);
            owner.playSound(SoundEvents.TRIDENT_RIPTIDE_2.value(), .93F, 1.03F);
        }
        if (age == RETURN_START) owner.playSound(SoundEvents.AMETHYST_BLOCK_RESONATE, .95F, 1.28F);
        if (age == RELEASE) launch();
        owner.setTridentCast(age + 1, yaw);
        return true;
    }

    private void aim() {
        Vec3 delta = target.position().subtract(owner.position());
        if (delta.horizontalDistanceSqr() > .001) {
            yaw = Mth.approachDegrees(yaw, (float) Math.toDegrees(Math.atan2(-delta.x, delta.z)), 24);
        }
        face();
    }

    private void face() {
        owner.setYRot(yaw);
        owner.setYBodyRot(yaw);
        owner.setYHeadRot(yaw);
    }

    private void sweep() {
        Vec3 center = owner.position().add(0, 1.28, 0);
        var players = owner.level().getEntitiesOfClass(Player.class,
                new AABB(center, center).inflate(SWEEP_REACH + .4, 1.6, SWEEP_REACH + .4),
                p -> !sweepHits.contains(p.getUUID()) && BossCombat.valid(owner, p, SWEEP_REACH + 1));
        if (players.isEmpty()) return;
        int samples = age == WINDUP ? 0 : 5;
        for (int i = 0; i <= samples; i++) {
            float t = Math.max(WINDUP, age - 1) + (age == WINDUP ? 0 : i / 5F);
            Vec3 end = sweepEdge(center, yaw, t);
            Vec3 clip = FourRailgunPath.straightEnd(owner, center, end);
            for (Player player : players) {
                if (!sweepHits.contains(player.getUUID())
                        && FourRailgunPath.intersects(owner, center, clip, player.getBoundingBox(), .39)
                        && sweepHits.add(player.getUUID())) {
                    FourDamage.melee(owner, player, FourDamage.TRIDENT_SWEEP);
                }
            }
        }
    }

    private void launch() {
        var launch = new Wave(owner.position().add(0, 1.48, 0), yaw, (float) WAVE_RANGE);
        float limit = (float) WAVE_RANGE;
        for (int i = 0; i <= WAVE_STEPS; i++) {
            double across = 2D * i / WAVE_STEPS - 1;
            Vec3 start = launch.point(0, across);
            Vec3 end = launch.point(WAVE_RANGE, across);
            // Also stop wings that would materialize beyond a wall at the release point.
            if (FourRailgunPath.straightEnd(owner, launch.origin(), start).distanceToSqr(start) > 1e-6) {
                limit = 0;
                break;
            }
            limit = Math.min(limit, (float) start.distanceTo(FourRailgunPath.straightEnd(owner, start, end)));
        }
        wave = new Wave(launch.origin(), yaw, limit);
        waveHits.clear();
        waveAge = 0;
        owner.setTridentWave(wave, waveAge);
        owner.playSound(SoundEvents.TRIDENT_RIPTIDE_3.value(), 1.14F, .86F);
    }

    private void tickWave() {
        if (wave == null) return;
        double from = Math.min(wave.limit(), waveAge * WAVE_SPEED);
        double to = Math.min(wave.limit(), ++waveAge * WAVE_SPEED);
        if (to > from) hitWave(from, to);
        if (from < wave.limit() && to >= wave.limit() && wave.limit() < WAVE_RANGE) {
            owner.level().playSound(null, wave.origin().x + wave.forward().x * to, wave.origin().y,
                    wave.origin().z + wave.forward().z * to, SoundEvents.AMETHYST_BLOCK_BREAK,
                    owner.getSoundSource(), .9F, 1.15F);
        }
        if (waveAge >= Math.ceil(wave.limit() / WAVE_SPEED) + IMPACT_TICKS) {
            wave = null;
            waveAge = -1;
        }
        owner.setTridentWave(wave, waveAge);
    }

    private void hitWave(double from, double to) {
        Vec3 start = wave.origin().add(wave.forward().scale(from));
        Vec3 end = wave.origin().add(wave.forward().scale(to));
        var players = owner.level().getEntitiesOfClass(Player.class, new AABB(start, end).inflate(2),
                p -> !waveHits.contains(p.getUUID()) && BossCombat.valid(owner, p, WAVE_RANGE + 4));
        for (Player player : players) {
            for (int i = 0; i <= WAVE_STEPS; i++) {
                double across = 2D * i / WAVE_STEPS - 1;
                Vec3 a = wave.point(from, across);
                Vec3 b = wave.point(to, across);
                if (FourRailgunPath.intersects(owner, a, b, player.getBoundingBox(), WAVE_RADIUS)) {
                    waveHits.add(player.getUUID());
                    FourDamage.melee(owner, player, FourDamage.TRIDENT_WAVE);
                    break;
                }
            }
        }
    }

    void cancel() {
        if (age >= 0) endCast();
        if (wave != null) {
            wave = null;
            waveAge = -1;
            owner.setTridentWave(null, -1);
        }
    }

    private void endCast() {
        age = -1;
        target = null;
        sweepHits.clear();
        owner.setTridentCast(0, yaw);
    }

    public static float sweepAngle(float frame) {
        return Mth.lerp(ease(frame, WINDUP, SWEEP_END), 70, -70);
    }

    public static Vec3 sweepEdge(Vec3 center, float yaw, float frame) {
        return center.add(Vec3.directionFromRotation(0, yaw + sweepAngle(frame)).scale(SWEEP_REACH));
    }

    public static float ease(float frame, float start, float end) {
        float t = Mth.clamp((frame - start) / (end - start), 0, 1);
        return t * t * (3 - 2 * t);
    }
}
