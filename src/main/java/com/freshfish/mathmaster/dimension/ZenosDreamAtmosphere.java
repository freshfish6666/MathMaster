package com.freshfish.mathmaster.dimension;

import com.freshfish.mathmaster.MathMaster;
import com.freshfish.mathmaster.network.ZenosDreamAtmospherePayload;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/** Derive ambience from existing saved progress, without writing shared vanilla weather data. */
@EventBusSubscriber(modid = MathMaster.MODID)
public final class ZenosDreamAtmosphere {
    private static final Map<UUID, ZenosDreamAtmospherePayload> SENT = new HashMap<>();
    private ZenosDreamAtmosphere() {}
    static ZenosDreamAtmospherePayload state(ServerPlayer player) {
        boolean storm = ZenosDream.isDream(player.level()) && !player.isRemoved()
                && ZenosDreamEncounterData.get(player.serverLevel()).complete();
        boolean music = storm && player.isAlive() && ZenosDreamParkourData.get(player.serverLevel()).ready();
        return new ZenosDreamAtmospherePayload(storm, music);
    }
    static void sync(ServerPlayer player, boolean force) {
        var state = state(player);
        if (force || !state.equals(SENT.get(player.getUUID()))) {
            SENT.put(player.getUUID(), state);
            PacketDistributor.sendToPlayer(player, state);
        }
    }
    @SubscribeEvent(priority = EventPriority.LOWEST) public static void tick(PlayerTickEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer player) sync(player, false);
    }
    @SubscribeEvent public static void login(PlayerEvent.PlayerLoggedInEvent event) { if (event.getEntity() instanceof ServerPlayer p) sync(p, true); }
    @SubscribeEvent public static void changed(PlayerEvent.PlayerChangedDimensionEvent event) { if (event.getEntity() instanceof ServerPlayer p) sync(p, true); }
    @SubscribeEvent public static void respawn(PlayerEvent.PlayerRespawnEvent event) { if (event.getEntity() instanceof ServerPlayer p) sync(p, true); }
    @SubscribeEvent public static void logout(PlayerEvent.PlayerLoggedOutEvent event) { SENT.remove(event.getEntity().getUUID()); }
    @SubscribeEvent public static void stopped(ServerStoppedEvent event) { SENT.clear(); }
}
