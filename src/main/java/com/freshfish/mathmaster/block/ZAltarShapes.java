package com.freshfish.mathmaster.block;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Collision and selection shapes use the same cuboids as the visible altar model. */
final class ZAltarShapes {
    private static final VoxelShape[][] SHAPES = build();
    private static VoxelShape[][] build() {
        VoxelShape[][] result = new VoxelShape[4][4];
        result[0][0] = Shapes.or(
                Block.box(0.0, 0.0, 0.0, 16.0, 2.0, 16.0),
                Block.box(1.0, 2.0, 1.0, 16.0, 3.0, 15.0),
                Block.box(4.0, 3.0, 3.0, 16.0, 11.5, 14.0),
                Block.box(3.0, 11.5, 2.0, 16.0, 13.0, 15.0),
                Block.box(4.5, 3.5, 2.5, 14.0, 11.0, 3.5),
                Block.box(3.5, 3.0, 2.0, 5.0, 11.5, 4.0),
                Block.box(15.0, 3.0, 2.0, 16.0, 11.5, 4.0),
                Block.box(11.0, 13.0, 7.0, 16.0, 16.0, 12.0),
                Block.box(11.0, 13.0, 5.5, 15.0, 15.5, 8.0),
                Block.box(8.0, 13.0, 3.5, 11.0, 16.0, 8.0),
                Block.box(1.0, 12.0, 9.0, 5.0, 16.0, 14.0),
                Block.box(3.0, 10.5, 9.0, 7.0, 14.0, 14.0),
                Block.box(2.0, 13.0, 7.5, 4.0, 16.0, 9.0));
        for (int r = 1; r < 4; r++) result[0][r] = rotate(result[0][r - 1]);
        result[1][0] = Shapes.or(
                Block.box(0.0, 0.0, 0.0, 16.0, 2.0, 16.0),
                Block.box(0.0, 2.0, 1.0, 15.0, 3.0, 15.0),
                Block.box(0.0, 3.0, 3.0, 12.0, 11.5, 14.0),
                Block.box(0.0, 11.5, 2.0, 13.0, 13.0, 15.0),
                Block.box(2.0, 3.5, 2.5, 11.5, 11.0, 3.5),
                Block.box(0.0, 3.0, 2.0, 0.5, 11.5, 4.0),
                Block.box(11.0, 3.0, 2.0, 12.5, 11.5, 4.0),
                Block.box(0.0, 13.0, 7.0, 5.0, 16.0, 12.0),
                Block.box(1.0, 13.0, 5.5, 5.0, 15.5, 8.0),
                Block.box(5.0, 13.0, 3.5, 8.0, 16.0, 8.0),
                Block.box(11.0, 12.0, 9.0, 15.0, 16.0, 14.0),
                Block.box(9.0, 10.5, 9.0, 13.0, 14.0, 14.0),
                Block.box(12.0, 13.0, 7.5, 14.0, 16.0, 9.0));
        for (int r = 1; r < 4; r++) result[1][r] = rotate(result[1][r - 1]);
        result[2][0] = Shapes.or(
                Block.box(11.0, 0.0, 7.0, 16.0, 1.0, 12.0),
                Block.box(11.0, 0.0, 8.0, 16.0, 9.0, 12.0),
                Block.box(11.0, 0.0, 5.0, 16.0, 1.3000000000000007, 8.0),
                Block.box(11.0, 8.0, 5.5, 16.0, 9.0, 8.0),
                Block.box(15.0, 1.3000000000000007, 7.0, 16.0, 8.0, 8.0),
                Block.box(11.0, 2.0, 5.0, 15.0, 3.3000000000000007, 8.0),
                Block.box(11.0, 4.300000000000001, 5.0, 15.0, 5.600000000000001, 8.0),
                Block.box(11.0, 6.600000000000001, 5.0, 15.0, 7.900000000000002, 8.0),
                Block.box(8.0, 6.0, 6.0, 11.0, 9.2, 11.0),
                Block.box(8.3, 0.0, 5.5, 10.7, 6.0, 9.5),
                Block.box(8.0, 0.0, 3.5, 11.0, 0.5, 8.0),
                Block.box(11.0, 8.5, 7.0, 16.0, 14.3, 10.0),
                Block.box(11.0, 12.5, 4.0, 16.0, 14.3, 7.0),
                Block.box(11.0, 9.8, 4.8, 16.0, 11.100000000000001, 7.0),
                Block.box(11.0, 11.100000000000001, 4.2, 12.2, 12.5, 7.0),
                Block.box(11.8, 8.5, 5.2, 15.2, 9.8, 8.0),
                Block.box(15.3, 9.399999999999999, 3.5, 16.0, 14.3, 7.0),
                Block.box(13.0, 9.0, 5.0, 16.0, 9.8, 8.0),
                Block.box(12.0, 14.3, 7.0, 13.5, 16.0, 9.0),
                Block.box(6.0, 11.0, 10.0, 11.0, 15.0, 14.0),
                Block.box(3.0, 7.0, 9.5, 8.0, 12.0, 14.0),
                Block.box(1.0, 2.0, 9.0, 6.0, 8.0, 14.0),
                Block.box(1.0, 0.0, 9.0, 5.0, 3.0, 14.0),
                Block.box(2.0, 2.5, 7.5, 4.0, 7.0, 9.0),
                Block.box(2.0, 0.0, 7.5, 4.0, 1.5, 9.0));
        for (int r = 1; r < 4; r++) result[2][r] = rotate(result[2][r - 1]);
        result[3][0] = Shapes.or(
                Block.box(0.0, 0.0, 7.0, 5.0, 1.0, 12.0),
                Block.box(0.0, 0.0, 8.0, 5.0, 9.0, 12.0),
                Block.box(0.0, 0.0, 5.0, 5.0, 1.3000000000000007, 8.0),
                Block.box(0.0, 8.0, 5.5, 5.0, 9.0, 8.0),
                Block.box(0.0, 1.3000000000000007, 7.0, 1.0, 8.0, 8.0),
                Block.box(1.0, 2.0, 5.0, 5.0, 3.3000000000000007, 8.0),
                Block.box(1.0, 4.300000000000001, 5.0, 5.0, 5.600000000000001, 8.0),
                Block.box(1.0, 6.600000000000001, 5.0, 5.0, 7.900000000000002, 8.0),
                Block.box(5.0, 6.0, 6.0, 8.0, 9.2, 11.0),
                Block.box(5.300000000000001, 0.0, 5.5, 7.699999999999999, 6.0, 9.5),
                Block.box(5.0, 0.0, 3.5, 8.0, 0.5, 8.0),
                Block.box(0.0, 8.5, 7.0, 5.0, 14.3, 10.0),
                Block.box(0.0, 12.5, 4.0, 5.0, 14.3, 7.0),
                Block.box(0.0, 9.8, 4.8, 5.0, 11.100000000000001, 7.0),
                Block.box(3.8000000000000007, 11.100000000000001, 4.2, 5.0, 12.5, 7.0),
                Block.box(0.8000000000000007, 8.5, 5.2, 4.199999999999999, 9.8, 8.0),
                Block.box(0.0, 9.399999999999999, 3.5, 0.6999999999999993, 14.3, 7.0),
                Block.box(0.0, 9.0, 5.0, 3.0, 9.8, 8.0),
                Block.box(2.0, 14.3, 7.0, 3.5, 15.5, 9.0),
                Block.box(5.0, 11.0, 10.0, 10.0, 15.0, 14.0),
                Block.box(8.0, 7.0, 9.5, 13.0, 12.0, 14.0),
                Block.box(10.0, 2.0, 9.0, 15.0, 8.0, 14.0),
                Block.box(11.0, 0.0, 9.0, 15.0, 3.0, 14.0),
                Block.box(12.0, 2.5, 7.5, 14.0, 7.0, 9.0),
                Block.box(12.0, 0.0, 7.5, 14.0, 1.5, 9.0));
        for (int r = 1; r < 4; r++) result[3][r] = rotate(result[3][r - 1]);
        return result;
    }
    private static VoxelShape rotate(VoxelShape shape) {
        VoxelShape result = Shapes.empty();
        for (var box : shape.toAabbs()) {
            result = Shapes.or(result, Shapes.box(1 - box.maxZ, box.minY, box.minX,
                    1 - box.minZ, box.maxY, box.maxX));
        }
        return result;
    }
    static VoxelShape get(ZAltarBlock.Part part, Direction facing) {
        int turn = switch (facing) { case NORTH -> 0; case EAST -> 1; case SOUTH -> 2; case WEST -> 3; default -> 0; };
        return SHAPES[part.ordinal()][turn];
    }
    private ZAltarShapes() {}
}
