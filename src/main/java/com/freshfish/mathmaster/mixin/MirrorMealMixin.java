package com.freshfish.mathmaster.mixin;

import com.freshfish.mathmaster.dimension.MirrorClock;
import com.freshfish.mathmaster.dimension.MirrorCurse;
import com.freshfish.mathmaster.dimension.MirrorMeal;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LivingEntity.class)
abstract class MirrorMealMixin implements MirrorMeal {
    @Unique private double mathmaster$mealProgress;
    @Unique private float mathmaster$mealStep;

    // Advance the original countdown at a reduced rate. Inflating its initial duration
    // breaks the hand animation (remaining / duration)^27 and duplicates use effects.
    @Inject(method = "updateUsingItem", at = @At("HEAD"), cancellable = true)
    private void mathmaster$slowEating(ItemStack stack, CallbackInfo ci) {
        double age;
        if ((Object)this instanceof ServerPlayer player) age = MirrorCurse.age(player);
        else if (this instanceof MirrorMeal.Local local) age = local.mathmaster$mirrorAge();
        else return;
        if (age < 0 || age >= MirrorClock.LOCK || MirrorClock.food(age) <= 1
                || stack.is(Items.ENCHANTED_GOLDEN_APPLE) || stack.getFoodProperties((LivingEntity)(Object)this) == null) {
            mathmaster$clearMeal();
            return;
        }
        double rate = 1 / MirrorClock.food(age);
        mathmaster$mealStep = (float)rate;
        mathmaster$mealProgress += rate;
        if (mathmaster$mealProgress < 1) ci.cancel();
        else mathmaster$mealProgress -= 1;
    }

    @Inject(method = "stopUsingItem", at = @At("HEAD"))
    private void mathmaster$releaseMeal(CallbackInfo ci) { mathmaster$clearMeal(); }

    @Unique private void mathmaster$clearMeal() {
        mathmaster$mealProgress = 0;
        mathmaster$mealStep = 0;
    }

    // Interpolate through a skipped tick instead of repeatedly jerking the hand back.
    @Override public float mathmaster$mealPartial(float partial) {
        return mathmaster$mealStep == 0 ? partial : 1 + (float)mathmaster$mealProgress - mathmaster$mealStep * (1 - partial);
    }
}
