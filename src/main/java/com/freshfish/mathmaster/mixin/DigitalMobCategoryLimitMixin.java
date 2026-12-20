package com.freshfish.mathmaster.mixin;

import com.freshfish.mathmaster.dimension.DigitalSpawnLimits;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.world.entity.MobCategory;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(MobCategory.class)
abstract class DigitalMobCategoryLimitMixin {
    @ModifyReturnValue(method = "getMaxInstancesPerChunk", at = @At("RETURN"))
    private int mathmaster$useDigitalLimit(int vanillaLimit) {
        return DigitalSpawnLimits.limit((MobCategory) (Object) this, vanillaLimit);
    }
}
