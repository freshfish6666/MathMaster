package com.freshfish.mathmaster.entity;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** One locked offhand attack. Pull and push share a direction, a target and a cooldown. */
public final class SteveStickyPiston {
    private static final String READY_TAG = "SteveStickyPistonReadyAt";
    private static final int COOLDOWN = 15 * 20;
    public static final int EXTEND = 6;
    public static final int RETRACT = 10;
    public static final int RELEASE = 15;
    public static final int SWORD_CONTACT = 20;
    public static final int PREPARE_PUSH = 24;
    public static final int PUSH = 31;
    public static final int RECOVER = 35;
    public static final int END = 42;
    private static final double PULL_MIN = 3;
    private static final double STOP_DISTANCE = 1.8;
    private static final float PUSH_DAMAGE = 3;
    private static final float PUSH_SPEED = 1.2F;

    private final SteveEntity steve;
    private long readyAt;
    private ServerPlayer player;
    private ItemStack piston = ItemStack.EMPTY;
    private ItemStack oldOffhand = ItemStack.EMPTY;
    private Vec3 forward = Vec3.ZERO;
    private float yaw;
    private double pullSpeed;
    private boolean attached;
    private boolean pushed;

    SteveStickyPiston(SteveEntity steve) {
        this.steve = steve;
    }

    private static float fraction(double reach) {
        return (float) Mth.clamp((reach - SteveApplePiston.REST_REACH)
                / (SteveApplePiston.FULL_REACH - SteveApplePiston.REST_REACH), 0, 1);
    }

    public static float extension(SteveEntity steve, float age) {
        return extension(steve.stickyPistonLimit(), age);
    }

    public static float extension(float limit, float age) {
        if (age < RETRACT) {
            return Math.min(limit, Mth.clamp((age - EXTEND + 1) / (RETRACT - EXTEND), 0, 1));
        }
        if (age < RELEASE + 1) {
            float contact = Math.min(limit, fraction(STOP_DISTANCE - .25));
            return age <= RELEASE ? Mth.lerp((age - RETRACT) / (RELEASE - RETRACT), limit, contact)
                    : contact * (RELEASE + 1 - age);
        }
        if (age < RECOVER) {
            return Mth.clamp((age - PUSH + 1) / (RECOVER - PUSH), 0, 1);
        }
        return limit * Mth.clamp((END - age) / (END - RECOVER), 0, 1);
    }

    public static float visibleReach(SteveEntity steve, float extension) {
        return SteveApplePiston.visibleReach(steve, extension);
    }

    boolean active() {
        return player != null;
    }

    boolean pushPending() {
        return active() && steve.stickyPistonAge(0) < RECOVER;
    }

    static boolean inRange(double horizontalDistanceSqr) {
        return horizontalDistanceSqr <= SteveApplePiston.FULL_REACH * SteveApplePiston.FULL_REACH;
    }

    static boolean isPushRange(double horizontalDistanceSqr) {
        return horizontalDistanceSqr < PULL_MIN * PULL_MIN;
    }

    private boolean validTarget(ServerPlayer opponent) {
        return opponent == steve.getTarget() && opponent.isAlive() && !opponent.isRemoved()
                && !opponent.isChangingDimension() && !opponent.isPassenger() && !opponent.isSleeping()
                && steve.canSensePlayer(opponent);
    }

    boolean canStart(LivingEntity target, boolean pushOnly) {
        if (active() || !(target instanceof ServerPlayer opponent) || steve.level().getGameTime() < readyAt
                || !steve.canStartRangedWindup() || steve.pearlUse().hasPearlInFlight()
                || !steve.getMainHandItem().is(ItemTags.SWORDS) || !validTarget(opponent)) {
            return false;
        }
        Vec3 offset = target.position().subtract(steve.position());
        double gap = offset.horizontalDistanceSqr();
        return Math.abs(offset.y) <= 1.5 && inRange(gap)
                && pushOnly == isPushRange(gap) && steve.hasLineOfSight(opponent)
                && reaches(opponent, Vec3.directionFromRotation(0, steve.yawTo(opponent)), 1);
    }

    boolean start(LivingEntity target, boolean pushOnly) {
        if (!canStart(target, pushOnly)) {
            return false;
        }
        steve.stopForRangedWindup();
        player = (ServerPlayer) target;
        yaw = steve.yawTo(player);
        forward = Vec3.directionFromRotation(0, yaw);
        attached = pushed = false;
        readyAt = steve.level().getGameTime() + COOLDOWN;
        oldOffhand = steve.getOffhandItem();
        piston = new ItemStack(Items.STICKY_PISTON);
        steve.setItemSlot(EquipmentSlot.OFFHAND, piston);
        steve.setStickyPistonLimit(1);
        steve.setStickyPistonAge(pushOnly ? PREPARE_PUSH : 0);
        aim();
        return true;
    }

    void tick() {
        if (!active()) {
            return;
        }
        int age = (int) steve.stickyPistonAge(0);
        if (age < 0 || age >= END || !(steve.level() instanceof ServerLevel level)
                || !steve.isPhaseTwo() || !steve.isAlive() || steve.isNoAi()
                || steve.getOffhandItem() != piston || !steve.getMainHandItem().is(ItemTags.SWORDS)
                || steve.isPassenger() || steve.isInLiquid() || !steve.hasThrowSupport() || !validTarget(player)) {
            stop();
            return;
        }
        aim();
        if (age == EXTEND || age == PUSH) {
            steve.playSound(SoundEvents.PISTON_EXTEND, .9F, 1);
        } else if (age == RETRACT || age == RECOVER) {
            steve.playSound(SoundEvents.PISTON_CONTRACT, .9F, 1);
        }

        if (age >= EXTEND && age < RETRACT && !attached) {
            tryAttach(level, age);
        } else if (age >= RETRACT && age <= RELEASE) {
            if (!attached || !pull(level, age)) {
                recover(age);
            }
        } else if (age == RELEASE + 1) {
            attached = false;
            steve.setStickyPistonLimit(1);
        } else if (age == SWORD_CONTACT) {
            steve.strikeStickyPiston(player);
        } else if (age == PREPARE_PUSH && !reaches(player, forward, 1)) {
            // The opponent slipped out during the cut. Do not turn and chase with the piston.
            recover(age);
        } else if (age >= PUSH && age < RECOVER && !pushed && reaches(player, forward, extension(steve, age))) {
            pushed = true;
            ServerPlayer struck = player;
            if (SteveApplePiston.hitAndPush(level, steve, struck, forward, PUSH_DAMAGE, PUSH_SPEED)) {
                steve.onCreatedSpace(struck);
            }
        }
    }

    private void aim() {
        steve.setYRot(yaw);
        steve.setYBodyRot(yaw);
        steve.setYHeadRot(yaw);
        Vec3 ahead = steve.getEyePosition().add(forward.scale(3));
        steve.getLookControl().setLookAt(ahead.x, ahead.y, ahead.z, 90, 90);
    }

    private boolean reaches(ServerPlayer opponent, Vec3 direction, float amount) {
        Vec3 grip = SteveApplePiston.gripAt(steve, direction, amount);
        Vec3 nose = SteveApplePiston.clippedTip(steve, grip, direction, amount);
        return SteveApplePiston.touches(steve, opponent, direction, grip, grip, nose, Mth.lerp(amount, .23, .56));
    }

    private void tryAttach(ServerLevel level, int age) {
        float amount = extension(steve, age);
        if (!reaches(player, forward, amount)) {
            if (age == RETRACT - 1) {
                recover(age);
            }
            return;
        }
        double contact = player.position().subtract(steve.position()).dot(forward) - player.getBbWidth() * .5;
        steve.setStickyPistonLimit(Math.min(amount, fraction(contact)));
        // This contact deals no damage. Check vanilla shield facing without a dummy hit.
        if (player.isDamageSourceBlocked(steve.damageSources().mobAttack(steve))) {
            player.playSound(SoundEvents.SHIELD_BLOCK, 1, 1);
            steve.shieldAxe().recordContact(player, true);
            recover(age);
            return;
        }
        attached = true;
        Vec3 center = player.getBoundingBox().getCenter();
        level.sendParticles(ParticleTypes.ITEM_SLIME, center.x, center.y, center.z, 6, .15, .2, .15, .04);
        steve.playSound(SoundEvents.SLIME_BLOCK_HIT, .75F, 1);
    }

    // Only change velocity along the locked axis. The player retains control of their
    // lateral movement and jumps, and a new obstacle breaks the tether.
    private boolean pull(ServerLevel level, int age) {
        if (!reaches(player, forward, 1)) {
            return false;
        }
        double remaining = player.position().subtract(steve.position()).dot(forward) - STOP_DISTANCE;
        // Bound the whole pull from the initial separation. A late client position
        // update must not make successive packets accelerate past Steve.
        if (age == RETRACT) {
            pullSpeed = Math.min(.95, Math.max(0, remaining) / (RELEASE - RETRACT));
        }
        if (remaining < -.2) {
            return true;
        }
        double speed = age == RELEASE ? 0 : Mth.clamp(remaining, 0, pullSpeed);
        Vec3 pull = forward.scale(-speed);
        AABB body = player.getBoundingBox();
        AABB swept = body.expandTowards(pull);
        if (!level.hasChunksAt(BlockPos.containing(swept.minX, swept.minY, swept.minZ),
                BlockPos.containing(swept.maxX, swept.maxY, swept.maxZ))
                || Entity.collideBoundingBox(player, pull, body, level, level.getEntityCollisions(player, swept))
                        .distanceToSqr(pull) > 1.0E-6) {
            return false;
        }
        // ServerPlayer.doTick runs before the next tracker update and would
        // apply extra friction. Send the impulse now, as vanilla melee does.
        Vec3 movement = player.getKnownMovement().multiply(1, 0, 1);
        Vec3 lateral = movement.subtract(forward.scale(movement.dot(forward)));
        Vec3 impulse = lateral.add(pull).add(0, player.getDeltaMovement().y, 0);
        player.connection.send(new ClientboundSetEntityMotionPacket(player.getId(), impulse));
        return true;
    }

    private void recover(int age) {
        float amount = extension(steve, age);
        steve.setStickyPistonLimit(amount);
        steve.setStickyPistonAge(RECOVER);
        attached = false;
        if (amount > 0 && age < RETRACT) {
            steve.playSound(SoundEvents.PISTON_CONTRACT, .9F, 1);
        }
    }

    void stop() {
        if (active() && steve.getOffhandItem() == piston) {
            steve.setItemSlot(EquipmentSlot.OFFHAND, oldOffhand);
        }
        player = null;
        piston = oldOffhand = ItemStack.EMPTY;
        steve.setStickyPistonAge(-1);
        steve.setStickyPistonLimit(1);
    }

    void save(CompoundTag tag) {
        if (readyAt > steve.level().getGameTime()) {
            tag.putLong(READY_TAG, readyAt);
        }
        if (active() && steve.getOffhandItem() == piston) {
            tag.getList("HandItems", Tag.TAG_COMPOUND).set(1, oldOffhand.saveOptional(steve.registryAccess()));
        }
    }

    void load(CompoundTag tag) {
        stop();
        long now = steve.level().getGameTime();
        long saved = tag.getLong(READY_TAG);
        readyAt = saved > now ? Math.min(saved, now + COOLDOWN) : 0;
    }
}
