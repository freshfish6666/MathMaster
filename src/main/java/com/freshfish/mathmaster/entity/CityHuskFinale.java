package com.freshfish.mathmaster.entity;

import com.freshfish.mathmaster.MathMaster;
import com.freshfish.mathmaster.axiom.GeodesicSkill;
import com.freshfish.mathmaster.axiom.PrismBeamSkill;
import com.freshfish.mathmaster.axiom.ReturnSkill;
import com.freshfish.mathmaster.dimension.DigitalDimension;
import com.freshfish.mathmaster.event.PhotoAbility;
import com.freshfish.mathmaster.network.CityHuskFinalePayload;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityInvulnerabilityCheckEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingKnockBackEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.level.ExplosionKnockbackEvent;

/** Viewer sessions exist only for players present when the photograph was actually awarded. */
@EventBusSubscriber(modid = MathMaster.MODID)
public final class CityHuskFinale {
    private static final Map<ServerPlayer, CityHuskFinalePayload> VIEWERS = new WeakHashMap<>();

    private CityHuskFinale() {}

    static void begin(ServerLevel level, CityHuskFinalePayload scene) {
        for (var player : level.players()) {
            if (!CityHuskResidents.eligible(player, scene.city()) || player.isChangingDimension()
                    || player.connection == null || !player.connection.hasChannel(CityHuskFinalePayload.TYPE)) continue;
            VIEWERS.put(player, scene);
            GeodesicSkill.cancel(player);
            ReturnSkill.cancel(player);
            PrismBeamSkill.cancel(player);
            PhotoAbility.endDash(player);
            player.stopUsingItem();
            player.setSprinting(false);
            player.setDeltaMovement(Vec3.ZERO);
            player.resetFallDistance();
            scene.send(player);
        }
    }

    public static boolean watching(ServerPlayer player) {
        var scene = VIEWERS.get(player);
        if (scene == null || !DigitalDimension.LEVEL.equals(player.level().dimension())
                || player.isChangingDimension() || !CityHuskResidents.eligible(player, scene.city())) return false;
        long age = player.level().getGameTime() - scene.start();
        return age >= -CityHuskFinalePayload.DELAY && age < CityHusk.ZERO_TICKS;
    }

    static void tick(ServerLevel level) {
        if (VIEWERS.isEmpty()) return;
        for (var player : List.copyOf(VIEWERS.keySet())) {
            if (player.level() == level && !watching(player)) end(player);
        }
    }

    private static void end(ServerPlayer player) {
        var scene = VIEWERS.remove(player);
        if (scene != null) new CityHuskFinalePayload(scene.city(), scene.origin(), scene.yaw(), -1).send(player);
    }

    @SubscribeEvent
    public static void logout(PlayerEvent.PlayerLoggedOutEvent event) {
        VIEWERS.remove(event.getEntity());
    }

    @SubscribeEvent
    public static void changeLevel(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) end(player);
    }

    @SubscribeEvent
    public static void death(LivingDeathEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) end(player);
    }

    // Leave abilities and the saved Invulnerable flag untouched, including across logout/restart.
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
}
