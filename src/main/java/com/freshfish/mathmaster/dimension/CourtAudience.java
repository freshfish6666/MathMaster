package com.freshfish.mathmaster.dimension;

import com.freshfish.mathmaster.MathMaster;
import com.freshfish.mathmaster.axiom.GeodesicSkill;
import com.freshfish.mathmaster.axiom.PrismBeamSkill;
import com.freshfish.mathmaster.axiom.ReturnSkill;
import com.freshfish.mathmaster.entity.FourSoulLock;
import com.freshfish.mathmaster.network.CourtLeavePayload;
import com.freshfish.mathmaster.network.CourtWatchPayload;
import com.freshfish.mathmaster.worldgen.CourtLayout;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityInvulnerabilityCheckEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;
import net.neoforged.neoforge.event.entity.living.LivingKnockBackEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.level.ExplosionKnockbackEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/** Short-lived server sessions keyed by the current player instance, never by a saved player ID. */
@EventBusSubscriber(modid = MathMaster.MODID)
public final class CourtAudience {
    private record Session(CourtLayout court, long start, Vec3 feet) {}
    private static final Map<ServerPlayer, Session> ACTIVE = new WeakHashMap<>();

    private CourtAudience() {}

    static void begin(ServerPlayer player, CourtLayout court, long start) {
        if (player.level().getGameTime() != start || !ready(player) || ACTIVE.containsKey(player)
                || !player.connection.hasChannel(CourtWatchPayload.TYPE)
                || !player.connection.hasChannel(CourtLeavePayload.TYPE)) return;
        ACTIVE.put(player, new Session(court, start, player.position()));
        PacketDistributor.sendToPlayer(player, new CourtWatchPayload(court.origin(), start, true));
    }

    private static boolean ready(ServerPlayer player) {
        return DigitalDimension.LEVEL.equals(player.level().dimension()) && !player.isChangingDimension()
                && !player.hasDisconnected() && player.isAlive() && !player.isSpectator() && player.getCamera() == player
                && player.onGround() && !player.isSleeping() && !player.isPassenger() && !player.isVehicle()
                && !player.getAbilities().flying && !player.isFallFlying() && !player.isInWaterOrBubble() && !player.isInLava()
                && !player.isUsingItem() && player.containerMenu == player.inventoryMenu
                && !FourSoulLock.controlled(player) && !GeodesicSkill.isActive(player)
                && !ReturnSkill.isCharging(player) && PrismBeamSkill.phase(player) == 0;
    }

    public static boolean watching(ServerPlayer player) {
        Session show = ACTIVE.get(player);
        if (show == null) return false;
        long age = player.level().getGameTime() - show.start;
        return age >= 0 && age < CourtShow.DURATION && ready(player)
                && show.feet.distanceToSqr(player.position()) <= 1.5 * 1.5
                && CourtProgress.get(player.serverLevel()).showStart(show.court) == show.start;
    }

    static void tick() {
        if (ACTIVE.isEmpty()) return;
        for (ServerPlayer player : List.copyOf(ACTIVE.keySet())) {
            if (!watching(player)) end(player);
        }
    }

    public static void leave(ServerPlayer player, CourtLeavePayload request) {
        Session show = ACTIVE.get(player);
        if (show != null && show.start == request.startTick() && show.court.origin().equals(request.origin())) end(player);
    }

    static void end(ServerPlayer player) {
        Session show = ACTIVE.remove(player);
        if (show != null && !player.hasDisconnected() && player.connection.hasChannel(CourtWatchPayload.TYPE)) {
            PacketDistributor.sendToPlayer(player, new CourtWatchPayload(show.court.origin(), show.start, false));
        }
    }

    @SubscribeEvent
    public static void logout(PlayerEvent.PlayerLoggedOutEvent event) { ACTIVE.remove(event.getEntity()); }

    @SubscribeEvent
    public static void changeLevel(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) end(player);
    }

    @SubscribeEvent
    public static void death(LivingDeathEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) end(player);
    }

    // Override only this damage check, before shields or other on-hit skills process it. /kill still works.
    @SubscribeEvent
    public static void protect(EntityInvulnerabilityCheckEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && watching(player)
                && !event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)) event.setInvulnerable(true);
    }

    @SubscribeEvent
    public static void knockback(LivingKnockBackEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && watching(player)) event.setCanceled(true);
    }

    @SubscribeEvent
    public static void explosion(ExplosionKnockbackEvent event) {
        if (event.getAffectedEntity() instanceof ServerPlayer player && watching(player)) event.setKnockbackVelocity(Vec3.ZERO);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void attack(AttackEntityEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && watching(player)) event.setCanceled(true);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void interact(PlayerInteractEvent.EntityInteract event) {
        if (event.getEntity() instanceof ServerPlayer player && watching(player)) event.setCanceled(true);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void interactAt(PlayerInteractEvent.EntityInteractSpecific event) {
        if (event.getEntity() instanceof ServerPlayer player && watching(player)) event.setCanceled(true);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void dig(PlayerInteractEvent.LeftClickBlock event) {
        if (event.getEntity() instanceof ServerPlayer player && watching(player)) event.setCanceled(true);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void useBlock(PlayerInteractEvent.RightClickBlock event) {
        if (event.getEntity() instanceof ServerPlayer player && watching(player)) event.setCanceled(true);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void useItem(PlayerInteractEvent.RightClickItem event) {
        if (event.getEntity() instanceof ServerPlayer player && watching(player)) event.setCanceled(true);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void use(LivingEntityUseItemEvent.Start event) {
        if (event.getEntity() instanceof ServerPlayer player && watching(player)) event.setCanceled(true);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void breakBlock(BlockEvent.BreakEvent event) {
        if (event.getPlayer() instanceof ServerPlayer player && watching(player)) event.setCanceled(true);
    }
}
