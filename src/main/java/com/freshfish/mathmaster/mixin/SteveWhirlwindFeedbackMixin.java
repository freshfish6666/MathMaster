package com.freshfish.mathmaster.mixin;

import com.freshfish.mathmaster.entity.SteveEntity;
import com.freshfish.mathmaster.entity.SteveSwordAttack;
import com.freshfish.mathmaster.entity.SteveWhirlwindDamage;
import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LivingEntity.class)
public abstract class SteveWhirlwindFeedbackMixin {
    // The counter broadcasts feedback for the first effective hit. Native hurt still processes every tick.
    @WrapWithCondition(method = "hurt", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/Level;broadcastDamageEvent(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/damagesource/DamageSource;)V"))
    private boolean mathmaster$whirlwindDamageFeedback(Level level, Entity entity, DamageSource source) {
        return !(source instanceof SteveWhirlwindDamage);
    }

    @WrapWithCondition(method = "hurt", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/Level;broadcastEntityEvent(Lnet/minecraft/world/entity/Entity;B)V"))
    private boolean mathmaster$steveBlockFeedback(Level level, Entity entity, byte event,
                                                  @Local(argsOnly = true) DamageSource source) {
        if (event != 29) {
            return true;
        }
        if (source instanceof SteveWhirlwindDamage wind) {
            return wind.showBlockCue(entity);
        }
        // The parry already sent its metal contact sound before the hurt cooldown was applied.
        return !(entity instanceof SteveEntity steve && source.is(DamageTypes.PLAYER_ATTACK)
                && steve.swordAttack() == SteveSwordAttack.SPIN && steve.swordAge(0) == 0);
    }

    @Inject(method = "playHurtSound", at = @At("HEAD"), cancellable = true)
    private void mathmaster$whirlwindHurtSound(DamageSource source, CallbackInfo callback) {
        if (source instanceof SteveWhirlwindDamage) {
            callback.cancel();
        }
    }
}
