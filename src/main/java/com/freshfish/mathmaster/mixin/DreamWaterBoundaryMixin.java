package com.freshfish.mathmaster.mixin;

import com.freshfish.mathmaster.dimension.ZenosDream;
import com.freshfish.mathmaster.dimension.ZenosDreamWater;
import com.freshfish.mathmaster.init.ModFluids;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.*;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(FlowingFluid.class)
public abstract class DreamWaterBoundaryMixin {
    @Inject(method="canSpreadTo",at=@At("HEAD"),cancellable=true)
    private void mathmaster$waterFloor(BlockGetter world, BlockPos from, BlockState fromState, Direction direction,
            BlockPos to, BlockState toState, FluidState toFluid, Fluid incoming, CallbackInfoReturnable<Boolean> result) {
        if (to.getY()<ZenosDreamWater.BOTTOM && world instanceof Level level && ZenosDream.isDream(level)
                && ((FlowingFluid)(Object)this).isSame(ModFluids.DIGITALLY_POLLUTED_WATER.get()))
            result.setReturnValue(false);
    }
}
