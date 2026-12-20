package com.freshfish.mathmaster.mixin.client;

import com.freshfish.mathmaster.client.HarmonicSwordClient;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Minecraft.class)
abstract class HarmonicBlockInputMixin {
    @Inject(method = "startAttack", at = @At(value = "INVOKE", target =
            "Lnet/minecraft/client/multiplayer/MultiPlayerGameMode;startDestroyBlock(Lnet/minecraft/core/BlockPos;Lnet/minecraft/core/Direction;)Z"),
            cancellable = true)
    private void mathmaster$deferHarmonicBlockAttack(CallbackInfoReturnable<Boolean> callback) {
        if (HarmonicSwordClient.deferBlockAttack((Minecraft) (Object) this)) callback.setReturnValue(false);
    }

    @Inject(method = "continueAttack", at = @At("HEAD"), cancellable = true)
    private void mathmaster$continueHarmonicBlockAttack(boolean held, CallbackInfo callback) {
        if (HarmonicSwordClient.continueBlockAttack((Minecraft) (Object) this, held)) callback.cancel();
    }
}
