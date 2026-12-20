package com.freshfish.mathmaster.entity;

import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

final class SteveRollSlash {
    private static final String READY_TAG = "SteveRollSlashReadyAt";
    private static final float REACTION_CHANCE = .12F;
    private static final int COOLDOWN_TICKS = 8 * 20;
    private static final double ROLL_DISTANCE = 4;
    private static final double SUPPORT_SAMPLE_SPACING = .25;

    private final SteveEntity steve;
    @Nullable private ServerPlayer attacker;
    private Vec3 retreat = Vec3.ZERO;
    private float yaw;
    private long readyAt;
    private boolean released;

    SteveRollSlash(SteveEntity steve) {
        this.steve = steve;
    }

    boolean active() {
        return attacker != null;
    }

    void onMeleeHit(ServerPlayer player) {
        if (!(steve.level() instanceof ServerLevel level) || active() || level.getGameTime() < readyAt
                || !steve.canStartRollSlash() || steve.swordCounter().isReady() || !steve.canSensePlayer(player)
                || !supported(level, steve.getBoundingBox()) || steve.getRandom().nextFloat() >= REACTION_CHANCE) {
            return;
        }
        Vec3 away = steve.position().subtract(player.position()).multiply(1, 0, 1);
        float facing = away.horizontalDistanceSqr() > 1.0E-6 ? steve.yawTo(player) : steve.getYRot();
        Vec3 step = Vec3.directionFromRotation(0, facing).scale(-ROLL_DISTANCE);
        if (!clearRetreat(level, step) || !SteveSlashWave.canOpenAfterRoll(steve, steve.position().add(step), facing)) {
            return;
        }

        attacker = player;
        retreat = step;
        yaw = facing;
        released = false;
        readyAt = level.getGameTime() + COOLDOWN_TICKS;
        steve.startRollSlash(facing);
    }

    void validate(ServerLevel level) {
        if (active() && (steve.swordAttack() != SteveSwordAttack.ROLL_SLASH || steve.swordAge(0) < 0
                || !steve.getMainHandItem().is(ItemTags.SWORDS) || steve.isPassenger() || steve.isInLiquid()
                || !supported(level, steve.getBoundingBox())
                || (steve.swordAge(0) < SteveSwordAttack.ROLL_LOCK_TICK && !steve.canSensePlayer(attacker)))) {
            clear();
        }
    }

    boolean drive(ServerLevel level) {
        int age = (int) steve.swordAge(0);
        if (age < 0 || age > SteveSwordAttack.ROLL_END_TICK) {
            return false;
        }

        float moved = SteveSwordAttack.rollProgress(age) - SteveSwordAttack.rollProgress(age - 1);
        Vec3 step = retreat.scale(moved);
        if (moved > 0 && !clearRetreat(level, step)) {
            // A new obstacle can shorten the roll without advancing through it.
            step = Vec3.ZERO;
        }
        steve.setDeltaMovement(Vec3.ZERO);
        steve.move(MoverType.SELF, step.add(0, -.045, 0));
        return true;
    }

    void afterTravel(ServerLevel level) {
        if (!active()) {
            return;
        }
        int age = (int) steve.swordAge(0);
        if (age >= SteveSwordAttack.ROLL_END_TICK && age <= SteveSwordAttack.ROLL_LOCK_TICK
                && steve.canSensePlayer(attacker)) {
            Vec3 offset = attacker.position().subtract(steve.position());
            if (offset.horizontalDistanceSqr() > 1.0E-6) {
                float remainingTurn = Mth.wrapDegrees(steve.yawTo(attacker) - yaw);
                int ticksToLock = SteveSwordAttack.ROLL_LOCK_TICK - age + 1;
                yaw = Mth.wrapDegrees(yaw + remainingTurn / ticksToLock);
            }
        }
        if (age >= 0) {
            steve.faceRollSlash(yaw);
        }
        if (!released && age >= SteveSwordAttack.ROLL_SLASH.contactTick()) {
            released = true;
            if (supported(level, steve.getBoundingBox())) {
                steve.releaseRollSlash();
                SteveSlashWave.launch(level, steve, yaw);
                steve.playSound(SoundEvents.PLAYER_ATTACK_SWEEP, 1.05F, steve.isPhaseTwo() ? .84F : 1.10F);
            }
        }
    }

    private boolean clearRetreat(ServerLevel level, Vec3 movement) {
        AABB body = steve.getBoundingBox();
        AABB swept = body.expandTowards(movement);
        if (!level.hasChunksAt(BlockPos.containing(swept.minX, swept.minY, swept.minZ),
                    BlockPos.containing(swept.maxX, swept.maxY, swept.maxZ))
                || !level.getWorldBorder().isWithinBounds(swept) || !level.noCollision(steve, swept)) {
            return false;
        }
        int samples = Mth.ceil(movement.horizontalDistance() / SUPPORT_SAMPLE_SPACING);
        for (int sample = 1; sample <= samples; sample++) {
            Vec3 step = movement.scale((double) sample / samples);
            if (!SteveEntity.isInForest(level, BlockPos.containing(steve.position().add(step)))
                    || !supported(level, body.move(step))) {
                return false;
            }
        }
        return true;
    }

    private boolean supported(ServerLevel level, AABB body) {
        AABB floor = new AABB(body.minX + .12, body.minY - .065, body.minZ + .12,
                body.maxX - .12, body.minY, body.maxZ - .12);
        return !level.noBlockCollision(steve, floor);
    }

    void clear() {
        if (active()) {
            attacker = null;
            steve.endRollSlash();
        }
    }

    void save(CompoundTag tag) {
        if (readyAt > steve.level().getGameTime()) {
            tag.putLong(READY_TAG, readyAt);
        }
    }

    void load(CompoundTag tag) {
        long now = steve.level().getGameTime();
        readyAt = Mth.clamp(tag.getLong(READY_TAG), 0, now + COOLDOWN_TICKS);
    }
}
