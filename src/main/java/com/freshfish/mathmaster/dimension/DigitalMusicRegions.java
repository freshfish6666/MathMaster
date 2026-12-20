package com.freshfish.mathmaster.dimension;

import com.freshfish.mathmaster.MathMaster;
import com.freshfish.mathmaster.network.DigitalMusicAreaPayload;
import com.freshfish.mathmaster.worldgen.CollatzForestLayout;
import com.freshfish.mathmaster.worldgen.DigitalStrata;
import com.freshfish.mathmaster.worldgen.FairyValleyLayout;
import com.freshfish.mathmaster.worldgen.FractalCityLayout;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

@EventBusSubscriber(modid = MathMaster.MODID)
public final class DigitalMusicRegions {
    private static final ResourceLocation COURT = ResourceLocation.fromNamespaceAndPath(MathMaster.MODID, "returning_court");
    private static final Map<ServerPlayer, DigitalMusicArea> SENT = new WeakHashMap<>();

    private DigitalMusicRegions() {}

    @SubscribeEvent
    public static void tick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !player.isAlive()
                || !DigitalDimension.LEVEL.equals(player.level().dimension()) || player.tickCount % 5 != 0
                || !player.connection.hasChannel(DigitalMusicAreaPayload.TYPE)) return;
        var area = at(player.serverLevel(), player.blockPosition());
        if (area != null && SENT.put(player, area) != area) {
            PacketDistributor.sendToPlayer(player, new DigitalMusicAreaPayload(area));
        }
    }

    @SubscribeEvent
    public static void changedDimension(PlayerEvent.PlayerChangedDimensionEvent event) { SENT.remove(event.getEntity()); }

    @SubscribeEvent
    public static void loggedOut(PlayerEvent.PlayerLoggedOutEvent event) { SENT.remove(event.getEntity()); }

    public static DigitalMusicArea at(ServerLevel level, BlockPos pos) {
        if (!DigitalDimension.LEVEL.equals(level.dimension())) return null;
        var chunk = level.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4);
        if (chunk == null) return null;
        if (pos.getY() < 54) return DigitalMusicArea.SEA; // The bedrock separator starts at Y=54.
        if (pos.getY() < 88) return DigitalMusicArea.CAVES;
        var biome = level.getBiome(pos);
        if (insideCourt(level, chunk, pos)) return DigitalMusicArea.RETURNING_COURT;
        if (biome.is(FractalCityLayout.BIOME)) return DigitalMusicArea.FRACTAL_CITY;
        if (underRock(chunk, pos)) return DigitalMusicArea.CAVES;
        if (biome.is(FairyValleyLayout.BIOME)) return DigitalMusicArea.FAIRY_VALLEY;
        if (biome.is(CollatzForestLayout.BIOME)) return DigitalMusicArea.FOREST;
        return biome.is(DigitalDimension.WASTELAND_BIOME) ? DigitalMusicArea.WASTELAND : DigitalMusicArea.OTHER;
    }

    private static boolean underRock(LevelChunk chunk, BlockPos pos) {
        if (chunk.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, pos.getX() & 15, pos.getZ() & 15) < pos.getY() + 2) return false;
        var roof = pos.mutable();
        for (int y = pos.getY() + 2; y <= pos.getY() + 12; y++) {
            if (DigitalStrata.isRock(chunk.getBlockState(roof.setY(y)))) return true;
        }
        return false;
    }

    private static boolean insideCourt(ServerLevel level, LevelChunk chunk, BlockPos pos) {
        var structure = level.registryAccess().registryOrThrow(Registries.STRUCTURE).get(COURT);
        if (structure == null) return false;
        for (long reference : chunk.getReferencesForStructure(structure)) {
            var startChunk = level.getChunkSource().getChunkNow(ChunkPos.getX(reference), ChunkPos.getZ(reference));
            if (startChunk == null) continue;
            var start = startChunk.getStartForStructure(structure);
            if (start != null && start.isValid() && start.getBoundingBox().isInside(pos)) return true;
        }
        return false;
    }
}
