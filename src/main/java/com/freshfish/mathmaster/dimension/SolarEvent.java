package com.freshfish.mathmaster.dimension;

import static com.freshfish.mathmaster.dimension.SolarPattern.*;

import com.freshfish.mathmaster.init.ModItems;
import com.freshfish.mathmaster.network.SolarPayload;
import com.freshfish.mathmaster.network.SolarPayload.Mark;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.Difficulty;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** Server-owned cues. The marks sent at lock are the same immutable geometry used to resolve a hit. */
final class SolarEvent {
    private static final int MAX_PER_WAVE = 16;
    private static final int RANGE = 128;
    private static final float ROCK_RADIUS = 2.5F, BEAM_RADIUS = 3.5F;
    private final SolarPattern pattern;
    private final List<Mark> marks = new ArrayList<>();
    private final List<SolarPayload.Loft> lofts = new ArrayList<>(6);
    // Independent audiences prevent a concurrent rain warning from rearming a spent beam.
    private final Map<ServerPlayer, List<Mark>> rainWarnings = new IdentityHashMap<>();
    private final Map<ServerPlayer, Mark> beamWarnings = new IdentityHashMap<>();
    private final Map<ServerPlayer, Pull> lifting = new IdentityHashMap<>();

    private static final class Pull {
        final int start;
        int protection;
        Pull(int start) { this.start = start; }
    }

    SolarEvent(SolarPattern pattern) { this.pattern = pattern; }
    SolarPattern pattern() { return pattern; }

    SolarPayload snapshot(ServerPlayer viewer, long start) {
        return new SolarPayload(start, pattern, marks.stream().filter(mark -> nearby(viewer, mark)).toList(),
                lofts.stream().filter(block -> viewer.position().distanceToSqr(block.origin()) <= RANGE*RANGE).toList());
    }

    private static boolean nearby(ServerPlayer player, Mark mark) {
        return player.position().distanceToSqr(mark.point()) <= RANGE*RANGE;
    }

    boolean impactDue(long age) {
        if (pattern == BLESSING) return age == GIFT;
        for (int i = 0; i < pattern.waves(); i++) if (pattern.waveTick(i) == age) return true;
        for (int i = 0; i < pattern.beams(); i++) if (pattern.fireTick(i) == age) return true;
        return pattern == TRIPLE && SolarUplift.index(age) >= 0;
    }

    /** True requests an immediate snapshot, even between the normal once-per-second heartbeats. */
    boolean tick(ServerLevel level, List<ServerPlayer> players, ServerPlayer target, int age) {
        if (pattern == BLESSING) {
            if (age == GIFT) SkyBlessing.SUN.apply(level, players);
            return false;
        }
        rainWarnings.keySet().removeIf(p -> !vulnerable(level, p) || !players.contains(p));
        beamWarnings.keySet().removeIf(p -> !vulnerable(level, p) || !players.contains(p));
        boolean changed = marks.removeIf(mark -> age >= mark.tick() + (mark.meteor() ? 20 : pattern.burn() + 16));
        for (int i = 0; i < pattern.waves(); i++) {
            int waveTick = pattern.waveTick(i);
            if (age == waveTick - FALL && ZenithEvents.exposed(level, target)) {
                rain(level, players, target, i, waveTick);
                changed = true;
            }
            if (age == waveTick) land(level, i);
        }
        for (int i = 0; i < pattern.beams(); i++) {
            int lead = pattern.fireTick(i) - age - pattern.lock();
            if (lead >= 0 && lead <= pattern.follow() && lead % 4 == 0) {
                aim(level, players, target, i, lead == 0);
                changed = true;
            }
        }
        for (var mark : marks) {
            if (mark.meteor()) continue;
            int elapsed = age - mark.tick();
            if (elapsed == 0) sound(level, mark, SoundEvents.WARDEN_SONIC_BOOM, 1.7F, 1.2F);
            if (elapsed >= 0 && elapsed < pattern.burn()) {
                if (elapsed == 0 || pattern == BEAM) fire(level, mark, age);
                lifting.entrySet().removeIf(entry -> !vulnerable(level, entry.getKey()) || !players.contains(entry.getKey())
                        || !pull(level, entry.getKey(), entry.getValue(), mark, age));
            }
            if (elapsed == pattern.burn()) {
                lifting.clear();
                beamWarnings.clear();
            }
        }
        if (pattern == TRIPLE) {
            changed |= lofts.removeIf(block -> age >= block.tick() + SolarPattern.FLIGHT);
            int index = SolarUplift.index(age);
            if (index >= 0 && ZenithEvents.exposed(level, target)) {
                var block = SolarUplift.attempt(level, target, age, index, marks);
                if (block != null) {
                    lofts.add(block);
                    changed = true;
                }
            }
        }
        return changed;
    }

    private static boolean vulnerable(ServerLevel level, ServerPlayer player) {
        return level.getDifficulty() != Difficulty.PEACEFUL && ZenithEvents.eligible(level, player)
                && player.connection.hasChannel(SolarPayload.TYPE) && player.gameMode.getGameModeForPlayer().isSurvival()
                && !player.getAbilities().invulnerable && !player.getAbilities().flying && !player.isFallFlying()
                && !player.isPassenger() && !player.isVehicle() && ZenithEvents.exposed(level, player);
    }

    private void rain(ServerLevel level, List<ServerPlayer> players, ServerPlayer target, int wave, int tick) {
        int population = (int)players.stream().filter(player -> ZenithEvents.eligible(level, player)).count();
        int count = pattern.meteorCount(population);
        int inner = pattern == TWINS ? 0 : 1;
        double phase = level.random.nextDouble() * Math.TAU;
        var incoming = new ArrayList<Mark>(count);
        for (int i = 0; i < count; i++) {
            double angle = phase + i * Math.TAU / (count - inner);
            double radius = i < inner ? 0 : (count > 9 ? 9 : 6) + (count > 9 ? 2 : 5) * level.random.nextDouble();
            int x = target.getBlockX() + (int)Math.round(radius * Math.cos(angle));
            int z = target.getBlockZ() + (int)Math.round(radius * Math.sin(angle));
            Vec3 point = surface(level, x, z);
            if (point == null) continue;
            var direction = new Vec3(.36 + .12 * Math.cos(angle), 1, -.25 + .12 * Math.sin(angle)).normalize();
            incoming.add(new Mark(tick, wave * MAX_PER_WAVE + i, point, direction, ROCK_RADIUS, true));
        }
        if (incoming.isEmpty()) return;
        marks.addAll(incoming);
        sound(level, incoming.getFirst(), SoundEvents.FIREWORK_ROCKET_LAUNCH, 1.4F, .65F);
        for (var player : players) {
            if (!vulnerable(level, player)) continue;
            var seen = incoming.stream().filter(mark -> nearby(player, mark)).toList();
            if (!seen.isEmpty()) rainWarnings.put(player, seen);
        }
    }

    private static Vec3 surface(ServerLevel level, int x, int z) {
        var chunk = level.getChunkSource().getChunkNow(x >> 4, z >> 4);
        if (chunk == null) return null;
        var floor = new BlockPos(x, chunk.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z), z);
        if (floor.getY() + 1 < 76 || !level.isInWorldBounds(floor.above()) || !chunk.getFluidState(floor).isEmpty()) return null;
        return Vec3.atBottomCenterOf(floor.above());
    }

    private void land(ServerLevel level, int wave) {
        boolean reward = pattern != TWINS && (wave == 0 || level.random.nextInt(4) == 0);
        int audible = 0;
        for (var mark : marks) {
            if (!mark.meteor() || mark.tick() != pattern.waveTick(wave)) continue;
            Vec3 point = mark.point();
            var pos = BlockPos.containing(point);
            // A new roof cancels the impact rather than relocating it onto its builder.
            if (!point.equals(surface(level, pos.getX(), pos.getZ()))) continue;
            if (audible++ < 3) sound(level, mark, SoundEvents.GENERIC_EXPLODE.value(), .95F, .86F + .05F * (mark.index() % 4));
            if (reward) {
                var shard = new ItemEntity(level, point.x, point.y + .1, point.z, new ItemStack(ModItems.CORONA_SHARD.get()), 0, .15, 0);
                shard.setDefaultPickUpDelay();
                level.addFreshEntity(shard);
                reward = false;
            }
            rainWarnings.entrySet().removeIf(entry -> {
                var player = entry.getKey();
                var delta = player.position().subtract(point);
                if (Math.abs(delta.y) > 2.5 || delta.horizontalDistanceSqr() > mark.radius() * mark.radius()
                        || !entry.getValue().contains(mark) || !clear(level, player, point.add(0, .25, 0))) return false;
                player.hurt(level.damageSources().source(DamageTypes.FALLING_BLOCK), 5);
                return true;
            });
        }
        rainWarnings.clear();
    }

    private void aim(ServerLevel level, List<ServerPlayer> players, ServerPlayer target, int index, boolean lock) {
        marks.removeIf(mark -> !mark.meteor() && mark.index() == index);
        if (!ZenithEvents.exposed(level, target)) return;
        double angle = level.getTimeOfDay(0) * Math.TAU;
        var direction = new Vec3(-Math.sin(angle), Math.cos(angle), pattern.offset(index) / 100).normalize();
        Vec3 point = target.position();
        if (lock) {
            Vec3 ground = surface(level, target.getBlockX(), target.getBlockZ());
            if (ground != null && ground.y <= point.y && point.y - ground.y <= 2) {
                point = new Vec3(point.x, ground.y, point.z);
            }
        }
        var mark = new Mark(pattern.fireTick(index), index, point, direction, BEAM_RADIUS, false);
        marks.add(mark);
        if (lock) {
            sound(level, mark, SoundEvents.RESPAWN_ANCHOR_CHARGE, 1.65F, 1.1F);
            for (var player : players) {
                if (vulnerable(level, player) && nearby(player, mark)) beamWarnings.put(player, mark);
            }
        }
    }

    private void fire(ServerLevel level, Mark mark, int age) {
        beamWarnings.entrySet().removeIf(entry -> {
            var player = entry.getKey();
            if (entry.getValue() != mark || !inBeam(player, mark)
                    || !clear(level, player, player.getEyePosition().add(mark.direction().scale(12)))) return false;
            if (player.hurt(level.damageSources().lightningBolt(), pattern.damage()) && player.isAlive()) {
                lifting.put(player, new Pull(age));
            }
            // Consume the warning even when an existing immunity window rejects the hit.
            return true;
        });
    }

    private static boolean inBeam(ServerPlayer player, Mark mark) {
        Vec3 delta = player.position().subtract(mark.point());
        double radius2 = mark.radius() * mark.radius();
        // Use the displayed circular footprint near the ground, even at a very low solar angle.
        if (Math.abs(delta.y) <= 2) return delta.horizontalDistanceSqr() <= radius2;
        return delta.y > 0 && delta.dot(mark.direction()) > 0 && delta.cross(mark.direction()).lengthSqr() <= radius2;
    }

    private static boolean clear(ServerLevel level, ServerPlayer player, Vec3 to) {
        var from = player.getEyePosition();
        return loaded(level, new AABB(from, to).inflate(.001))
                && level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player))
                        .getType() == HitResult.Type.MISS;
    }

    private static boolean loaded(ServerLevel level, AABB box) {
        for (int x = Mth.floor(box.minX / 16); x <= Mth.floor(box.maxX / 16); x++) {
            for (int z = Mth.floor(box.minZ / 16); z <= Mth.floor(box.maxZ / 16); z++) {
                if (level.getChunkSource().getChunkNow(x, z) == null) return false;
            }
        }
        return true;
    }

    private boolean pull(ServerLevel level, ServerPlayer player, Pull pull, Mark mark, int age) {
        int elapsed = age - pull.start;
        int duration = Math.min(pattern.lift(), mark.tick()+pattern.burn()-pull.start);
        if (elapsed >= duration) return false;
        Vec3 delta = player.position().subtract(mark.point());
        if (elapsed > 0 && (delta.lengthSqr() > 48 * 48
                || delta.cross(mark.direction()).lengthSqr() > mark.radius() * mark.radius())) return false;
        Vec3 step = mark.direction().scale(.23 + .54 * Math.sin(Math.PI * elapsed / duration));
        var swept = player.getBoundingBox().expandTowards(step);
        if (swept.maxY >= level.getMaxBuildHeight() || !loaded(level, swept)
                || !level.getWorldBorder().isWithinBounds(swept) || !level.noCollision(player, swept)) return false;
        Vec3 next = player.position().add(step);
        int protection = protectionTicks(level, next);
        if (elapsed == duration - 1) protection = Math.max(protection, protectionTicks(level, next.add(step.scale(10))));
        if (protection > pull.protection) {
            var old = player.getEffect(MobEffects.SLOW_FALLING);
            int remaining = protection - elapsed;
            if (old == null || old.endsWithin(remaining - 1)) {
                player.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, remaining, 0,
                        old != null && old.isAmbient(), old != null && old.isVisible(), old == null || old.showIcon()));
            }
            pull.protection = protection;
        }
        if (!player.hasEffect(MobEffects.SLOW_FALLING)) return false;
        player.resetFallDistance();
        player.setDeltaMovement(step);
        player.connection.send(new ClientboundSetEntityMotionPacket(player));
        player.hurtMarked = false;
        return true;
    }

    private int protectionTicks(ServerLevel level, Vec3 next) {
        int base = pattern == BEAM ? 200 : pattern == TRIPLE ? 140 : 100;
        var pos = BlockPos.containing(next);
        var chunk = level.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4);
        if (chunk == null) return base;
        int y = chunk.getHeight(Heightmap.Types.MOTION_BLOCKING, pos.getX(), pos.getZ()) + 1;
        int ledge = Mth.ceil((next.y - y - (pattern == BEAM ? 34 : 12)) / 16);
        return base + 36 * Math.clamp(ledge, 0, 24);
    }

    private static void sound(ServerLevel level, Mark mark, SoundEvent sound, float volume, float pitch) {
        Vec3 p = mark.point();
        level.playSound(null, p.x, p.y, p.z, sound, SoundSource.WEATHER, volume, pitch);
    }
}
