package com.freshfish.mathmaster.entity;

import com.freshfish.mathmaster.init.ModEntities;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

public final class FairyValleyFlowerPetalSpin {
    public static final int WINDUP = 32, FLAT = 40, TILT_IN = 6, TILTED = 40, RECOVERY = 20;
    public static final int TILT_START = WINDUP + FLAT;
    public static final int PRECESS_START = TILT_START + TILT_IN;
    public static final int RECOVERY_START = PRECESS_START + TILTED;
    public static final int DURATION = RECOVERY_START + RECOVERY;
    public static final Vec3 HEAD_PIVOT = new Vec3(1.35, 8.95, 1.35);
    public static final double RIM_RADIUS = 3.25;
    private static final float TILT = 32 * Mth.DEG_TO_RAD;
    private static final int WAVE_INTERVAL = 5, HIT_INTERVAL = 10;
    private static final int FLAT_DIRECTIONS = 12, TILT_DIRECTIONS = 7;
    private static final double ELEVATION_STEP = Math.PI / 8;
    private static final float INITIAL_SPEED = .045F;
    // End on the base pose after seven revolutions, with a continuous deceleration.
    private static final float FAST_SPEED = (7 * Mth.TWO_PI - INITIAL_SPEED * WINDUP * .8F)
            / (FLAT + TILT_IN + TILTED + WINDUP * .2F + RECOVERY * .5F);
    private final Map<UUID, Long> nextHit = new HashMap<>();

    void tick(FairyValleyFlower flower, ServerLevel level, long age) {
        if (age == 0) flower.playSound(SoundEvents.AZALEA_LEAVES_FALL, 1.6F, .68F);
        if (age == WINDUP - 8) flower.playSound(SoundEvents.BAMBOO_WOOD_BREAK, 1.5F, .76F);
        if (age >= WINDUP && age < TILT_START && (age - WINDUP) % WAVE_INTERVAL == 0) {
            Frame frame = frame(age);
            double step = Math.TAU / FLAT_DIRECTIONS;
            double offset = (age - WINDUP) / WAVE_INTERVAL * step / 4;
            emitWave(flower, level, frame, FLAT_DIRECTIONS, offset, step);
            flower.playSound(SoundEvents.PLAYER_ATTACK_SWEEP, 1.0F, 1.34F);
        }
        if (age >= PRECESS_START && age < RECOVERY_START && (age - PRECESS_START) % WAVE_INTERVAL == 0) {
            Frame frame = frame(age);
            double step = Math.toRadians(8);
            double startAngle = frame.lowAngle() - (TILT_DIRECTIONS - 1) * step / 2;
            emitWave(flower, level, frame, TILT_DIRECTIONS, startAngle, step);
            flower.playSound(SoundEvents.PLAYER_ATTACK_SWEEP, 1.16F, .94F);
        }
    }

    void hit(FairyValleyFlower flower, FairyFlowerPetal petal, ServerPlayer player, long now) {
        if (now < nextHit.getOrDefault(player.getUUID(), Long.MIN_VALUE)) return;
        if (FairyValleyTank.hurtPlayer(player, petal.damageSources().mobProjectile(petal, flower), 10F, 10F, 10F)) {
            nextHit.put(player.getUUID(), now + HIT_INTERVAL);
        }
    }

    void reset() {
        nextHit.clear();
    }

    private static void emitWave(FairyValleyFlower flower, ServerLevel level, Frame frame,
                                 int directions, double startAngle, double step) {
        float yaw = -flower.petalSpinYaw() * Mth.DEG_TO_RAD;
        Vec3 head = flower.position().add(HEAD_PIVOT.yRot(yaw));
        if (!level.hasChunkAt(BlockPos.containing(head))) return;
        Vec3 normal = frame.normal().yRot(yaw);
        for (int i = 0; i < directions; i++) {
            Vec3 radial = frame.direction(startAngle + i * step).yRot(yaw);
            Vec3 rim = head.add(radial.scale(RIM_RADIUS));
            if (!level.hasChunkAt(BlockPos.containing(rim))
                    || FairyFlowerPetal.blockImpact(level, head, rim).getType() != HitResult.Type.MISS) continue;
            for (int layer = -2; layer <= 2; layer++) {
                double elevation = layer * ELEVATION_STEP;
                Vec3 direction = radial.scale(Math.cos(elevation)).add(normal.scale(Math.sin(elevation)));
                emitPetal(flower, level, rim, direction);
            }
        }
    }

    private static void emitPetal(FairyValleyFlower flower, ServerLevel level, Vec3 rim, Vec3 direction) {
        var petal = ModEntities.FAIRY_FLOWER_PETAL.get().create(level);
        if (petal == null) return;
        petal.setPos(rim);
        petal.setOwner(flower);
        petal.setDeltaMovement(direction.scale(FairyFlowerPetal.SPEED));
        level.addFreshEntity(petal);
    }

    public static Frame frame(float age) {
        float windup = Mth.clamp(age / WINDUP, 0, 1);
        float recovery = Mth.clamp((age - RECOVERY_START) / RECOVERY, 0, 1);
        float tiltProgress = Mth.clamp((age - PRECESS_START) / TILTED, 0, 1);
        float bend = ease(windup) * (1 - ease(recovery));
        float tilt = TILT * ease((age - TILT_START) / TILT_IN) * (1 - ease(recovery));
        float azimuth = tiltProgress * Mth.TWO_PI;
        float spin = INITIAL_SPEED * WINDUP * windup + (FAST_SPEED - INITIAL_SPEED) * WINDUP * .2F
                * windup * windup * windup * windup * windup
                + FAST_SPEED * Mth.clamp(age - WINDUP, 0, RECOVERY_START - WINDUP)
                + FAST_SPEED * RECOVERY * (recovery - recovery * recovery / 2);
        // Minecraft Y is the vertical axis. Tilt toward the azimuth without adding roll to the disk.
        var rotation = new Quaternionf().rotateY(azimuth).rotateX(tilt).rotateY(-azimuth)
                .rotateX(-Mth.HALF_PI * bend);
        return new Frame(rotation, spin, azimuth - Mth.HALF_PI);
    }

    private static float ease(float value) {
        float t = Mth.clamp(value, 0, 1);
        return t * t * (3 - 2 * t);
    }

    public record Frame(Quaternionf rotation, float spin, float lowAngle) {
        public Vec3 direction(double angle) {
            var direction = rotation.transform(new Vector3f((float) Math.cos(angle), (float) Math.sin(angle), 0));
            return new Vec3(direction.x, direction.y, direction.z);
        }

        private Vec3 normal() {
            var axis = rotation.transform(new Vector3f(0, 0, 1));
            return new Vec3(axis.x, axis.y, axis.z);
        }
    }
}
