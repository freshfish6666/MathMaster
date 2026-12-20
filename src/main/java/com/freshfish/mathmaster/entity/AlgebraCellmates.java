package com.freshfish.mathmaster.entity;

import com.freshfish.mathmaster.MathMaster;
import com.freshfish.mathmaster.advancement.MathAdvancements;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.CombatTracker;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.damagesource.DamageContainer;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

/** Consecutive fights only need a lookup of the last opponent, never a search around each Boss. */
@EventBusSubscriber(modid = MathMaster.MODID)
public final class AlgebraCellmates {
    private static final Map<ServerPlayer, Encounter> LAST = new WeakHashMap<>();
    private record Encounter(int entityId, long tick) {}

    private AlgebraCellmates() {}

    @SubscribeEvent
    public static void onDamage(LivingDamageEvent.Post event) {
        var attacker = event.getSource().getEntity();
        var hurt = event.getEntity();
        if (!(event.getNewDamage() > 0 || event.getReduction(DamageContainer.Reduction.ABSORPTION) > 0)) return;
        if (attacker instanceof ServerPlayer player && hurt instanceof AlgebraCondemnedEntity boss) hit(player, boss);
        else if (hurt instanceof ServerPlayer player && attacker instanceof AlgebraCondemnedEntity boss) hit(player, boss);
    }

    private static void hit(ServerPlayer player, AlgebraCondemnedEntity boss) {
        if (player.isFakePlayer() || !fighting(player, boss)
                || MathAdvancements.completed(player, "algebra/cellmates")) return;
        long now = player.level().getGameTime();
        var last = LAST.put(player, new Encounter(boss.getId(), now));
        if (last != null && last.entityId != boss.getId() && now >= last.tick
                && now - last.tick <= CombatTracker.RESET_COMBAT_STATUS_TIME
                && player.serverLevel().getEntity(last.entityId) instanceof AlgebraCondemnedEntity other
                && fighting(player, other)) {
            LAST.remove(player);
            MathAdvancements.award(player, "algebra/cellmates");
        }
    }

    private static boolean fighting(ServerPlayer player, AlgebraCondemnedEntity boss) {
        return boss.isAlive() && boss.isAddedToLevel() && !boss.isNoAi()
                && BossCombat.valid(boss, player, AlgebraCondemnedEntity.FLIGHT_RELEASE_RADIUS);
    }

    @SubscribeEvent
    public static void onChangeDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) LAST.remove(player);
    }
}
