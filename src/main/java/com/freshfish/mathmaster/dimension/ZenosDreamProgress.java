package com.freshfish.mathmaster.dimension;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.Vec3;
import com.freshfish.mathmaster.entity.FiveEntity;

/** Shared dimension progress, independent of players and their external respawn points. */
public final class ZenosDreamProgress extends SavedData {
    private static final Factory<ZenosDreamProgress> FACTORY = new Factory<>(ZenosDreamProgress::new, ZenosDreamProgress::load);
    private boolean firstActivated;
    private boolean secondActivated;
    private int parkourCheckpoint;

    public static ZenosDreamProgress get(ServerLevel level) {
        if (!ZenosDream.isDream(level)) throw new IllegalArgumentException("Dream progress belongs to the dream dimension");
        return level.getDataStorage().computeIfAbsent(FACTORY, "mathmaster_zenos_dream_progress");
    }
    public boolean firstActivated() { return firstActivated; }
    public boolean secondActivated() { return secondActivated; }
    public int parkourCheckpoint() { return parkourCheckpoint; }
    public BlockPos checkpoint() { return parkourCheckpoint >= 3 ? ZenosDreamParkour.checkpoint(parkourCheckpoint)
            : secondActivated ? BlockPos.containing(arrival()).below() : BlockPos.ZERO; }
    /** Exact feet position: the second point is an entity surface, not a new bedrock block. */
    public Vec3 arrival() {
        if (parkourCheckpoint >= 3) return ZenosDreamParkour.feet(checkpoint());
        return secondActivated ? FiveEntity.DREAM_POSITION.add(0, FiveEntity.PLATFORM_HEIGHT, 0) : ZenosDream.ENTRANCE;
    }
    public void activateFirst() {
        if (!firstActivated) { firstActivated = true; setDirty(); }
    }
    public void activateSecond() {
        activateFirst();
        if (!secondActivated) { secondActivated = true; setDirty(); }
    }
    public void activateParkour(int stage) {
        if (stage < 3 || stage > 5) throw new IllegalArgumentException("Invalid parkour checkpoint");
        activateSecond();
        if (stage > parkourCheckpoint) { parkourCheckpoint = stage; setDirty(); }
    }
    private static ZenosDreamProgress load(CompoundTag tag, HolderLookup.Provider provider) {
        var data = new ZenosDreamProgress();
        data.firstActivated = tag.getBoolean("first_activated");
        data.secondActivated = tag.getBoolean("second_activated");
        data.parkourCheckpoint = Math.clamp(tag.getInt("parkour_checkpoint"), 0, 5);
        if (data.parkourCheckpoint < 3) data.parkourCheckpoint = 0;
        if (data.parkourCheckpoint >= 3) data.secondActivated = true;
        if (data.secondActivated) data.firstActivated = true;
        return data;
    }
    @Override public CompoundTag save(CompoundTag tag, HolderLookup.Provider provider) {
        tag.putBoolean("first_activated", firstActivated);
        tag.putBoolean("second_activated", secondActivated);
        tag.putInt("parkour_checkpoint", parkourCheckpoint);
        return tag;
    }
}
