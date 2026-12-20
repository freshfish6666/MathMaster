package com.freshfish.mathmaster.block.entity;

import com.freshfish.mathmaster.block.WellSocketBlock;
import com.freshfish.mathmaster.dimension.WellProgress;
import com.freshfish.mathmaster.init.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** Render anchor with no inventory or ticker. The block state mirrors the well's saved projection. */
public final class WellSocketBlockEntity extends BlockEntity {
    public WellSocketBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.WELL_SOCKET.get(), pos, state);
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (!(level instanceof ServerLevel server)) return;
        var state = getBlockState();
        var facing = state.getValue(WellSocketBlock.FACING);
        var well = WellSocketBlock.center(worldPosition, facing);
        var saved = WellProgress.get(server).projection(well, facing);
        if (state.getValue(WellSocketBlock.PROJECTION) != saved) {
            server.setBlock(worldPosition, state.setValue(WellSocketBlock.PROJECTION, saved),
                    Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        }
    }
}
