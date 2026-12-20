package com.freshfish.mathmaster.entity;

import com.freshfish.mathmaster.event.MannequinJoint;
import com.freshfish.mathmaster.init.ModSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.pathfinder.WalkNodeEvaluator;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

final class FittingMannequinBlink {
    static final int WINDUP_TICKS = 6;
    static final int ARRIVAL_TICKS = 3;
    private static final int FIRST_ROLL = 30;
    private static final int ROLL_INTERVAL = 10;
    private static final int MAX_RANGE = 24;
    private static final int FAR_RANGE = 12;
    private static final int[] CHANCES = {10, 25, 35, 45, 50};
    private static final int[] LANDING_HEIGHTS = {0, 1, -1, 2, -2};
    private static final int[] LANDING_ANGLES = {120, -120, 155, -155, 180, 102, -102};
    private static final double[] LANDING_RADII = {5.5, 4.5, 6.5};
    private static final DustParticleOptions SEAM = new DustParticleOptions(new Vector3f(.66F, .59F, .49F), .68F);
    private static final DustParticleOptions SHADOW = new DustParticleOptions(new Vector3f(.16F, .14F, .13F), .83F);
    private final FittingMannequin mob;
    private ServerPlayer viewer;
    private Vec3 landing;
    private int nextRoll = FIRST_ROLL;
    private int chanceIndex;

    FittingMannequinBlink(FittingMannequin mob) { this.mob = mob; }

    boolean tickWindup(ServerLevel level, FittingMannequinPursuit pursuit) {
        int frame = mob.blinkFrame();
        if (frame < 0) {
            mob.setBlinkFrame(frame + 1);
            return true;
        }
        if (frame == 0) return false;
        if (!canObserve(level, pursuit, viewer) || !validLanding(level, viewer, landing)) {
            reset();
            return false;
        }
        if (frame > 1) {
            drawSeam(level, mob.position(), (frame - 1) / (double) WINDUP_TICKS, false);
            mob.setBlinkFrame(frame - 1);
            return true;
        }

        drawSeam(level, mob.position(), .03, false);
        mob.teleportTo(landing.x, landing.y, landing.z);
        mob.setDeltaMovement(Vec3.ZERO);
        mob.resetFallDistance();
        pursuit.resetAfterBlink();
        resetObservation();
        mob.setBlinkFrame(-ARRIVAL_TICKS);
        drawSeam(level, mob.position(), .25, true);
        level.playSound(null, mob.getX(), mob.getY() + mob.getBbHeight() * .55, mob.getZ(),
                ModSounds.FITTING_MANNEQUIN_BLINK_ARRIVE.get(), SoundSource.HOSTILE, 1F, 1F);
        return true;
    }

    boolean consider(ServerLevel level, FittingMannequinPursuit pursuit) {
        if (!canCharge(level, pursuit, viewer)) {
            resetObservation();
            double best = MAX_RANGE * MAX_RANGE;
            for (ServerPlayer player : level.players()) {
                double distance = mob.distanceToSqr(player);
                if (distance <= best && MannequinJoint.withinSight(mob, player, MAX_RANGE)
                        && canCharge(level, pursuit, player)) {
                    viewer = player;
                    best = distance;
                }
            }
        }
        if (viewer == null || --nextRoll > 0) return false;
        nextRoll = ROLL_INTERVAL;
        int chance = CHANCES[chanceIndex];
        chanceIndex = Math.min(chanceIndex + 1, CHANCES.length - 1);
        if (mob.getRandom().nextInt(100) >= chance) return false;
        landing = findLanding(level, viewer);
        if (landing == null) return false;

        mob.setBlinkFrame(WINDUP_TICKS);
        drawSeam(level, mob.position(), 1, false);
        level.playSound(null, mob.getX(), mob.getY() + mob.getBbHeight() * .55, mob.getZ(),
                ModSounds.FITTING_MANNEQUIN_BLINK_DRAW.get(), SoundSource.HOSTILE, 1F, 1F);
        return true;
    }

    void reset() {
        resetObservation();
        mob.setBlinkFrame(0);
    }

    private void resetObservation() {
        viewer = null;
        landing = null;
        nextRoll = FIRST_ROLL;
        chanceIndex = 0;
    }

    private boolean canCharge(ServerLevel level, FittingMannequinPursuit pursuit, ServerPlayer player) {
        return player != null
                && (mob.distanceToSqr(player) >= FAR_RANGE * FAR_RANGE || pursuit.routeObstructed(player))
                && canObserve(level, pursuit, player);
    }

    private boolean canObserve(ServerLevel level, FittingMannequinPursuit pursuit, ServerPlayer player) {
        return player != null && player.level() == level && FittingMannequin.canPursue(player)
                && mob.distanceToSqr(player) <= MAX_RANGE * MAX_RANGE && pursuit.canSeeMannequin(player);
    }

    private Vec3 findLanding(ServerLevel level, ServerPlayer player) {
        int side = (mob.getId() & 1) == 0 ? 1 : -1;
        for (int height : LANDING_HEIGHTS) {
            for (int angle : LANDING_ANGLES) {
                Vec3 direction = Vec3.directionFromRotation(0, player.getYRot() + side * angle);
                for (double radius : LANDING_RADII) {
                    BlockPos slot = BlockPos.containing(player.position().add(direction.scale(radius))).above(height);
                    if (!level.isInWorldBounds(slot.below()) || !level.hasChunkAt(slot)) continue;
                    Vec3 feet = new Vec3(slot.getX() + .5, WalkNodeEvaluator.getFloorLevel(level, slot), slot.getZ() + .5);
                    if (validLanding(level, player, feet)) return feet;
                }
            }
        }
        return null;
    }

    private boolean validLanding(ServerLevel level, ServerPlayer player, Vec3 feet) {
        Vec3 offset = feet.subtract(player.position());
        double radius = offset.horizontalDistanceSqr();
        if (radius < 16 || radius > 49 || Math.abs(offset.y) > 2.25) return false;
        AABB box = mob.getBoundingBox().move(feet.subtract(mob.position()));
        BlockPos min = BlockPos.containing(box.minX, box.minY - .13, box.minZ);
        BlockPos max = BlockPos.containing(box.maxX, box.maxY, box.maxZ);
        if (!level.isInWorldBounds(min) || !level.isInWorldBounds(max) || !level.hasChunksAt(min, max)
                || !level.getWorldBorder().isWithinBounds(box) || !FittingMannequinPursuit.outsideView(player, box)
                || level.containsAnyLiquid(box) || !level.noCollision(mob, box)
                || !level.getEntitiesOfClass(LivingEntity.class, box, other -> other != mob && other.isAlive()).isEmpty()) {
            return false;
        }
        AABB soles = new AABB(box.minX + .06, box.minY - .13, box.minZ + .06,
                box.maxX - .06, box.minY, box.maxZ - .06);
        return level.getBlockCollisions(mob, soles).iterator().hasNext()
                && level.getBlockStates(box.inflate(0, .14, 0)).noneMatch(state -> state.is(BlockTags.FIRE)
                    || state.is(Blocks.MAGMA_BLOCK) || state.is(BlockTags.CAMPFIRES) || state.is(Blocks.CACTUS)
                    || state.is(Blocks.POWDER_SNOW) || state.is(Blocks.WITHER_ROSE) || state.is(Blocks.SWEET_BERRY_BUSH));
    }

    private void drawSeam(ServerLevel level, Vec3 feet, double width, boolean arrival) {
        int dots = arrival ? 12 : 6;
        double phase = (1 - width) * Math.PI * 2.2;
        for (int i = 0; i < dots; i++) {
            double height = (i + .5) / dots;
            double angle = phase + height * Math.PI * 3;
            double radius = (.055 + width * .51) * Math.sin(Math.PI * height);
            level.sendParticles(i % 3 == 0 ? SEAM : SHADOW,
                    feet.x + Math.cos(angle) * radius, feet.y + mob.getBbHeight() * height,
                    feet.z + Math.sin(angle) * radius, 1, .02, .02, .02, 0);
        }
    }
}
