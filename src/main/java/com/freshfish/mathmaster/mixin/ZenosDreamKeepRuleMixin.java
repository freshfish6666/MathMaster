package com.freshfish.mathmaster.mixin;

import com.freshfish.mathmaster.dimension.ZenosDreamDeath;
import net.minecraft.world.level.GameRules;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(GameRules.class)
abstract class ZenosDreamKeepRuleMixin {
    @Inject(method = "getBoolean", at = @At("HEAD"), cancellable = true)
    private void mathmaster$keepDreamInventory(GameRules.Key<GameRules.BooleanValue> key, CallbackInfoReturnable<Boolean> result) {
        if (key == GameRules.RULE_KEEPINVENTORY && ZenosDreamDeath.keeping()) result.setReturnValue(true);
    }
}
