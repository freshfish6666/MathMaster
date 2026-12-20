package com.freshfish.mathmaster.mixin.client;

import net.minecraft.world.level.biome.BiomeManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(BiomeManager.class)
public interface BiomeManagerSeedAccess {
    @Accessor("biomeZoomSeed")
    long mathmaster$getBiomeZoomSeed();
}
