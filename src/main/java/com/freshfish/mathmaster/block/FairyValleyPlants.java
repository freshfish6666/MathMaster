package com.freshfish.mathmaster.block;

import net.minecraft.world.item.component.SuspiciousStewEffects;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.FlowerBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;

public final class FairyValleyPlants {
    public static final BooleanProperty UNVEILED = BooleanProperty.create("unveiled");
    public static final BooleanProperty FAIRY_ONLY = BooleanProperty.create("fairy_only");

    private FairyValleyPlants() {}

    public static final class Trunk extends RotatedPillarBlock {
        public Trunk(Properties properties) {
            super(properties);
            registerDefaultState(defaultBlockState().setValue(UNVEILED, false).setValue(FAIRY_ONLY, false));
        }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
            super.createBlockStateDefinition(builder);
            builder.add(UNVEILED, FAIRY_ONLY);
        }
    }

    public static final class Crown extends LeavesBlock {
        public Crown(Properties properties) {
            super(properties);
            registerDefaultState(defaultBlockState().setValue(UNVEILED, false).setValue(FAIRY_ONLY, false));
        }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
            super.createBlockStateDefinition(builder);
            builder.add(UNVEILED, FAIRY_ONLY);
        }
    }

    public static final class Bloom extends FlowerBlock {
        public Bloom(Properties properties) {
            super(SuspiciousStewEffects.EMPTY, properties);
            registerDefaultState(defaultBlockState().setValue(UNVEILED, false));
        }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
            super.createBlockStateDefinition(builder);
            builder.add(UNVEILED);
        }
    }
}
