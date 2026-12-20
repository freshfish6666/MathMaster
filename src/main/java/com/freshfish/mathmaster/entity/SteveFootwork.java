package com.freshfish.mathmaster.entity;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Short, grounded moves. They never start a sword timer or inflict a hit. */
public final class SteveFootwork {
    public enum Move {
        NONE(0), PROBE(6), FEINT(7), SIDESTEP(9), RETREAT(10), RUSH(7);

        private final int duration;

        Move(int duration) {
            this.duration = duration;
        }

        public int duration() {
            return duration;
        }
    }

    private final SteveEntity steve;
    private final SteveCombatTactics tactics;
    private LivingEntity opponent;
    private int started;
    private int nextDecision;
    private int nextFeint;
    private int lastSide;
    private int nextReversal;
    private Vec3 direction = Vec3.ZERO;

    SteveFootwork(SteveEntity steve, SteveCombatTactics tactics) {
        this.steve = steve;
        this.tactics = tactics;
    }

    boolean active() {
        return opponent != null;
    }

    void stop() {
        if (active()) {
            opponent = null;
            steve.markFootwork(Move.NONE, 0);
        }
    }

    void reset() {
        stop();
        nextDecision = nextFeint = nextReversal = lastSide = 0;
    }

    private boolean grounded() {
        return steve.hasThrowSupport() && !steve.isPassenger() && !steve.isInLiquid()
                && !steve.onClimbable() && !steve.isUsingItem() && steve.getMainHandItem().is(ItemTags.SWORDS)
                && steve.getDeltaMovement().y <= .04 && steve.getDeltaMovement().horizontalDistanceSqr() < .36 * .36;
    }

    boolean tick(LivingEntity target, boolean visible, boolean needsSpace) {
        if (!visible || !grounded() || Math.abs(steve.getY() - target.getY()) > .85) {
            stop();
            return false;
        }
        double gap = target.position().subtract(steve.position()).horizontalDistance();
        if (active()) {
            if (opponent != target || gap > 5.75) {
                stop();
                return false;
            }
            steve.turnToward(target);
            Move move = steve.footworkMove();
            int age = steve.tickCount - started;
            if (move == Move.RUSH && steve.isWithinMeleeAttackRange(target)) {
                stop();
                return false;
            }
            if (age < move.duration()) return true;
            stop();
            // A tell can lead to one response. A response always yields to normal combat.
            if (move != Move.PROBE && move != Move.FEINT) return false;
            if (tactics.guarding()) return sidestep(target);
            if (tactics.readSwing(started - 1) && gap < 2.65) return begin(target, Move.RETREAT, 0);
            if (gap > 2.65 && gap < 4.45) return begin(target, Move.RUSH, 0);
            return false;
        }

        int now = steve.tickCount;
        if (now < nextDecision || gap > 4.45 || gap < .75 || steve.hurtTime > 6) return false;
        if ((needsSpace && gap < 3.25) || (tactics.underPressure() && gap < 2.8)) {
            nextDecision = now + 8;
            return begin(target, Move.RETREAT, 0);
        }
        if (!tactics.watching() || tactics.consuming()) return false;
        if (tactics.guarding() || tactics.recoveringFromMiss() && gap < 2.9) {
            nextDecision = now + 6;
            return sidestep(target);
        }
        if (gap < 2.65 || gap > 3.95) return false;
        nextDecision = now + 6;
        if (tactics.readSwing(now - 11) || tactics.withdrawing()) return begin(target, Move.RUSH, 0);
        float chance = steve.isPhaseTwo() ? .48F : .34F;
        if (tactics.oftenSwingsEarly()) chance += .28F;
        if (steve.getRandom().nextFloat() >= chance) return false;
        if (tactics.oftenGuards() || tactics.learnedSide() != 0) return sidestep(target);
        Move tell = now >= nextFeint && (tactics.oftenSwingsEarly() || steve.getRandom().nextBoolean())
                ? Move.FEINT : Move.PROBE;
        return begin(target, tell, 0);
    }

    private boolean sidestep(LivingEntity target) {
        int side = tactics.learnedSide();
        if (side == 0) side = lastSide == 0 ? (steve.getRandom().nextBoolean() ? 1 : -1) : -lastSide;
        return begin(target, Move.SIDESTEP, side) || begin(target, Move.SIDESTEP, -side);
    }

    private Vec3 heading(LivingEntity target, Move move, int side) {
        Vec3 forward = target.position().subtract(steve.position()).multiply(1, 0, 1).normalize();
        return switch (move) {
            case SIDESTEP -> new Vec3(-forward.z, 0, forward.x).scale(side).add(forward.scale(.28)).normalize();
            case RETREAT -> forward.scale(-1);
            default -> forward;
        };
    }

    private boolean begin(LivingEntity target, Move move, int side) {
        Vec3 heading = heading(target, move, side);
        if (!safe(heading, distance(move))) return false;
        direction = heading;
        started = steve.tickCount;
        nextDecision = started + move.duration() + (steve.isPhaseTwo() ? 16 : 22);
        if (move == Move.FEINT) nextFeint = started + 80;
        if (side != 0) lastSide = side;
        opponent = target;
        steve.markFootwork(move, side);
        steve.turnToward(target);
        return true;
    }

    private static double distance(Move move) {
        return switch (move) {
            case PROBE -> .18;
            case FEINT -> .28;
            case RETREAT -> 1.85;
            case SIDESTEP -> 1.7;
            case RUSH -> 1.64;
            default -> 0;
        };
    }

    void drive() {
        Move move = steve.footworkMove();
        int age = steve.tickCount - started;
        if (move == Move.SIDESTEP) {
            // Orbit the opponent. A player tracking the first three steps can be wrong-footed once.
            int side = steve.footworkSide();
            if (age == 4 && steve.tickCount >= nextReversal && tactics.watching() && tactics.guarding()
                    && steve.getRandom().nextFloat() < .3F && safe(heading(opponent, move, -side), .95)) {
                side = -side;
                lastSide = side;
                nextReversal = steve.tickCount + 80;
                steve.reverseFootwork(side);
            }
            direction = heading(opponent, move, side);
        }
        // Half steps at takeoff and braking, followed by one planted tick.
        int last = move.duration() - 2;
        double speed = distance(move) / last;
        if (age > last) speed = 0;
        else if (age == 0 || age == last) speed *= .5;
        if (move == Move.FEINT && age >= 4) speed *= -.65;
        if (move == Move.PROBE && age >= 2) speed = 0;
        Vec3 step = direction.scale(speed);
        if (speed != 0 && !safe(step.normalize(), Math.abs(speed))) {
            stop();
            step = Vec3.ZERO;
        }
        steve.setDeltaMovement(step.x, steve.getDeltaMovement().y, step.z);
    }

    private boolean safe(Vec3 heading, double distance) {
        if (!(steve.level() instanceof ServerLevel level) || heading.lengthSqr() < .9) return false;
        Vec3 offset = heading.scale(distance);
        AABB body = steve.getBoundingBox().deflate(.002);
        AABB swept = body.expandTowards(offset);
        if (!level.hasChunksAt(BlockPos.containing(swept.minX, swept.minY - .3, swept.minZ),
                BlockPos.containing(swept.maxX, swept.maxY, swept.maxZ))
                || !level.noCollision(steve, swept) || level.containsAnyLiquid(swept)) return false;
        int samples = Mth.ceil(distance / .25);
        for (int i = 1; i <= samples; i++) {
            Vec3 delta = offset.scale((double) i / samples);
            BlockPos feet = BlockPos.containing(steve.position().add(delta));
            if (!level.getWorldBorder().isWithinBounds(feet) || !SteveEntity.isInForest(level, feet)
                    || level.noBlockCollision(steve, body.deflate(.18, 0, .18).move(delta).move(0, -.14, 0))
                    || level.getBlockState(feet).is(Blocks.FIRE) || level.getBlockState(feet).is(Blocks.POWDER_SNOW)
                    || level.getBlockState(feet.below()).is(Blocks.MAGMA_BLOCK)) return false;
        }
        return true;
    }
}
