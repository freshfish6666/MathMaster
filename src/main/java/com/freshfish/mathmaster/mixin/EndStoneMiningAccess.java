package com.freshfish.mathmaster.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayerGameMode;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Read vanilla START/ABORT/STOP state; holding the dig action needs no new packet or timer. */
@Mixin(ServerPlayerGameMode.class)
public interface EndStoneMiningAccess {
    @Accessor("isDestroyingBlock") boolean mathmaster$isDestroyingBlock();
    @Accessor("destroyPos") BlockPos mathmaster$destroyPos();
}
