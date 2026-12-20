package com.freshfish.mathmaster.block;

import com.mojang.serialization.MapCodec;
import java.util.Locale;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;

public final class WellSealBlock extends WellFixtureBlock {
    private static final MapCodec<WellSealBlock> CODEC = simpleCodec(WellSealBlock::new);
    public static final EnumProperty<Material> MATERIAL = EnumProperty.create("material", Material.class);

    public enum Material implements StringRepresentable {
        POLISHED_BLACKSTONE_BRICKS, WAXED_EXPOSED_CUT_COPPER, POLISHED_BLACKSTONE,
        WAXED_WEATHERED_CUT_COPPER, WAXED_OXIDIZED_CUT_COPPER, WAXED_CUT_COPPER,
        CHISELED_TUFF_BRICKS, DEEPSLATE_TILES, GOLD_BLOCK, TUFF_BRICKS;

        @Override public String getSerializedName() { return name().toLowerCase(Locale.ROOT); }
    }

    public WellSealBlock(Properties properties) {
        super(properties);
    }

    @Override protected MapCodec<WellSealBlock> codec() { return CODEC; }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(MATERIAL);
    }
}
