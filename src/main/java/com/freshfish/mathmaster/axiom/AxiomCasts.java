package com.freshfish.mathmaster.axiom;

import com.freshfish.mathmaster.MathMaster;
import com.freshfish.mathmaster.advancement.MathAdvancements;
import com.freshfish.mathmaster.imprint.ImprintEffects;
import com.freshfish.mathmaster.init.ModAttachments;
import com.freshfish.mathmaster.pollution.DigitalPollutionManager;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.damagesource.DamageContainer;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

/** Only the successful activation of an active axiom counts, never marking or charging it. */
@EventBusSubscriber(modid = MathMaster.MODID)
public final class AxiomCasts {
    private AxiomCasts() {}

    static void complete(ServerPlayer player, AxiomDefinition axiom, int pollution) {
        charge(player, pollution);
        ImprintEffects.onAxiomCast(player);
        if (player.getData(ModAttachments.AXIOM_SKILL_DATA).thirdDistinctCast(player.level().getGameTime(), axiom)) {
            MathAdvancements.award(player, "axiom/practice");
        }
    }

    // Sustained flight and prime combo hits can incur costs without casting again.
    static void charge(ServerPlayer player, int amount) {
        if (amount <= 0) return;
        boolean high = DigitalPollutionManager.isHigh(player);
        var data = player.getData(ModAttachments.DIGITAL_POLLUTION);
        int before = data.getValue();
        DigitalPollutionManager.add(player, amount);
        // The identity shield leaves the value unchanged. Lethal pollution may reset it to zero.
        if (high && data.getValue() != before) MathAdvancements.award(player, "pollution/poison");
    }

    @SubscribeEvent
    public static void onDamage(LivingDamageEvent.Post event) {
        if (!(event.getSource().getEntity() instanceof LivingEntity attacker) || attacker == event.getEntity()
                || !(event.getNewDamage() > 0 || event.getReduction(DamageContainer.Reduction.ABSORPTION) > 0)) return;
        if (attacker instanceof ServerPlayer player) recordHit(player);
        if (event.getEntity() instanceof ServerPlayer player) recordHit(player);
    }

    private static void recordHit(ServerPlayer player) {
        player.getData(ModAttachments.AXIOM_SKILL_DATA).onCombatHit(player.level().getGameTime());
    }

    @SubscribeEvent
    public static void changeDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && player.hasData(ModAttachments.AXIOM_SKILL_DATA)) {
            player.getData(ModAttachments.AXIOM_SKILL_DATA).endCombat();
        }
    }
}
