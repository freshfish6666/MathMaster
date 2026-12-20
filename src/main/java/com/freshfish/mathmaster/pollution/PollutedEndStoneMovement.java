package com.freshfish.mathmaster.pollution;

import com.freshfish.mathmaster.MathMaster;
import com.freshfish.mathmaster.advancement.MathAdvancements;
import com.freshfish.mathmaster.block.DigitallyPollutedEndStoneBlock;
import com.freshfish.mathmaster.init.ModAttachments;
import com.freshfish.mathmaster.init.ModBlocks;
import com.freshfish.mathmaster.mixin.EndStoneMiningAccess;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.BlockSnapshot;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.level.ChunkEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

/** Loaded-block index and player-owned 60/30 hysteresis; no block entities, chunk tickets or save migration. */
@EventBusSubscriber(modid = MathMaster.MODID)
public final class PollutedEndStoneMovement {
    public static final int RANGE = 32, MOVE_TICKS = 20;
    private static final int CHUNK_RADIUS = (RANGE + 15) / 16;
    private static final int SECTION_VISITS_PER_TICK = 64;
    private static final int FULL_SCANS_PER_TICK = 4;
    private static final Map<ServerLevel, LevelState> LEVELS = new IdentityHashMap<>();
    private PollutedEndStoneMovement() {}

    private static LevelState state(ServerLevel level) { return LEVELS.computeIfAbsent(level, ignored -> new LevelState()); }
    public static void add(ServerLevel level, BlockPos pos) {
        state(level).chunks.computeIfAbsent(ChunkPos.asLong(pos), ignored -> new HashSet<>()).add(pos.immutable());
    }
    public static void remove(ServerLevel level, BlockPos pos) {
        var state = LEVELS.get(level);
        if (state == null) return;
        long key = ChunkPos.asLong(pos);
        var positions = state.chunks.get(key);
        if (positions != null) {
            positions.remove(pos);
            if (positions.isEmpty() && !state.pending.containsKey(key)) state.chunks.remove(key);
        }
        state.active.remove(pos);
    }

    @SubscribeEvent public static void chunkLoad(ChunkEvent.Load event) {
        if (event.getLevel() instanceof ServerLevel level && event.getChunk() instanceof LevelChunk chunk) {
            LevelState state = state(level);
            long key = chunk.getPos().toLong();
            state.pending.put(key, new ChunkScan(chunk));
            // A saved spread schedule can resume before the movement index is rebuilt.
            if (chunk.hasData(ModAttachments.POLLUTED_END_STONE_SPREAD))
                state.chunks.computeIfAbsent(key, ignored -> new HashSet<>());
        }
    }
    @SubscribeEvent public static void chunkUnload(ChunkEvent.Unload event) {
        if (!(event.getLevel() instanceof ServerLevel level) || !(event.getChunk() instanceof LevelChunk chunk)) return;
        var state = LEVELS.get(level);
        if (state == null) return;
        state.pending.remove(chunk.getPos().toLong());
        var positions = state.chunks.remove(chunk.getPos().toLong());
        if (positions != null) positions.forEach(state.active::remove);
    }
    @SubscribeEvent public static void unload(LevelEvent.Unload event) { LEVELS.remove(event.getLevel()); }
    @SubscribeEvent public static void stop(ServerStoppedEvent event) { LEVELS.clear(); }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void tick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level)) return;
        LevelState state = state(level);
        indexLoadedChunks(level, state);
        PollutedEndStoneSpread.tick(level, state.chunks.keySet());
        List<ServerPlayer> eligible = eligiblePlayers(level, state);
        Set<BlockPos> mining = new HashSet<>();
        for (ServerPlayer player : level.players()) {
            if (!player.isAlive() || player.isRemoved() || player.gameMode.getGameModeForPlayer() != GameType.SURVIVAL) continue;
            var access = (EndStoneMiningAccess) player.gameMode;
            if (access.mathmaster$isDestroyingBlock() && player.canInteractWithBlock(access.mathmaster$destroyPos(), 0))
                mining.add(access.mathmaster$destroyPos());
        }
        Map<BlockPos, ServerPlayer> targets = new HashMap<>();
        for (ServerPlayer player : eligible) {
            int cx = player.blockPosition().getX() >> 4, cz = player.blockPosition().getZ() >> 4;
            for (int x = cx - CHUNK_RADIUS; x <= cx + CHUNK_RADIUS; x++) for (int z = cz - CHUNK_RADIUS; z <= cz + CHUNK_RADIUS; z++) {
                var positions = state.chunks.get(ChunkPos.asLong(x, z));
                if (positions == null) continue;
                for (BlockPos pos : positions) {
                    double distance = rangeDistance(player, pos);
                    if (distance > RANGE * RANGE) continue;
                    ServerPlayer previous = targets.get(pos);
                    if (previous == null || prefer(player, previous, pos, state.active.get(pos))) targets.put(pos, player);
                }
            }
        }
        for (BlockPos pos : new ArrayList<>(state.active.keySet())) {
            if (!targets.containsKey(pos)) {
                state.active.remove(pos);
                activeFlag(level, pos, false);
            }
        }
        long now = level.getGameTime();
        targets.forEach((pos, player) -> {
            Motion motion = state.active.computeIfAbsent(pos, p -> new Motion(now + 1 + Math.floorMod(p.hashCode(), MOVE_TICKS)));
            motion.target = player;
            activeFlag(level, pos, true);
        });
        var due = state.active.entrySet().stream().filter(entry -> entry.getValue().nextMove <= now)
                .sorted(Comparator.comparingDouble(entry -> rangeDistance(entry.getValue().target, entry.getKey())))
                .map(entry -> Map.entry(entry.getKey(), entry.getValue())).toList();
        Map<ServerPlayer, EndStoneRoutes> routes = new IdentityHashMap<>();
        // A whole island can move on one tick. Count each actual target only once after protection checks.
        Set<ServerPlayer> chased = level.dimension() == Level.END && !due.isEmpty() ? new HashSet<>() : null;
        for (var entry : due) {
            BlockPos from = entry.getKey(); Motion motion = entry.getValue();
            if (state.active.get(from) != motion) continue;
            if (mining.contains(from)) continue; // Vanilla START holds it until vanilla ABORT/STOP/target change.
            motion.nextMove = now + MOVE_TICKS;
            var route = routes.computeIfAbsent(motion.target, player -> new EndStoneRoutes(level, player));
            BlockPos to = route.next(level, from);
            if (to != null && move(level, from, to, motion.target)) {
                // onRemove/onPlace update the index; keep this stone's own cooldown across its step.
                state.active.put(to, motion);
                if (chased != null) chased.add(motion.target);
            }
        }
        if (chased != null) chased.forEach(player -> MathAdvancements.award(player, "end/stone"));
    }

    private static List<ServerPlayer> eligiblePlayers(ServerLevel level, LevelState state) {
        Set<UUID> present = new HashSet<>();
        List<ServerPlayer> eligible = new ArrayList<>();
        for (ServerPlayer player : level.players()) {
            UUID id = player.getUUID(); present.add(id);
            if (!player.isAlive() || player.isRemoved() || player.gameMode.getGameModeForPlayer() != GameType.SURVIVAL) {
                state.eligible.remove(id); continue;
            }
            int pollution = player.getData(ModAttachments.DIGITAL_POLLUTION).getValue();
            if (pollution >= 60) state.eligible.add(id);
            else if (pollution < 30) state.eligible.remove(id);
            if (state.eligible.contains(id)) eligible.add(player);
        }
        state.eligible.retainAll(present);
        return eligible;
    }

    private static boolean prefer(ServerPlayer player, ServerPlayer previous, BlockPos pos, Motion motion) {
        int comparison = Double.compare(rangeDistance(player, pos), rangeDistance(previous, pos));
        if (comparison != 0) return comparison < 0;
        if (motion != null && (motion.target == player || motion.target == previous)) return motion.target == player;
        return player.getUUID().compareTo(previous.getUUID()) < 0;
    }
    private static double rangeDistance(ServerPlayer player, BlockPos pos) {
        return player.position().distanceToSqr(pos.getX() + .5, pos.getY() + .5, pos.getZ() + .5);
    }
    private static void activeFlag(ServerLevel level, BlockPos pos, boolean active) {
        if (level.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4) == null) return;
        var block = level.getBlockState(pos);
        if (DigitallyPollutedEndStoneBlock.isOrdinary(block) && block.getValue(DigitallyPollutedEndStoneBlock.ACTIVE) != active)
            level.setBlock(pos, block.setValue(DigitallyPollutedEndStoneBlock.ACTIVE, active), Block.UPDATE_CLIENTS);
    }

    private static void indexLoadedChunks(ServerLevel level, LevelState state) {
        int visits = SECTION_VISITS_PER_TICK;
        int scans = FULL_SCANS_PER_TICK;
        var queued = state.pending.entrySet().iterator();
        while (queued.hasNext() && visits > 0 && scans > 0) {
            var entry = queued.next();
            ChunkScan pending = entry.getValue();
            LevelChunk chunk = pending.chunk;
            // Stale entries also count against the budget.
            visits--;
            if (level.getChunkSource().getChunkNow(chunk.getPos().x, chunk.getPos().z) != chunk) {
                queued.remove();
                continue;
            }
            var sections = chunk.getSections();
            while (pending.nextSection < sections.length && visits > 0 && scans > 0) {
                int i = pending.nextSection++;
                visits--;
                var section = sections[i];
                if (!section.maybeHas(DigitallyPollutedEndStoneBlock::isOrdinary)) continue;
                scans--;
                int baseY = chunk.getSectionYFromSectionIndex(i) * 16;
                for (int y = 0; y < 16; y++) for (int z = 0; z < 16; z++) for (int x = 0; x < 16; x++) {
                    if (!DigitallyPollutedEndStoneBlock.isOrdinary(section.getBlockState(x, y, z))) continue;
                    BlockPos pos = new BlockPos(chunk.getPos().getMinBlockX() + x, baseY + y, chunk.getPos().getMinBlockZ() + z);
                    add(level, pos); activeFlag(level, pos, false);
                }
            }
            if (pending.nextSection == sections.length) {
                // Live placement/removal updates this same index between scan batches.
                long key = entry.getKey();
                var actual = state.chunks.getOrDefault(key, Set.of());
                PollutedEndStoneSpread.reconcile(chunk, actual);
                if (actual.isEmpty()) state.chunks.remove(key);
                queued.remove();
            }
        }
    }

    /** Two-cell transfer: only air can receive it, and vetoed/reentrant edits never get overwritten. */
    private static boolean move(ServerLevel level, BlockPos from, BlockPos to, ServerPlayer target) {
        if (!validCells(level, from, to) || !level.mayInteract(target, from) || !level.mayInteract(target, to)) return false;
        var original = level.getBlockState(from);
        var air = level.getBlockState(to);
        int spreadRemaining = PollutedEndStoneSpread.remaining(level, from);
        var snapshots = List.of(BlockSnapshot.create(level.dimension(), level, to),
                BlockSnapshot.create(level.dimension(), level, from));
        int quiet = Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS;
        if (!level.setBlock(to, original, quiet)) return false;
        var empty = Blocks.AIR.defaultBlockState();
        if (!level.setBlock(from, empty, quiet)) {
            if (level.getBlockState(to) == original) level.setBlock(to, air, quiet);
            return false;
        }
        // Autonomous movement is never a player break: vein miners act on BreakEvent immediately.
        // Both original cells remain visible to protection handlers; null actor also avoids fake placements.
        var event = new BlockEvent.EntityMultiPlaceEvent(snapshots, original, null) {
            // NeoForge 21.1 uses the replaced snapshot for null actors by default.
            @Override public BlockState getPlacedBlock() { return original; }
            @Override public BlockState getState() { return original; }
        };
        boolean denied = NeoForge.EVENT_BUS.post(event).isCanceled();
        if (denied || level.getBlockState(from) != empty || level.getBlockState(to) != original) {
            if (level.getBlockState(to) == original) level.setBlock(to, air, quiet);
            if (level.getBlockState(from) == empty) {
                level.setBlock(from, original, quiet);
                PollutedEndStoneSpread.setRemaining(level, from, spreadRemaining);
            }
            return false;
        }
        level.sendBlockUpdated(from, original, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
        level.sendBlockUpdated(to, air, original, Block.UPDATE_CLIENTS);
        if (level.getBlockState(to).is(original.getBlock())) PollutedEndStoneSpread.setRemaining(level, to, spreadRemaining);
        for (BlockPos pos : List.of(from, to)) {
            level.getBlockState(pos).updateNeighbourShapes(level, pos, Block.UPDATE_ALL);
            level.updateNeighborsAt(pos, original.getBlock());
        }
        return true;
    }
    private static boolean validCells(ServerLevel level, BlockPos from, BlockPos to) {
        return from.distManhattan(to) == 1 && !level.isOutsideBuildHeight(to)
                && level.getWorldBorder().isWithinBounds(from) && level.getWorldBorder().isWithinBounds(to)
                && level.getChunkSource().getChunkNow(from.getX() >> 4, from.getZ() >> 4) != null
                && level.getChunkSource().getChunkNow(to.getX() >> 4, to.getZ() >> 4) != null
                && DigitallyPollutedEndStoneBlock.isOrdinary(level.getBlockState(from))
                && level.getBlockState(to).isAir() && level.getFluidState(to).isEmpty();
    }

    private static final class LevelState {
        private final Map<Long, Set<BlockPos>> chunks = new HashMap<>();
        private final Map<Long, ChunkScan> pending = new LinkedHashMap<>();
        private final Set<UUID> eligible = new HashSet<>();
        private final Map<BlockPos, Motion> active = new HashMap<>();
    }
    private static final class ChunkScan {
        private final LevelChunk chunk;
        private int nextSection;
        private ChunkScan(LevelChunk chunk) { this.chunk = chunk; }
    }
    private static final class Motion {
        private long nextMove;
        private ServerPlayer target;
        private Motion(long nextMove) { this.nextMove = nextMove; }
    }
}
