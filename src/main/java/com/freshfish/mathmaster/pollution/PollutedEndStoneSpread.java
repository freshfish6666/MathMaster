package com.freshfish.mathmaster.pollution;

import com.freshfish.mathmaster.block.DigitallyPollutedEndStoneBlock;
import com.freshfish.mathmaster.init.ModAttachments;
import com.freshfish.mathmaster.init.ModBlocks;
import java.util.ArrayList;
import java.util.Collection;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.BlockSnapshot;
import net.neoforged.neoforge.event.level.BlockEvent;

/** Six-face environmental spread, independent of player eligibility and randomTickSpeed. */
public final class PollutedEndStoneSpread {
    public static final int INTERVAL = 200;
    private PollutedEndStoneSpread() {}

    private static LevelChunk loaded(ServerLevel level, BlockPos pos) {
        return level.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4);
    }
    public static void add(ServerLevel level, BlockPos pos) { setRemaining(level, pos, INTERVAL); }
    public static void remove(ServerLevel level, BlockPos pos) {
        var chunk = loaded(level, pos);
        if (chunk != null && chunk.hasData(ModAttachments.POLLUTED_END_STONE_SPREAD)) {
            chunk.getData(ModAttachments.POLLUTED_END_STONE_SPREAD).remove(pos); chunk.setUnsaved(true);
        }
    }
    static int remaining(ServerLevel level, BlockPos pos) {
        var chunk = loaded(level, pos);
        return chunk == null ? INTERVAL : chunk.getData(ModAttachments.POLLUTED_END_STONE_SPREAD).remaining(pos);
    }
    static void setRemaining(ServerLevel level, BlockPos pos, int remaining) {
        var chunk = loaded(level, pos);
        if (chunk != null) {
            chunk.getData(ModAttachments.POLLUTED_END_STONE_SPREAD).put(pos, remaining); chunk.setUnsaved(true);
        }
    }
    static void reconcile(LevelChunk chunk, Set<BlockPos> actual) {
        if (!actual.isEmpty() || chunk.hasData(ModAttachments.POLLUTED_END_STONE_SPREAD)) {
            chunk.getData(ModAttachments.POLLUTED_END_STONE_SPREAD).reconcile(actual); chunk.setUnsaved(true);
        }
    }

    static void tick(ServerLevel level, Collection<Long> indexedChunks) {
        List<Attempt> ready = new ArrayList<>();
        // Advance every loaded chunk before any conversion, so cross-chunk newborns also wait a full 200 ticks.
        for (long key : List.copyOf(indexedChunks)) {
            var chunk = level.getChunkSource().getChunkNow(ChunkPos.getX(key), ChunkPos.getZ(key));
            if (chunk == null) continue;
            var data = chunk.getData(ModAttachments.POLLUTED_END_STONE_SPREAD);
            for (BlockPos pos : data.advance()) ready.add(new Attempt(pos, data));
            chunk.setUnsaved(true);
        }
        for (Attempt attempt : ready) {
            BlockPos pos = attempt.pos();
            if (!attempt.data().isDue(pos) || loaded(level, pos) == null) continue;
            if (!DigitallyPollutedEndStoneBlock.isOrdinary(level.getBlockState(pos))) {
                remove(level, pos); continue;
            }
            setRemaining(level, pos, INTERVAL);
            List<BlockPos> candidates = new ArrayList<>(6);
            for (Direction direction : Direction.values()) {
                BlockPos next = pos.relative(direction);
                if (valid(level, next) && level.getBlockState(next).is(Blocks.END_STONE)) candidates.add(next);
            }
            if (candidates.isEmpty()) continue;
            BlockPos target = candidates.get(level.random.nextInt(candidates.size()));
            if (level.random.nextInt(5) == 0) convert(level, pos, target);
        }
    }
    private static boolean valid(ServerLevel level, BlockPos pos) {
        return !level.isOutsideBuildHeight(pos) && level.getWorldBorder().isWithinBounds(pos) && loaded(level, pos) != null;
    }
    private static void convert(ServerLevel level, BlockPos source, BlockPos target) {
        if (!valid(level, source) || !valid(level, target)
                || !DigitallyPollutedEndStoneBlock.isOrdinary(level.getBlockState(source))
                || !level.getBlockState(target).is(Blocks.END_STONE)) return;
        BlockState before = level.getBlockState(target), after = ModBlocks.DIGITALLY_POLLUTED_END_STONE.get().defaultBlockState();
        var snapshot = BlockSnapshot.create(level.dimension(), level, target);
        int quiet = Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS;
        if (!level.setBlock(target, after, quiet)) return;
        // Non-player placement snapshots retain the old state; expose the proposed state through the event getters.
        var event = new BlockEvent.EntityPlaceEvent(snapshot, level.getBlockState(source), null) {
            @Override public BlockState getPlacedBlock() { return after; }
            @Override public BlockState getState() { return after; }
        };
        boolean denied = NeoForge.EVENT_BUS.post(event).isCanceled();
        if (denied || !valid(level, source) || !DigitallyPollutedEndStoneBlock.isOrdinary(level.getBlockState(source))
                || level.getBlockState(target) != after) {
            if (level.getBlockState(target) == after) level.setBlock(target, before, quiet);
            return;
        }
        level.sendBlockUpdated(target, before, after, Block.UPDATE_CLIENTS);
        // Bulk neighbor updates query unloaded chunks. Notify only loaded neighbors at the spread boundary.
        var sides = EnumSet.noneOf(Direction.class);
        for (Direction direction : Direction.values()) if (valid(level, target.relative(direction))) sides.add(direction);
        var notification = new BlockEvent.NeighborNotifyEvent(level, target, after, sides, false);
        if (!NeoForge.EVENT_BUS.post(notification).isCanceled()) for (Direction direction : notification.getNotifiedSides()) {
            BlockPos neighbor = target.relative(direction);
            if (!valid(level, neighbor)) continue;
            level.neighborShapeChanged(direction.getOpposite(), after, neighbor, target, Block.UPDATE_ALL, 512);
            level.neighborChanged(neighbor, after.getBlock(), target);
        }
    }
    private record Attempt(BlockPos pos, PollutedEndStoneSpreadData data) {}
}
