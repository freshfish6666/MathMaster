package com.freshfish.mathmaster.axiom;

import com.freshfish.mathmaster.MathMaster;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;

@EventBusSubscriber(modid = MathMaster.MODID)
public final class PrismDodge {
    private PrismDodge() {}

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onDamage(LivingDamageEvent.Pre event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !player.isAlive() || player.isSpectator()
                || !Float.isFinite(event.getNewDamage()) || event.getNewDamage() <= 0
                || event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)
                || !GeometricPrism.isEquipped(player)) return;
        // Pre is after shields/cooldown/mitigation, before health and absorption are consumed.
        // Keep forced kills (including maximum pollution) authoritative; several prisms do not stack.
        if (player.getRandom().nextInt(100) >= 3) return;
        event.setNewDamage(0);
        player.serverLevel().playSound(null, player.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME,
                SoundSource.PLAYERS, .8F, 1.6F);
    }
}
