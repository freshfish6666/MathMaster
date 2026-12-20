package com.freshfish.mathmaster.entity;

import static com.freshfish.mathmaster.entity.CityHusk.QUAKE_END;
import static com.freshfish.mathmaster.entity.CityHusk.QUAKE_RADIUS;
import static com.freshfish.mathmaster.entity.CityHusk.QUAKE_WINDUP;
import static com.freshfish.mathmaster.entity.CityHusk.SWEEP_END;
import static com.freshfish.mathmaster.entity.CityHusk.SWEEP_FRAMES;
import static com.freshfish.mathmaster.entity.CityHusk.SWEEP_WINDUP;

import com.freshfish.mathmaster.entity.CityHusk.Move;
import com.freshfish.mathmaster.init.ModSounds;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/** The facing and centre are committed at the warning. Neither follows the player. */
final class CityHuskAreaAttack {
    private static final int SWEEP_COOLDOWN = 120, QUAKE_COOLDOWN = 240;
    private static final double REACH = 4.5;
    private static final float HALF_ARC = 110, STEP = 2 * HALF_ARC / SWEEP_FRAMES;
    private static final DustParticleOptions AMBER = new DustParticleOptions(new Vector3f(1, .53F, .08F), 1.4F);
    private static final DustParticleOptions RED = new DustParticleOptions(new Vector3f(1, .18F, .06F), 1.5F);
    private final CityHusk husk;
    private final Set<UUID> resolved = new HashSet<>();
    private long sweepReady, quakeReady;
    private boolean released;
    private Vec3 centre;
    private float yaw;

    CityHuskAreaAttack(CityHusk husk) {
        this.husk = husk;
    }

    void saveCooldowns(CompoundTag tag) {
        long now = husk.level().getGameTime();
        if (sweepReady > now) tag.putLong("SweepReadyAt", sweepReady);
        if (quakeReady > now) tag.putLong("QuakeReadyAt", quakeReady);
    }

    void loadCooldowns(CompoundTag tag) {
        sweepReady = tag.getLong("SweepReadyAt");
        quakeReady = tag.getLong("QuakeReadyAt");
    }

    boolean released() {
        return released;
    }

    boolean isActive() {
        return husk.move() == Move.SWEEP || husk.move() == Move.QUAKE;
    }

    boolean slamWindup() {
        return husk.move() == Move.QUAKE && husk.level().getGameTime() - husk.moveStart() < QUAKE_WINDUP;
    }

    boolean tryStart(ServerLevel level, ServerPlayer target) {
        if (isActive() || !husk.onGround() || husk.isPassenger() || !husk.eligible(target)) return false;
        long now = level.getGameTime();
        centre = husk.position();
        double range = target.position().subtract(centre).horizontalDistanceSqr();
        if (range > QUAKE_RADIUS * QUAKE_RADIUS) return false;
        yaw = husk.yawTo(target);
        if (range <= REACH * REACH) {
            if (now < sweepReady || !inSweep(level, target, -HALF_ARC, HALF_ARC)) return false;
            // Keep the ordinary overhead blow for a lone player approaching head-on.
            if (range <= 3 * 3 && Math.abs(Mth.wrapDegrees(yaw - husk.yBodyRot)) < 45
                    && level.players().stream().noneMatch(p -> p != target && husk.eligible(p)
                    && inSweep(level, p, -HALF_ARC, HALF_ARC))) return false;
            sweepReady = now + SWEEP_COOLDOWN;
            husk.showMove(Move.SWEEP);
            husk.playSound(SoundEvents.CHAIN_BREAK, 1.45F, .68F);
        } else {
            if (now < quakeReady || !target.onGround() || Math.abs(target.getY() - centre.y) > .55
                    || !clear(level, target.position(), true)) return false;
            quakeReady = now + QUAKE_COOLDOWN;
            husk.showMove(Move.QUAKE);
            husk.playSound(ModSounds.CITY_HUSK_GROWL.get(), 1.8F, .62F);
        }
        husk.face(yaw);
        warning(level);
        return true;
    }

    void tick(ServerLevel level, ServerPlayer target) {
        if (!isActive()) return;
        long elapsed = level.getGameTime() - husk.moveStart();
        boolean sweep = husk.move() == Move.SWEEP;
        if ((!released && !husk.eligible(target)) || husk.isPassenger() || !husk.onGround()
                || husk.position().distanceToSqr(centre) > 1 || elapsed < 0 || elapsed >= (sweep ? SWEEP_END : QUAKE_END)) {
            cancel();
            return;
        }
        husk.face(yaw);
        int frame = (int) elapsed - (sweep ? SWEEP_WINDUP : QUAKE_WINDUP);
        if (frame < 0) {
            if (elapsed > 0 && elapsed % (sweep ? 6 : 8) == 0) warning(level);
            if (!sweep && frame == -4) husk.playSound(SoundEvents.IRON_GOLEM_STEP, 1.6F, .68F);
        } else if (sweep && frame < SWEEP_FRAMES) {
            released = true;
            sweep(level, frame);
        } else if (!sweep && frame < QUAKE_RADIUS) {
            released = true;
            quake(level, frame + 1);
        }
    }

    void cancel() {
        if (!isActive()) return;
        husk.showMove(Move.NONE);
        released = false;
        resolved.clear();
    }

    private boolean inSweep(ServerLevel level, ServerPlayer player, float left, float right) {
        Vec3 delta = player.position().subtract(centre);
        if (delta.horizontalDistanceSqr() > REACH * REACH || Math.abs(delta.y) > 1.4) return false;
        double angle = Mth.wrapDegrees(Math.toDegrees(Math.atan2(-delta.x, delta.z)) - yaw);
        return angle >= left - .001 && angle <= right + .001 && clear(level, player.position(), false);
    }

    private void sweep(ServerLevel level, int frame) {
        if (frame == 0) husk.playSound(SoundEvents.PLAYER_ATTACK_SWEEP, 1.9F, .61F);
        float right = HALF_ARC - STEP * frame;
        arc(level, REACH, right - STEP, STEP, 6, false, true);
        for (ServerPlayer player : level.players()) {
            if (!husk.eligible(player) || resolved.contains(player.getUUID())
                    || !inSweep(level, player, right - STEP, right)) continue;
            resolved.add(player.getUUID());
            if (husk.hitPlayer(player, 24) && player.isAlive()) {
                player.knockback(.95, centre.x - player.getX(), centre.z - player.getZ());
                player.hurtMarked = true;
            }
        }
    }

    private void quake(ServerLevel level, int radius) {
        if (radius == 1) husk.playSound(SoundEvents.MACE_SMASH_GROUND_HEAVY, 2F, .73F);
        arc(level, radius, 0, 360, 6 + radius * 3, true, true);
        for (ServerPlayer player : level.players()) {
            if (!husk.eligible(player) || resolved.contains(player.getUUID())) continue;
            Vec3 delta = player.position().subtract(centre);
            double distance = delta.horizontalDistance();
            // Count a jump as a dodge when the wave passes, even if the player lands next tick.
            if (distance > radius || distance < radius - 1 - player.getBbWidth() * .5) continue;
            resolved.add(player.getUUID());
            if (player.onGround() && Math.abs(delta.y) <= .55 && clear(level, player.position(), true))
                husk.hitPlayer(player, 28);
        }
    }

    private void warning(ServerLevel level) {
        if (husk.move() == Move.SWEEP) {
            arc(level, REACH, -HALF_ARC, 2 * HALF_ARC, 16, false, false);
            arc(level, 1.8, -HALF_ARC, 2 * HALF_ARC, 7, false, false);
        } else {
            arc(level, QUAKE_RADIUS, 0, 360, 24, true, false);
            arc(level, 3, 0, 360, 12, true, false);
            level.sendParticles(ParticleTypes.ELECTRIC_SPARK, centre.x, centre.y + .3, centre.z, 14, .8, .1, .8, .045);
        }
    }

    private void arc(ServerLevel level, double radius, float start, float width, int count, boolean quake, boolean strike) {
        for (int i = 0; i < count; i++) {
            double angle = Math.toRadians(yaw + start + width * i / (quake ? count : count - 1));
            Vec3 point = centre.add(-Math.sin(angle) * radius, 0, Math.cos(angle) * radius);
            if (!clear(level, point, quake)) continue;
            if (strike && !quake) {
                level.sendParticles(ParticleTypes.SWEEP_ATTACK, point.x, point.y + .9, point.z, 1, 0, 0, 0, 0);
            } else {
                level.sendParticles(quake ? RED : AMBER, point.x, point.y + (quake ? .22 : .9), point.z,
                        strike ? 3 : 1, .09, .05, .09, .01);
            }
        }
    }

    // Trace at arm/ankle height rather than from the eyes, which would see over cover.
    // Ground waves also need continuous footing, allowing half-slabs but no open shafts.
    private boolean clear(ServerLevel level, Vec3 point, boolean quake) {
        if (!husk.inCity(BlockPos.containing(point))) return false;
        BlockPos min = BlockPos.containing(Math.min(centre.x, point.x), centre.y, Math.min(centre.z, point.z));
        BlockPos max = BlockPos.containing(Math.max(centre.x, point.x), centre.y, Math.max(centre.z, point.z));
        if (!level.hasChunksAt(min, max)) return false;
        Vec3 from = centre.add(0, quake ? .6 : .9, 0);
        Vec3 to = new Vec3(point.x, from.y, point.z);
        if (blocked(level, from, to)) return false;
        if (!quake) return true;
        int steps = Mth.ceil(from.distanceTo(to) / .8);
        for (int i = 1; i <= steps; i++) {
            Vec3 sample = from.lerp(to, (double) i / steps);
            if (!blocked(level, sample, sample.add(0, -1.2, 0))) return false;
        }
        return true;
    }

    private boolean blocked(ServerLevel level, Vec3 from, Vec3 to) {
        return level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, husk))
                .getType() == HitResult.Type.BLOCK;
    }
}
