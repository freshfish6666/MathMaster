package com.freshfish.mathmaster.mixin;

import com.freshfish.mathmaster.entity.*;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.pathfinder.*;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;

@Mixin(WalkNodeEvaluator.class)
public abstract class FiveWalkNodeMixin extends NodeEvaluator {
    @Shadow protected abstract Node getStartNode(BlockPos pos);
    @Inject(method="getStart",at=@At("HEAD"),cancellable=true)
    private void mathmaster$start(CallbackInfoReturnable<Node> result) {
        var five=((FivePathContext)currentContext).mathmaster$fiveSupport();
        if(five!=null&&Math.abs(mob.getY()-five.platformTopY())<1e-4)
            result.setReturnValue(getStartNode(new BlockPos(mob.getBlockX(),FivePathSupport.nodeY(five),mob.getBlockZ())));
    }
    @Inject(method="getFloorLevel(Lnet/minecraft/core/BlockPos;)D",at=@At("RETURN"),cancellable=true)
    private void mathmaster$floor(BlockPos pos,CallbackInfoReturnable<Double> result) {
        var five=((FivePathContext)currentContext).mathmaster$fiveSupport();
        if(five!=null&&pos.getY()==FivePathSupport.nodeY(five)&&FivePathSupport.cell(five,pos.getX(),pos.getZ()))
            result.setReturnValue(Math.max(result.getReturnValue(),five.platformTopY()));
    }
    @Inject(method="getPathTypeOfMob",at=@At("RETURN"),cancellable=true)
    private void mathmaster$footprint(PathfindingContext context,int x,int y,int z,net.minecraft.world.entity.Mob rider,CallbackInfoReturnable<PathType> result) {
        var five=((FivePathContext)context).mathmaster$fiveSupport();
        if(five!=null&&y==FivePathSupport.nodeY(five)&&result.getReturnValue()==PathType.WALKABLE
                &&!FivePathSupport.supportedFootprint(rider,five,new BlockPos(x,y,z)))result.setReturnValue(PathType.BLOCKED);
    }
}
