package com.freshfish.mathmaster.entity;

import java.util.EnumSet;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.phys.Vec3;

/**
 * Server-only observations for the current opponent. Skills own their cooldowns,
 * random draws and item swaps. Comparing the same offers never rolls again.
 */
final class SteveCombatTactics {
    enum Action { CHASE, ROD, PEARL, VOLLEY, SWIFTNESS }

    private LivingEntity opponent;
    private int sampledAt;
    private Vec3 previous;
    private Vec3 motion = Vec3.ZERO;
    private Vec3 trend = Vec3.ZERO;
    private int shieldTicks;
    private int pressureUntil;
    private int missedUntil;
    private double retreat;
    private double strafe;
    private boolean consuming;
    private int sightTicks;
    private int lastSwing;
    private int lastHit;
    private int earlySwingUntil;
    private int repeatedSwingUntil;
    private int repeatedHitUntil;
    private int shieldHabitUntil;
    private int sideUntil;
    private int sideBias;
    private boolean swinging;
    private boolean facing;
    private Action lastAction;
    private int repeatUntil;

    void reset() {
        opponent = null;
        sampledAt = 0;
        previous = null;
        motion = trend = Vec3.ZERO;
        shieldTicks = pressureUntil = missedUntil = 0;
        retreat = strafe = 0;
        consuming = false;
        sightTicks = earlySwingUntil = repeatedSwingUntil = repeatedHitUntil = shieldHabitUntil = 0;
        lastSwing = lastHit = -1000;
        sideUntil = sideBias = repeatUntil = 0;
        swinging = facing = false;
        lastAction = null;
    }

    void observe(SteveEntity steve, LivingEntity target, boolean visible) {
        int now = steve.tickCount;
        if (opponent != target || sampledAt != now - 1) {
            reset();
            opponent = target;
        }
        sampledAt = now;
        // Forest sense gives a position to pursue. Reading a dodge or an item
        // requires sight, and the first sample after cover has no velocity.
        Vec3 current = visible ? target.position() : null;
        motion = previous != null && current != null ? current.subtract(previous) : Vec3.ZERO;
        previous = current;
        if (!visible || motion.horizontalDistanceSqr() > 1) {
            motion = trend = Vec3.ZERO;
        } else {
            trend = trend.lerp(motion, .4);
        }
        Vec3 forward = target.position().subtract(steve.position()).multiply(1, 0, 1).normalize();
        retreat = trend.dot(forward);
        strafe = Math.abs(trend.z * forward.x - trend.x * forward.z);
        shieldTicks = visible && target.isBlocking() ? Math.min(20, shieldTicks + 1) : 0;
        UseAnim use = visible && target.isUsingItem() ? target.getUseItem().getUseAnimation() : UseAnim.NONE;
        consuming = use == UseAnim.EAT || use == UseAnim.DRINK;
        sightTicks = visible ? sightTicks + 1 : 0;
        facing = visible && target.getLookAngle().dot(forward) < -.62;
        if (shieldTicks >= 10) {
            shieldHabitUntil = now + 100;
        }
        if (now >= sideUntil) sideBias = 0;
        if (strafe >= .095) {
            int side = trend.z * forward.x > trend.x * forward.z ? 1 : -1;
            sideBias = Math.clamp(sideBias + side, -10, 10);
            sideUntil = now + 80;
        }
        // Only react to the visible start of a front-facing main-hand swing.
        // A late hit cancels the read. Mining or baiting can still fool Steve.
        boolean swing = visible && target.swinging && target.swingingArm == InteractionHand.MAIN_HAND;
        if (swing && !swinging && facing && sightTicks > 1 && steve.distanceToSqr(target) < 25) {
            lastSwing = now;
            if (!steve.isWithinMeleeAttackRange(target)) {
                if (now < earlySwingUntil) repeatedSwingUntil = now + 100;
                earlySwingUntil = now + 100;
            }
        }
        if (!visible) lastSwing = -1000;
        swinging = swing;
    }

    Vec3 motion() {
        return motion;
    }

    Vec3 trend() {
        return trend;
    }

    void recordPressure(LivingEntity attacker, int now) {
        if (attacker == opponent) {
            if (now - lastHit <= 32) repeatedHitUntil = now + 32;
            lastHit = now;
            pressureUntil = now + 20;
        }
    }

    void recordContact(LivingEntity target, int now, boolean damaged) {
        if (target == opponent) {
            missedUntil = damaged ? 0 : now + 30;
        }
    }

    boolean commitToDouble() {
        // Do not commit to a second long swing after losing a retreating
        // opponent. A held shield still goes through the usual axe draw.
        return sampledAt >= missedUntil || retreat < .10 || shieldTicks > 0;
    }

    boolean readSwing(int since) {
        return lastSwing >= since && lastHit < lastSwing - 1 && sampledAt - lastSwing >= 4
                && sampledAt - lastSwing <= 11;
    }

    boolean underPressure() {
        return sampledAt < repeatedHitUntil && sampledAt - lastHit >= 4;
    }

    boolean recoveringFromMiss() {
        return sampledAt < missedUntil;
    }

    int learnedSide() {
        return Math.abs(sideBias) >= 5 ? Integer.signum(sideBias) : 0;
    }

    boolean watching() {
        return facing && sightTicks >= 4;
    }

    boolean guarding() {
        return shieldTicks >= 4;
    }

    boolean oftenGuards() {
        return sampledAt < shieldHabitUntil;
    }

    boolean oftenSwingsEarly() {
        return sampledAt < repeatedSwingUntil;
    }

    boolean withdrawing() {
        return retreat > .09;
    }

    boolean consuming() {
        return consuming;
    }

    boolean canLineUpJump() {
        // Check a launch corridor at most four times per second, after a visible approach.
        return sightTicks >= 4 && (sightTicks - 4) % 5 == 0 && retreat >= -.12;
    }

    boolean wantsPiston(boolean close, boolean needsSpace) {
        if (sightTicks < 4) return false;
        if (close) return needsSpace || underPressure();
        return needsSpace || consuming || withdrawing() || recoveringFromMiss()
                || sightTicks >= 12 && !guarding() && strafe < .10 && retreat >= -.06;
    }

    void committed(Action choice) {
        lastAction = choice;
        repeatUntil = sampledAt + 120;
    }

    private int repetition(Action choice) {
        if (sampledAt >= repeatUntil) return 0;
        // Don't burn another gap closer immediately after the previous approach.
        boolean approach = choice == Action.ROD || choice == Action.PEARL;
        return lastAction == choice || approach && (lastAction == Action.ROD || lastAction == Action.PEARL) ? 15 : 0;
    }

    Action choose(SteveEntity steve, boolean blocked, EnumSet<Action> offers) {
        if (offers.isEmpty() || opponent == null) {
            return Action.CHASE;
        }
        double height = Math.abs(opponent.getY() - steve.getY());
        boolean closing = retreat < -.12;
        boolean guarded = shieldTicks >= 5;
        boolean pressed = sampledAt < pressureUntil || steve.getHealth() < steve.getMaxHealth() * .35F;

        // A clear run at an approaching player beats a stationary windup.
        // Scores rank eligible actions only, never change costs or hit chances.
        int best = blocked ? 0 : closing ? 65 : 35;
        Action choice = Action.CHASE;
        if (offers.contains(Action.ROD)) {
            int pull = 55 - repetition(Action.ROD) + (consuming ? 24 : 0) + (blocked ? 15 : 0)
                    - (strafe > .16 ? 30 : 0) - (pressed && closing ? 18 : 0);
            if (pull > best) {
                best = pull;
                choice = Action.ROD;
            }
        }
        if (offers.contains(Action.VOLLEY)) {
            int suppress = 52 - repetition(Action.VOLLEY) + (height >= 3 ? 12 : 0) + (consuming ? 25 : 0)
                    + (pressed ? 10 : 0) - (guarded ? 20 : 0);
            if (suppress > best) {
                best = suppress;
                choice = Action.VOLLEY;
            }
        }
        if (offers.contains(Action.PEARL)) {
            int intercept = (blocked ? 90 : 58) - repetition(Action.PEARL) + (retreat > .10 || guarded ? 16 : 0)
                    - (pressed && !blocked ? 12 : 0);
            if (intercept > best) {
                best = intercept;
                choice = Action.PEARL;
            }
        }
        if (offers.contains(Action.SWIFTNESS)) {
            int chase = 44 - repetition(Action.SWIFTNESS) + (retreat > .10 || guarded ? 16 : 0) - (pressed || consuming ? 13 : 0);
            if (chase > best) {
                choice = Action.SWIFTNESS;
            }
        }
        return choice;
    }
}
