package com.freshfish.mathmaster.mixin;

import com.freshfish.mathmaster.event.PhotoAbility;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Entity.class)
abstract class PhotoCollisionMixin {
    // Solid mobs (notably shulkers) join the vanilla move() collision list separately from blocks.
    @Inject(method = "canCollideWith", at = @At("RETURN"), cancellable = true)
    private void mathmaster$passMobs(Entity other, CallbackInfoReturnable<Boolean> callback) {
        if (callback.getReturnValueZ() && other instanceof LivingEntity
                && (Object) this instanceof Player player && PhotoAbility.dashing(player)) {
            callback.setReturnValue(false);
        }
    }
}
