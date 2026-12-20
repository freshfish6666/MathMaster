package com.freshfish.mathmaster.dimension;

import com.freshfish.mathmaster.MathMaster;
import java.util.Map;
import net.minecraft.network.protocol.game.ClientboundSetChunkCacheRadiusPacket;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

/** Per-dimension chunk tracking limit and vanilla client cache-radius synchronization. */
@EventBusSubscriber(modid = MathMaster.MODID)
public final class DimensionViewDistance {
    public static final int DIGITAL_LIMIT = 7;
    private static final Map<ResourceKey<Level>, Integer> LIMITS = Map.of(
            DigitalDimension.LEVEL, DIGITAL_LIMIT, ZenosDream.LEVEL, 7);

    private DimensionViewDistance() {}

    public static int cap(ServerLevel level, int distance) {
        return Math.min(distance, LIMITS.getOrDefault(level.dimension(), distance));
    }

    private static void sync(ServerPlayer player) {
        int distance = cap(player.serverLevel(), player.getServer().getPlayerList().getViewDistance());
        player.connection.send(new ClientboundSetChunkCacheRadiusPacket(distance));
    }

    public static void syncLimitedLevels(MinecraftServer server) {
        for (var dimension : LIMITS.keySet()) {
            var level = server.getLevel(dimension);
            if (level != null) level.players().forEach(DimensionViewDistance::sync);
        }
    }

    @SubscribeEvent
    public static void changed(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) sync(player);
    }

    @SubscribeEvent
    public static void login(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) sync(player);
    }

    @SubscribeEvent
    public static void respawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) sync(player);
    }
}
