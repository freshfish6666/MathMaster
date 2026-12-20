package com.freshfish.mathmaster.item;

import com.freshfish.mathmaster.block.QAltarBlock;
import com.freshfish.mathmaster.block.QAltarBlock.Part;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

public final class QAltarBlockItem extends BlockItem {
    public QAltarBlockItem(QAltarBlock block, Properties properties) { super(block, properties); }

    @Override protected boolean placeBlock(BlockPlaceContext context, BlockState state) {
        // BlockItem has already validated every cell in getStateForPlacement.
        Level level = context.getLevel();
        Direction facing = state.getValue(QAltarBlock.FACING);
        Part[] parts = Part.values();
        BlockPos[] positions = new BlockPos[parts.length];
        BlockState[] previous = new BlockState[parts.length];
        for (int i = 0; i < parts.length; i++) {
            positions[i] = QAltarBlock.cell(context.getClickedPos(), facing, parts[i]);
            previous[i] = level.getBlockState(positions[i]);
        }
        int quiet = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;
        for (int i = 0; i < parts.length; i++) {
            if (!level.setBlock(positions[i], state.setValue(QAltarBlock.PART, parts[i]), quiet)) {
                for (int j = i - 1; j >= 0; j--) level.setBlock(positions[j], previous[j], quiet);
                return false;
            }
        }
        // Neighbours may only see the completed sculpture, never the first row in isolation.
        for (BlockPos pos : positions) {
            level.getBlockState(pos).updateNeighbourShapes(level, pos, Block.UPDATE_ALL);
            level.updateNeighborsAt(pos, getBlock());
        }
        return true;
    }
}
