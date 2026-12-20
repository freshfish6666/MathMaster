package com.freshfish.mathmaster.mixin;

import com.freshfish.mathmaster.event.PhotoAbility;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Player.class)
abstract class PhotoEdgeMixin {
    // Sneaking would shorten X and Z independently after the dash has already swept the straight path.
    @Inject(method = "maybeBackOffFromEdge", at = @At("HEAD"), cancellable = true)
    private void mathmaster$keepDashHeading(Vec3 step, MoverType mover, CallbackInfoReturnable<Vec3> callback) {
        if ((mover == MoverType.SELF || mover == MoverType.PLAYER) && step.y == 0
                && PhotoAbility.dashing((Player) (Object) this)) callback.setReturnValue(step);
    }
}
