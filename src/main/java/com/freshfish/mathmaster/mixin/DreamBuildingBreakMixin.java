package com.freshfish.mathmaster.mixin;

import com.freshfish.mathmaster.dimension.ZenosDreamBuildingPenalty;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerPlayerGameMode;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ServerPlayerGameMode.class)
public abstract class DreamBuildingBreakMixin {
    @Shadow @Final protected ServerPlayer player;
    @WrapMethod(method="destroyBlock")
    private boolean mathmaster$break(BlockPos pos,Operation<Boolean> original) {
        return ZenosDreamBuildingPenalty.breaking(player,()->original.call(pos));
    }
    @WrapOperation(method="destroyBlock",at=@At(value="INVOKE",target="Lnet/minecraft/server/level/ServerPlayerGameMode;removeBlock(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;Z)Z"))
    private boolean mathmaster$removed(ServerPlayerGameMode mode,BlockPos pos,BlockState state,boolean harvest,Operation<Boolean> original) {
        boolean result=original.call(mode,pos,state,harvest);ZenosDreamBuildingPenalty.removed(result);return result;
    }
}
