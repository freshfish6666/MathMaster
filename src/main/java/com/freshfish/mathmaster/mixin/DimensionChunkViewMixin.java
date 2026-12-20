package com.freshfish.mathmaster.mixin;

import com.freshfish.mathmaster.dimension.DimensionViewDistance;
import net.minecraft.server.level.ChunkMap;
import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(ChunkMap.class)
public abstract class DimensionChunkViewMixin {
    @Shadow @Final private ServerLevel level;

    @ModifyVariable(method = "setServerViewDistance", at = @At("HEAD"), argsOnly = true)
    private int mathmaster$capViewDistance(int distance) {
        return DimensionViewDistance.cap(level, distance);
    }
}
