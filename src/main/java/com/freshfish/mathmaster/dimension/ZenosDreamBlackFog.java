package com.freshfish.mathmaster.dimension;

import com.freshfish.mathmaster.MathMaster;
import com.freshfish.mathmaster.network.ZenosDreamBlackFogPayload;
import com.freshfish.mathmaster.network.ZenosDreamRunWarningPayload;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.damagesource.DamageContainer;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/** Unbounded Z half-space; no fog entities, block scans, chunk tickets or wall-sized packets. */
@EventBusSubscriber(modid = MathMaster.MODID)
public final class ZenosDreamBlackFog {
    public static final double BOTTOM = ZenosDreamWater.TOP + 1, TOP = 100;
    public static final int STOP_X = ZenosDreamParkour.FIFTH.getX() - 4, MAX_TICKS = STOP_X * 20;
    public static final ResourceKey<DamageType> DAMAGE = ResourceKey.create(Registries.DAMAGE_TYPE,
            ResourceLocation.fromNamespaceAndPath(MathMaster.MODID, "zenos_dream_black_fog"));
    private static final Map<UUID, Integer> SENT = new HashMap<>(), EXPOSURE = new HashMap<>();
    private ZenosDreamBlackFog() {}
    static void clearTransient() { SENT.clear(); EXPOSURE.clear(); }
    static boolean ready(ServerLevel level) {
        return ZenosDreamEncounterData.get(level).complete() && ZenosDreamParkourData.get(level).ready();
    }
    static void advance(ServerLevel level) {
        if (!ready(level)) return;
        var fog = ZenosDreamBlackFogData.get(level);
        fog.advance(); // First ready tick creates the front at X=0; every following tick adds 0.05 blocks.
        if (fog.elapsed() == 0) {
            for (ServerPlayer player : level.players()) {
                if (ZenosDreamEncounter.eligible(player) && player.connection.hasChannel(ZenosDreamRunWarningPayload.TYPE)) {
                    sync(player, false);
                    PacketDistributor.sendToPlayer(player, ZenosDreamRunWarningPayload.INSTANCE);
                }
            }
        }
        var progress = ZenosDreamProgress.get(level);
        int checkpoint = progress.parkourCheckpoint();
        if (checkpoint >= 3 && checkpoint < 5 && fog.front() >= ZenosDreamParkour.checkpoint(checkpoint).getX() - 4)
            progress.activateParkour(checkpoint + 1);
    }
    public static boolean touches(AABB box, double front) {
        return box.minX <= front && box.maxY > BOTTOM && box.minY < TOP;
    }
    public static boolean isDamage(DamageSource source) { return source.is(DAMAGE); }
    public static float damage(ServerPlayer player) {
        float amount = player.getMaxHealth() / 5;
        // Avoid a sixth tick caused only by float subtraction residue on unusual maximum health values.
        return player.getHealth() <= amount + player.getMaxHealth() * .000001f ? player.getHealth() : amount;
    }
    @SubscribeEvent(priority = EventPriority.LOWEST) public static void absorption(LivingIncomingDamageEvent event) {
        if (isDamage(event.getSource()))
            event.addReductionModifier(DamageContainer.Reduction.ABSORPTION, (container, reduction) -> 0);
    }
    static void hurtTick(ServerPlayer player) {
        var id = player.getUUID();
        if (!ZenosDreamEncounter.eligible(player)) { EXPOSURE.remove(id); return; }
        var level = player.serverLevel();
        var fog = ZenosDreamBlackFogData.get(level);
        if (!fog.active() || !ready(level) || !touches(player.getBoundingBox(), fog.front())) return;
        int exposure = EXPOSURE.getOrDefault(id, 0) + 1;
        if (exposure < 20) { EXPOSURE.put(id, exposure); return; }
        EXPOSURE.put(id, 0);
        var source = new DamageSource(level.registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(DAMAGE));
        player.hurt(source, damage(player)); // Native damage/death/keep-inventory path, never direct setHealth/die.
    }
    static int state(ServerPlayer player) {
        return ZenosDream.isDream(player.level()) && !player.isRemoved() && ready(player.serverLevel())
                ? ZenosDreamBlackFogData.get(player.serverLevel()).elapsed() : -1;
    }
    static void sync(ServerPlayer player, boolean force) {
        int elapsed = state(player);
        var old = SENT.get(player.getUUID());
        if (force || old == null || (elapsed < 0) != (old < 0) || elapsed / 20 != old / 20) {
            SENT.put(player.getUUID(), elapsed);
            PacketDistributor.sendToPlayer(player, new ZenosDreamBlackFogPayload(elapsed));
        }
    }
    @SubscribeEvent(priority = EventPriority.LOWEST) public static void tick(PlayerTickEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer player) { hurtTick(player); sync(player, false); }
    }
    @SubscribeEvent public static void login(PlayerEvent.PlayerLoggedInEvent event) { if (event.getEntity() instanceof ServerPlayer p) sync(p, true); }
    @SubscribeEvent public static void changed(PlayerEvent.PlayerChangedDimensionEvent event) {
        EXPOSURE.remove(event.getEntity().getUUID());
        if (event.getEntity() instanceof ServerPlayer p) sync(p, true);
    }
    @SubscribeEvent public static void respawn(PlayerEvent.PlayerRespawnEvent event) {
        EXPOSURE.remove(event.getEntity().getUUID());
        if (event.getEntity() instanceof ServerPlayer p) sync(p, true);
    }
    @SubscribeEvent public static void logout(PlayerEvent.PlayerLoggedOutEvent event) {
        var id = event.getEntity().getUUID(); SENT.remove(id); EXPOSURE.remove(id);
    }
    @SubscribeEvent public static void stopped(ServerStoppedEvent event) { SENT.clear(); EXPOSURE.clear(); }
}
