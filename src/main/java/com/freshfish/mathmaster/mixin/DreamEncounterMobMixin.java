package com.freshfish.mathmaster.mixin;

import com.freshfish.mathmaster.dimension.ZenosDreamEncounter;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;

/** Only UUID-registered encounter mobs; normal enemies in every dimension retain vanilla policies. */
@Mixin(Mob.class)
public abstract class DreamEncounterMobMixin {
    @Inject(method="getTarget",at=@At("RETURN"),cancellable=true)
    private void dreamTarget(CallbackInfoReturnable<LivingEntity> cir) {
        Mob mob=(Mob)(Object)this;
        if(ZenosDreamEncounter.member(mob))cir.setReturnValue(ZenosDreamEncounter.target(mob,cir.getReturnValue()));
    }
    @Inject(method="checkDespawn",at=@At("HEAD"),cancellable=true)
    private void dreamPersistence(CallbackInfo ci) {
        if(ZenosDreamEncounter.member((Mob)(Object)this))ci.cancel();
    }
    @Inject(method="isSunBurnTick",at=@At("HEAD"),cancellable=true)
    private void dreamSun(CallbackInfoReturnable<Boolean> cir) {
        if(ZenosDreamEncounter.member((Mob)(Object)this))cir.setReturnValue(false);
    }
}
