package com.freshfish.mathmaster.mixin.client;

import com.freshfish.mathmaster.client.CityHuskCinematic;
import com.freshfish.mathmaster.client.CourtCinematic;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(GameRenderer.class)
abstract class CourtRenderMixin {
    // Camera.detached alone doesn't stop these first-person passes in GameRenderer.renderLevel.
    @Inject(method = {"renderItemInHand", "bobView", "bobHurt"}, at = @At("HEAD"), cancellable = true)
    private void mathmaster$hideBodyEffects(CallbackInfo ci) {
        if (CourtCinematic.active() || CityHuskCinematic.showing()) ci.cancel();
    }

    @Inject(method = "shouldRenderBlockOutline", at = @At("HEAD"), cancellable = true)
    private void mathmaster$hideOutline(CallbackInfoReturnable<Boolean> ci) {
        if (CourtCinematic.active() || CityHuskCinematic.showing()) ci.setReturnValue(false);
    }
}
