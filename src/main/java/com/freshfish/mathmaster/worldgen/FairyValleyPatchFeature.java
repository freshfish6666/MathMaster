package com.freshfish.mathmaster.worldgen;

import com.freshfish.mathmaster.init.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.SimpleBlockConfiguration;

/** Small phyllotactic clusters follow the ground, even on the sloping bank across the creek. */
public final class FairyValleyPatchFeature extends Feature<SimpleBlockConfiguration> {
    private static final double GOLDEN_ANGLE = Math.PI * (3 - Math.sqrt(5));

    public FairyValleyPatchFeature() {
        super(SimpleBlockConfiguration.CODEC);
    }

    @Override
    public boolean place(FeaturePlaceContext<SimpleBlockConfiguration> context) {
        var level = context.level();
        var random = context.random();
        var origin = context.origin();
        var plant = context.config().toPlace().getState(random, origin);
        var shape = FairyValleyLayout.at(origin.getX(), origin.getZ());
        double bank = shape.streamDistance();
        double meadow = shape.clearingDistance();
        boolean suited;
        if (plant.is(ModBlocks.FAIRY_VALLEY_FERN.get())) suited = bank < 17;
        else if (plant.is(ModBlocks.FAIRY_VALLEY_BELL.get())) suited = meadow > 18 && meadow < 47;
        else suited = meadow <= 24 || bank >= 13 && bank <= 28;
        if (!suited && random.nextInt(5) != 0) return false;

        double angle = random.nextDouble() * Math.TAU;
        int attempts = suited ? 5 + random.nextInt(4) : 2;
        boolean changed = false;
        for (int i = 0; i < attempts; i++, angle += GOLDEN_ANGLE) {
            double radius = 1.85 * Math.sqrt(i);
            int x = origin.getX() + (int) Math.round(radius * Math.cos(angle));
            int z = origin.getZ() + (int) Math.round(radius * Math.sin(angle));
            int y = level.getHeight(Heightmap.Types.WORLD_SURFACE_WG, x, z);
            if (y < 96 || y > 119) continue;
            var pos = new BlockPos(x, y, z);
            if (level.isEmptyBlock(pos) && level.getBlockState(pos.below()).is(Blocks.GRASS_BLOCK)
                    && level.getBiome(pos).is(FairyValleyLayout.BIOME) && plant.canSurvive(level, pos)) {
                setBlock(level, pos, plant);
                changed = true;
            }
        }
        return changed;
    }
}
