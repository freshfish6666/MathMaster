package com.freshfish.mathmaster.worldgen;

import com.freshfish.mathmaster.MathMaster;
import com.freshfish.mathmaster.block.FairyValleyPlants;
import com.freshfish.mathmaster.dimension.DigitalDimension;
import com.freshfish.mathmaster.init.ModBlocks;
import com.mojang.serialization.Codec;
import java.util.LinkedHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.feature.ConfiguredFeature;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.FeatureConfiguration;

public final class FairyValleyTreeFeature extends Feature<FairyValleyTreeFeature.Configuration> {
    public static final ResourceKey<ConfiguredFeature<?, ?>> FROM_SAPLING = ResourceKey.create(Registries.CONFIGURED_FEATURE,
            ResourceLocation.fromNamespaceAndPath(MathMaster.MODID, "digital/fairy_valley_sapling_tree"));
    private static final int[] CROWN_RADII = {2, 3, 4, 3, 1};

    public record Configuration(boolean sapling) implements FeatureConfiguration {
        private static final Codec<Configuration> CODEC = Codec.BOOL.optionalFieldOf("sapling", false)
                .xmap(Configuration::new, Configuration::sapling).codec();
    }

    public FairyValleyTreeFeature() { super(Configuration.CODEC); }

    @Override
    public boolean place(FeaturePlaceContext<Configuration> context) {
        var origin = context.origin();
        var level = context.level();
        var ground = level.getBlockState(origin.below());
        boolean fairyOnly = false;
        if (context.config().sapling()) {
            if (!isDirt(ground) && !ground.is(Blocks.FARMLAND)) return false;
            fairyOnly = !level.getLevel().dimension().equals(DigitalDimension.LEVEL)
                    || !level.getBiome(origin).is(FairyValleyLayout.BIOME);
        } else {
            var shape = FairyValleyLayout.at(origin.getX(), origin.getZ());
            if (!ground.is(Blocks.GRASS_BLOCK) || !level.getBiome(origin).is(FairyValleyLayout.BIOME)
                    || origin.getY() < 96 || origin.getY() > 119 || shape.clearingDistance() < 19
                    || shape.streamDistance() < 9) return false;
            // Leave intermittent views of the creek. Keep the denser woods on the two shoulders.
            if (shape.streamDistance() < 20 && context.random().nextInt(3) != 0) return false;
        }

        var trunk = ModBlocks.FAIRY_VALLEY_TRUNK.get().defaultBlockState().setValue(FairyValleyPlants.FAIRY_ONLY, fairyOnly);
        var leaves = ModBlocks.FAIRY_VALLEY_CROWN.get().defaultBlockState().setValue(FairyValleyPlants.FAIRY_ONLY, fairyOnly);
        var blocks = new LinkedHashMap<BlockPos, BlockState>();
        int height = 5 + context.random().nextInt(3);
        for (int y = 0; y < height; y++) blocks.put(origin.above(y), trunk);
        var branchSide = context.random().nextBoolean() ? Direction.EAST : Direction.NORTH;
        var branch = trunk.setValue(RotatedPillarBlock.AXIS, branchSide.getAxis());
        blocks.put(origin.above(height - 3).relative(branchSide), branch);
        blocks.put(origin.above(height - 2).relative(branchSide.getOpposite()), branch);
        for (int layer = 0; layer < CROWN_RADII.length; layer++) {
            int y = height - 3 + layer;
            int radius = CROWN_RADII[layer];
            for (int x = -radius; x <= radius; x++) {
                for (int z = -radius; z <= radius; z++) {
                    if (x * x + z * z > radius * radius + (layer == 2 ? 0 : 1)) continue;
                    int distance = Math.min(6, Math.max(1, Math.abs(x) + Math.abs(z) + Math.max(0, y - height + 1)));
                    blocks.putIfAbsent(origin.offset(x, y, z), leaves.setValue(LeavesBlock.DISTANCE, distance));
                }
            }
        }
        for (var pos : blocks.keySet()) {
            if (level.isOutsideBuildHeight(pos)) return false;
            var existing = level.getBlockState(pos);
            if (!existing.isAir() && !existing.is(Blocks.SHORT_GRASS) && !existing.is(Blocks.TALL_GRASS)) return false;
        }
        blocks.forEach((pos, state) -> setBlock(level, pos, state));
        return true;
    }
}
