package com.freshfish.mathmaster.mixin;

import com.freshfish.mathmaster.event.ConfirmedDeathEffects;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LivingEntity.class)
abstract class ConfirmedMobDeathMixin {
    // NeoForge 21.1.248 returns early on cancellation. The normal tail follows setPose(DYING).
    @Inject(method = "die", at = @At("TAIL"))
    private void mathmaster$finishMobDeath(DamageSource source, CallbackInfo ci) {
        ConfirmedDeathEffects.finishMobDeath((LivingEntity) (Object) this);
    }
}
