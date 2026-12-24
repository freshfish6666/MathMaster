package com.freshfish.mathmaster.entity;

import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.world.phys.shapes.Shapes;
import net.neoforged.neoforge.common.CommonHooks;

/** Dragon-style contact destruction; immune/unbreakable blocks remain intact and are permeable. */
public final class AlgebraCondemnedTerrain {
    private AlgebraCondemnedTerrain() {}
    /** Lava is traversable for this Boss; other fluids retain the flight avoidance rule. */
    public static boolean flightFluidPassable(FluidState fluid) {
        return fluid.isEmpty() || fluid.is(FluidTags.LAVA);
    }
    public static boolean passThrough(BlockState state, BlockGetter level, BlockPos pos) {
        return state.is(BlockTags.DRAGON_IMMUNE) || state.is(BlockTags.DRAGON_TRANSPARENT)
                || state.getDestroySpeed(level, pos) < 0;
    }
    static boolean loadedAndInside(AlgebraCondemnedEntity boss, AABB box) {
        var level = boss.level();
        return box.minY >= level.getMinBuildHeight() && box.maxY < level.getMaxBuildHeight()
                && level.getWorldBorder().isWithinBounds(box)
                && level.hasChunksAt(BlockPos.containing(box.minX, box.minY, box.minZ),
                        BlockPos.containing(box.maxX, box.maxY, box.maxZ));
    }
    static boolean inWall(AlgebraCondemnedEntity boss) {
        if (boss.noPhysics) return false;
        double width = boss.getBbWidth() * .8;
        AABB eye = AABB.ofSize(boss.getEyePosition(), width, 1e-6, width);
        if (!loadedAndInside(boss, eye)) return false;
        return BlockPos.betweenClosedStream(eye).anyMatch(pos -> {
            BlockState state = boss.level().getBlockState(pos);
            return !state.isAir() && !passThrough(state, boss.level(), pos)
                    && state.isSuffocating(boss.level(), pos)
                    && Shapes.joinIsNotEmpty(state.getCollisionShape(boss.level(), pos)
                            .move(pos.getX(), pos.getY(), pos.getZ()), Shapes.create(eye), BooleanOp.AND);
        });
    }
    static void breakTouching(AlgebraCondemnedEntity boss, AABB box) {
        if (boss.level().isClientSide || !boss.isAlive() || boss.isNoAi() || boss.isPassenger()
                || !loadedAndInside(boss, box)) return;
        BlockPos effect = null;
        for (BlockPos pos : BlockPos.betweenClosed(BlockPos.containing(box.minX + 1e-7, box.minY + 1e-7, box.minZ + 1e-7),
                BlockPos.containing(box.maxX - 1e-7, box.maxY - 1e-7, box.maxZ - 1e-7))) {
            BlockState state = boss.level().getBlockState(pos);
            if (state.isAir() || state.hasBlockEntity() || state.getBlock() instanceof LiquidBlock
                    || passThrough(state, boss.level(), pos)) continue;
            if (TerrainProtection.allows(boss.level(), pos) && CommonHooks.canEntityDestroy(boss.level(), pos, boss)
                    && boss.level().getBlockState(pos) == state
                    && boss.level().removeBlock(pos, false)) effect = pos.immutable();
        }
        // Like the dragon: no block loot, one destruction effect per contact step.
        if (effect != null) boss.level().levelEvent(2008, effect, 0);
    }
}
