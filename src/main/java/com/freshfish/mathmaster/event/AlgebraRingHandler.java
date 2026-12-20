package com.freshfish.mathmaster.event;

import com.freshfish.mathmaster.MathMaster;
import com.freshfish.mathmaster.advancement.MathAdvancements;
import com.freshfish.mathmaster.axiom.AlgebraRing;
import com.freshfish.mathmaster.entity.NineEntity;
import com.freshfish.mathmaster.init.ModAttachments;
import com.freshfish.mathmaster.init.ModItems;
import com.freshfish.mathmaster.pollution.DigitalPollutionManager;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.damagesource.DamageContainer;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import top.theillusivec4.curios.api.event.CurioChangeEvent;

@EventBusSubscriber(modid = MathMaster.MODID)
public final class AlgebraRingHandler {
    private AlgebraRingHandler() {}

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void equipped(CurioChangeEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && "trinkets".equals(event.getIdentifier())
                && event.getTo().is(ModItems.ALGEBRA_RING.get()) && AlgebraRing.equipped(player)) {
            MathAdvancements.award(player, "algebra/succession");
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void immunity(LivingIncomingDamageEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && AlgebraRing.digitized(player)
                && !event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)
                && (event.getSource().getEntity() instanceof NineEntity
                || event.getSource().getDirectEntity() instanceof NineEntity)) event.setCanceled(true);
    }
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void damaged(LivingDamageEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !player.isAlive() || player.isSpectator()
                || event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY) || AlgebraRing.digitized(player)) return;
        var attacker = event.getSource().getEntity();
        if (attacker == null) attacker = event.getSource().getDirectEntity();
        float loss = event.getNewDamage() + event.getReduction(DamageContainer.Reduction.ABSORPTION);
        if (attacker == null || attacker == player || !Float.isFinite(loss) || loss <= 0 || !AlgebraRing.equipped(player)) return;
        if (player.getRandom().nextInt(100) < 10) {
            player.getData(ModAttachments.ALGEBRA_DIGITIZATION).begin(AlgebraRing.fixedFee(player.level()));
            MathAdvancements.award(player, "algebra/one_of_us");
            player.displayClientMessage(Component.translatable("message.mathmaster.algebra_ring.digitized"), true);
        }
    }
    @SubscribeEvent public static void tick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !player.hasData(ModAttachments.ALGEBRA_DIGITIZATION)) return;
        var state = player.getData(ModAttachments.ALGEBRA_DIGITIZATION);
        if (!player.isAlive()) { state.clear(); return; }
        int fee = state.tick();
        if (fee >= 0) {
            DigitalPollutionManager.add(player, fee);
            if (player.isAlive()) player.displayClientMessage(Component.translatable("message.mathmaster.algebra_ring.ended"), true);
        }
    }
}
