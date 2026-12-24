package com.freshfish.mathmaster.mixin;

import com.freshfish.mathmaster.event.BetterCombatSwing;
import com.llamalad7.mixinextras.sugar.Local;
import net.bettercombat.api.AttackHand;
import net.bettercombat.network.Packets;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/** Better Combat 2.4 schedules one task per swing, then calls Player.attack per target. */
@Pseudo
@Mixin(targets = "net.bettercombat.network.ServerNetwork", remap = false)
abstract class BetterCombatSwingMixin {
    @ModifyArg(method = "handleAttackRequest", require = 0, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/server/MinecraftServer;executeIfPossible(Ljava/lang/Runnable;)V"))
    private static Runnable mathmaster$groupAttacks(Runnable task, @Local(argsOnly = true) ServerPlayer player,
            @Local(argsOnly = true) Packets.C2S_AttackRequest request, @Local AttackHand hand) {
        return BetterCombatSwing.wrap(player, hand.isOffHand(), request.cursorTarget(), request.entityIds(), task);
    }
}
