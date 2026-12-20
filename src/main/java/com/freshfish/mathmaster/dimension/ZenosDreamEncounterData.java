package com.freshfish.mathmaster.dimension;

import java.util.*;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.saveddata.SavedData;

/** One shared encounter; native entities own health/equipment, this file owns only progression and identity. */
public final class ZenosDreamEncounterData extends SavedData {
    private static final Factory<ZenosDreamEncounterData> FACTORY = new Factory<>(ZenosDreamEncounterData::new, ZenosDreamEncounterData::load);
    final Set<UUID> greeted = new HashSet<>();
    final Map<UUID, Slot> slots = new LinkedHashMap<>();
    int wave, waveSize, intermission;
    long spawnTick;
    boolean complete;

    public static ZenosDreamEncounterData get(ServerLevel level) {
        if (!ZenosDream.isDream(level)) throw new IllegalArgumentException("Encounter belongs to the dream");
        return level.getDataStorage().computeIfAbsent(FACTORY, "mathmaster_zenos_dream_encounter");
    }
    public int wave() { return wave; }
    public int waveSize() { return waveSize; }
    public int intermission() { return intermission; }
    public boolean complete() { return complete; }
    public List<UUID> livingIds() { return slots.values().stream().filter(s -> !s.resolved).map(s -> s.id).toList(); }
    boolean active(UUID id) { var slot = slots.get(id); return !complete && slot != null && slot.spawned && !slot.resolved; }
    void begin(int players) {
        wave++;
        var roster = ZenosDreamWaves.roster(wave, players);
        waveSize = roster.size();
        slots.clear();
        for (var kind : roster) {
            var id=UUID.randomUUID(); slots.put(id, new Slot(id, kind));
        }
        setDirty();
    }
    void resolve(UUID id) {
        var slot=slots.get(id);
        if (slot!=null && !slot.resolved) { slot.resolved=true; setDirty(); }
    }
    static final class Slot {
        final UUID id;
        final ZenosDreamWaves.Kind kind;
        boolean spawned, resolved;
        long chunk = new ChunkPos(1,0).toLong();
        int farTicks;
        long nextSpawnTick;
        Slot(UUID id, ZenosDreamWaves.Kind kind) { this.id=id; this.kind=kind; }
    }
    private static ZenosDreamEncounterData load(CompoundTag tag, HolderLookup.Provider provider) {
        var data=new ZenosDreamEncounterData();
        data.wave=Math.clamp(tag.getInt("wave"),0,ZenosDreamWaves.WAVES);
        data.waveSize=Math.clamp(tag.getInt("wave_size"),0,ZenosDreamWaves.MAX_MEMBERS);
        data.intermission=Math.clamp(tag.getInt("intermission"),0,ZenosDreamEncounter.BETWEEN_WAVES);
        // Preserve completed three-wave worlds; active legacy members keep their old species/UUIDs.
        data.complete=tag.getBoolean("complete") && data.wave>=3;
        for(var entry:tag.getList("greeted",Tag.TAG_COMPOUND)) {
            var value=(CompoundTag)entry;
            if(value.hasUUID("id"))data.greeted.add(value.getUUID("id"));
        }
        for(var entry:tag.getList("members",Tag.TAG_COMPOUND)) {
            var value=(CompoundTag)entry;
            if(!value.hasUUID("id") || data.slots.size()>=ZenosDreamWaves.MAX_MEMBERS)continue;
            var slot=new Slot(value.getUUID("id"), ZenosDreamWaves.Kind.read(value.getString("kind"), data.wave));
            slot.spawned=value.getBoolean("spawned");slot.resolved=value.getBoolean("resolved");
            slot.chunk=value.getLong("chunk");slot.farTicks=Math.clamp(value.getInt("far_ticks"),0,200);
            data.slots.put(slot.id,slot);
        }
        return data;
    }
    @Override public CompoundTag save(CompoundTag tag, HolderLookup.Provider provider) {
        tag.putInt("wave",wave);tag.putInt("wave_size",waveSize);tag.putInt("intermission",intermission);tag.putBoolean("complete",complete);
        var players=new ListTag();
        greeted.stream().sorted().forEach(id->{var item=new CompoundTag();item.putUUID("id",id);players.add(item);});
        tag.put("greeted",players);
        var members=new ListTag();
        for(var slot:slots.values()) {
            var item=new CompoundTag();item.putUUID("id",slot.id);item.putBoolean("spawned",slot.spawned);item.putBoolean("resolved",slot.resolved);
            item.putString("kind",slot.kind.id());
            item.putLong("chunk",slot.chunk);item.putInt("far_ticks",slot.farTicks);members.add(item);
        }
        tag.put("members",members);return tag;
    }
}
