package com.freshfish.mathmaster.dimension;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

/** One shared monotonic clock. Reaching the cap also persists the permanent stop. */
public final class ZenosDreamBlackFogData extends SavedData {
    private static final Factory<ZenosDreamBlackFogData> FACTORY = new Factory<>(ZenosDreamBlackFogData::new, ZenosDreamBlackFogData::load);
    private int elapsed = -1;
    public static ZenosDreamBlackFogData get(ServerLevel level) {
        if (!ZenosDream.isDream(level)) throw new IllegalArgumentException("Black fog belongs to the dream");
        return level.getDataStorage().computeIfAbsent(FACTORY, "mathmaster_zenos_dream_black_fog");
    }
    public int elapsed() { return elapsed; }
    public boolean active() { return elapsed >= 0; }
    public boolean stopped() { return elapsed == ZenosDreamBlackFog.MAX_TICKS; }
    public double front() { return Math.max(0, elapsed) / 20.0; }
    void advance() {
        if (!stopped()) { elapsed++; setDirty(); }
    }
    private static ZenosDreamBlackFogData load(CompoundTag tag, HolderLookup.Provider provider) {
        var data = new ZenosDreamBlackFogData();
        if (tag.contains("elapsed_ticks", Tag.TAG_INT)) data.elapsed = Math.clamp(tag.getInt("elapsed_ticks"), -1, ZenosDreamBlackFog.MAX_TICKS);
        return data;
    }
    @Override public CompoundTag save(CompoundTag tag, HolderLookup.Provider provider) {
        tag.putInt("elapsed_ticks", elapsed); return tag;
    }
}
