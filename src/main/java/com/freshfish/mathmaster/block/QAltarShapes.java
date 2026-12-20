package com.freshfish.mathmaster.block;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Coarse solid sections leave the halo aperture and the space around the feet open. */
final class QAltarShapes {
    private static final VoxelShape[][] SHAPES = build();

    private static VoxelShape[][] build() {
        VoxelShape[][] result = new VoxelShape[QAltarBlock.Part.values().length][4];
        // Sculpture-local coordinates, facing south. Split boxes only at cell boundaries.
        double[][] volumes = {
                {4, 0, 1, 28, 5, 15}, {12, 5, 7, 20, 17, 11},
                {7.5, 17, 7, 24.5, 24.5, 11}, {8, 24.5, 7, 24, 29, 11},
                {12, 29, 5, 20, 37, 14}, {12, 30, 7, 20, 36, 15}, {12, 37, 10, 20, 38, 13},
                {4, 5, 9, 8, 10, 11}, {5.5, 10, 9, 10, 14, 11}, {6, 13, 9, 11, 17, 11},
                {21, 5, 8, 24, 17, 11}, {20, 18, 6.75, 24.75, 20, 11.25},
                // Open Q, including its diagonal stroke at the viewer's right.
                {12, 23.5, 1.25, 20, 25, 2.75}, {12, 44, 1.25, 20, 45.5, 2.75},
                {8, 24.5, 1.25, 12, 27, 2.75}, {20, 24.5, 1.25, 24, 27, 2.75},
                {6, 26.5, 1.25, 8, 29.5, 2.75}, {24, 26.5, 1.25, 26, 29.5, 2.75},
                {5, 28.5, 1.25, 6, 30.5, 2.75}, {26, 28.5, 1.25, 27, 30.5, 2.75},
                {4, 30.5, 1.25, 5.5, 38.5, 2.75}, {26.5, 30.5, 1.25, 28, 38.5, 2.75},
                {5, 38.5, 1.25, 6, 40.5, 2.75}, {26, 38.5, 1.25, 27, 40.5, 2.75},
                {6, 39.5, 1.25, 8, 42.5, 2.75}, {24, 39.5, 1.25, 26, 42.5, 2.75},
                {8, 42, 1.25, 12, 44.5, 2.75}, {20, 42, 1.25, 24, 44.5, 2.75},
                {22.75, 27.25, 1, 24.75, 30.25, 3}, {24.75, 25.25, 1, 26.75, 28.25, 3},
                {26.75, 23.25, 1, 28.75, 26.25, 3}
        };
        for (var part : QAltarBlock.Part.values()) {
            int x = 16 * part.column(), y = 16 * part.row();
            VoxelShape[] turns = result[part.ordinal()];
            turns[0] = Shapes.empty();
            for (var b : volumes) {
                if (b[0] >= x + 16 || b[1] >= y + 16 || b[3] <= x || b[4] <= y) continue;
                turns[0] = Shapes.or(turns[0], Block.box(Math.max(0, b[0] - x), Math.max(0, b[1] - y), b[2],
                        Math.min(16, b[3] - x), Math.min(16, b[4] - y), b[5]));
            }
            for (int turn = 1; turn < 4; turn++) {
                VoxelShape rotated = Shapes.empty();
                for (var b : turns[turn - 1].toAabbs()) {
                    rotated = Shapes.or(rotated, Shapes.box(1 - b.maxZ, b.minY, b.minX, 1 - b.minZ, b.maxY, b.maxX));
                }
                turns[turn] = rotated;
            }
        }
        return result;
    }

    static VoxelShape get(QAltarBlock.Part part, Direction facing) {
        // Vanilla horizontal indices are south, west, north, east.
        return SHAPES[part.ordinal()][facing.get2DDataValue()];
    }

    private QAltarShapes() {}
}
