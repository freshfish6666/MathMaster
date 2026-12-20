package com.freshfish.mathmaster.entity;

import com.freshfish.mathmaster.init.ModSounds;
import com.freshfish.mathmaster.worldgen.FractalCityLayout;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

final class CityHuskReassembly {
    private static final int RUN_TICKS = 12;
    private static final int NORMAL_COOLDOWN = 30 * 20;
    private static final int HUNT_COOLDOWN = 20 * 20;
    private static final int[] INTERCEPT_DISTANCES = {10, 9, 11, 8, 12};
    private static final int TRANSIT_END = CityHusk.DISASSEMBLE_TICKS + CityHusk.DEBRIS_TRAVEL_TICKS;
    private static final BlockParticleOption STONE =
            new BlockParticleOption(ParticleTypes.BLOCK, Blocks.POLISHED_ANDESITE.defaultBlockState());
    private static final BlockParticleOption GRIT =
            new BlockParticleOption(ParticleTypes.BLOCK, Blocks.GRAY_CONCRETE.defaultBlockState());
    private static final BlockParticleOption IRON =
            new BlockParticleOption(ParticleTypes.BLOCK, Blocks.IRON_BARS.defaultBlockState());
    private final CityHusk husk;
    private int stalled, beganAt;
    private long readyAt;
    private double bestRange = Double.POSITIVE_INFINITY, bestClimb = Double.NEGATIVE_INFINITY;
    private int climbDirection;
    private Path lastPath;
    private int lastNode = -1;
    private ServerPlayer focus;
    private Vec3 origin, landing;
    private int lastSample, running, nextProbe;
    private Vec3 previousPlayer, runningDirection;
    private boolean intercepting;

    CityHuskReassembly(CityHusk husk) {
        this.husk = husk;
    }

    private long nextUse() {
        return husk.level().getGameTime() + (husk.fullHunt() ? HUNT_COOLDOWN : NORMAL_COOLDOWN);
    }

    void saveCooldown(CompoundTag tag) {
        if (isActive() || readyAt > husk.level().getGameTime()) {
            tag.putLong("ReassemblyReadyAt", isActive() ? nextUse() : readyAt);
        }
    }

    void loadCooldown(CompoundTag tag) {
        readyAt = tag.getLong("ReassemblyReadyAt");
    }

    boolean isActive() {
        return landing != null;
    }

    boolean tryStart(ServerLevel level, ServerPlayer target) {
        if (isActive()) return false;
        if (focus != target) {
            resetProgress();
            focus = target;
        }
        // A shaft through the foundations can pin the husk at the lower boundary without a solid floor.
        if (husk.isPassenger() || (!husk.onGround() && husk.getY() > FractalCityLayout.TEMPLATE_Y + .001)) return false;
        boolean hunting = husk.fullHunt();
        if (hunting) trackRunner(target);
        var path = husk.getNavigation().getPath();
        int node = path == null ? -1 : path.getNextNodeIndex();
        boolean advanced = path != null && path == lastPath && path.canReach() && node > lastNode;
        lastPath = path;
        lastNode = node;

        double distance = husk.distanceTo(target);
        double height = target.getY() - husk.getY();
        int direction = Math.abs(height) > 1.5 ? (height > 0 ? 1 : -1) : 0;
        double climb = husk.getY() * direction;
        if (climbDirection != direction) {
            climbDirection = direction;
            bestClimb = climb;
        }
        if (distance < bestRange - .8) {
            bestRange = distance;
            stalled = 0;
        }
        if (climb > bestClimb + .65) {
            bestClimb = climb;
            stalled = 0;
        }
        if (advanced) stalled = 0;
        int limit = hunting ? 40 : 60;
        stalled = Math.min(limit, stalled + 1);
        if (level.getGameTime() < readyAt || husk.tickCount < nextProbe) return false;

        boolean intercept = hunting && running >= RUN_TICKS && Math.abs(height) <= 1.5
                && target.position().subtract(husk.position()).horizontalDistanceSqr() >= 20 * 20;
        if (!intercept && stalled < limit) return false;
        landing = intercept ? findIntercept(level, target) : findLanding(level, target);
        if (landing == null) {
            nextProbe = husk.tickCount + 20;
            return false;
        }
        intercepting = intercept;
        origin = husk.position();
        beganAt = husk.tickCount;
        husk.setReassemblyFrame(0);
        sound(level, origin, SoundEvents.CHAIN_BREAK, 1.2F, .68F);
        sound(level, origin, SoundEvents.DEEPSLATE_BREAK, 1.65F, .74F);
        fragments(level, origin.add(0, 1.8, 0), 15, 5, .72, .95, .07);
        if (intercepting) {
            sound(level, landing, SoundEvents.CHAIN_BREAK, 1.35F, .68F);
            fragments(level, landing.add(0, .14, 0), 10, 5, .65, .12, .035);
        }
        return true;
    }

    private void trackRunner(ServerPlayer target) {
        // Player deltaMovement is not the walking velocity on a dedicated server.
        Vec3 here = target.position();
        if (previousPlayer == null || lastSample + 1 != husk.tickCount) {
            running = 0;
        } else {
            var motion = here.subtract(previousPlayer).multiply(1, 0, 1);
            var away = here.subtract(husk.position()).multiply(1, 0, 1);
            double speed = motion.horizontalDistance();
            if (speed < .12 || speed > 1.2 || motion.dot(away) < .5 * speed * away.horizontalDistance()) {
                running = 0;
            } else {
                var direction = motion.scale(1 / speed);
                if (running == 0 || runningDirection.dot(direction) < .8) {
                    running = 1;
                    runningDirection = direction;
                } else {
                    running = Math.min(RUN_TICKS, running + 1);
                    runningDirection = runningDirection.lerp(direction, .25).normalize();
                }
            }
        }
        previousPlayer = here;
        lastSample = husk.tickCount;
    }

    private Vec3 findIntercept(ServerLevel level, ServerPlayer target) {
        for (int radius : INTERCEPT_DISTANCES) {
            var ahead = target.position().add(runningDirection.scale(radius));
            // A 1.7-wide body fits two-block passages when centred on the block seam.
            var probe = new Vec3(Math.rint(ahead.x), ahead.y + 1, Math.rint(ahead.z));
            double range = probe.subtract(target.position()).horizontalDistanceSqr();
            if (range < 64 || range > 144 || !loaded(level, probe)) continue;
            double floor = CityHuskNavigation.supportHeight(level, husk, probe, 2);
            if (Double.isNaN(floor)) continue;
            var feet = new Vec3(probe.x, floor, probe.z);
            if (canStand(level, feet) && level.clip(new ClipContext(target.getEyePosition(), feet.add(0, 1.35, 0),
                    ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, target)).getType() == HitResult.Type.MISS) {
                return feet;
            }
        }
        return null;
    }

    void tick(ServerLevel level) {
        int frame = husk.tickCount - beganAt;
        if (!husk.eligible(focus) || frame >= TRANSIT_END + CityHusk.REBUILD_TICKS) {
            cancel();
            return;
        }
        husk.setReassemblyFrame(frame);
        if (frame < CityHusk.DISASSEMBLE_TICKS) {
            if (frame % 3 == 0) fragments(level, origin.add(0, 1.5 - frame * .1, 0), 8, 2, .68, .31, .06);
            if (intercepting && frame % 3 == 0) fragments(level, landing.add(0, .14, 0), 6, 2, .61, .09, .017);
        } else if (frame < TRANSIT_END) {
            travelDebris(level, frame - CityHusk.DISASSEMBLE_TICKS);
        } else {
            if (frame == TRANSIT_END) {
                // A player can change the selected floor during the warning, so validate it again.
                if (canStand(level, landing)) {
                    husk.teleportTo(landing.x, landing.y, landing.z);
                    husk.resetFallDistance();
                } else {
                    landing = husk.position();
                }
                sound(level, landing, SoundEvents.TUFF_BREAK, 1.35F, .65F);
            }
            int rebuild = frame - TRANSIT_END;
            if (rebuild % 3 == 0) {
                fragments(level, landing.add(0, .14 + rebuild * .2, 0), 11, 3, .63, .25, .045);
            }
            if (rebuild == CityHusk.REBUILD_TICKS - 3) {
                husk.face(husk.yawTo(focus));
                sound(level, landing, ModSounds.CITY_HUSK_STEP.get(), 2.2F, .84F);
                sound(level, landing, SoundEvents.CHAIN_PLACE, .85F, .57F);
            }
        }
    }

    private void travelDebris(ServerLevel level, int frame) {
        for (int i = 1; i <= 3; i++) {
            double progress = (frame + i / 3.0) / CityHusk.DEBRIS_TRAVEL_TICKS;
            Vec3 point = origin.lerp(landing, progress).add(0, .18, 0);
            BlockPos pos = BlockPos.containing(point);
            if (level.hasChunkAt(pos) && level.getBlockState(pos).getCollisionShape(level, pos).isEmpty()) {
                fragments(level, point, 7, 2, .62, .095, .023);
            }
        }
        if (frame == 2) sound(level, landing, SoundEvents.GRAVEL_FALL, 1.35F, .66F);
        if (frame == 7) sound(level, landing, SoundEvents.CHAIN_PLACE, 1.05F, .72F);
        fragments(level, landing.add(0, .13, 0), 6, 2, .61, .09, .017);
    }

    private Vec3 findLanding(ServerLevel level, ServerPlayer target) {
        Vec3 facing = target.getLookAngle().multiply(1, 0, 1).normalize();
        Vec3 best = null;
        double bestScore = Double.NEGATIVE_INFINITY;
        for (int radius = 7; radius <= 10; radius++) {
            for (int sample = 0; sample < 16; sample++) {
                double angle = target.getYRot() * Math.PI / 180 + sample * Math.PI / 8;
                double x = Math.rint(target.getX() + radius * Math.cos(angle));
                double z = Math.rint(target.getZ() + radius * Math.sin(angle));
                var probe = new Vec3(x, target.getY() + 1, z);
                var horizontal = probe.subtract(target.position()).multiply(1, 0, 1);
                double distance = horizontal.horizontalDistance();
                if (distance < 7 || distance > 10 || !loaded(level, new Vec3(x, target.getY(), z))) continue;
                double floor = CityHuskNavigation.supportHeight(level, husk, probe, 2);
                if (Double.isNaN(floor)) continue;
                var feet = new Vec3(x, floor, z);
                if (!canStand(level, feet)) continue;

                double bearing = horizontal.scale(1 / distance).dot(facing);
                boolean visible = level.clip(new ClipContext(target.getEyePosition(), feet.add(0, 1.35, 0),
                        ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, target)).getType() == HitResult.Type.MISS;
                double score = (visible ? .9 : 0) - Math.abs(bearing - .28) * 1.8
                        - Math.abs(floor - target.getY()) * 1.7 - Math.abs(distance - 8.5) * .12;
                if (score > bestScore) {
                    best = feet;
                    bestScore = score;
                }
            }
        }
        return best;
    }

    private boolean canStand(ServerLevel level, Vec3 feet) {
        if (!loaded(level, feet)) return false;
        AABB body = husk.getDimensions(Pose.STANDING).makeBoundingBox(feet).deflate(.002);
        AABB footing = new AABB(feet.x - .22, feet.y - .15, feet.z - .22,
                feet.x + .22, feet.y - .002, feet.z + .22);
        return level.noCollision(husk, body) && !level.containsAnyLiquid(body) && !level.noBlockCollision(husk, footing)
                && level.getEntities(husk, body, entity -> entity instanceof LivingEntity && entity.isAlive()).isEmpty();
    }

    private boolean loaded(ServerLevel level, Vec3 feet) {
        AABB body = husk.getDimensions(Pose.STANDING).makeBoundingBox(feet);
        if (!CityHuskBoundary.contains(husk, body)) return false;
        var min = BlockPos.containing(body.minX, body.minY, body.minZ);
        var max = BlockPos.containing(Math.nextDown(body.maxX), Math.nextDown(body.maxY), Math.nextDown(body.maxZ));
        return level.hasChunksAt(min, max)
                && level.getWorldBorder().isWithinBounds(min) && level.getWorldBorder().isWithinBounds(max);
    }

    private void sound(ServerLevel level, Vec3 at, SoundEvent sound, float volume, float pitch) {
        if (!husk.isSilent()) level.playSound(null, at.x, at.y, at.z, sound, SoundSource.HOSTILE, volume, pitch);
    }

    static void scatterForSleep(ServerLevel level, CityHusk husk) {
        for (int i = 0; i < 4; i++) {
            fragments(level, husk.position().add(0, .4 + i * .85, 0), 11, 4, .48, .34, .07);
        }
    }

    private static void fragments(ServerLevel level, Vec3 at, int count, int iron,
                                  double spread, double height, double speed) {
        level.sendParticles(STONE, at.x, at.y, at.z, count, spread, height, spread, speed);
        level.sendParticles(GRIT, at.x, at.y, at.z, count, spread * .78, height, spread * .78, speed * .62);
        level.sendParticles(IRON, at.x, at.y, at.z, iron, spread * .75, height * .85, spread * .75, speed);
    }

    void resetProgress() {
        focus = null;
        previousPlayer = null;
        running = 0;
        nextProbe = 0;
        stalled = 0;
        bestRange = Double.POSITIVE_INFINITY;
        bestClimb = Double.NEGATIVE_INFINITY;
        climbDirection = 0;
        lastPath = null;
        lastNode = -1;
    }

    void cancel() {
        if (isActive()) {
            origin = landing = null;
            readyAt = nextUse();
            husk.setReassemblyFrame(-1);
        }
        resetProgress();
    }
}
