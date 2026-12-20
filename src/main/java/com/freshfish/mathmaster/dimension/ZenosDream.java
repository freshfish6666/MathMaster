package com.freshfish.mathmaster.dimension;

import com.freshfish.mathmaster.MathMaster;
import com.freshfish.mathmaster.init.ModAttachments;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.portal.DimensionTransition;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityTravelToDimensionEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerRespawnPositionEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

/** Shared dream world and per-player, transactional round-trip travel. */
@EventBusSubscriber(modid = MathMaster.MODID)
public final class ZenosDream {
    public static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath(MathMaster.MODID, "zenos_dream");
    public static final ResourceKey<Level> LEVEL = ResourceKey.create(Registries.DIMENSION, ID);
    public static final Vec3 ENTRANCE = new Vec3(0, 1, 0);
    private static final Set<UUID> MANAGED = new HashSet<>();
    private static final Map<UUID, ZenosDreamReturnData.Point> ENTERING = new HashMap<>();
    private ZenosDream() {}

    public static boolean isDream(Level level) { return level.dimension().equals(LEVEL); }
    private static ZenosDreamReturnData data(ServerPlayer player) { return player.getData(ModAttachments.ZENOS_DREAM_RETURN); }

    private static Vec3 entrance(ServerLevel level) { return ZenosDreamProgress.get(level).arrival(); }

    public static void prepare(ServerLevel level) {
        // The entrance crosses four chunks at the origin; only fill air, preserving existing construction.
        for (int x = -2; x <= 2; x++) for (int z = -2; z <= 2; z++) {
            BlockPos pos = new BlockPos(x, 0, z);
            if (level.getBlockState(pos).isAir()) {
                var block = x == 0 && z == 0 ? Blocks.BEDROCK : Blocks.OBSIDIAN;
                level.setBlock(pos, block.defaultBlockState(), Block.UPDATE_ALL);
            }
        }
    }

    public static boolean enter(ServerPlayer player) {
        if (!player.isAlive() || player.isRemoved() || isDream(player.level()) || MANAGED.contains(player.getUUID())) return false;
        ServerLevel dream = player.getServer().getLevel(LEVEL);
        if (dream == null) return false;
        prepare(dream);
        if (!ZenosDreamReset.entryReady(dream, entrance(dream))) return false;
        var previous = data(player).point();
        data(player).set(ZenosDreamReturnData.Point.capture(player));
        if (travel(player, dream, entrance(dream), player.getYRot(), player.getXRot())) {
            ZenosDreamProgress.get(dream).activateFirst();
            ZenosDreamEncounter.arrived(player);
            return true;
        }
        // Cancellation must not consume a saved return point or replace it with a failed entry.
        data(player).set(previous);
        return false;
    }

    public static boolean leave(ServerPlayer player) {
        if (!player.isAlive() || player.isRemoved() || !isDream(player.level())) return false;
        return returnToOrigin(player);
    }

    private static boolean returnToOrigin(ServerPlayer player) {
        var point = data(player).point();
        var level = point == null ? null : player.getServer().getLevel(ResourceKey.create(Registries.DIMENSION, point.dimension()));
        if (level != null && !isDream(level)) {
            if (!travel(player, level, new Vec3(point.x(), point.y(), point.z()), point.yaw(), point.pitch())) return false;
        } else {
            // Missing/corrupt origin data uses the normal external respawn destination, never the dream entrance.
            var fallback = outsideRespawn(player);
            if (!travel(player, fallback.newLevel(), fallback.pos(), fallback.yRot(), fallback.xRot())) return false;
        }
        data(player).clear();
        return true;
    }

    private static boolean travel(ServerPlayer player, ServerLevel level, Vec3 pos, float yaw, float pitch) {
        if (!MANAGED.add(player.getUUID())) return false;
        try {
            player.teleportTo(level, pos.x, pos.y, pos.z, Set.of(), yaw, pitch);
            boolean arrived = player.serverLevel() == level && player.position().distanceToSqr(pos) < .000001;
            if (arrived) { player.setDeltaMovement(Vec3.ZERO); player.resetFallDistance(); }
            return arrived;
        } finally { MANAGED.remove(player.getUUID()); }
    }

    private static DimensionTransition outsideRespawn(ServerPlayer player) {
        if (!player.getRespawnDimension().equals(LEVEL))
            return player.findRespawnPositionAndUseSpawnBlock(true, DimensionTransition.DO_NOTHING);
        return new DimensionTransition(player.getServer().overworld(), player, DimensionTransition.DO_NOTHING);
    }

    @SubscribeEvent public static void started(ServerStartedEvent event) {
        var dream = event.getServer().getLevel(LEVEL);
        if (dream != null) prepare(dream);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void loggingOut(PlayerEvent.PlayerLoggedOutEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        ENTERING.remove(player.getUUID());
        if (!isDream(player.level())) return;
        // NeoForge fires logout before PlayerList captures the level and saves/removes the player.
        if (player.isAlive()) returnToOrigin(player);
        else data(player).clear(); // A dead logout must not become a successful dream return.
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void loggingIn(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !isDream(player.level())) return;
        // Also recover autosaves/crashes or a protected logout that could not teleport before saving.
        if (player.isAlive()) returnToOrigin(player);
        else {
            var target = outsideRespawn(player);
            if (travel(player, target.newLevel(), target.pos(), target.yRot(), target.xRot())) data(player).clear();
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void respawning(PlayerRespawnPositionEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !isDream(event.getDimensionTransition().newLevel())) return;
        event.setDimensionTransition(new DimensionTransition(player.getServer().overworld(), player, DimensionTransition.DO_NOTHING));
        event.setCopyOriginalSpawnPosition(false);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void traveling(EntityTravelToDimensionEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || MANAGED.contains(player.getUUID())) return;
        // Normal play has no voluntary exit before the future finish portal. Managed logout/death
        // travel and the admin command retain their existing lifecycle and return-origin semantics.
        if(isDream(player.level())&&!event.getDimension().equals(LEVEL)&&player.isAlive()&&!player.hasPermissions(2)) {
            event.setCanceled(true);return;
        }
        ENTERING.remove(player.getUUID());
        if (!isDream(player.level()) && event.getDimension().equals(LEVEL) && player.isAlive())
            ENTERING.put(player.getUUID(), ZenosDreamReturnData.Point.capture(player));
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void changed(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || MANAGED.contains(player.getUUID())) return;
        var origin = ENTERING.remove(player.getUUID());
        if (event.getTo().equals(LEVEL) && isDream(player.level())) {
            if (origin != null) data(player).set(origin);
            prepare(player.serverLevel());
            if (travel(player, player.serverLevel(), entrance(player.serverLevel()), player.getYRot(), player.getXRot())) {
                ZenosDreamProgress.get(player.serverLevel()).activateFirst();
                ZenosDreamEncounter.arrived(player);
            }
        } else if (event.getFrom().equals(LEVEL) && !isDream(player.level()) && player.isAlive()) returnToOrigin(player);
    }

    @SubscribeEvent public static void stopped(ServerStoppedEvent event) { ENTERING.clear(); MANAGED.clear(); }
}
