package com.freshfish.mathmaster.mixin;

import com.freshfish.mathmaster.entity.*;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.CollisionGetter;
import net.minecraft.world.level.pathfinder.*;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;

@Mixin(PathfindingContext.class)
public abstract class FivePathContextMixin implements FivePathContext {
    @Shadow @Final @Mutable private PathTypeCache cache;
    @Unique private FiveEntity mathmaster$five;
    @Inject(method="<init>",at=@At("RETURN"))
    private void mathmaster$capture(CollisionGetter level,Mob mob,CallbackInfo ci) {
        mathmaster$five=FivePathSupport.find(mob);
        // Entity-backed terrain belongs to this query, never the level's shared block-only cache.
        if(mathmaster$five!=null)cache=null;
    }
    @Override public FiveEntity mathmaster$fiveSupport() { return mathmaster$five!=null&&mathmaster$five.isAlive()?mathmaster$five:null; }
    @Inject(method="getPathTypeFromState",at=@At("HEAD"),cancellable=true)
    private void mathmaster$supportCell(int x,int y,int z,CallbackInfoReturnable<PathType> result) {
        var five=mathmaster$fiveSupport();
        // Only a conceptual floor cell, read by this path query. Real blocks/hazards retain priority.
        if(five!=null && FivePathSupport.cell(five,x,z)) {
            var view=((PathfindingContext)(Object)this).level();
            var pos=new net.minecraft.core.BlockPos(x,y,z);var state=view.getBlockState(pos);
            var fluid=state.getFluidState();
            boolean water=(fluid.is(net.minecraft.tags.FluidTags.WATER)||fluid.getType().isSame(com.freshfish.mathmaster.init.ModFluids.DIGITALLY_POLLUTED_WATER.get()))
                    &&state.getCollisionShape(view,pos).isEmpty();
            if(y==FivePathSupport.nodeY(five)-1 && (state.isAir()||water))result.setReturnValue(PathType.BLOCKED);
            else if(y==FivePathSupport.nodeY(five)&&water)result.setReturnValue(PathType.OPEN);
        }
    }
}
