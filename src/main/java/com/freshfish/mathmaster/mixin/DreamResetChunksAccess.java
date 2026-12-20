package com.freshfish.mathmaster.mixin;
import net.minecraft.server.level.ChunkMap;
import net.minecraft.server.level.ChunkHolder;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;
@Mixin(ChunkMap.class)
public interface DreamResetChunksAccess {
    @Invoker("getChunks") Iterable<ChunkHolder> mathmaster$resetChunks();
}
