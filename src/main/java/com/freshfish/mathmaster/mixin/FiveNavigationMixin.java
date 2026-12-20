package com.freshfish.mathmaster.mixin;

import com.freshfish.mathmaster.entity.FivePathSupport;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;

@Mixin(PathNavigation.class)
public abstract class FiveNavigationMixin {
    @Shadow @Final protected Mob mob;
    @Shadow @Final protected Level level;
    @Inject(method="isStableDestination",at=@At("RETURN"),cancellable=true)
    private void mathmaster$stable(BlockPos pos,CallbackInfoReturnable<Boolean> result) {
        if(!result.getReturnValue()) {
            var five=FivePathSupport.find(mob);
            if(five!=null&&FivePathSupport.destination(mob,five,pos))result.setReturnValue(true);
        }
    }
    @Inject(method="getGroundY",at=@At("RETURN"),cancellable=true)
    private void mathmaster$ground(Vec3 target,CallbackInfoReturnable<Double> result) {
        var five=FivePathSupport.find(mob);var pos=BlockPos.containing(target);
        if(five!=null&&pos.getY()==FivePathSupport.nodeY(five)&&FivePathSupport.cell(five,pos.getX(),pos.getZ()))
            result.setReturnValue(FivePathSupport.floor(level,pos,five));
    }
}
