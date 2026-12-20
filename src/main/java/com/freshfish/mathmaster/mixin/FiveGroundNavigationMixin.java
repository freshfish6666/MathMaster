package com.freshfish.mathmaster.mixin;

import com.freshfish.mathmaster.entity.FivePathSupport;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.navigation.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.pathfinder.Path;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;

@Mixin(GroundPathNavigation.class)
public abstract class FiveGroundNavigationMixin extends PathNavigation {
    protected FiveGroundNavigationMixin(Mob mob,Level level) {super(mob,level);}
    @Inject(method="createPath(Lnet/minecraft/core/BlockPos;I)Lnet/minecraft/world/level/pathfinder/Path;",at=@At("HEAD"),cancellable=true)
    private void mathmaster$target(BlockPos target,int accuracy,CallbackInfoReturnable<Path> result) {
        var five=FivePathSupport.find(mob);
        if(five!=null&&Math.abs(target.getY()-five.platformTopY())<=1
                && FivePathSupport.cell(five,target.getX(),target.getZ()) && level.hasChunkAt(target))
            result.setReturnValue(super.createPath(new BlockPos(target.getX(),FivePathSupport.nodeY(five),target.getZ()),accuracy));
    }
    @Inject(method="getSurfaceY",at=@At("RETURN"),cancellable=true)
    private void mathmaster$surface(CallbackInfoReturnable<Integer> result) {
        var five=FivePathSupport.find(mob);
        if(five!=null&&Math.abs(mob.getY()-five.platformTopY())<1e-4)result.setReturnValue(FivePathSupport.nodeY(five));
    }
}
