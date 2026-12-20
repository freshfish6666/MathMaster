package com.freshfish.mathmaster.pollution;

import it.unimi.dsi.fastutil.longs.Long2LongOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.neoforged.neoforge.common.util.INBTSerializable;

/** Chunk-local loaded time: saving remaining delays avoids both offline catch-up and per-block tick updates. */
public final class PollutedEndStoneSpreadData implements INBTSerializable<CompoundTag> {
    private long clock;
    private final Long2LongOpenHashMap due = new Long2LongOpenHashMap();
    private final TreeMap<Long, LongOpenHashSet> batches = new TreeMap<>();

    public PollutedEndStoneSpreadData() { due.defaultReturnValue(-1); }

    void put(BlockPos pos, int remaining) {
        long key = pos.asLong();
        remove(pos);
        long at = clock + Math.clamp(remaining, 1, PollutedEndStoneSpread.INTERVAL);
        due.put(key, at);
        batches.computeIfAbsent(at, ignored -> new LongOpenHashSet()).add(key);
    }
    void remove(BlockPos pos) {
        long key = pos.asLong(), at = due.remove(key);
        var batch = batches.get(at);
        if (batch != null) { batch.remove(key); if (batch.isEmpty()) batches.remove(at); }
    }
    int remaining(BlockPos pos) {
        long at = due.get(pos.asLong());
        return at < 0 ? PollutedEndStoneSpread.INTERVAL : (int) Math.clamp(at - clock, 0, PollutedEndStoneSpread.INTERVAL);
    }
    boolean isDue(BlockPos pos) { long at = due.get(pos.asLong()); return at >= 0 && at <= clock; }
    void reconcile(Set<BlockPos> actual) {
        for (long key : due.keySet().toLongArray()) if (!actual.contains(BlockPos.of(key))) remove(BlockPos.of(key));
        for (BlockPos pos : actual) if (!due.containsKey(pos.asLong())) put(pos, PollutedEndStoneSpread.INTERVAL);
    }
    List<BlockPos> advance() {
        clock++;
        List<BlockPos> ready = new ArrayList<>();
        while (!batches.isEmpty() && batches.firstKey() <= clock) {
            var batch = batches.pollFirstEntry();
            for (long key : batch.getValue()) if (due.get(key) == batch.getKey()) ready.add(BlockPos.of(key));
        }
        return ready;
    }

    @Override public CompoundTag serializeNBT(HolderLookup.Provider provider) {
        CompoundTag tag = new CompoundTag();
        long[] positions = new long[due.size()];
        int[] remaining = new int[due.size()];
        int i = 0;
        for (var entry : due.long2LongEntrySet()) {
            positions[i] = entry.getLongKey();
            remaining[i++] = (int) Math.clamp(entry.getLongValue() - clock, 1, PollutedEndStoneSpread.INTERVAL);
        }
        tag.putLongArray("positions", positions);
        tag.putIntArray("remaining", remaining);
        return tag;
    }
    @Override public void deserializeNBT(HolderLookup.Provider provider, CompoundTag tag) {
        clock = 0; due.clear(); batches.clear();
        long[] positions = tag.getLongArray("positions");
        int[] remaining = tag.getIntArray("remaining");
        for (int i = 0; i < Math.min(positions.length, remaining.length); i++) put(BlockPos.of(positions[i]), remaining[i]);
    }
}
