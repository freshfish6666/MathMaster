package com.freshfish.mathmaster.entity;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;

public final class FairyValleyFlowerSweep {
    public static final int WINDUP = 30, SWEEP = 7, RECOVERY = 12;
    public static final int LOCK_AGE = WINDUP / 2;
    public static final float RADIUS = 7, HALF_ANGLE = 75;
    private static final float BLADE_HALF_ANGLE = 40;
    private static final float HEAD_TRAVEL = HALF_ANGLE - BLADE_HALF_ANGLE;
    private static final int REARM_TICKS = 36;
    private static final double WATCH_RANGE_SQUARED = 24 * 24;
    private static final double SPIN_RANGE_SQUARED = 16 * 16;
    private static final double HIT_HEIGHT = 1.65;

    private final Set<UUID> hit = new HashSet<>();
    private final FairyFlowerLeafSlash leafSlash = new FairyFlowerLeafSlash();
    private ServerPlayer target;
    private long nextAttack;
    private boolean lastWasSweep;
    private boolean lastWasLeafSlash;

    void tick(FairyValleyFlower flower, ServerLevel level) {
        long now = level.getGameTime();
        long started = flower.sweepStarted();
        long spinStarted = flower.petalSpinStarted();
        long leafStarted = flower.leafSlashStarted();
        if (flower.isNoAi() || level.getDifficulty() == Difficulty.PEACEFUL) {
            if (started >= 0) finish(flower, now);
            if (spinStarted >= 0) finishSpin(flower, now);
            if (leafStarted >= 0) finishLeafSlash(flower, now);
            return;
        }
        if (leafStarted >= 0) {
            long age = now - leafStarted;
            if (age >= FairyFlowerLeafSlash.DURATION) finishLeafSlash(flower, now);
            else leafSlash.tick(flower, level, (int) age);
            return;
        }
        if (spinStarted >= 0) {
            long age = now - spinStarted;
            if (age >= FairyValleyFlowerPetalSpin.DURATION) finishSpin(flower, now);
            else flower.petalSpin().tick(flower, level, age);
            return;
        }
        if (started < 0) {
            if ((flower.tickCount + flower.getId()) % 5 == 0 || target != null && !valid(flower, target)) selectTarget(flower, level);
            if (target == null) return;
            float aimError = flower.faceSweepTarget(target);
            if (now >= nextAttack && aimError <= 20) {
                boolean canSweep = inReach(flower, target);
                double distance = flower.distanceToSqr(target);
                boolean canSpin = distance >= 4 * 4 && distance <= SPIN_RANGE_SQUARED
                        && flower.hasLineOfSight(target);
                var offset = target.position().subtract(flower.position());
                if (!lastWasLeafSlash && canSweep
                        && offset.horizontalDistanceSqr() <= FairyFlowerLeafSlash.RANGE * FairyFlowerLeafSlash.RANGE) {
                    leafSlash.begin(flower, now, level.random.nextBoolean() ? -1 : 1);
                    lastWasLeafSlash = true;
                } else if (canSweep && (!lastWasSweep || !canSpin)) {
                    flower.beginSweep(now, flower.getYRot(), level.random.nextBoolean());
                    lastWasSweep = true;
                    lastWasLeafSlash = false;
                } else if (canSpin) {
                    flower.beginPetalSpin(level, now);
                    lastWasSweep = false;
                    lastWasLeafSlash = false;
                }
            }
            return;
        }

        long age = now - started;
        if (age < LOCK_AGE) {
            if (valid(flower, target)) {
                flower.faceSweepTarget(target);
                flower.updateSweepYaw(flower.getYRot());
            }
        } else if (age == LOCK_AGE) {
            flower.playSound(SoundEvents.BAMBOO_WOOD_BREAK, 1.8F, .6F);
        } else if (age >= WINDUP && age < WINDUP + SWEEP) {
            if (age == WINDUP) {
                flower.playSound(SoundEvents.PLAYER_ATTACK_SWEEP, 1.8F, .56F);
                flower.playSound(SoundEvents.AZALEA_LEAVES_FALL, 1.5F, .62F);
            }
            strike(flower, level, (int) (age - WINDUP));
        } else if (age >= WINDUP + SWEEP + RECOVERY) {
            finish(flower, now);
        }
    }

    private static boolean valid(FairyValleyFlower flower, ServerPlayer player) {
        return player != null && player.level() == flower.level() && player.isAlive() && !player.isRemoved()
                && !player.isSpectator() && !player.isCreative() && player.distanceToSqr(flower) <= WATCH_RANGE_SQUARED;
    }

    private void selectTarget(FairyValleyFlower flower, ServerLevel level) {
        target = null;
        double best = WATCH_RANGE_SQUARED;
        for (var player : level.players()) {
            if (!valid(flower, player)) continue;
            double distance = player.distanceToSqr(flower);
            if (distance <= best) {
                target = player;
                best = distance;
            }
        }
    }

    private void finish(FairyValleyFlower flower, long now) {
        flower.endSweep();
        hit.clear();
        nextAttack = now + REARM_TICKS;
    }

    private void finishSpin(FairyValleyFlower flower, long now) {
        flower.endPetalSpin();
        nextAttack = now + REARM_TICKS;
    }

    private void finishLeafSlash(FairyValleyFlower flower, long now) {
        leafSlash.end(flower);
        nextAttack = now + REARM_TICKS;
    }

    private static boolean inReach(FairyValleyFlower flower, ServerPlayer player) {
        Vec3 delta = player.position().subtract(flower.position());
        if (delta.horizontalDistanceSqr() > RADIUS * RADIUS || Math.abs(delta.y) > 4.5) return false;
        return canReach(flower, player);
    }

    private static boolean canReach(FairyValleyFlower flower, ServerPlayer player) {
        var origin = flower.position();
        var level = flower.level();
        double ground = groundHeight(level, origin, player.getBlockX(), player.getBlockZ());
        if (!Double.isFinite(ground) || player.getY() < ground - .25 || player.getY() > ground + HIT_HEIGHT) return false;
        var from = origin.add(0, 1.45, 0);
        var to = player.position().add(0, .8, 0);
        return level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER,
                ClipContext.Fluid.NONE, CollisionContext.empty())).getType() == HitResult.Type.MISS;
    }

    private void strike(FairyValleyFlower flower, ServerLevel level, int step) {
        float a = sweepingHeadAngle(step / (float) SWEEP, flower.sweepReversed());
        float b = sweepingHeadAngle((step + 1) / (float) SWEEP, flower.sweepReversed());
        float min = Math.min(a, b) - BLADE_HALF_ANGLE;
        float max = Math.max(a, b) + BLADE_HALF_ANGLE;
        var origin = flower.position();
        for (var player : level.players()) {
            if (!valid(flower, player) || hit.contains(player.getUUID())) continue;
            var delta = player.position().subtract(origin);
            if (delta.horizontalDistanceSqr() > RADIUS * RADIUS || Math.abs(delta.y) > 4.5) continue;
            float bearing = (float) (Mth.atan2(-delta.x, delta.z) * Mth.RAD_TO_DEG);
            float relative = Mth.wrapDegrees(bearing - flower.sweepYaw());
            if (relative < min || relative > max || !canReach(flower, player)) continue;
            hit.add(player.getUUID());
            if (FairyValleyTank.hurtPlayer(player, flower.damageSources().mobAttack(flower), 25F, 20F, 15F)) {
                Vec3 sideways = Vec3.directionFromRotation(0, bearing + (flower.sweepReversed() ? -90 : 90));
                player.knockback(.53, -sideways.x, -sideways.z);
            }
        }
    }

    public static double groundHeight(Level level, Vec3 origin, int x, int z) {
        if (!level.hasChunkAt(new BlockPos(x, Mth.floor(origin.y), z))) return Double.NaN;
        var top = new Vec3(x + .5, origin.y + 2.7, z + .5);
        var hit = level.clip(new ClipContext(top, top.add(0, -5.7, 0), ClipContext.Block.COLLIDER,
                ClipContext.Fluid.NONE, CollisionContext.empty()));
        return hit.getType() == HitResult.Type.BLOCK ? hit.getLocation().y : Double.NaN;
    }

    public static float sweepingHeadAngle(float progress, boolean reversed) {
        return Mth.lerp(progress, -HEAD_TRAVEL, HEAD_TRAVEL) * (reversed ? -1 : 1);
    }
}
