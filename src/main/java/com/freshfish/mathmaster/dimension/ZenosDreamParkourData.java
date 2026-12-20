package com.freshfish.mathmaster.dimension;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

/** Shared placement cursor and per-player completion; independent of player death/clone data. */
public final class ZenosDreamParkourData extends SavedData {
    private static final Factory<ZenosDreamParkourData> FACTORY = new Factory<>(ZenosDreamParkourData::new, ZenosDreamParkourData::load);
    private int placedChunks;
    private final Set<UUID> completed = new HashSet<>();
    private final Set<UUID> pending = new HashSet<>();

    public static ZenosDreamParkourData get(ServerLevel level) {
        if (!ZenosDream.isDream(level)) throw new IllegalArgumentException("Parkour belongs to the dream");
        return level.getDataStorage().computeIfAbsent(FACTORY, "mathmaster_zenos_dream_parkour");
    }
    public int placedChunks() { return placedChunks; }
    public boolean ready() { return placedChunks == ZenosDreamParkour.CHUNK_COUNT; }
    void placedChunk() { if (!ready()) { placedChunks++; setDirty(); } }
    public boolean completed(UUID id) { return completed.contains(id); }
    public boolean pending(UUID id) { return pending.contains(id); }
    boolean finish(UUID id) {
        if (!completed.add(id)) return false;
        pending.add(id); setDirty(); return true;
    }
    void delivered(UUID id) { if (pending.remove(id)) setDirty(); }

    private static ZenosDreamParkourData load(CompoundTag tag, HolderLookup.Provider provider) {
        var data = new ZenosDreamParkourData();
        data.placedChunks = Math.clamp(tag.getInt("placed_chunks"), 0, ZenosDreamParkour.CHUNK_COUNT);
        for (var entry : tag.getList("completed", Tag.TAG_COMPOUND)) {
            var value = (CompoundTag) entry;
            if (value.hasUUID("id")) data.completed.add(value.getUUID("id"));
        }
        for (var entry : tag.getList("pending", Tag.TAG_COMPOUND)) {
            var value = (CompoundTag) entry;
            if (value.hasUUID("id") && data.completed.contains(value.getUUID("id"))) data.pending.add(value.getUUID("id"));
        }
        return data;
    }
    @Override public CompoundTag save(CompoundTag tag, HolderLookup.Provider provider) {
        tag.putInt("placed_chunks", placedChunks);
        tag.put("completed", ids(completed)); tag.put("pending", ids(pending)); return tag;
    }
    private static ListTag ids(Set<UUID> values) {
        var result = new ListTag();
        values.stream().sorted().forEach(id -> { var entry = new CompoundTag(); entry.putUUID("id", id); result.add(entry); });
        return result;
    }
}
