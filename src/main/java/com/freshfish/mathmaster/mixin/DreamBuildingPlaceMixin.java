package com.freshfish.mathmaster.mixin;

import com.freshfish.mathmaster.dimension.ZenosDreamBuildingPenalty;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.context.UseOnContext;
import net.neoforged.neoforge.common.CommonHooks;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(value=CommonHooks.class,remap=false)
public abstract class DreamBuildingPlaceMixin {
    @WrapMethod(method="onPlaceItemIntoWorld")
    private static InteractionResult mathmaster$place(UseOnContext context,Operation<InteractionResult> original) {
        return ZenosDreamBuildingPenalty.placing(context,()->original.call(context));
    }
}
