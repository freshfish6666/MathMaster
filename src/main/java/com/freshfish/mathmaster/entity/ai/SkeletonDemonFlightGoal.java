package com.freshfish.mathmaster.entity.ai;

import com.freshfish.mathmaster.entity.SkeletonDemonEntity;
import com.freshfish.mathmaster.dimension.ZenosDreamEncounter;
import com.freshfish.mathmaster.event.MannequinJoint;
import java.util.EnumSet;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** One movement channel owns orbit/pathing; bow timing remains independent of range. */
public final class SkeletonDemonFlightGoal extends Goal {
    private final SkeletonDemonEntity mob;
    private LivingEntity previousTarget;
    private Vec3 idleAnchor, destination;
    private int unseenTicks, cooldown, scanTicks, moveTicks, turnTicks;
    private double angle;
    private boolean repositioning;

    public SkeletonDemonFlightGoal(SkeletonDemonEntity mob) {
        this.mob = mob;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }
    @Override public boolean canUse() { return !mob.isPassenger(); }
    @Override public boolean requiresUpdateEveryTick() { return true; }
    @Override public void stop() {
        mob.getNavigation().stop(); mob.stopUsingItem(); mob.setAggressive(false);
        previousTarget = null; destination = null; cooldown = unseenTicks = 0; repositioning = false;
    }
    @Override public void tick() {
        if (idleAnchor == null) idleAnchor = mob.position();
        LivingEntity target = mob.getTarget();
        boolean encounter = ZenosDreamEncounter.member(mob);
        if (target != null && (!valid(target) || !encounter && mob.distanceToSqr(target) > 24 * 24)) {
            mob.setTarget(null); target = null;
        }
        if (target == null && --scanTicks <= 0) {
            scanTicks = 10;
            double best = 16 * 16;
            for (Player player : mob.level().players()) {
                double distance = mob.distanceToSqr(player);
                if (valid(player) && distance <= best && MannequinJoint.withinSight(mob, player, 16)
                        && mob.getSensing().hasLineOfSight(player)) {
                    target = player; best = distance;
                }
            }
            if (target != null) mob.setTarget(target);
        }
        if (target != previousTarget) {
            mob.stopUsingItem(); mob.setAggressive(false); cooldown = unseenTicks = moveTicks = turnTicks = 0;
            destination = null; repositioning = false; idleAnchor = mob.position();
            if (target != null) angle = Math.atan2(mob.getZ()-target.getZ(), mob.getX()-target.getX());
            previousTarget = target;
        }
        if (target == null) { idle(); return; }

        boolean visible = mob.getSensing().hasLineOfSight(target);
        unseenTicks = visible ? 0 : unseenTicks + 1;
        if (!encounter && unseenTicks >= 100) {
            mob.setTarget(null); stop(); idleAnchor = mob.position(); scanTicks = 10;
            return;
        }
        mob.lookAt(target, 20F, 20F);
        mob.getLookControl().setLookAt(target, 20F, 20F);
        if (--turnTicks <= 0) {
            turnTicks = 40 + mob.getRandom().nextInt(21);
            angle += (mob.getRandom().nextBoolean() ? 1 : -1) * .3;
            moveTicks = 0;
        }
        if (--moveTicks <= 0) {
            moveTicks = 10;
            chooseCombatDestination(target);
        }
        steer();
        boolean canShoot = visible && mob.distanceToSqr(target) <= 16 * 16 && clearShot(target)
                && mob.getMainHandItem().is(Items.BOW);
        if (!canShoot) { mob.stopUsingItem(); mob.setAggressive(false); }
        if (cooldown > 0 && --cooldown > 0) return;
        if (!canShoot) return;
        if (!mob.isUsingItem()) {
            mob.startUsingItem(InteractionHand.MAIN_HAND); mob.setAggressive(true);
        } else if (mob.getTicksUsingItem() >= SkeletonDemonEntity.DRAW_TICKS) {
            mob.stopUsingItem(); mob.setAggressive(false);
            mob.performRangedAttack(target, 1F);
            cooldown = SkeletonDemonEntity.REST_TICKS;
        }
    }
    private boolean valid(LivingEntity target) {
        return target.isAlive() && target.level() == mob.level() && mob.canAttack(target)
                && (!(target instanceof Player player) || !player.isCreative() && !player.isSpectator());
    }
    private boolean clearShot(LivingEntity target) {
        return clearShotFrom(mob.position(), target);
    }
    private boolean clearShotFrom(Vec3 feet, LivingEntity target) {
        Vec3 from = feet.add(0, mob.getEyeHeight()-.1, 0);
        Vec3 to = new Vec3(target.getX(), target.getY(1.0/3.0), target.getZ());
        return mob.level().clip(new ClipContext(from, to, ClipContext.Block.COLLIDER,
                ClipContext.Fluid.NONE, mob)).getType() == HitResult.Type.MISS;
    }
    private void chooseCombatDestination(LivingEntity target) {
        // Finish a chosen escape sector before another sidestep can reverse the route.
        if (repositioning && destination != null && mob.position().distanceToSqr(destination) > .36
                && safe(destination) && clearShotFrom(destination, target)) {
            if (direct(destination)) { mob.getNavigation().stop(); return; }
            if (!mob.getNavigation().isDone()) return;
            Path path = mob.getNavigation().createPath(BlockPos.containing(destination), 0);
            if (path != null && path.canReach()) { mob.getNavigation().moveTo(path, 1); return; }
        }
        repositioning = !mob.getSensing().hasLineOfSight(target);
        // Try nearby sectors first, lowering the feet target under a ceiling. No teleport fallback.
        for (double offset : new double[]{0, .65, -.65, 1.3, -1.3, Math.PI}) {
            double a = angle + offset;
            for (double height = 4; height >= .5; height -= .5) {
                Vec3 candidate = new Vec3(target.getX()+Math.cos(a)*8, target.getY()+height,
                        target.getZ()+Math.sin(a)*8);
                if (!safe(candidate) || !clearShotFrom(candidate, target)) continue;
                if (direct(candidate)) {
                    destination = candidate; mob.getNavigation().stop(); return;
                }
                Path path = mob.getNavigation().createPath(BlockPos.containing(candidate), 0);
                if (path != null && path.canReach()) {
                    destination = candidate; mob.getNavigation().moveTo(path, 1); return;
                }
                break; // A blocked sector should change angle before repeating expensive path searches.
            }
        }
        destination = null; mob.getNavigation().stop();
    }
    private void idle() {
        mob.setAggressive(false);
        if (--moveTicks <= 0) {
            moveTicks = 60;
            Vec3 candidate = idleAnchor.add((mob.getRandom().nextDouble()-.5)*6,
                    (mob.getRandom().nextDouble()-.5)*2, (mob.getRandom().nextDouble()-.5)*6);
            destination = safe(candidate) && direct(candidate) ? candidate : null;
            mob.getNavigation().stop();
        }
        if (destination != null) {
            mob.getLookControl().setLookAt(destination.x, destination.y + mob.getEyeHeight(), destination.z);
            mob.getMoveControl().setWantedPosition(destination.x, destination.y, destination.z, .5);
        }
    }
    private void steer() {
        if (destination != null && direct(destination)) {
            mob.getNavigation().stop();
            mob.getMoveControl().setWantedPosition(destination.x, destination.y, destination.z, 1);
        }
    }
    private boolean safe(Vec3 feet) {
        AABB box = mob.getBoundingBox().move(feet.subtract(mob.position()));
        return box.minY >= mob.level().getMinBuildHeight() && box.maxY < mob.level().getMaxBuildHeight()
                && mob.level().getWorldBorder().isWithinBounds(box)
                && mob.level().hasChunksAt(BlockPos.containing(box.minX, box.minY, box.minZ),
                        BlockPos.containing(box.maxX, box.maxY, box.maxZ))
                && mob.level().noCollision(mob, box)
                && mob.level().getBlockStates(box).allMatch(s -> s.getFluidState().isEmpty());
    }
    private boolean direct(Vec3 feet) {
        return mob.level().noCollision(mob, mob.getBoundingBox().expandTowards(feet.subtract(mob.position())));
    }
}
