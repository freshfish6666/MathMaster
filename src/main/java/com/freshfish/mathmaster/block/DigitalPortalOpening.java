package com.freshfish.mathmaster.block;

import com.freshfish.mathmaster.init.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;

/** Finds the closest complete five-by-six door without requesting chunks. */
public final class DigitalPortalOpening {
    private static final int SEARCH_RADIUS = 64;

    private DigitalPortalOpening() {}

    public static boolean openNearest(ServerLevel level, BlockPos deathSite, BlockPos throne) {
        Door nearest = find(level, deathSite, SEARCH_RADIUS);
        if (nearest == null && throne != null && deathSite.distSqr(throne) > 16) nearest = find(level, throne, 6);
        return nearest != null && nearest.open(level);
    }

    private static Door find(ServerLevel level, BlockPos origin, int radius) {
        double limit = radius * radius;
        Door nearest = null;
        int minY = Math.max(level.getMinBuildHeight(), origin.getY() - radius);
        int maxY = Math.min(level.getMaxBuildHeight() - 1, origin.getY() + radius);
        if (minY > maxY) return null;
        for (int cx = (origin.getX() - radius) >> 4; cx <= (origin.getX() + radius) >> 4; cx++) {
            for (int cz = (origin.getZ() - radius) >> 4; cz <= (origin.getZ() + radius) >> 4; cz++) {
                var chunk = level.getChunkSource().getChunkNow(cx, cz);
                if (chunk == null) continue;
                for (int sy = minY >> 4; sy <= maxY >> 4; sy++) {
                    var section = chunk.getSection(level.getSectionIndexFromSectionY(sy));
                    if (!section.maybeHas(DigitalPortalOpening::isSill)) continue;
                    for (int y = 0; y < 16; y++) for (int z = 0; z < 16; z++) for (int x = 0; x < 16; x++) {
                        var state = section.getBlockState(x, y, z);
                        if (!isSill(state)) continue;
                        var base = new BlockPos((cx << 4) + x, (sy << 4) + y, (cz << 4) + z);
                        double distance = origin.distSqr(base.above(2));
                        if (distance > limit || (distance == limit && nearest != null)) continue;
                        var candidate = new Door(base, state.getValue(HorizontalDirectionalBlock.FACING));
                        if (candidate.valid(level)) {
                            nearest = candidate;
                            limit = distance;
                        }
                    }
                }
            }
        }
        return nearest;
    }

    private static boolean isSill(BlockState state) {
        return state.is(ModBlocks.DIGITAL_PORTAL_FRAME.get())
                && state.getValue(DigitalPortalFrameBlock.PART) == DigitalPortalFrameBlock.Part.BOTTOM;
    }

    private record Door(BlockPos bottom, Direction facing) {
        private BlockPos at(int side, int up) { return bottom.relative(facing.getClockWise(), side).above(up); }

        boolean valid(ServerLevel level) {
            for (int up = 0; up < 6; up++) for (int side = -2; side <= 2; side++) {
                BlockPos pos = at(side, up);
                var chunk = level.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4);
                if (chunk == null || level.isOutsideBuildHeight(pos) || !level.getWorldBorder().isWithinBounds(pos)) return false;
                var state = chunk.getBlockState(pos);
                var part = framePart(side, up);
                if (part != null) {
                    if (!state.is(ModBlocks.DIGITAL_PORTAL_FRAME.get()) || state.getValue(HorizontalDirectionalBlock.FACING) != facing
                            || state.getValue(DigitalPortalFrameBlock.PART) != part) return false;
                } else if (!state.isAir() && !state.is(ModBlocks.PURPLE_COLLATZ_PLANKS.get())
                        && !(state.is(ModBlocks.DIGITAL_PORTAL.get()) && state.getValue(HorizontalDirectionalBlock.FACING) == facing)) {
                    return false;
                }
            }
            return true;
        }

        boolean open(ServerLevel level) {
            var active = ModBlocks.DIGITAL_PORTAL.get().defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, facing);
            for (int up = 1; up <= 4; up++) for (int side = -1; side <= 1; side++) {
                BlockPos pos = at(side, up);
                if (level.getBlockState(pos) != active && !level.setBlock(pos, active, Block.UPDATE_ALL)) return false;
            }
            return true;
        }
    }

    private static DigitalPortalFrameBlock.Part framePart(int side, int up) {
        if (side == 2) return switch (up) {
            case 0 -> DigitalPortalFrameBlock.Part.BOTTOM_LEFT;
            case 5 -> DigitalPortalFrameBlock.Part.TOP_LEFT;
            default -> DigitalPortalFrameBlock.Part.LEFT;
        };
        if (side == -2) return switch (up) {
            case 0 -> DigitalPortalFrameBlock.Part.BOTTOM_RIGHT;
            case 5 -> DigitalPortalFrameBlock.Part.TOP_RIGHT;
            default -> DigitalPortalFrameBlock.Part.RIGHT;
        };
        return switch (up) {
            case 0 -> DigitalPortalFrameBlock.Part.BOTTOM;
            case 5 -> DigitalPortalFrameBlock.Part.TOP;
            default -> null;
        };
    }
}
