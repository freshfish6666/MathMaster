package com.freshfish.mathmaster.mixin;

import com.freshfish.mathmaster.event.CityHuskChests;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.storage.loot.LootTable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(RandomizableContainerBlockEntity.class)
abstract class CityHuskChestMixin {
    @Inject(method = "setLootTable(Lnet/minecraft/resources/ResourceKey;)V", at = @At("HEAD"))
    private void mathmaster$rememberCityChest(ResourceKey<LootTable> table, CallbackInfo callback) {
        if (table == null && (Object) this instanceof ChestBlockEntity chest) CityHuskChests.remember(chest);
    }
}
