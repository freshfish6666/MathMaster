package com.freshfish.mathmaster.mixin;

import com.freshfish.mathmaster.dimension.SolarGravity;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Entity.class)
abstract class SolarGravityMixin {
    @ModifyReturnValue(method = "getGravity", at = @At("RETURN"))
    private double mathmaster$solarGravity(double gravity) {
        return SolarGravity.apply((Entity)(Object)this, gravity);
    }
}
