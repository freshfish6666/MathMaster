package com.freshfish.mathmaster.dimension;

import com.freshfish.mathmaster.MathMaster;
import com.freshfish.mathmaster.network.ZenosDreamMusicPayload;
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

/** Sync changes and late joins; no timer packet, client saved state or per-wave audio restarts. */
@EventBusSubscriber(modid=MathMaster.MODID)
public final class ZenosDreamEncounterMusic {
    private static final Map<UUID,Boolean> SENT = new HashMap<>();
    private ZenosDreamEncounterMusic() {}
    public static boolean playing(int wave, boolean complete) { return !complete && wave>=1 && wave<=4; }
    static void sync(ServerPlayer player, boolean force) {
        boolean active=false;
        if(ZenosDream.isDream(player.level()) && player.isAlive() && !player.isRemoved()) {
            var data=ZenosDreamEncounterData.get(player.serverLevel()); active=playing(data.wave(),data.complete());
        }
        if(force || !Boolean.valueOf(active).equals(SENT.get(player.getUUID()))) {
            SENT.put(player.getUUID(),active);PacketDistributor.sendToPlayer(player,new ZenosDreamMusicPayload(active));
        }
    }
    @SubscribeEvent(priority=EventPriority.LOWEST) public static void tick(PlayerTickEvent.Post event) {
        if(event.getEntity() instanceof ServerPlayer player)sync(player,false);
    }
    @SubscribeEvent public static void login(PlayerEvent.PlayerLoggedInEvent event) { if(event.getEntity() instanceof ServerPlayer p)sync(p,true); }
    @SubscribeEvent public static void changed(PlayerEvent.PlayerChangedDimensionEvent event) { if(event.getEntity() instanceof ServerPlayer p)sync(p,true); }
    @SubscribeEvent public static void respawn(PlayerEvent.PlayerRespawnEvent event) { if(event.getEntity() instanceof ServerPlayer p)sync(p,true); }
    @SubscribeEvent public static void logout(PlayerEvent.PlayerLoggedOutEvent event) { SENT.remove(event.getEntity().getUUID()); }
    @SubscribeEvent public static void stopped(ServerStoppedEvent event) { SENT.clear(); }
}
