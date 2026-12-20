package com.freshfish.mathmaster.entity;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Pursuit and action selection for both forms. */
final class FourDuel {
    static final int INACTIVE = 0, WATCH = 1, STRAFE_LEFT = 2, STRAFE_RIGHT = 3, LEAP = 4;
    static final int LEAP_PLANT = 5, LEAP_FORWARD = 6;
    static final int CHASE = 7, CHASE_LEAP = 8;
    static final int BACKSTEP = 9, REPOSITION = 10;
    static final double TARGET_RANGE = 24;
    static final double CLOSE_RANGE = 3.5;
    static final double CHASE_STOP_RANGE = 12;
    private static final double ARMED_NEAR = 5, ARMED_FAR = 7;
    static final int STRAFE_TICKS = 60;
    private static final int WATCH_TICKS = 10;
    private static final int TERRAIN_CHECK_TICKS = 40;
    private static final int PLANT_TICKS = 4;
    private static final int CHASE_COOLDOWN_TICKS = 60 * 20;
    private static final String CHASE_COOLDOWNS_TAG = "MathMasterChaseCooldowns";
    private static final double CHASE_STEP = .14;
    private static final double ARMED_WALK_SCALE = .70;
    private static final double STRAFE_SPEED = .060;
    private static final double BACKSTEP_SPEED = .075;
    private static final double LEAP_SPEED_Y = .34;
    private static final double LEAP_MAX_DISTANCE = 7.8;
    private static final double LEAP_MAX_STEP = 1.06;
    private static final double[] LEAP_RADII = {7.5, 6.5, 5.5, 4.5, 4};
    private static final double[] RETREAT_DISTANCES = {6.5, 5.5, 4.5, 3.5, 2};
    private static final float[] BACK_ANGLES = {0, .52F, -.52F};
    private static final float[] FORWARD_ANGLES = {.68F, -.68F, 1.05F, -1.05F};
    private static final float[] CHASE_ANGLES = {0, .26F, -.26F};

    private final FourEntity owner;
    private final FourRailgun railgun;
    private final FourSummon summon;
    private final FourPortal portal;
    private final FourPlasma plasma;
    private final FourSoulPalm soulPalm;
    private final FourClaw claw;
    private final FourTrident trident;
    private final FourThrust thrust;
    private final FourTempest tempest;
    private final FourVolley volley;
    private final FourParry parry;
    private final FourSwap swap;
    private final FourSlam slam;
    private final FourDisc disc;
    private Player target;
    private int closeTicks;
    private int decisionTicks;
    private int strafeTicks;
    private boolean strafedSinceAttack;
    private double strafeRadius;
    private Vec3 landing;
    private int plantTicks;
    private int flightTicks;
    private int chasePathTicks;
    private int terrainCheckTicks;
    private final int[] chaseCooldowns = new int[2];
    private int pendingChaseSlot = -1;

    FourDuel(FourEntity owner, FourRailgun railgun) {
        this.owner = owner;
        this.railgun = railgun;
        this.summon = new FourSummon(owner);
        this.portal = new FourPortal(owner);
        this.plasma = new FourPlasma(owner);
        this.soulPalm = new FourSoulPalm(owner);
        this.claw = new FourClaw(owner);
        this.trident = new FourTrident(owner);
        this.thrust = new FourThrust(owner);
        this.tempest = new FourTempest(owner);
        this.volley = new FourVolley(owner);
        this.parry = new FourParry(owner);
        this.swap = new FourSwap(owner);
        this.slam = new FourSlam(owner, thrust);
        this.disc = new FourDisc(owner);
    }

    boolean blockParry(DamageSource source) { return parry.block(source); }

    void onCloneDeath(FourCloneEntity clone, Player attacker) { swap.onCloneDeath(clone, attacker); }

    void plasmaDamage(float lost) { plasma.damage(lost); }

    void savePlasma(CompoundTag tag) { plasma.save(tag); }

    void loadPlasma(CompoundTag tag) { plasma.load(tag); }

    void cancelClaw() { claw.cancel(); }

    void stopForTransition() {
        trident.cancel();
        thrust.cancel();
        tempest.cancel();
        volley.cancel();
        disc.cancel();
        parry.cancel();
        clear();
        plasma.end();
    }

    void startTransitionLeap(Player focus) {
        target = focus;
        if (focus == null || !owner.onGround()) return;
        queueRetreat(horizontalAway());
    }

    boolean tickTransitionLeap() {
        int motion = owner.duelMotion();
        if (motion == LEAP_PLANT) return advancePlant(horizontalAway());
        if (leapDirection(motion) != 0) return advanceLeap();
        return !owner.onGround() && !owner.isInLiquid();
    }

    void finishTransitionLeap() {
        stopMoving();
        target = null;
    }

    boolean hasCombatTarget() {
        return BossCombat.valid(owner, target, TARGET_RANGE);
    }

    void tick() {
        summon.tickCooldown();
        plasma.tickTimers();
        if (terrainCheckTicks > 0) terrainCheckTicks--;
        for (int i = 0; i < chaseCooldowns.length; i++) {
            if (chaseCooldowns[i] > 0) chaseCooldowns[i]--;
        }
        if (plasma.active()) {
            if (owner.plasmaStage() == FourPlasma.RETREAT) {
                if (!owner.canDuel() || !BossCombat.valid(owner, target, TARGET_RANGE + 7)) {
                    stopMoving();
                    plasma.end();
                    return;
                }
                int motion = owner.duelMotion();
                if (motion == LEAP_PLANT && advancePlant(horizontalAway())) return;
                if (leapDirection(owner.duelMotion()) != 0 && advanceLeap()) return;
                plasma.afterRetreat();
            } else plasma.tick();
            return;
        }
        portal.tick();
        boolean volleying = volley.tick();
        boolean throwingDisc = disc.tick();
        boolean sweeping = trident.tick();
        boolean dashing = thrust.tick();
        boolean parrying = parry.tick();
        boolean swapping = swap.tick();
        boolean slamming = slam.tick();
        if (tempest.tick() || dashing || sweeping || parrying || swapping || slamming) return;
        Player counterTarget = parry.takeFollowUp();
        if (counterTarget != null && BossCombat.valid(owner, counterTarget, TARGET_RANGE)
                && owner.hasCombatSupport() && owner.hasLineOfSight(counterTarget) && !owner.isPortalHandBusy()
                && owner.railgunFrame() == 0) {
            target = counterTarget;
            stopMoving();
            railgun.start(target);
            return;
        }
        Player swapTarget = swap.takeFollowUp();
        if (BossCombat.valid(owner, swapTarget, TARGET_RANGE)) {
            target = swapTarget;
            if (trySwapFollowUp(target)) return;
        }
        if (owner.isArmedForm() && summon.tick(target)) return;
        if (soulPalm.tick()) return;
        if (claw.tick()) return;
        if (owner.tickAerial()) return;
        if (!volleying && !throwingDisc && swap.tryDeathJump(target)) {
            stopMoving();
            return;
        }
        if (!owner.canPursue()) {
            clear();
            return;
        }
        if (!BossCombat.valid(owner, target, TARGET_RANGE)) {
            if (owner.duelMotion() == REPOSITION) stopMoving();
            target = BossCombat.randomTarget(owner, TARGET_RANGE, owner::hasLineOfSight);
            closeTicks = 0;
            decisionTicks = 0;
            chasePathTicks = 0;
            if (target == null) {
                if (portal.active()) {
                    if (owner.duelMotion() != INACTIVE) stopMoving();
                    if (!owner.isPortalHandBusy()) owner.setDuelMotion(INACTIVE);
                }
                else clear();
                return;
            }
        }
        if (owner.duelMotion() == INACTIVE) {
            if (!owner.hasCombatSupport()) return;
            owner.stopForDuelMotion();
            owner.setDuelMotion(WATCH);
        }

        Vec3 away = horizontalAway();
        double distance = away.length();
        boolean pursuing = owner.distanceToSqr(target) > CHASE_STOP_RANGE * CHASE_STOP_RANGE;
        boolean dueling = owner.canDuel();
        if (dueling) plasma.buildPressure();
        boolean close = distance <= CLOSE_RANGE && Math.abs(owner.getY() - target.getY()) <= 1.25;
        boolean visible = owner.hasLineOfSight(target);
        int motion = owner.duelMotion();
        boolean jumping = leapDirection(motion) != 0 || motion == LEAP_PLANT;
        closeTicks = close && visible && !jumping ? Math.min(60, closeTicks + 1) : 0;
        boolean clapping = !owner.isArmedForm() && summon.tick(target);
        boolean bracing = owner.isRailgunBracing();

        if (!dueling && (motion == LEAP || motion == LEAP_FORWARD
                || (motion == LEAP_PLANT && pendingChaseSlot < 0) || strafeSign(motion) != 0)) {
            stopMoving();
            motion = owner.duelMotion();
        }
        if (leapDirection(motion) != 0 && advanceLeap()) return;
        if (motion == LEAP_PLANT && advancePlant(away)) {
            if (leapDirection(owner.duelMotion()) != 0 && dueling && visible && !clapping && railgun.ready()
                    && owner.getRandom().nextFloat() < .30F) railgun.start(target);
            return;
        }
        if (strafeSign(motion) != 0 && !advanceStrafe(away, distance, visible)) {
            stopMoving();
        }
        if (!continueReposition(dueling, visible)) {
            if (owner.isInLiquid()) updateLiquidMovement(away, distance, dueling);
            else if (!dueling) updateArmedSpacing(away, distance, pursuing);
            else if (close && !pursuing) updateBackstep(away, distance, CLOSE_RANGE + .025);
            else {
                if (owner.duelMotion() == BACKSTEP) stopMoving();
                updateChase(pursuing, away);
            }
            if (!clapping && !bracing && !owner.isPortalHandBusy()) tryReposition(dueling, visible);
        }
        if (volleying || throwingDisc) return;
        if (!bracing && !owner.isPortalHandBusy() && (owner.duelMotion() != CHASE || clapping || owner.getNavigation().isDone())) faceTarget();
        if (clapping) return;
        if (dueling && visible && !bracing && !portal.active() && !jumping && plasma.wantsCast()) {
            beginPlasma(away);
            return;
        }
        if (bracing) {
            if (dueling && owner.hasCombatSupport() && visible) {
                if (owner.railgunFrame() == FourRailgun.FIRE_TICK - 4 && tryCannonLeap(away, distance, pursuing)) return;
                if (canDecide()) {
                    if (close && claw.weight(target, true, portal.active()) > 0
                            && owner.getRandom().nextFloat() < .32F && startClaw(true)) return;
                    if (portal.ready() && owner.getRandom().nextFloat() < (close ? .25F : .45F)) portal.start(target);
                    decisionTicks = WATCH_TICKS;
                }
            }
            return;
        }
        if ((!dueling && owner.isPortalHandBusy()) || !owner.hasCombatSupport() || !canDecide()) return;
        choose(away, distance, visible, close, pursuing, dueling);
    }

    private boolean canDecide() {
        decisionTicks = Math.max(0, decisionTicks - owner.attackCooldownStep());
        return decisionTicks == 0;
    }

    private boolean trySwapFollowUp(Player player) {
        if (!owner.hasLineOfSight(player) || owner.getRandom().nextFloat() >= .8F) return false;
        boolean preferParry = owner.getRandom().nextBoolean();
        return (preferParry && parry.start(player)) || trident.start(player) || (!preferParry && parry.start(player));
    }

    private void beginPlasma(Vec3 away) {
        if (queueRetreat(away)) {
            plasma.start(target);
            return;
        }
        stopMoving();
        plasma.start(target);
        plasma.afterRetreat();
    }

    private boolean queueRetreat(Vec3 away) {
        var heights = leapHeights();
        return !heights.isEmpty() && queueLeap(findLanding(owner.position(), outward(away), RETREAT_DISTANCES,
                BACK_ANGLES, heights, LEAP_MAX_DISTANCE), -1);
    }

    private void choose(Vec3 away, double distance, boolean visible, boolean close, boolean pursuing, boolean dueling) {
        var exchange = dueling ? null : swap.select(target);
        float swapWeight = exchange == null ? 0 : exchange.provoked() ? 12F : 3.5F;
        float armedSummon = !dueling && visible && summon.armedReady() ? 5F : 0;
        float slamWeight = !dueling && visible ? slam.weight(target) : 0;
        float parryWeight = !dueling && visible ? parry.weight(target) : 0;
        float tridentWeight = !dueling && visible ? trident.weight(target) : 0;
        float thrustWeight = !dueling && visible ? thrust.weight(target) : 0;
        float tempestWeight = !dueling && visible ? tempest.weight(target) : 0;
        float volleyWeight = !dueling && visible ? volley.weight(target) : 0;
        float discWeight = !dueling && visible ? disc.weight(target) : 0;
        float leap = dueling && visible && close && owner.onGround() ? retreatWeight(closeTicks) : 0;
        float cannon = visible && railgun.ready() && (dueling || !owner.isPortalHandBusy())
                ? (close ? 3F : distance <= 9 ? 5F : 2.5F) : 0;
        float clones = dueling && visible && !portal.active() && summon.ready() ? (close ? 1.2F : distance <= 12 ? 3F : 1.5F) : 0;
        float strafe = dueling && !pursuing && visible && !strafedSinceAttack && owner.duelMotion() != REPOSITION
                && distance >= 4 && distance <= 7.5 ? 4F : 0;
        int chaseSlot = pursuing && visible && owner.onGround() ? readyChaseSlot() : -1;
        float chase = chaseSlot < 0 ? 0 : distance >= 18 ? 6F : 3F;
        float aerial = dueling && visible && !portal.active() && railgun.ready()
                && FourAerial.canLaunchAt(owner.distanceToSqr(target), closeTicks) ? (close ? 2F : 3F) : 0;
        float gate = visible && portal.ready() ? (close ? 2F : 3.5F) : 0;
        float palm = dueling && visible && close ? soulPalm.weight(target) : 0;
        float grip = dueling && visible ? claw.weight(target, false, portal.active()) : 0;
        float roll = owner.getRandom().nextFloat()
                * (3F + swapWeight + armedSummon + slamWeight + parryWeight + volleyWeight + discWeight + tempestWeight
                + thrustWeight + tridentWeight + palm + grip
                + leap + cannon + clones + strafe + chase + aerial + gate);
        if (roll < swapWeight) {
            if (swap.start(exchange)) stopMoving();
            else decisionTicks = WATCH_TICKS;
            return;
        }
        roll -= swapWeight;
        if (roll < armedSummon) {
            if (summon.startArmed()) stopMoving();
            else decisionTicks = WATCH_TICKS;
            return;
        }
        roll -= armedSummon;
        if (roll < slamWeight) {
            if (slam.start(target)) stopMoving();
            else decisionTicks = WATCH_TICKS;
            return;
        }
        roll -= slamWeight;
        if (roll < parryWeight) {
            if (parry.start(target)) stopMoving();
            else decisionTicks = WATCH_TICKS;
            return;
        }
        roll -= parryWeight;
        if (roll < volleyWeight) {
            if (!volley.start(target)) decisionTicks = WATCH_TICKS;
            return;
        }
        roll -= volleyWeight;
        if (roll < discWeight) {
            if (!disc.start(target)) decisionTicks = WATCH_TICKS;
            return;
        }
        roll -= discWeight;
        if (roll < tempestWeight) {
            if (tempest.start(target)) stopMoving();
            else decisionTicks = WATCH_TICKS;
            return;
        }
        roll -= tempestWeight;
        if (roll < thrustWeight) {
            if (thrust.start(target)) stopMoving();
            else decisionTicks = WATCH_TICKS;
            return;
        }
        roll -= thrustWeight;
        if (roll < tridentWeight) {
            if (trident.start(target)) stopMoving();
            else decisionTicks = WATCH_TICKS;
            return;
        }
        roll -= tridentWeight;
        if (roll < palm) {
            if (soulPalm.start(target)) {
                stopMoving();
                strafedSinceAttack = false;
            } else decisionTicks = WATCH_TICKS;
            return;
        }
        roll -= palm;
        if (roll < grip) {
            if (!startClaw(false)) decisionTicks = WATCH_TICKS;
            return;
        }
        roll -= grip;
        if (roll < leap) {
            if (beginLeap(away)) return;
        } else if (roll < leap + cannon) {
            strafedSinceAttack = strafeSign(owner.duelMotion()) != 0;
            railgun.start(target);
            return;
        } else if (roll < leap + cannon + clones) {
            strafedSinceAttack = strafeSign(owner.duelMotion()) != 0;
            summon.start();
            return;
        } else if (roll < leap + cannon + clones + strafe) {
            if (beginStrafe(away, distance)) return;
        } else if (roll < leap + cannon + clones + strafe + chase) {
            if (beginChaseLeap(away, chaseSlot)) return;
        } else if (roll < leap + cannon + clones + strafe + chase + aerial) {
            if (owner.startAerial(target, closeTicks)) {
                stopMoving();
                closeTicks = 0;
                strafedSinceAttack = false;
                return;
            }
        } else if (roll < leap + cannon + clones + strafe + chase + aerial + gate) {
            if (portal.start(target)) {
                strafedSinceAttack = false;
                return;
            }
        }
        decisionTicks = WATCH_TICKS;
    }

    private boolean startClaw(boolean rightBusy) {
        if (!claw.start(target, rightBusy, portal.active())) return false;
        stopMoving();
        strafedSinceAttack = false;
        return true;
    }

    private boolean tryCannonLeap(Vec3 away, double distance, boolean pursuing) {
        if (!owner.onGround()) return false;
        if (pursuing) {
            int slot = readyChaseSlot();
            return slot >= 0 && owner.getRandom().nextFloat() < .55F && beginChaseLeap(away, slot);
        }
        return distance <= 9 && owner.getRandom().nextFloat() < (distance <= CLOSE_RANGE ? .65F : .38F)
                && beginLeap(away);
    }

    static float retreatWeight(int closeTicks) {
        if (closeTicks <= 0) return 0;
        float build = Math.clamp((closeTicks - 20) / 30F, 0F, 1F);
        return .018F + 8F * build * build;
    }

    private Vec3 horizontalAway() {
        return new Vec3(owner.getX() - target.getX(), 0, owner.getZ() - target.getZ());
    }

    private void faceTarget() {
        Vec3 toward = target.position().subtract(owner.position());
        float heading = (float) Math.toDegrees(Math.atan2(-toward.x, toward.z));
        float yaw = Mth.approachDegrees(owner.getYRot(), heading, 12F);
        owner.setYRot(yaw);
        owner.setYBodyRot(yaw);
        owner.setYHeadRot(yaw);
        owner.setXRot(Mth.approachDegrees(owner.getXRot(), 0, 5F));
    }

    static int strafeSign(int motion) {
        return motion == STRAFE_LEFT ? 1 : motion == STRAFE_RIGHT ? -1 : 0;
    }

    static int leapDirection(int motion) {
        return motion == LEAP_FORWARD || motion == CHASE_LEAP ? 1 : motion == LEAP ? -1 : 0;
    }

    static boolean isWalking(int motion) {
        return motion == CHASE || motion == BACKSTEP || motion == REPOSITION || strafeSign(motion) != 0;
    }

    private boolean continueReposition(boolean dueling, boolean visible) {
        if (owner.duelMotion() != REPOSITION) return false;
        if (!owner.isInLiquid() && visible && terrainCheckTicks > 0 && !owner.getNavigation().isDone()
                && inStandingRange(owner.position(), dueling)) return true;
        stopMoving();
        return false;
    }

    private void tryReposition(boolean dueling, boolean visible) {
        if (!visible || !owner.onGround() || owner.isInLiquid() || owner.duelMotion() != WATCH
                || terrainCheckTicks > 0 || !inStandingRange(owner.position(), dueling)) return;
        terrainCheckTicks = TERRAIN_CHECK_TICKS;
        Vec3 aim = target.getEyePosition();
        var path = FourTerrain.pathToBetterGround(owner, pos -> {
            Vec3 feet = Vec3.atBottomCenterOf(pos);
            return inStandingRange(feet, dueling)
                    && FourRailgunPath.straightEnd(owner, feet.add(0, owner.getEyeHeight(), 0), aim).distanceToSqr(aim) < .01;
        });
        if (path == null || !owner.getNavigation().moveTo(path, walkScale())) return;
        owner.startChaseWalk();
        owner.setDuelMotion(REPOSITION);
    }

    private boolean inStandingRange(Vec3 feet, boolean dueling) {
        Vec3 difference = feet.subtract(target.position());
        double distance = difference.horizontalDistance();
        return Math.abs(difference.y) <= 1.25 && distance >= (dueling ? CLOSE_RANGE : ARMED_NEAR - .15)
                && distance <= (dueling ? CHASE_STOP_RANGE : ARMED_FAR + .15);
    }

    private void updateLiquidMovement(Vec3 away, double distance, boolean dueling) {
        if (chasePathTicks != 0 || !owner.getNavigation().isDone()) {
            owner.stopChaseWalk();
            chasePathTicks = 0;
        }
        int motion = owner.duelMotion();
        double near = dueling ? CLOSE_RANGE : ARMED_NEAR;
        double far = dueling ? CHASE_STOP_RANGE : ARMED_FAR;
        double heightError = target.getY() - owner.getY();
        double rise = Math.abs(heightError) < .12 ? 0 : Math.clamp(heightError * .22, -.19, .23);
        Vec3 horizontal = Vec3.ZERO;
        if (strafeSign(motion) != 0) {
            horizontal = owner.getDeltaMovement().multiply(1, 0, 1);
        } else if (distance > far || (heightError > 1.25 && distance > near)) {
            motion = CHASE;
            horizontal = away.normalize().scale(-.20 * walkScale());
        } else if (distance < near && Math.abs(heightError) < 1.25) {
            motion = BACKSTEP;
            horizontal = outward(away).scale(Math.min(.12 * walkScale(), near + .04 - distance));
        } else {
            motion = rise != 0 ? CHASE : WATCH;
        }
        owner.setDuelMotion(motion);
        Vec3 step = horizontal.add(0, rise, 0);
        AABB body = owner.getBoundingBox();
        if (!clear(body.expandTowards(step))) {
            // A wall on one axis should not prevent swimming along a neighboring clear axis.
            step = new Vec3(clear(body.expandTowards(horizontal.x, 0, 0)) ? horizontal.x : 0,
                    clear(body.expandTowards(0, rise, 0)) ? rise : 0,
                    clear(body.expandTowards(0, 0, horizontal.z)) ? horizontal.z : 0);
        }
        owner.setDeltaMovement(step);
    }

    private void updateArmedSpacing(Vec3 away, double distance, boolean pursuing) {
        boolean sameLevel = Math.abs(owner.getY() - target.getY()) <= 1.25;
        int motion = owner.duelMotion();
        double retreatTo = motion == BACKSTEP ? ARMED_NEAR + .149 : ARMED_NEAR;
        if (sameLevel && distance < retreatTo) {
            if (motion == CHASE) stopMoving();
            updateBackstep(away, distance, ARMED_NEAR + .15);
            return;
        }
        if (motion == BACKSTEP) stopMoving();
        double approachTo = motion == CHASE ? ARMED_FAR - .149 : ARMED_FAR;
        boolean approach = sameLevel ? distance > approachTo : owner.distanceToSqr(target) > ARMED_FAR * ARMED_FAR;
        if (approach && sameLevel && !pursuing && owner.onGround()) {
            double stepLength = Math.min(.105 * ARMED_WALK_SCALE, distance - (ARMED_FAR - .15));
            Vec3 step = away.scale(-stepLength / distance);
            if (canStep(step)) {
                if (motion == CHASE && chasePathTicks > 0) owner.stopChaseWalk();
                chasePathTicks = 0;
                owner.setDuelMotion(CHASE);
                setHorizontal(step);
                return;
            }
        }
        updateChase(approach, away);
    }

    private void updateBackstep(Vec3 away, double distance, double retreatTo) {
        double speed = BACKSTEP_SPEED * walkScale();
        Vec3 step = outward(away).scale(Math.min(speed, retreatTo - distance));
        if (!owner.onGround() || !canStep(step)) {
            if (owner.duelMotion() == BACKSTEP) stopMoving();
            return;
        }
        if (owner.duelMotion() == CHASE) owner.stopChaseWalk();
        owner.setDuelMotion(BACKSTEP);
        setHorizontal(step);
    }

    private void updateChase(boolean pursuing, Vec3 away) {
        if (!pursuing) {
            if (owner.duelMotion() == CHASE) stopMoving();
            return;
        }
        if (owner.duelMotion() != CHASE) {
            owner.setDuelMotion(CHASE);
            chasePathTicks = 0;
        }
        if (--chasePathTicks <= 0) {
            owner.startChaseWalk();
            owner.getNavigation().moveTo(target, walkScale());
            chasePathTicks = WATCH_TICKS;
        }
        // Ground navigation can reject a passage that fits the actual hitbox.
        if (owner.getNavigation().isDone() && owner.onGround()) {
            Vec3 step = away.normalize().scale(-CHASE_STEP * walkScale());
            setHorizontal(canStep(step) ? step : Vec3.ZERO);
        }
    }

    private double walkScale() { return owner.isArmedForm() ? ARMED_WALK_SCALE : 1; }

    private int readyChaseSlot() {
        for (int i = 0; i < chaseCooldowns.length; i++) {
            if (chaseCooldowns[i] == 0) return i;
        }
        return -1;
    }

    void saveChaseCooldowns(CompoundTag tag) {
        if (chaseCooldowns[0] > 0 || chaseCooldowns[1] > 0) tag.putIntArray(CHASE_COOLDOWNS_TAG, chaseCooldowns.clone());
    }

    void loadChaseCooldowns(CompoundTag tag) {
        int[] saved = tag.getIntArray(CHASE_COOLDOWNS_TAG);
        for (int i = 0; i < chaseCooldowns.length; i++) {
            chaseCooldowns[i] = i < saved.length ? Math.clamp(saved[i], 0, CHASE_COOLDOWN_TICKS) : 0;
        }
    }

    private boolean beginStrafe(Vec3 away, double distance) {
        strafeRadius = Math.clamp(distance, 4.5, 6.5);
        int first = owner.getRandom().nextBoolean() ? 1 : -1;
        if (!owner.isInLiquid()) {
            Vec3 chosenSide = strafeStep(away, distance, first).normalize();
            Vec3 otherSide = strafeStep(away, distance, -first).normalize();
            if (FourTerrain.score(owner, owner.position().add(otherSide))
                    > FourTerrain.score(owner, owner.position().add(chosenSide))) first = -first;
        }
        for (int sign : new int[]{first, -first}) {
            Vec3 step = strafeStep(away, distance, sign);
            if (!canStep(step)) continue;
            owner.setDuelMotion(sign > 0 ? STRAFE_LEFT : STRAFE_RIGHT);
            strafedSinceAttack = true;
            strafeTicks = STRAFE_TICKS;
            decisionTicks = WATCH_TICKS;
            setHorizontal(step);
            return true;
        }
        return false;
    }

    private boolean advanceStrafe(Vec3 away, double distance, boolean visible) {
        if (--strafeTicks <= 0 || !visible || !owner.hasCombatSupport() || distance < 3.25 || distance > 9) return false;
        Vec3 step = strafeStep(away, distance, strafeSign(owner.duelMotion()));
        if (!canStep(step)) return false;
        setHorizontal(step);
        return true;
    }

    private Vec3 strafeStep(Vec3 away, double distance, int sign) {
        Vec3 radial = away.scale(1 / distance);
        Vec3 tangent = new Vec3(-radial.z, 0, radial.x).scale(STRAFE_SPEED * sign);
        return tangent.add(radial.scale(Math.clamp((strafeRadius - distance) * .030, -.028, .028)));
    }

    private boolean canStep(Vec3 step) {
        AABB box = owner.getBoundingBox();
        return clear(box.expandTowards(step)) && (owner.isInLiquid() || supported(box.move(step)));
    }

    private boolean beginLeap(Vec3 away) {
        List<Double> heights = leapHeights();
        if (heights.isEmpty()) return false;
        Vec3 outward = outward(away);
        Vec3 center = new Vec3(target.getX(), owner.getY(), target.getZ());
        boolean preferForward = owner.getRandom().nextFloat() < .30F;
        Vec3 forward = findLanding(owner.position(), outward.scale(-1), LEAP_RADII, FORWARD_ANGLES, heights, LEAP_MAX_DISTANCE);
        Vec3 back = findLanding(center, outward, LEAP_RADII, BACK_ANGLES, heights, LEAP_MAX_DISTANCE);
        if (back == null) return queueLeap(forward, -1);
        if (forward == null) return queueLeap(back, -1);
        int forwardScore = FourTerrain.score(owner, forward);
        int backScore = FourTerrain.score(owner, back);
        return queueLeap(forwardScore > backScore || (forwardScore == backScore && preferForward) ? forward : back, -1);
    }

    private boolean beginChaseLeap(Vec3 away, int slot) {
        double distance = away.horizontalDistance();
        if (distance < 5) return false;
        List<Double> heights = leapHeights();
        if (heights.isEmpty()) return false;
        Vec3 forward = away.normalize().scale(-1);
        return queueLeap(findLanding(owner.position(), forward, LEAP_RADII, CHASE_ANGLES, heights, distance - 1), slot);
    }

    private boolean queueLeap(Vec3 end, int chaseSlot) {
        if (end == null) return false;
        if (owner.duelMotion() == CHASE || owner.duelMotion() == REPOSITION) owner.stopChaseWalk();
        landing = end;
        pendingChaseSlot = chaseSlot;
        owner.setDuelMotion(LEAP_PLANT);
        setHorizontal(Vec3.ZERO);
        plantTicks = chaseSlot >= 0 ? 2 : PLANT_TICKS;
        closeTicks = 0;
        strafedSinceAttack = false;
        return true;
    }

    private Vec3 findLanding(Vec3 center, Vec3 direction, double[] radii, float[] angles, List<Double> heights, double radiusLimit) {
        Vec3 best = null;
        int bestScore = -1;
        for (double radius : radii) {
            if (radius > radiusLimit) continue;
            for (float angle : angles) {
                Vec3 end = center.add(direction.yRot(angle).scale(radius));
                Vec3 travel = end.subtract(owner.position());
                double length = travel.lengthSqr();
                if (length < 1 || length > LEAP_MAX_DISTANCE * LEAP_MAX_DISTANCE
                        || travel.horizontalDistance() > (heights.size() - 1) * LEAP_MAX_STEP
                        || !clearsPlayer(travel, horizontalAway())) continue;
                int score = FourTerrain.score(owner, end);
                if (score > bestScore && clearLeap(travel, heights)) {
                    best = end;
                    bestScore = score;
                }
            }
        }
        return best;
    }

    private Vec3 outward(Vec3 away) {
        return away.lengthSqr() < .001 ? Vec3.directionFromRotation(0, owner.getYRot()).scale(-1) : away.normalize();
    }

    private boolean clearsPlayer(Vec3 travel, Vec3 away) {
        double toward = -away.dot(travel);
        if (toward <= 0) return true;
        double t = Math.clamp(toward / travel.horizontalDistanceSqr(), 0, 1);
        return away.add(travel.scale(t)).horizontalDistanceSqr() >= .85 * .85;
    }

    private boolean advancePlant(Vec3 away) {
        if (!owner.isRailgunBracing() && !owner.isPortalHandBusy()) faceTarget();
        if (--plantTicks > 0) return true;
        var heights = leapHeights();
        Vec3 travel = landing.subtract(owner.position());
        // Recheck the arc after the right-foot plant. The player or a block can move into it.
        boolean chase = pendingChaseSlot >= 0;
        if (!owner.onGround() || heights.isEmpty() || !clearsPlayer(travel, away) || !clearLeap(travel, heights)
                || (chase && (owner.distanceToSqr(target) <= CHASE_STOP_RANGE * CHASE_STOP_RANGE
                || travel.dot(away) >= 0))) {
            stopMoving();
            decisionTicks = WATCH_TICKS;
            return false;
        }
        flightTicks = heights.size() - 1;
        if (chase) {
            chaseCooldowns[pendingChaseSlot] = CHASE_COOLDOWN_TICKS;
            pendingChaseSlot = -1;
        }
        owner.setDuelMotion(chase ? CHASE_LEAP : travel.dot(outward(away)) < 0 ? LEAP_FORWARD : LEAP);
        var surface = owner.level().getBlockState(owner.getOnPos());
        owner.playSound(surface.getSoundType().getStepSound(), .36F, .84F);
        Vec3 velocity = travel.scale(1D / flightTicks);
        owner.setDeltaMovement(velocity.x, LEAP_SPEED_Y, velocity.z);
        owner.hasImpulse = true;
        return true;
    }

    private List<Double> leapHeights() {
        double gravity = owner.getGravity();
        if (!owner.onGround() || gravity <= 0 || owner.hasEffect(MobEffects.LEVITATION) || owner.hasEffect(MobEffects.SLOW_FALLING)) {
            return List.of();
        }
        var heights = new ArrayList<Double>();
        heights.add(0D);
        double height = 0, velocity = LEAP_SPEED_Y;
        for (int tick = 1; tick <= 18; tick++) {
            height += velocity;
            heights.add(Math.max(0, height));
            if (height <= 0) return heights;
            velocity = (velocity - gravity) * .98F;
        }
        return List.of();
    }

    private boolean clearLeap(Vec3 travel, List<Double> heights) {
        AABB origin = owner.getBoundingBox();
        Vec3 previous = Vec3.ZERO;
        for (int i = 1; i < heights.size(); i++) {
            Vec3 next = travel.scale(i / (double) (heights.size() - 1)).add(0, heights.get(i), 0);
            if (!clear(origin.move(previous).expandTowards(next.subtract(previous)))) return false;
            previous = next;
        }
        return supported(origin.move(travel));
    }

    private boolean advanceLeap() {
        if (owner.onGround()) {
            stopMoving();
            decisionTicks = 0;
            return false;
        }
        if (--flightTicks <= 0) {
            setHorizontal(Vec3.ZERO);
            return true;
        }
        Vec3 step = new Vec3(landing.x - owner.getX(), 0, landing.z - owner.getZ()).scale(1D / flightTicks);
        // The arena can change after takeoff. Native vertical motion still finishes the jump.
        AABB swept = owner.getBoundingBox().expandTowards(step);
        if (step.lengthSqr() > LEAP_MAX_STEP * LEAP_MAX_STEP || !clear(swept)) {
            flightTicks = 0;
            step = Vec3.ZERO;
        }
        setHorizontal(step);
        return true;
    }

    private boolean clear(AABB box) {
        return loaded(box) && owner.level().getWorldBorder().isWithinBounds(box) && owner.level().noCollision(owner, box);
    }

    private boolean supported(AABB box) {
        AABB below = box.move(0, -.08, 0);
        return loaded(below) && owner.level().getBlockCollisions(owner, below).iterator().hasNext();
    }

    private boolean loaded(AABB box) {
        return owner.level().hasChunksAt(BlockPos.containing(box.minX, box.minY, box.minZ),
                BlockPos.containing(box.maxX, box.maxY, box.maxZ));
    }

    private void setHorizontal(Vec3 step) {
        owner.setDeltaMovement(step.x, owner.getDeltaMovement().y, step.z);
    }

    private void stopMoving() {
        if (owner.duelMotion() == CHASE || owner.duelMotion() == REPOSITION) owner.stopChaseWalk();
        setHorizontal(Vec3.ZERO);
        landing = null;
        pendingChaseSlot = -1;
        owner.setDuelMotion(WATCH);
    }

    void clear() {
        claw.cancel();
        soulPalm.cancel();
        summon.cancel();
        swap.cancel();
        slam.cancel();
        disc.cancelCast();
        portal.cancel();
        int motion = owner.duelMotion();
        if (motion != INACTIVE) stopMoving();
        if (motion != INACTIVE) owner.setDuelMotion(INACTIVE);
        target = null;
        landing = null;
        closeTicks = 0;
        decisionTicks = 0;
        chasePathTicks = 0;
        strafedSinceAttack = false;
    }
}
