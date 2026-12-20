package com.freshfish.mathmaster.mixin.client;

import com.freshfish.mathmaster.dimension.MirrorMeal;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ItemInHandRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(ItemInHandRenderer.class)
abstract class MirrorHandMixin {
    @ModifyVariable(method = "applyEatTransform", at = @At("HEAD"), argsOnly = true, ordinal = 0)
    private float mathmaster$interpolateEating(float partial) {
        return Minecraft.getInstance().player instanceof MirrorMeal meal ? meal.mathmaster$mealPartial(partial) : partial;
    }
}
