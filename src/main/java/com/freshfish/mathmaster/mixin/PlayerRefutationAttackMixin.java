package com.freshfish.mathmaster.mixin;

import com.freshfish.mathmaster.event.RefutationShieldHandler;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;

/** One scope covers the primary hit and every sweep target without changing native combat. */
@Mixin(Player.class)
abstract class PlayerRefutationAttackMixin {
    @WrapMethod(method = "attack")
    private void mathmaster$chargeOncePerSwing(Entity target, Operation<Void> original) {
        RefutationShieldHandler.withMeleeAttack((Player)(Object)this, () -> original.call(target));
    }
}
