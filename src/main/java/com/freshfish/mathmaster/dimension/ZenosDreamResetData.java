package com.freshfish.mathmaster.dimension;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;
public final class ZenosDreamResetData extends SavedData {
    private static final Factory<ZenosDreamResetData> FACTORY = new Factory<>(ZenosDreamResetData::new,ZenosDreamResetData::load);
    long generation;
    public static ZenosDreamResetData get(ServerLevel level) { return level.getDataStorage().computeIfAbsent(FACTORY,"mathmaster_zenos_dream_reset"); }
    private static ZenosDreamResetData load(CompoundTag tag,HolderLookup.Provider lookup) {
        var data=new ZenosDreamResetData();data.generation=Math.max(0,tag.getLong("generation"));return data;
    }
    @Override public CompoundTag save(CompoundTag tag,HolderLookup.Provider lookup) {tag.putLong("generation",generation);return tag;}
}
