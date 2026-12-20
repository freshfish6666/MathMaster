package com.freshfish.mathmaster.item;

import com.freshfish.mathmaster.block.ZAltarBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/** Install the whole 2x2 statue before publishing neighbour shape updates. */
public final class ZAltarBlockItem extends BlockItem {
    public ZAltarBlockItem(ZAltarBlock block, Properties properties) { super(block, properties); }

    @Override protected boolean placeBlock(BlockPlaceContext context, BlockState state) {
        ZAltarBlock block = (ZAltarBlock) getBlock();
        if (!block.canPlaceAll(context, state)) return false;
        Level level = context.getLevel();
        Direction facing = state.getValue(ZAltarBlock.FACING);
        BlockPos[] positions = new BlockPos[4];
        BlockState[] previous = new BlockState[4];
        ZAltarBlock.Part[] parts = ZAltarBlock.Part.values();
        for (int i = 0; i < parts.length; i++) {
            positions[i] = ZAltarBlock.cell(context.getClickedPos(), facing, parts[i]);
            previous[i] = level.getBlockState(positions[i]);
        }
        int quiet = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;
        for (int i = 0; i < parts.length; i++) {
            if (!level.setBlock(positions[i], state.setValue(ZAltarBlock.PART, parts[i]), quiet)) {
                for (int j = 0; j < i; j++) level.setBlock(positions[j], previous[j], quiet);
                return false;
            }
        }
        for (BlockPos pos : positions) {
            level.getBlockState(pos).updateNeighbourShapes(level, pos, Block.UPDATE_ALL);
            level.updateNeighborsAt(pos, block);
        }
        return true;
    }
}
