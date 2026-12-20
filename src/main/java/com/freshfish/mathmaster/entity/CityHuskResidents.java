package com.freshfish.mathmaster.entity;

import com.freshfish.mathmaster.MathMaster;
import com.freshfish.mathmaster.dimension.DigitalDimension;
import com.freshfish.mathmaster.network.CityHuntStatePayload;
import com.freshfish.mathmaster.worldgen.FractalCityLayout;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import net.neoforged.neoforge.common.util.FakePlayer;

@EventBusSubscriber(modid = MathMaster.MODID)
public final class CityHuskResidents extends SavedData {
    private static final Factory<CityHuskResidents> FACTORY =
            new Factory<>(CityHuskResidents::new, CityHuskResidents::load);
    private static final TicketType<UUID> TICKET = TicketType.create("mathmaster_city_husk", UUID::compareTo, 40);
    private static final int TICKET_RADIUS = 3;
    private final Map<UUID, Resident> residents = new HashMap<>();
    private final Map<UUID, ChunkPos> tickets = new HashMap<>();
    private final Map<BlockPos, CityHuskEncounter> encounters = new HashMap<>();
    private final HashSet<CityHuskEncounter> running = new HashSet<>();
    private final Map<CityHusk, Long> retiring = new HashMap<>();
    private final Map<ServerPlayer, CityHuntStatePayload> sent = new HashMap<>();

    void retire(CityHusk husk, long end) {
        retiring.put(husk, end);
    }

    static CityHuskResidents get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(FACTORY, "mathmaster_city_husks");
    }

    static boolean eligible(ServerPlayer player, BlockPos city) {
        return player.isAlive() && !player.isRemoved() && !player.hasDisconnected() && !(player instanceof FakePlayer)
                && !player.isCreative() && !player.isSpectator()
                && FractalCityLayout.containsCity(city, player.blockPosition());
    }

    CityHuskEncounter encounter(BlockPos city) {
        return encounters.computeIfAbsent(city, CityHuskEncounter::new);
    }

    void activate(CityHuskEncounter encounter) {
        running.add(encounter);
    }

    boolean tracked(UUID id) {
        return residents.containsKey(id);
    }

    void track(CityHusk husk, BlockPos city) {
        var current = new Resident(city, husk.chunkPosition());
        if (!current.equals(residents.put(husk.getUUID(), current))) setDirty();
    }

    void forget(ServerLevel level, UUID id) {
        release(level, id);
        if (residents.remove(id) != null) setDirty();
    }

    @SubscribeEvent
    public static void afterLevelTick(LevelTickEvent.Post event) {
        if (event.getLevel() instanceof ServerLevel level && level.dimension().equals(DigitalDimension.LEVEL)) {
            get(level).refresh(level);
        }
    }

    // Apply the shell after armor, including against large individual hits from a falling mace.
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void protectResident(LivingDamageEvent.Pre event) {
        if (event.getEntity() instanceof CityHusk husk && husk.citySummoned() && event.getNewDamage() > 0
                && !event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            event.setNewDamage(Math.min(2.5F, event.getNewDamage() * .10F));
        }
    }

    void refresh(ServerLevel level) {
        CityHuskFinale.tick(level);
        if (residents.isEmpty() && encounters.isEmpty()) return;
        retiring.entrySet().removeIf(entry -> {
            if (entry.getKey().isRemoved()) return true;
            if (level.getGameTime() < entry.getValue()) return false;
            entry.getKey().discard();
            return true;
        });
        sent.keySet().removeIf(player -> player.isRemoved() || player.hasDisconnected() || player.level() != level);
        var activeCities = new HashSet<BlockPos>();
        for (ServerPlayer player : level.players()) {
            BlockPos city = FractalCityLayout.cityOrigin(player.chunkPosition());
            boolean present = eligible(player, city);
            var encounter = present ? encounters.get(city) : null;
            if (encounter == null) {
                var previous = sent.remove(player);
                if (previous != null) new CityHuntStatePayload(previous.city(), false, List.of()).send(player);
            } else {
                var state = encounter.snapshot();
                if (sent.put(player, state) != state) state.send(player);
            }
            if (present && activeCities.add(city) && encounter != null && encounter.available()) {
                running.add(encounter);
            }
        }
        running.removeIf(encounter -> !encounter.update(level, this, activeCities));
        if (level.getGameTime() % 10 != 0) return;
        var iterator = residents.entrySet().iterator();
        while (iterator.hasNext()) {
            var entry = iterator.next();
            UUID id = entry.getKey();
            Resident resident = entry.getValue();
            if (!activeCities.contains(resident.city())) {
                release(level, id);
                continue;
            }
            var previous = tickets.get(id);
            if (resident.chunk().equals(previous) && level.areEntitiesLoaded(previous.toLong())
                    && !(level.getEntity(id) instanceof CityHusk)) {
                release(level, id);
                iterator.remove();
                setDirty();
                continue;
            }
            if (previous != null && !previous.equals(resident.chunk())) release(level, id);
            // Keep only the boss and its immediate route ticking while its own city has players.
            level.getChunkSource().addRegionTicket(TICKET, resident.chunk(), TICKET_RADIUS, id, true);
            tickets.put(id, resident.chunk());
        }
    }

    private void release(ServerLevel level, UUID id) {
        var chunk = tickets.remove(id);
        if (chunk != null) level.getChunkSource().removeRegionTicket(TICKET, chunk, TICKET_RADIUS, id, true);
    }

    private static CityHuskResidents load(CompoundTag tag, HolderLookup.Provider registries) {
        var index = new CityHuskResidents();
        for (Tag item : tag.getList("Residents", Tag.TAG_COMPOUND)) {
            if (item instanceof CompoundTag entry && entry.hasUUID("Id")) {
                index.residents.put(entry.getUUID("Id"),
                        new Resident(BlockPos.of(entry.getLong("City")), new ChunkPos(entry.getLong("Chunk"))));
            }
        }
        for (Tag item : tag.getList("Encounters", Tag.TAG_COMPOUND)) {
            if (!(item instanceof CompoundTag entry) || !entry.contains("City", Tag.TAG_LONG)) continue;
            BlockPos city = BlockPos.of(entry.getLong("City"));
            if (!FractalCityLayout.cityOrigin(new ChunkPos(city)).equals(city)) continue;
            var encounter = CityHuskEncounter.load(city, entry);
            index.encounters.put(city, encounter);
            if (encounter.hasResident()) index.activate(encounter);
        }
        return index;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        var list = new ListTag();
        residents.forEach((id, resident) -> {
            var entry = new CompoundTag();
            entry.putUUID("Id", id);
            entry.putLong("City", resident.city().asLong());
            entry.putLong("Chunk", resident.chunk().toLong());
            list.add(entry);
        });
        tag.put("Residents", list);
        var cities = new ListTag();
        encounters.values().forEach(encounter -> cities.add(encounter.save()));
        tag.put("Encounters", cities);
        return tag;
    }

    private record Resident(BlockPos city, ChunkPos chunk) {}
}
