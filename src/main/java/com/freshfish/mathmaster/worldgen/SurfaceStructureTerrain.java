package com.freshfish.mathmaster.worldgen;

import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

final class SurfaceStructureTerrain {
    private SurfaceStructureTerrain() {}

    static void grade(WorldGenLevel level, BoundingBox box, BoundingBox piece, int originX, int originZ,
                      int side, int edgeWidth, int targetY) {
        var pos = new BlockPos.MutableBlockPos();
        for (int z = Math.max(box.minZ(), piece.minZ()); z <= Math.min(box.maxZ(), piece.maxZ()); z++) {
            for (int x = Math.max(box.minX(), piece.minX()); x <= Math.min(box.maxX(), piece.maxX()); x++) {
                int offsetX = x - originX, offsetZ = z - originZ;
                int edge = Math.min(Math.min(offsetX, side - 1 - offsetX), Math.min(offsetZ, side - 1 - offsetZ));
                if (edge <= 0) continue;
                int oldY = level.getHeight(Heightmap.Types.WORLD_SURFACE_WG, x, z) - 1;
                double t = Math.min(1.0, (double) edge / edgeWidth);
                int newY = Mth.floor(Mth.lerp(t * t * (3.0 - 2.0 * t), oldY, targetY) + 0.5);
                setSurface(level, pos, x, z, oldY, newY);
            }
        }
    }

    static void gradeTreehouse(WorldGenLevel level, BoundingBox box, BoundingBox piece,
                               int centerX, int centerZ, int ground) {
        var pos = new BlockPos.MutableBlockPos();
        for (int z = Math.max(box.minZ(), piece.minZ()); z <= Math.min(box.maxZ(), piece.maxZ()); z++) {
            int south = z - centerZ;
            for (int x = Math.max(box.minX(), piece.minX()); x <= Math.min(box.maxX(), piece.maxX()); x++) {
                int east = x - centerX;
                // Blend the rooted site into the forest floor, with a longer landing south of the entrance.
                double apron = fade(Math.hypot(east, south), 34, 52);
                double approach = south > 0 ? fade(Math.abs(east), 9, 18) * fade(south, 43, 55) : 0;
                double weight = Math.max(apron, approach);
                if (weight <= 0) continue;

                int oldY = level.getHeight(Heightmap.Types.WORLD_SURFACE_WG, x, z) - 1;
                int newY = Mth.floor(Mth.lerp(weight, oldY, ground) + 0.5);
                setSurface(level, pos, x, z, oldY, newY);
            }
        }
    }

    static void gradeWell(WorldGenLevel level, BoundingBox box, BlockPos well) {
        var pos = new BlockPos.MutableBlockPos();
        for (int z = box.minZ(); z <= box.maxZ(); z++) {
            int south = z - well.getZ();
            for (int x = box.minX(); x <= box.maxX(); x++) {
                int east = x - well.getX();
                // Round the apron around the rim, the keeper's house and its path to the south stairs.
                double rim = Math.hypot(east, south) - 45;
                double house = Math.hypot(Math.max(0, Math.abs(east + 42) - 11), Math.max(0, Math.abs(south - 33) - 13));
                double path = Math.hypot(Math.max(0, Math.abs(east + 16) - 26), Math.max(0, Math.abs(south - 43) - 7));
                double weight = fade(Math.min(rim, Math.min(house, path)), 0, 18);
                if (weight <= 0) continue;
                int oldY = level.getHeight(Heightmap.Types.WORLD_SURFACE_WG, x, z) - 1;
                int newY = Mth.floor(Mth.lerp(weight, oldY, ZeroWellStructure.RIM_Y) + 0.5);
                setSurface(level, pos, x, z, oldY, newY);
            }
        }
    }

    private static double fade(double distance, double start, double end) {
        double t = Mth.clamp((end - distance) / (end - start), 0, 1);
        return t * t * (3.0 - 2.0 * t);
    }

    static void gradeFootprint(WorldGenLevel level, BoundingBox box, BoundingBox footprint, int margin, int targetY) {
        if (margin <= 0) return;
        var pos = new BlockPos.MutableBlockPos();
        for (int z = Math.max(box.minZ(), footprint.minZ() - margin); z <= Math.min(box.maxZ(), footprint.maxZ() + margin); z++) {
            int dz = Math.max(0, Math.max(footprint.minZ() - z, z - footprint.maxZ()));
            for (int x = Math.max(box.minX(), footprint.minX() - margin); x <= Math.min(box.maxX(), footprint.maxX() + margin); x++) {
                int dx = Math.max(0, Math.max(footprint.minX() - x, x - footprint.maxX()));
                double t = 1.0 - Math.sqrt(dx * dx + dz * dz) / margin;
                if (t <= 0.0) continue;
                int oldY = level.getHeight(Heightmap.Types.WORLD_SURFACE_WG, x, z) - 1;
                int newY = Mth.floor(Mth.lerp(t * t * (3.0 - 2.0 * t), oldY, targetY) + 0.5);
                setSurface(level, pos, x, z, oldY, newY);
            }
        }
    }

    private static void setSurface(WorldGenLevel level, BlockPos.MutableBlockPos pos, int x, int z, int oldY, int newY) {
        // Preserve both the divider and the five solid courses above it.
        if (newY == oldY || newY <= 61 || oldY <= 61) return;
        var top = level.getBlockState(pos.set(x, oldY, z));
        if (!top.getFluidState().isEmpty()) return;
        boolean rock = DigitalStrata.isRock(top);
        for (int y = newY + 1; y <= oldY; y++) {
            level.setBlock(pos.set(x, y, z), Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
        }
        for (int y = Math.max(62, Math.min(newY - 2, oldY)); y < newY; y++) {
            var fill = rock || y < newY - 2 ? Blocks.STONE : Blocks.DIRT;
            level.setBlock(pos.set(x, y, z), fill.defaultBlockState(), Block.UPDATE_CLIENTS);
        }
        // Carry the local stone or ash across the cut instead of painting a bright rectangular lawn.
        var cap = rock || top.is(Blocks.COARSE_DIRT) || top.is(Blocks.GRAVEL) ? top : Blocks.GRASS_BLOCK.defaultBlockState();
        level.setBlock(pos.set(x, newY, z), cap, Block.UPDATE_CLIENTS);
    }
}
