package com.freshfish.mathmaster.mixin.client;

import com.freshfish.mathmaster.client.CityHuskCinematic;
import com.freshfish.mathmaster.client.CourtCinematic;
import com.freshfish.mathmaster.client.PrismBeamRenderer;
import com.freshfish.mathmaster.client.MirrorInfluence;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** MouseHandler drains its input before Entity.turn; cancel here so no delta accumulates. */
@Mixin(Entity.class)
abstract class PrismViewLockMixin {
    @Inject(method = "turn", at = @At("HEAD"), cancellable = true)
    private void mathmaster$lockPrismView(double yaw, double pitch, CallbackInfo callback) {
        if ((Object) this == Minecraft.getInstance().player
                && (PrismBeamRenderer.isViewLocked() || CourtCinematic.active()
                || CityHuskCinematic.active() || MirrorInfluence.locked())) callback.cancel();
    }

    @ModifyVariable(method = "turn", at = @At("HEAD"), argsOnly = true, ordinal = 0)
    private double mathmaster$stiffYaw(double delta) {
        return (Object)this == Minecraft.getInstance().player ? MirrorInfluence.turn(delta) : delta;
    }

    @ModifyVariable(method = "turn", at = @At("HEAD"), argsOnly = true, ordinal = 1)
    private double mathmaster$stiffPitch(double delta) {
        return (Object)this == Minecraft.getInstance().player ? MirrorInfluence.turn(delta) : delta;
    }
}
