package com.freshfish.mathmaster.mixin;

import com.freshfish.mathmaster.event.BetterCombatSwing;
import com.freshfish.mathmaster.event.HarmonicSwordAttack;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Player.class)
abstract class HarmonicSwordAttackMixin {
    @WrapMethod(method = "attack")
    private void mathmaster$sampleBeforeAttack(Entity target, Operation<Void> original) {
        BetterCombatSwing.withTarget((Player) (Object) this, target, () -> original.call(target));
    }

    @Inject(method = "attack", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/player/Player;resetAttackStrengthTicker()V"))
    private void mathmaster$fireAtCommittedAttack(Entity target, CallbackInfo ci) {
        HarmonicSwordAttack.commit((Player) (Object) this);
    }
}
