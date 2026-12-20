package com.freshfish.mathmaster.dimension;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

public final class FairyValleyLetterPopulation extends SavedData {
    public static final int LIMIT = 27;
    private static final Factory<FairyValleyLetterPopulation> FACTORY = new Factory<>(
            FairyValleyLetterPopulation::new, FairyValleyLetterPopulation::load);
    private final Map<UUID, Long> residents = new HashMap<>();

    public static FairyValleyLetterPopulation get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(FACTORY, "mathmaster_fairy_valley_letters");
    }

    public int count(long region) {
        int count = 0;
        for (long residentRegion : residents.values()) if (residentRegion == region) count++;
        return count;
    }

    public void track(UUID id, long region) {
        Long previous = residents.get(id);
        if (previous != null && previous == region) return;
        residents.put(id, region);
        setDirty();
    }

    public void forget(UUID id) {
        if (residents.remove(id) != null) setDirty();
    }

    private static FairyValleyLetterPopulation load(CompoundTag tag, HolderLookup.Provider registries) {
        var population = new FairyValleyLetterPopulation();
        for (Tag item : tag.getList("Residents", Tag.TAG_COMPOUND)) {
            if (item instanceof CompoundTag resident && resident.hasUUID("Id")) {
                population.residents.put(resident.getUUID("Id"), resident.getLong("Region"));
            }
        }
        return population;
    }

    @Override public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        var list = new ListTag();
        residents.forEach((id, region) -> {
            var resident = new CompoundTag();
            resident.putUUID("Id", id);
            resident.putLong("Region", region);
            list.add(resident);
        });
        tag.put("Residents", list);
        return tag;
    }
}
