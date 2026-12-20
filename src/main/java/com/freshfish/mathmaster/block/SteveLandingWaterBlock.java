package com.freshfish.mathmaster.block;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;

public final class SteveLandingWaterBlock extends Block {
    private static final int UPDATE_FLAGS = UPDATE_CLIENTS | UPDATE_KNOWN_SHAPE;
    private static final int LIFETIME_TICKS = 4;

    public SteveLandingWaterBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.INVISIBLE;
    }

    @Override
    protected FluidState getFluidState(BlockState state) {
        return Fluids.WATER.getSource(false);
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean moving) {
        if (level instanceof ServerLevel server && !oldState.is(this)) {
            server.scheduleTick(pos, this, LIFETIME_TICKS);
        }
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        // Stored with the chunk's block ticks, so an interrupted clutch cannot leave a source behind.
        removeWater(level, pos);
    }

    public boolean placeWater(ServerLevel level, BlockPos pos) {
        return level.getBlockState(pos).isAir() && level.setBlock(pos, defaultBlockState(), UPDATE_FLAGS);
    }

    public boolean removeWater(ServerLevel level, BlockPos pos) {
        return level.getBlockState(pos).is(this) && level.setBlock(pos, Blocks.AIR.defaultBlockState(), UPDATE_FLAGS);
    }
}
