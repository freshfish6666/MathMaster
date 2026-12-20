package com.freshfish.mathmaster.dimension;

import com.freshfish.mathmaster.MathMaster;
import com.freshfish.mathmaster.dimension.CourtPuzzle.Station;
import com.freshfish.mathmaster.network.CourtShowPayload;
import com.freshfish.mathmaster.network.CourtStatePayload;
import com.freshfish.mathmaster.worldgen.CourtLayout;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

@EventBusSubscriber(modid = MathMaster.MODID)
public final class CourtObservations {
    private static final Map<ServerPlayer, CourtObservations> ACTIVE = new WeakHashMap<>();
    private final CourtPuzzle.Focus focus = new CourtPuzzle.Focus();
    private CourtStatePayload sent;

    @SubscribeEvent
    public static void levelTick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level) || !DigitalDimension.LEVEL.equals(level.dimension())) return;
        CourtAudience.tick();
        if (!CourtProgress.get(level).tick(level)) return;
        // This is the one dimension-wide handoff. Preserve personal focus without sampling it twice.
        for (ServerPlayer player : level.players()) {
            var observer = ACTIVE.get(player);
            if (observer == null || observer.sent == null || observer.sent.sky()) continue;
            var old = observer.sent;
            observer.sent = new CourtStatePayload(true, old.court(), old.solved(), old.station(), old.ticks(), old.rewards());
            if (player.connection.hasChannel(CourtStatePayload.TYPE)) PacketDistributor.sendToPlayer(player, observer.sent);
        }
    }

    @SubscribeEvent
    public static void tick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !DigitalDimension.LEVEL.equals(player.level().dimension())
                || player.tickCount % CourtPuzzle.SAMPLE != 0) return;
        if (!player.isAlive()) {
            ACTIVE.remove(player);
            return;
        }
        var observer = ACTIVE.computeIfAbsent(player, ignored -> new CourtObservations());
        // Avoid looking up structure references ten times per second in the open wasteland.
        if (observer.sent != null && observer.sent.court().isEmpty() && player.tickCount % 10 != 0) return;
        observer.sample(player, CourtProgress.get(player.serverLevel()));
    }

    private void send(ServerPlayer player, CourtProgress data, CourtStatePayload state, boolean opening) {
        var previous = sent;
        if (state.equals(previous)) return;
        if (previous != null && !previous.court().equals(state.court())) CourtAudience.end(player);
        sent = state;
        if (!player.connection.hasChannel(CourtStatePayload.TYPE)) return;
        PacketDistributor.sendToPlayer(player, state);
        // The optional clock follows the location and is sent once per visit, never on sky/loot changes.
        if (state.solved() == CourtPuzzle.ALL && (previous == null || previous.solved() != CourtPuzzle.ALL
                || !previous.court().equals(state.court()))) {
            var court = state.court().orElseThrow();
            long start = data.showStart(court);
            if (start >= 0 && player.connection.hasChannel(CourtShowPayload.TYPE)) {
                PacketDistributor.sendToPlayer(player, new CourtShowPayload(court.origin(), start));
                if (opening) CourtAudience.begin(player, court, start);
            }
        }
    }

    private void sample(ServerPlayer player, CourtProgress data) {
        var level = player.serverLevel();
        var local = CourtLayout.find(level, player.blockPosition());
        if (local.isEmpty()) {
            focus.reset();
            send(player, data, CourtStatePayload.outside(data.skyAwakened()), false);
            return;
        }
        var court = local.get();
        if (sent != null && !local.equals(sent.court())) focus.reset();
        int solved = data.solved(court);
        Station active = data.target(court);
        Station nearby = active != null && !player.isSpectator() && active.contains(court, player.position())
                ? active : null;
        Vec3 target = CourtPuzzle.center(court);
        boolean opening = false;
        if (focus.sample(nearby, nearby != null && visible(level, player, target))
                && data.solve(court, nearby, player)) {
            solved = data.solved(court);
            active = data.target(court);
            focus.reset();
            level.playSound(null, player.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME,
                    SoundSource.BLOCKS, 1.4F, .75F + .22F * Integer.bitCount(solved));
            if (solved == CourtPuzzle.ALL) {
                opening = true;
                level.playSound(null, BlockPos.containing(target), SoundEvents.BEACON_ACTIVATE,
                        SoundSource.BLOCKS, 3.5F, .9F);
            }
        }
        data.advance(level, court);
        var state = new CourtStatePayload(data.skyAwakened(), local, solved,
                active == null ? -1 : active.ordinal(), focus.ticks(), data.rewards(court));
        send(player, data, state, opening);
        // Only the actual solve captures the audience. A clock sync (even later this tick) never enrolls anyone.
        if (opening) {
            for (ServerPlayer other : level.players()) {
                if (other != player) openFor(other, data, state);
            }
        }
    }

    static void openFor(ServerPlayer other, CourtProgress data, CourtStatePayload solved) {
        if (!other.isAlive() || !solved.court().equals(CourtLayout.find(other.serverLevel(), other.blockPosition()))) return;
        var observer = ACTIVE.computeIfAbsent(other, ignored -> new CourtObservations());
        observer.focus.reset();
        observer.send(other, data, solved, true);
    }

    private static boolean visible(ServerLevel level, ServerPlayer player, Vec3 target) {
        Vec3 eye = player.getEyePosition();
        if (!CourtPuzzle.facing(eye, player.getLookAngle(), target)) return false;
        // Ray casting must not load missing chunks at the edge of a short server view distance.
        BlockPos from = BlockPos.containing(eye), to = BlockPos.containing(target);
        for (int x = Math.min(from.getX(), to.getX()) >> 4; x <= Math.max(from.getX(), to.getX()) >> 4; x++) {
            for (int z = Math.min(from.getZ(), to.getZ()) >> 4; z <= Math.max(from.getZ(), to.getZ()) >> 4; z++) {
                if (level.getChunkSource().getChunkNow(x, z) == null) return false;
            }
        }
        return level.clip(new ClipContext(eye, target, ClipContext.Block.COLLIDER,
                ClipContext.Fluid.NONE, player)).getType() == HitResult.Type.MISS;
    }

    @SubscribeEvent
    public static void changedDimension(PlayerEvent.PlayerChangedDimensionEvent event) { ACTIVE.remove(event.getEntity()); }

    @SubscribeEvent
    public static void loggedOut(PlayerEvent.PlayerLoggedOutEvent event) { ACTIVE.remove(event.getEntity()); }
}
