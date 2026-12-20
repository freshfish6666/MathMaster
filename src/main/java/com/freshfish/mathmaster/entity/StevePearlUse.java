package com.freshfish.mathmaster.entity;

import com.freshfish.mathmaster.init.ModEntities;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

final class StevePearlUse {
    private static final String REFILL_TAG = "StevePearlRefillAt";
    private static final int REFILL_TICKS = 20 * 20;
    private static final int CHASE_TICKS = 30;
    private static final int BLOCKED_ROUTE_TICKS = 40;
    private static final int PRESSURE_WINDOW = 50;
    private static final int PRESSURE_REACTION_TICKS = 20;
    private static final int LANDING_RECHECK_TICKS = 10;
    private static final int EVADE_LEAD = SteveSwordAttack.PEARL_THROW.contactTick() + StevePearlTrajectory.EVADE_FLIGHT;
    private static final double CHASE_MIN = 12;
    private static final double CHASE_MAX = 22;
    private static final double BLOCKED_MIN = 4;
    private static final double MAX_PURSUIT_HEIGHT = 8;
    private static final float CHASE_CHANCE = .35F;
    private static final float PRESSURE_CHANCE = .30F;

    private final SteveEntity steve;
    private long refillAt;
    private ThrowOrder winding;
    private ItemStack pearl = ItemStack.EMPTY;
    private ItemStack sword = ItemStack.EMPTY;
    private SteveThrownPearl inFlight;
    private ThrowOrder thrown;

    private LivingEntity pursued;
    private int lastPursuitTick = -1;
    private int pursuitTicks;
    private boolean blockedRoute;
    private double referenceGap;
    private boolean triedChase;
    private int nextLandingCheck;
    private Vec3 pursuitVelocity = Vec3.ZERO;

    private ServerPlayer aggressor;
    private long olderHit = -1;
    private long lastHit = -1;
    private long reactUntil = -1;
    private boolean pressureResolved;

    StevePearlUse(SteveEntity steve) {
        this.steve = steve;
    }

    boolean windingUp() {
        return winding != null;
    }

    boolean hasPearlInFlight() {
        return inFlight != null && !inFlight.isRemoved();
    }

    private boolean canStart() {
        return !windingUp() && inFlight == null && steve.level().getGameTime() >= refillAt
                && steve.canStartRangedWindup();
    }

    void resetPursuit() {
        if (winding != null && winding.plan.evasive() && steve.getTarget() != winding.target) {
            cancelWindup();
        }
        pursued = null;
        lastPursuitTick = -1;
        pursuitTicks = 0;
        pursuitVelocity = Vec3.ZERO;
    }

    void observeRoute(LivingEntity target, Vec3 motion, boolean visible, boolean pathBlocked) {
        if (!steve.isPhaseTwo() || steve.tickCount == lastPursuitTick) {
            return;
        }
        Vec3 offset = target.position().subtract(steve.position());
        double gap = offset.horizontalDistance();
        double min = pathBlocked ? BLOCKED_MIN : CHASE_MIN;
        boolean qualifies = visible && gap >= min && gap <= CHASE_MAX
                && Math.abs(offset.y) <= MAX_PURSUIT_HEIGHT;
        if (!qualifies) {
            resetPursuit();
            return;
        }

        boolean shortened = !pathBlocked && gap < referenceGap - .65;
        if (pursued != target || lastPursuitTick != steve.tickCount - 1 || blockedRoute != pathBlocked || shortened) {
            pursued = target;
            pursuitTicks = 0;
            blockedRoute = pathBlocked;
            referenceGap = gap;
            triedChase = false;
            nextLandingCheck = steve.tickCount;
            pursuitVelocity = Vec3.ZERO;
        }
        lastPursuitTick = steve.tickCount;
        pursuitTicks = Math.min(pursuitTicks + 1, BLOCKED_ROUTE_TICKS);
        pursuitVelocity = pursuitVelocity.lerp(motion.multiply(1, 0, 1), .4);
    }

    boolean offerPursuit(LivingEntity target) {
        if (pursued != target || lastPursuitTick != steve.tickCount || !canStart()) {
            return false;
        }
        if (blockedRoute) {
            if (pursuitTicks < BLOCKED_ROUTE_TICKS || steve.tickCount < nextLandingCheck) {
                return false;
            }
            nextLandingCheck = steve.tickCount + LANDING_RECHECK_TICKS;
            return true;
        }
        if (pursuitTicks < CHASE_TICKS || triedChase) {
            return false;
        }
        triedChase = true;
        return steve.getRandom().nextFloat() < CHASE_CHANCE;
    }

    boolean startPursuit(LivingEntity target) {
        if (!(steve.level() instanceof ServerLevel level)) {
            return false;
        }
        return begin(target, StevePearlTrajectory.intercept(level, steve, target, pursuitVelocity));
    }

    boolean tryEvade(LivingEntity target, Vec3 motion) {
        if (!(target instanceof ServerPlayer player) || player != steve.getTarget() || player.onGround() || player.isPassenger()
                || player.isInLiquid() || player.isFallFlying() || player.isUsingItem()
                || !canStart() || !(steve.level() instanceof ServerLevel level)) {
            return false;
        }
        ItemStack weapon = player.getMainHandItem();
        Vec3 offset = player.position().subtract(steve.position());
        boolean plunge = weapon.is(Items.MACE) && motion.y < -.08 && offset.y >= 4;
        boolean leap = player.isSprinting() && motion.y > .08 && motion.horizontalDistanceSqr() >= .22 * .22
                && (weapon.is(ItemTags.SWORDS) || weapon.is(ItemTags.AXES) || weapon.is(Items.MACE));
        if ((!plunge && !leap) || !incoming(offset, motion)) return false;
        Vec3 aim = steve.getBoundingBox().getCenter().subtract(player.getEyePosition()).normalize();
        if (player.getLookAngle().dot(aim) < .8 || !steve.canAttack(player) || !steve.hasLineOfSight(player)) {
            return false;
        }
        Vec3 projected = player.position().add(motion.scale(EVADE_LEAD));
        return begin(player, StevePearlTrajectory.evade(level, steve, player, projected));
    }

    // Use the displacement seen on consecutive visible ticks. A player can
    // feint or turn after the tell, and hits during the throw still count.
    private static boolean incoming(Vec3 offset, Vec3 motion) {
        double height = offset.y;
        double vertical = motion.y;
        for (int tick = 1; tick <= EVADE_LEAD + 4; tick++) {
            vertical = (vertical - .08) * .98;
            height += vertical;
            if (height < -1) return false;
            double x = offset.x + motion.x * tick;
            double z = offset.z + motion.z * tick;
            if (height <= 3 && x * x + z * z <= 3.25 * 3.25) {
                return tick >= EVADE_LEAD;
            }
        }
        return false;
    }

    void recordPressure(ServerPlayer player) {
        long now = steve.level().getGameTime();
        if (!steve.isPhaseTwo() || !steve.swordCounter().guardCoolingDown() || !steve.canAttack(player)) {
            return;
        }
        if (aggressor != player || now - lastHit > PRESSURE_WINDOW) {
            aggressor = player;
            olderHit = -1;
            lastHit = -1;
            reactUntil = -1;
            pressureResolved = false;
        }
        if (!pressureResolved && olderHit >= 0 && now - olderHit <= PRESSURE_WINDOW) {
            pressureResolved = true;
            reactUntil = now + PRESSURE_REACTION_TICKS;
        }
        olderHit = lastHit;
        lastHit = now;
    }

    boolean tryRetaliation() {
        if (aggressor == null || steve.level().getGameTime() > reactUntil
                || !steve.swordCounter().guardCoolingDown() || !canStart()) {
            return false;
        }
        reactUntil = -1;
        if (!steve.canAttack(aggressor) || !steve.hasLineOfSight(aggressor)
                || steve.getRandom().nextFloat() >= PRESSURE_CHANCE) {
            return false;
        }
        Vec3 front = Vec3.directionFromRotation(0, aggressor.getYHeadRot());
        Vec3 side = new Vec3(-front.z, 0, front.x).scale(.85);
        Vec3 ahead = aggressor.position().add(front.scale(2));
        return begin(aggressor, ahead.add(side)) || begin(aggressor, ahead.subtract(side));
    }

    private boolean begin(LivingEntity target, Vec3 aim) {
        if (!(steve.level() instanceof ServerLevel level)) {
            return false;
        }
        return begin(target, StevePearlTrajectory.find(level, steve, aim));
    }

    private boolean begin(LivingEntity target, StevePearlTrajectory.Plan plan) {
        if (plan == null) {
            return false;
        }
        steve.stopForRangedWindup();
        ItemStack held = steve.getMainHandItem();
        if (!held.is(ItemTags.SWORDS)) {
            return false;
        }
        sword = held;
        pearl = new ItemStack(Items.ENDER_PEARL);
        winding = new ThrowOrder(target, plan);
        steve.setItemSlot(EquipmentSlot.MAINHAND, pearl);
        steve.startPearlThrow();
        aim(plan);
        return true;
    }

    void tick(ServerLevel level) {
        if (inFlight != null && inFlight.isRemoved()) {
            inFlight = null;
            thrown = null;
        }
        ThrowOrder order = winding;
        if (order == null) {
            return;
        }
        if (!steve.isPhaseTwo() || !steve.hasThrowSupport() || steve.isPassenger() || steve.getMainHandItem() != pearl
                || !steve.canAttack(order.target) || steve.swordAttack() != SteveSwordAttack.PEARL_THROW
                || steve.swordAge(0) < 0) {
            cancelWindup();
            return;
        }
        aim(order.plan);
        if (steve.swordAge(0) == SteveSwordAttack.PEARL_THROW.contactTick()) {
            release(level, order);
        }
    }

    private void aim(StevePearlTrajectory.Plan plan) {
        steve.turnToward(plan.feet());
        Vec3 origin = StevePearlTrajectory.releasePosition(steve, plan.feet());
        Vec3 look = steve.getEyePosition().add(plan.velocityFrom(origin).scale(4));
        steve.getLookControl().setLookAt(look.x, look.y, look.z, 35, 30);
    }

    private void release(ServerLevel level, ThrowOrder order) {
        Vec3 origin = StevePearlTrajectory.releasePosition(steve, order.plan.feet());
        // Revalidate the locked plan without retargeting the throw. After release
        // a player can still block it or dodge the predicted landing.
        if (!order.plan.canLand(level, steve)
                || !StevePearlTrajectory.willLand(level, steve, order.plan, origin)) {
            cancelWindup();
            return;
        }
        var shot = new SteveThrownPearl(ModEntities.STEVE_THROWN_PEARL.get(), level);
        shot.setOwner(steve);
        shot.setPos(origin.x, origin.y, origin.z);
        Vec3 velocity = order.plan.velocityFrom(origin);
        shot.shoot(velocity.x, velocity.y, velocity.z, (float) velocity.length(), 0);
        if (level.addFreshEntity(shot)) {
            inFlight = shot;
            thrown = order;
            refillAt = level.getGameTime() + REFILL_TICKS;
            steve.swing(InteractionHand.MAIN_HAND);
            steve.playSound(SoundEvents.ENDER_PEARL_THROW, .9F, .97F);
        }
        restoreHand();
    }

    void land(SteveThrownPearl shot, HitResult hit) {
        if (shot != inFlight) {
            return;
        }
        ThrowOrder order = thrown;
        inFlight = null;
        thrown = null;
        if (!steve.isAlive() || !steve.isPhaseTwo() || steve.isNoAi() || steve.isPassenger()
                || steve.projectileCounter().slamming() || !steve.canAttack(order.target)
                || !order.plan.matches(hit) || !(steve.level() instanceof ServerLevel level)
                || !order.plan.canLand(level, steve)) {
            return;
        }
        steve.landFromPearl(order.plan.feet(), order.target, !order.plan.evasive());
    }

    void cancelWindup() {
        if (windingUp()) {
            restoreHand();
            steve.cancelPearlThrowAnimation();
        }
    }

    private void restoreHand() {
        if (steve.getMainHandItem() == pearl) {
            steve.setItemSlot(EquipmentSlot.MAINHAND, sword);
        }
        winding = null;
        pearl = ItemStack.EMPTY;
        sword = ItemStack.EMPTY;
    }

    void clearCombat() {
        cancelWindup();
        if (inFlight != null) {
            inFlight.discard();
            inFlight = null;
            thrown = null;
        }
        resetPursuit();
        aggressor = null;
        reactUntil = -1;
    }

    void save(CompoundTag tag) {
        if (refillAt > steve.level().getGameTime()) {
            tag.putLong(REFILL_TAG, refillAt);
        }
        if (windingUp() && steve.getMainHandItem() == pearl) {
            tag.getList("HandItems", Tag.TAG_COMPOUND).set(0, sword.saveOptional(steve.registryAccess()));
        }
    }

    void load(CompoundTag tag) {
        long now = steve.level().getGameTime();
        long saved = tag.getLong(REFILL_TAG);
        refillAt = saved > now ? Math.min(saved, now + REFILL_TICKS) : 0;
    }

    private record ThrowOrder(LivingEntity target, StevePearlTrajectory.Plan plan) {}
}
