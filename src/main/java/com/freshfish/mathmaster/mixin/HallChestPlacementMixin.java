package com.freshfish.mathmaster.mixin;

import com.freshfish.mathmaster.worldgen.HallChestRewards;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import java.util.List;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate.StructureBlockInfo;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(StructureTemplate.class)
abstract class HallChestPlacementMixin {
    @ModifyExpressionValue(method = "placeInWorld", at = @At(value = "INVOKE", target =
            "Lnet/minecraft/world/level/levelgen/structure/templatesystem/StructureTemplate;processBlockInfos("
                    + "Lnet/minecraft/world/level/ServerLevelAccessor;Lnet/minecraft/core/BlockPos;"
                    + "Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/levelgen/structure/templatesystem/StructurePlaceSettings;"
                    + "Ljava/util/List;Lnet/minecraft/world/level/levelgen/structure/templatesystem/StructureTemplate;)Ljava/util/List;"))
    private List<StructureBlockInfo> mathmaster$assignHallChestTiers(List<StructureBlockInfo> blocks,
                                                                    @Local(argsOnly = true) StructurePlaceSettings settings,
                                                                    @Local(argsOnly = true) RandomSource random) {
        // Vanilla has already copied block entity NBT for this placement.
        HallChestRewards.assign(blocks, settings.getBoundingBox(), random);
        return blocks;
    }
}
