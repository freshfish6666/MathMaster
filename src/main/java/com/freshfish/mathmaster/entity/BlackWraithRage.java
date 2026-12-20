package com.freshfish.mathmaster.entity;

import com.freshfish.mathmaster.init.ModParticles;
import com.freshfish.mathmaster.init.ModSounds;
import com.freshfish.mathmaster.worldgen.BlackWraithSpawns;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.phys.Vec3;

final class BlackWraithRage {
    private static final int SCREAM_TICKS = 12;
    private static final int AIM_TICKS = 6;
    private static final int STRIKES = 3;
    private static final int COOLDOWN_TICKS = 100;
    private static final double TARGET_RANGE_SQR = 40 * 40;
    private static final double DASH_SPEED = .9;
    private static final double SWEEP_STEP = .22;
    private static final int[] BLINK_HEIGHTS = {3, 4, 2, 1, 0};
    private static final double[] BLINK_RADII = {4.6, 5.3, 6};
    private static final int BLINK_ANGLES = 16;

    private final BlackWraith mob;
    private final Set<UUID> dashHits = new HashSet<>();
    private ServerPlayer target;
    private int stageTicks;
    private int strikes;
    private long readyAt;
    private Vec3 direction = Vec3.ZERO;
    private Vec3 lastSide = Vec3.ZERO;
    private double remaining;

    BlackWraithRage(BlackWraith mob) {
        this.mob = mob;
    }

    static boolean canEngage(ServerPlayer player) {
        return player.isAlive() && !player.isCreative() && !player.isSpectator();
    }

    boolean provoke(ServerLevel level, ServerPlayer player) {
        if (mob.rageStage() != BlackWraith.RageStage.NONE || level.getGameTime() < readyAt
                || level.getDifficulty() == Difficulty.PEACEFUL || mob.isNoAi()
                || !mob.isAlive() || !validTarget(level, player)) return false;
        target = player;
        strikes = 0;
        lastSide = Vec3.ZERO;
        stageTicks = SCREAM_TICKS;
        mob.setRageStage(BlackWraith.RageStage.SCREAM);
        mob.stopRoaming();
        playScream(level);
        return true;
    }

    boolean tick(ServerLevel level) {
        var stage = mob.rageStage();
        if (stage == BlackWraith.RageStage.NONE) return false;
        if (level.getDifficulty() == Difficulty.PEACEFUL || !validTarget(level, target)) {
            finish(level);
            return true;
        }

        switch (stage) {
            case SCREAM -> {
                if (--stageTicks == 0) beginStrike(level);
            }
            case AIM -> {
                if (--stageTicks == 0) {
                    mob.setRageStage(BlackWraith.RageStage.DASH);
                    if (!mob.isSilent()) {
                        var roar = switch (strikes) {
                            case 0 -> ModSounds.BLACK_WRAITH_DASH_ROAR;
                            case 1 -> ModSounds.BLACK_WRAITH_DASH_ROAR_2;
                            default -> ModSounds.BLACK_WRAITH_DASH_ROAR_3;
                        };
                        level.playSound(null, mob, roar.get(), SoundSource.HOSTILE,
                                1.05F, .96F + mob.getRandom().nextFloat() * .08F);
                    }
                    dash(level);
                }
            }
            case DASH -> dash(level);
        }
        return true;
    }

    private boolean validTarget(ServerLevel level, ServerPlayer player) {
        return player != null && player.level() == level && canEngage(player)
                && mob.distanceToSqr(player) <= TARGET_RANGE_SQR;
    }

    private void playScream(ServerLevel level) {
        if (!mob.isSilent()) {
            level.playSound(null, mob, ModSounds.BLACK_WRAITH_RAGE_SCREAM.get(), SoundSource.HOSTILE, 1.1F, 1);
        }
        level.sendParticles(ModParticles.WRAITH_SMOKE.get(), mob.getX(), mob.getY() + 1.1, mob.getZ(),
                20, .33, .43, .33, .05);
    }

    private void beginStrike(ServerLevel level) {
        // Aim the center of the wraith's hitbox at the player's chest.
        Vec3 playerPosition = target.position();
        Vec3 lock = playerPosition.add(0, target.getBbHeight() * .55 - mob.getBbHeight() * .5, 0);
        Vec3 landing = findLanding(level, playerPosition, lock);
        if (landing == null) {
            finish(level);
            return;
        }

        direction = lock.subtract(landing).normalize();
        remaining = landing.distanceTo(lock) + 3;
        lastSide = landing.subtract(playerPosition).multiply(1, 0, 1).normalize();
        mob.blinkTo(level, landing, 1.08F);
        level.sendParticles(ModParticles.WRAITH_SEAM.get(), landing.x, landing.y + .78, landing.z, 1, 0, 0, 0, 0);
        float yaw = (float) Math.toDegrees(Math.atan2(-direction.x, direction.z));
        mob.setYRot(yaw);
        mob.setYHeadRot(yaw);
        mob.setYBodyRot(yaw);
        mob.setOldPosAndRot();
        stageTicks = AIM_TICKS;
        dashHits.clear();
        mob.setRageStage(BlackWraith.RageStage.AIM);

        for (int i = 1; i <= 3; i++) {
            Vec3 smoke = landing.add(direction.scale(i * .7)).add(0, mob.getBbHeight() * .5, 0);
            level.sendParticles(ModParticles.WRAITH_SMOKE.get(), smoke.x, smoke.y, smoke.z,
                    3, .08, .09, .08, .004);
        }
    }

    private Vec3 findLanding(ServerLevel level, Vec3 player, Vec3 lock) {
        // Sweep nearby angles from the opposite side of the previous strike, then try lower heights.
        double start = lastSide.equals(Vec3.ZERO) ? mob.getRandom().nextDouble() * Mth.TWO_PI
                : Math.atan2(-lastSide.z, -lastSide.x) + (mob.getRandom().nextDouble() - .5) * 1.1;
        for (int height : BLINK_HEIGHTS) {
            for (double radius : BLINK_RADII) {
                for (int i = 0; i < BLINK_ANGLES; i++) {
                    int offset = (i & 1) == 0 ? -i / 2 : (i + 1) / 2;
                    double angle = start + offset * Mth.TWO_PI / BLINK_ANGLES;
                    Vec3 landing = player.add(Math.cos(angle) * radius, height, Math.sin(angle) * radius);
                    if (!BlackWraithSpawns.inFlightArea(level, landing)) continue;
                    var box = mob.getDimensions(mob.getPose()).makeBoundingBox(landing);
                    if (!level.noCollision(mob, box) || level.containsAnyLiquid(box)) continue;
                    Vec3 end = lock.add(lock.subtract(landing).normalize().scale(3));
                    if (BlackWraithSpawns.inFlightArea(level, end)) return landing;
                }
            }
        }
        return null;
    }

    private void dash(ServerLevel level) {
        double advance = Math.min(DASH_SPEED, remaining);
        int steps = Mth.ceil(advance / SWEEP_STEP);
        Vec3 movement = direction.scale(advance / steps);
        for (int i = 0; i < steps; i++) {
            if (!BlackWraithSpawns.inFlightArea(level, mob.position().add(movement))) {
                finish(level);
                return;
            }
            mob.move(MoverType.SELF, movement);
            hitOverlappingPlayers(level);
            if (!mob.isAlive()) {
                finish(level);
                return;
            }
        }
        remaining -= advance;
        if (remaining <= 0) {
            if (++strikes < STRIKES) beginStrike(level);
            else finish(level);
        }
    }

    private void hitOverlappingPlayers(ServerLevel level) {
        var body = mob.getBoundingBox();
        if (level.getBlockCollisions(mob, body).iterator().hasNext()) return;
        for (var player : level.getEntitiesOfClass(ServerPlayer.class, body, BlackWraithRage::canEngage)) {
            if (dashHits.add(player.getUUID())) mob.hitPlayer(player);
            if (!mob.isAlive()) break;
        }
    }

    void finish(ServerLevel level) {
        target = null;
        dashHits.clear();
        readyAt = level.getGameTime() + COOLDOWN_TICKS;
        mob.setRageStage(BlackWraith.RageStage.NONE);
        mob.stopRoaming();
    }
}
