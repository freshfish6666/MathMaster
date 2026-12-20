package com.freshfish.mathmaster.mixin;

import com.freshfish.mathmaster.entity.FiveSurfaceCollision;
import java.util.List;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.EntityGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(EntityGetter.class)
public interface FiveSurfaceCollisionMixin {
    @Inject(method = "getEntityCollisions", at = @At("RETURN"), cancellable = true)
    private void mathmaster$fiveBack(Entity rider, AABB area, CallbackInfoReturnable<List<VoxelShape>> result) {
        if ((Object)this instanceof Level level) result.setReturnValue(FiveSurfaceCollision.append(level,rider,area,result.getReturnValue()));
    }
}
