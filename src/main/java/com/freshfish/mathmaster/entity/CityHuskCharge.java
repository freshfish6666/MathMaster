package com.freshfish.mathmaster.entity;

import static com.freshfish.mathmaster.entity.CityHusk.RUSH_WINDUP;

import com.freshfish.mathmaster.init.ModSounds;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.EventHooks;

final class CityHuskCharge {
    private static final double WALL_RANGE = 12;
    private static final double RUSH_RANGE = 18;
    private static final double SUBSTEP = .18;
    private static final int RUSH_COOLDOWN = 160;
    private final CityHusk husk;
    private Vec3 direction = Vec3.ZERO;
    private float yaw;
    private boolean rush;
    private int windup, stagger, wallCooldown;
    private long wallReady, rushReady;
    private double remaining;

    CityHuskCharge(CityHusk husk) {
        this.husk = husk;
    }

    void saveCooldowns(CompoundTag tag) {
        // Reload never resumes a partially travelled charge into an unprepared player.
        long now = husk.level().getGameTime();
        if (rushReady > now || remaining > 0 && rush)
            tag.putLong("RushReadyAt", remaining > 0 && rush ? now + RUSH_COOLDOWN : rushReady);
        if (wallReady > now || remaining > 0 && !rush)
            tag.putLong("BreachReadyAt", remaining > 0 && !rush ? now + wallCooldown : wallReady);
    }

    void loadCooldowns(CompoundTag tag) {
        rushReady = tag.getLong("RushReadyAt");
        wallReady = tag.getLong("BreachReadyAt");
    }

    boolean isActive() {
        return remaining > 0 || stagger > 0;
    }

    boolean rushWindup() {
        long elapsed = husk.level().getGameTime() - husk.moveStart();
        return rush && remaining > 0 && elapsed >= 0 && elapsed < RUSH_WINDUP;
    }

    boolean staggered() {
        return stagger > 0;
    }

    boolean tryStart(ServerLevel level, ServerPlayer target) {
        if (isActive() || !husk.onGround() || husk.isPassenger() || !husk.eligible(target)
                || Math.abs(target.getY() - husk.getY()) > 1) return false;
        Vec3 offset = target.position().subtract(husk.position()).multiply(1, 0, 1);
        double distance = offset.horizontalDistance();
        if (distance < 1 || distance > RUSH_RANGE) return false;
        boolean hunting = husk.fullHunt();
        boolean canRush = hunting && level.getGameTime() >= rushReady && distance >= 6;
        boolean canBreach = level.getGameTime() >= wallReady && distance <= WALL_RANGE;
        if (!canRush && !canBreach) return false;

        // A horizontal torso ray singles out a wall, even when the player is visible over it.
        Vec3 chest = husk.position().add(0, 1.2, 0);
        var hit = level.clip(new ClipContext(chest, chest.add(offset), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, husk));
        if (hit.getType() == HitResult.Type.BLOCK) {
            if (!canBreach || !CityHuskTerrain.canBreak(level, husk, hit.getBlockPos(), level.getBlockState(hit.getBlockPos()))
                    || !EventHooks.canEntityGrief(level, husk)) return false;
            rush = false;
            wallCooldown = hunting ? 50 : 70;
            remaining = Mth.clamp(distance + 1.5, 4, WALL_RANGE);
            windup = 8;
        } else {
            if (!canRush || !husk.hasLineOfSight(target)) return false;
            rush = true;
            remaining = RUSH_RANGE;
            windup = RUSH_WINDUP;
            husk.showMove(CityHusk.Move.RUSH);
        }

        direction = offset.scale(1 / distance);
        yaw = (float) (Mth.atan2(direction.z, direction.x) * Mth.RAD_TO_DEG) - 90;
        husk.face(yaw);
        husk.playSound(ModSounds.CITY_HUSK_GROWL.get(), 1.65F, .78F);
        if (rush) husk.playSound(SoundEvents.IRON_GOLEM_REPAIR, 1.4F, .55F);
        return true;
    }

    void travel(ServerLevel level) {
        husk.face(yaw);
        husk.setDeltaMovement(Vec3.ZERO);
        if (stagger > 0) {
            if (stagger % 5 == 0) {
                level.sendParticles(ParticleTypes.CRIT, husk.getX(), husk.getEyeY(), husk.getZ(), 4, .5, .15, .5, .03);
            }
            if (--stagger == 0) husk.showMove(CityHusk.Move.NONE);
            return;
        }
        if (windup > 0) {
            if (!husk.onGround()) {
                cancel();
                return;
            }
            if (rush && windup % 4 == 0) warnLane(level);
            windup--;
            return;
        }

        double length = Math.min(remaining, rush ? 1.1 : .72);
        int samples = Mth.ceil(length / SUBSTEP);
        Vec3 step = direction.scale(length / samples);
        if (!rush && !EventHooks.canEntityGrief(level, husk)) {
            cancel();
            return;
        }
        var path = husk.getBoundingBox().expandTowards(direction.scale(length));
        List<ServerPlayer> players = rush ? level.getPlayers(p -> path.intersects(p.getBoundingBox()) && husk.eligible(p))
                : List.of();
        for (int i = 0; i < samples; i++) {
            if (!advance(level, step, players)) {
                finish();
                return;
            }
        }
        remaining -= length;
        if (remaining <= .0001) finish();
    }

    private void warnLane(ServerLevel level) {
        for (int i = 2; i <= RUSH_RANGE; i += 2) {
            var at = husk.position().add(direction.scale(i)).add(0, .18, 0);
            var pos = BlockPos.containing(at);
            if (!husk.inCity(pos) || !level.hasChunkAt(pos) || !level.getWorldBorder().isWithinBounds(pos)) break;
            level.sendParticles(ParticleTypes.ELECTRIC_SPARK, at.x, at.y, at.z, 3, .14, .1, .14, .012);
        }
    }

    private boolean advance(ServerLevel level, Vec3 step, List<ServerPlayer> players) {
        Vec3 destination = husk.position().add(step);
        AABB body = husk.getBoundingBox().expandTowards(step);
        if (!CityHuskBoundary.contains(husk, body)) return false;
        AABB swept = body.deflate(.001);
        BlockPos min = BlockPos.containing(swept.minX, swept.minY, swept.minZ);
        BlockPos max = BlockPos.containing(swept.maxX, swept.maxY, swept.maxZ);
        if (!level.hasChunksAt(min, max)
                || !level.getWorldBorder().isWithinBounds(min) || !level.getWorldBorder().isWithinBounds(max)) return false;

        AABB footing = new AABB(destination.x - .14, destination.y - .12, destination.z - .14,
                destination.x + .14, destination.y - .002, destination.z + .14);
        if (level.noBlockCollision(husk, footing)) return false;
        if (!level.noBlockCollision(husk, swept)) {
            if (rush) {
                if (struckWall(level, swept, min, max)) {
                    stagger = CityHusk.STAGGER_TICKS;
                    husk.showMove(CityHusk.Move.STAGGER);
                    husk.playSound(SoundEvents.ANVIL_LAND, 1.3F, .65F);
                }
                return false;
            }
            breakObstacles(level, swept, min, max);
            if (!level.noBlockCollision(husk, swept)) return false;
        }

        husk.move(MoverType.SELF, step);
        husk.setOnGround(true);
        return husk.position().distanceToSqr(destination) < .0001 && !contact(players, swept);
    }

    private boolean struckWall(ServerLevel level, AABB swept, BlockPos min, BlockPos max) {
        // A raised step or a low ceiling stops the rush without counting as a torso impact.
        int y = Mth.floor(husk.getY() + 1.2);
        for (var pos : BlockPos.betweenClosed(min.atY(y), max.atY(y))) {
            if (level.getBlockState(pos).isCollisionShapeFullBlock(level, pos) && swept.intersects(new AABB(pos))) return true;
        }
        return false;
    }

    private boolean contact(List<ServerPlayer> players, AABB swept) {
        for (var player : players) {
            if (!swept.intersects(player.getBoundingBox()) || !husk.hasLineOfSight(player)) continue;
            // Vanilla retains half of the initial .4 hit impulse, then applies this forward push.
            if (husk.hitPlayer(player, 24) && player.isAlive()) {
                player.knockback(.65, -direction.x, -direction.z);
                player.hurtMarked = true;
            }
            husk.playSound(SoundEvents.IRON_GOLEM_ATTACK, 1.3F, .7F);
            return true;
        }
        return false;
    }

    private void breakObstacles(ServerLevel level, AABB swept, BlockPos min, BlockPos max) {
        // The extra row includes fences and walls whose shapes extend above their own block.
        for (BlockPos pos : BlockPos.betweenClosed(min.below(), max)) {
            BlockState state = level.getBlockState(pos);
            if (!CityHuskTerrain.canBreak(level, husk, pos, state)) continue;
            boolean obstructs = state.getCollisionShape(level, pos).toAabbs().stream()
                    .anyMatch(box -> box.move(pos).intersects(swept));
            if (obstructs) CityHuskTerrain.breakBlock(level, husk, pos, state);
        }
    }

    void cancel() {
        if (remaining > 0) finish();
        if (stagger > 0) husk.showMove(CityHusk.Move.NONE);
        stagger = 0;
    }

    private void finish() {
        remaining = 0;
        if (rush) {
            rushReady = husk.level().getGameTime() + RUSH_COOLDOWN;
            if (!staggered()) husk.showMove(CityHusk.Move.NONE);
        } else wallReady = husk.level().getGameTime() + wallCooldown;
    }
}
