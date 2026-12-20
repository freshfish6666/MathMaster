package com.freshfish.mathmaster.mixin;

import com.freshfish.mathmaster.dimension.ZenosDreamDeath;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(ServerPlayer.class)
abstract class ZenosDreamDeathMixin {
    @WrapMethod(method = "die")
    private void mathmaster$dreamDeath(DamageSource source, Operation<Void> original) {
        ZenosDreamDeath.die((ServerPlayer)(Object)this, () -> original.call(source));
    }
    @WrapMethod(method = "restoreFrom")
    private void mathmaster$dreamClone(ServerPlayer oldPlayer, boolean keepEverything, Operation<Void> original) {
        ZenosDreamDeath.cloneFrom(oldPlayer, (ServerPlayer)(Object)this, () -> original.call(oldPlayer, keepEverything));
    }
}
