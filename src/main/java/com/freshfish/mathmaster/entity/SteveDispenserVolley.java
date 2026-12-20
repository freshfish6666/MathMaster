package com.freshfish.mathmaster.entity;

import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public final class SteveDispenserVolley {
    public static final int ASCENT_TICKS = 14;
    public static final int SHOT_INTERVAL = 2;
    public static final int SHOTS = 20;
    public static final int LAST_SHOT_TICK = ASCENT_TICKS + (SHOTS - 1) * SHOT_INTERVAL;
    public static final int DESCENT_TICKS = 12;
    public static final int LAND_RECOVERY_TICKS = 8;
    public static final int DURATION_TICKS = LAST_SHOT_TICK + 2 + DESCENT_TICKS + LAND_RECOVERY_TICKS;

    // World distances at the boss's normal size, shared with the hand pose and the muzzle.
    public static final double PROP_WIDTH = .66;
    public static final double PROP_HEIGHT = 1.03;
    public static final double PROP_FORWARD = .44;
    public static final double RECOIL_DISTANCE = .095;

    private static final String COOLDOWN_TAG = "SteveDispenserReadyAt";
    private static final int COOLDOWN_TICKS = 30 * 20;
    private static final int PURSUIT_INTERVAL = 20;
    private static final float CAST_CHANCE = .25F;
    private static final double MIN_RANGE = 13;
    private static final double MAX_RANGE = 24;
    private static final double MAX_LIFT = 4;
    private static final double MIN_LIFT = .65;
    private static final double MAX_LEAD = 1.4;

    private final SteveEntity steve;
    @Nullable private ServerPlayer pursued;
    private long lastObservation = Long.MIN_VALUE;
    private long nextCheck;
    private long readyAt;

    @Nullable private ServerPlayer target;
    private ItemStack sword = ItemStack.EMPTY;
    private ItemStack dispenser = ItemStack.EMPTY;
    private Vec3 seenPoint = Vec3.ZERO;
    private Vec3 seenFeet = Vec3.ZERO;
    private Vec3 lead = Vec3.ZERO;
    private long lastSeen = Long.MIN_VALUE;
    private double groundY;
    private double lift;
    private double descentY;
    private int descentAt = -1;
    private int landedAt = -1;
    private int shots;
    private int nextShot;
    private float yaw;
    private float pitch;

    SteveDispenserVolley(SteveEntity steve) {
        this.steve = steve;
    }

    boolean active() {
        return target != null;
    }

    void resetPursuit() {
        pursued = null;
    }

    void observe(LivingEntity candidate, boolean visible) {
        if (!(steve.level() instanceof ServerLevel level) || !(candidate instanceof ServerPlayer player)
                || !steve.isPhaseTwo() || !visible || !canFollow(player)) {
            pursued = null;
            return;
        }
        double distance = player.position().subtract(steve.position()).horizontalDistanceSqr();
        if (distance < MIN_RANGE * MIN_RANGE || distance > MAX_RANGE * MAX_RANGE) {
            pursued = null;
            return;
        }

        long now = level.getGameTime();
        if (pursued == player && lastObservation == now) {
            return;
        }
        if (pursued != player || lastObservation != now - 1) {
            pursued = player;
            nextCheck = now + PURSUIT_INTERVAL - 1;
        }
        lastObservation = now;
    }

    boolean offerVolley() {
        long now = steve.level().getGameTime();
        if (pursued == null || lastObservation != now || now < nextCheck || now < readyAt
                || active() || !steve.canStartDispenserVolley()) {
            return false;
        }
        nextCheck = now + PURSUIT_INTERVAL;
        return steve.getRandom().nextFloat() < CAST_CHANCE;
    }

    boolean tryVolley() {
        if (pursued == null || !(steve.level() instanceof ServerLevel level)) {
            return false;
        }
        double space = ascentSpace(level);
        return space >= MIN_LIFT && start(level, pursued, space);
    }

    private boolean canFollow(ServerPlayer player) {
        return player.isAlive() && !player.isRemoved() && !player.isChangingDimension()
                && steve.canSensePlayer(player) && !SteveFieldcraft.trapped(player);
    }

    private double ascentSpace(ServerLevel level) {
        AABB body = steve.getBoundingBox();
        double rise = Math.min(MAX_LIFT, level.getMaxBuildHeight() - body.maxY - .05);
        if (rise < MIN_LIFT || !level.getWorldBorder().isWithinBounds(body)) {
            return 0;
        }
        Vec3 motion = new Vec3(0, rise, 0);
        AABB swept = body.expandTowards(motion);
        if (!level.hasChunksAt(BlockPos.containing(swept.minX, swept.minY, swept.minZ),
                BlockPos.containing(swept.maxX, swept.maxY, swept.maxZ))) {
            return 0;
        }
        return Entity.collideBoundingBox(steve, motion, body, level, level.getEntityCollisions(steve, swept)).y;
    }

    private boolean start(ServerLevel level, ServerPlayer player, double space) {
        steve.stopForRangedWindup();
        ItemStack held = steve.getMainHandItem();
        if (!held.is(ItemTags.SWORDS)) {
            return false;
        }
        target = player;
        sword = held;
        dispenser = new ItemStack(Items.DISPENSER);
        groundY = steve.getY();
        lift = space;
        descentAt = -1;
        landedAt = -1;
        shots = 0;
        nextShot = ASCENT_TICKS;
        readyAt = level.getGameTime() + COOLDOWN_TICKS;
        lastSeen = Long.MIN_VALUE;
        yaw = steve.yawTo(player);
        pitch = 0;
        observe(level, player, true);
        steve.setItemSlot(EquipmentSlot.MAINHAND, dispenser);
        steve.startDispenserVolley();
        aim();
        return true;
    }

    void validate() {
        if (!active()) {
            return;
        }
        int age = (int) steve.swordAge(0);
        if (age < 0 || steve.swordAttack() != SteveSwordAttack.DISPENSER_VOLLEY || !steve.isPhaseTwo()
                || steve.isPassenger() || steve.isInLiquid() || !SteveEntity.isInForest(steve.level(), steve.blockPosition())) {
            clear();
        } else if (descentAt < 0 && (shots >= SHOTS || steve.getMainHandItem() != dispenser || !canFollow(target))) {
            beginDescent(age);
        }
    }

    boolean drive() {
        if (landedAt >= 0) {
            return false;
        }
        int age = (int) steve.swordAge(0);
        steve.setDeltaMovement(Vec3.ZERO);
        if (descentAt >= 0) {
            float ease = ease((age - descentAt) / (float) DESCENT_TICKS);
            // Reach slightly past the expected floor so landing registers as a real downward collision.
            double wanted = Mth.lerp(ease, descentY, groundY - .045);
            steve.move(MoverType.SELF, new Vec3(0, Mth.clamp(wanted - steve.getY(), -.58, -.035), 0));
        } else if (age <= ASCENT_TICKS) {
            double wanted = groundY + lift * ease(age / (float) ASCENT_TICKS);
            double step = Mth.clamp(wanted - steve.getY(), 0, .55);
            if (step > 1.0E-6) {
                steve.move(MoverType.SELF, new Vec3(0, step, 0));
            }
        }
        return true;
    }

    void afterTravel(ServerLevel level) {
        if (!active()) {
            return;
        }
        int age = (int) steve.swordAge(0);
        if (descentAt >= 0) {
            if (landedAt < 0 && steve.onGround()) {
                landedAt = age;
            }
            if ((landedAt >= 0 && age - landedAt >= LAND_RECOVERY_TICKS)
                    || (landedAt < 0 && age - descentAt >= DESCENT_TICKS)) {
                clear();
            }
            return;
        }
        observe(level, target, steve.hasLineOfSight(target));
        aim();
        if (age >= nextShot && shots < SHOTS) {
            if (steve.getY() - groundY < MIN_LIFT - .06) {
                beginDescent(age);
                return;
            }
            fire(level);
            shots++;
            nextShot = age + SHOT_INTERVAL;
        }
    }

    private void observe(ServerLevel level, ServerPlayer player, boolean visible) {
        if (!visible) {
            lead = Vec3.ZERO;
            return;
        }
        Vec3 feet = player.position();
        long now = level.getGameTime();
        Vec3 motion = lastSeen == now - 1 ? feet.subtract(seenFeet).multiply(1, 0, 1) : Vec3.ZERO;
        seenFeet = feet;
        seenPoint = feet.add(0, player.getBbHeight() * .59, 0);
        lastSeen = now;
        double flightTicks = feet.subtract(steve.position()).horizontalDistance() / SteveDispenserArrow.LAUNCH_SPEED;
        Vec3 estimate = motion.scale(Math.min(5, flightTicks * .47));
        lead = estimate.lengthSqr() <= MAX_LEAD * MAX_LEAD ? estimate : estimate.normalize().scale(MAX_LEAD);
    }

    private void aim() {
        Vec3 offset = seenPoint.add(lead).subtract(muzzle(Vec3.directionFromRotation(pitch, yaw)));
        double travel = Math.max(1, offset.length() / SteveDispenserArrow.LAUNCH_SPEED);
        // The arrow applies 0.05 of downward gravity after each registered flight step.
        offset = offset.add(0, .025 * travel * (travel - 1), 0);
        if (offset.lengthSqr() > 1.0E-6) {
            float targetYaw = (float) (Mth.atan2(offset.z, offset.x) * Mth.RAD_TO_DEG) - 90;
            float targetPitch = (float) (-Mth.atan2(offset.y, offset.horizontalDistance()) * Mth.RAD_TO_DEG);
            yaw = Mth.wrapDegrees(Mth.approachDegrees(yaw, targetYaw, 12));
            pitch = Mth.approach(pitch, targetPitch, 9);
        }
        steve.faceDispenserVolley(yaw, pitch);
    }

    private Vec3 muzzle(Vec3 direction) {
        double scale = steve.getScale();
        return steve.position().add(0, PROP_HEIGHT * scale, 0)
                .add(Vec3.directionFromRotation(0, yaw).scale(PROP_FORWARD * scale))
                .add(direction.scale((PROP_WIDTH * .5 + .025) * scale));
    }

    private void fire(ServerLevel level) {
        Vec3 direction = Vec3.directionFromRotation(pitch, yaw);
        Vec3 muzzle = muzzle(direction);
        Vec3 chest = steve.position().add(0, PROP_HEIGHT * steve.getScale(), 0);
        var contact = FourRailgunPath.clip(steve, chest, muzzle);
        Vec3 origin = !contact.inside() && contact.point().distanceToSqr(muzzle) < 1.0E-8 ? muzzle : chest;
        if (SteveDispenserArrow.fire(level, steve, origin, direction)) {
            steve.markDispenserShot();
            level.playSound(null, origin.x, origin.y, origin.z, SoundEvents.DISPENSER_LAUNCH,
                    steve.getSoundSource(), .72F, 1.08F + (shots % 3) * .025F);
            level.sendParticles(ParticleTypes.CRIT, origin.x, origin.y, origin.z, 3, .065, .045, .065, .07);
        }
    }

    private void beginDescent(int age) {
        descentAt = age;
        descentY = steve.getY();
        restoreHand();
    }

    private void restoreHand() {
        if (!dispenser.isEmpty() && steve.getMainHandItem() == dispenser) {
            steve.setItemSlot(EquipmentSlot.MAINHAND, sword);
        }
        dispenser = ItemStack.EMPTY;
        sword = ItemStack.EMPTY;
    }

    void clear() {
        resetPursuit();
        if (!active()) {
            return;
        }
        target = null;
        restoreHand();
        steve.endDispenserVolley();
    }

    void save(CompoundTag tag) {
        if (readyAt > steve.level().getGameTime()) {
            tag.putLong(COOLDOWN_TAG, readyAt);
        }
        if (active() && !dispenser.isEmpty() && steve.getMainHandItem() == dispenser) {
            tag.getList("HandItems", Tag.TAG_COMPOUND).set(0, sword.saveOptional(steve.registryAccess()));
        }
    }

    void load(CompoundTag tag) {
        long now = steve.level().getGameTime();
        long saved = tag.getLong(COOLDOWN_TAG);
        readyAt = saved > now ? Math.min(saved, now + COOLDOWN_TICKS) : 0;
    }

    public static float ease(float progress) {
        float t = Mth.clamp(progress, 0, 1);
        return t * t * (3 - 2 * t);
    }
}
