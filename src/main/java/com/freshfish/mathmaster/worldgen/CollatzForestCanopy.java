package com.freshfish.mathmaster.worldgen;

import com.freshfish.mathmaster.tree.CollatzTreeFamily;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.status.ChunkStatus;

/** A fixed forest tree uses the sequence as a blueprint without leaving a ticking growth controller. */
final class CollatzForestCanopy {
    static final int WOOD_RADIUS = 3;
    static final int CROWN_REACH = WOOD_RADIUS + Form.EMERGENT.crownRadius;
    private static final Direction[] SIDES = {Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST};

    private CollatzForestCanopy() {}

    static boolean place(WorldGenLevel level, BlockPos base, CollatzTreeFamily family, int tier, RandomSource random,
                         int centerX, int centerZ) {
        var form = tier < 20 ? Form.UNDERSTORY : tier < 78 ? Form.CANOPY : Form.EMERGENT;
        var trunk = family.log().defaultBlockState();
        var node = family.node().defaultBlockState();
        var wood = new LinkedHashMap<BlockPos, BlockState>();
        var crowns = new ArrayList<Crown>();
        var writable = new WritableChunks(level, base);
        int firstSide = random.nextInt(SIDES.length);
        int turn = random.nextBoolean() ? 1 : -1;
        var tip = base.below();
        int segment = 0;

        for (int value = form.start; ; value = next(value)) {
            int length = (int) Math.ceil(value * form.scale) + (segment == 0 ? random.nextInt(4) : 0);
            for (int i = 0; i < length; i++) {
                tip = tip.above();
                wood.put(tip, trunk);
            }
            tip = tip.above();
            wood.put(tip, node);
            if (value == 1) {
                crowns.add(new Crown(tip, form.crownRadius, form.crownRadius - 1 + random.nextInt(2),
                        form == Form.UNDERSTORY ? 2 : 3, true));
                break;
            }

            var side = SIDES[Math.floorMod(firstSide + turn * segment, SIDES.length)];
            if (tip.getY() - base.getY() >= 5) {
                int drift = (tip.getX() - base.getX()) * side.getStepX() + (tip.getZ() - base.getZ()) * side.getStepZ();
                int reach = Mth.clamp((next(value) + 1) / 2, 1, WOOD_RADIUS - Math.max(0, drift));
                var branchTip = branch(wood, tip, trunk, node, side, reach);
                int radius = form.crownRadius - 1 + random.nextInt(2);
                crowns.add(new Crown(branchTip, radius, Math.max(2, radius - random.nextInt(2)), 2, false));
                if (form == Form.EMERGENT && value == 16) {
                    var forkTip = branch(wood, tip.below(2), trunk, node, side.getOpposite(), 3);
                    crowns.add(new Crown(forkTip, radius - 1, radius, 2, false));
                }
            }
            if (segment == 1 && form != Form.UNDERSTORY) {
                var bend = side.getClockWise();
                tip = tip.relative(bend);
                wood.put(tip, trunk.setValue(RotatedPillarBlock.AXIS, bend.getAxis()));
            }
            segment++;
        }

        var wideFace = SIDES[firstSide];
        if (form == Form.CANOPY) {
            addButtress(level, writable, wood, base, trunk, wideFace, 5);
        } else if (form == Form.EMERGENT) {
            addButtress(level, writable, wood, base, trunk, wideFace, 14);
            addButtress(level, writable, wood, base, trunk, wideFace.getClockWise(), 9);
            addButtress(level, writable, wood, base, trunk, wideFace.getOpposite(), 5);
        }
        for (var pos : wood.keySet()) {
            if (!writable.contains(pos) || level.isOutsideBuildHeight(pos)) return false;
            if (!canGrowInto(level.getBlockState(pos))) return false;
        }

        if (!level.setBlock(base.below(), family.root().defaultBlockState(), Block.UPDATE_CLIENTS)) return false;
        wood.forEach((pos, state) -> level.setBlock(pos, state, Block.UPDATE_CLIENTS));
        var leaf = family.leaves(false).defaultBlockState().setValue(LeavesBlock.PERSISTENT, true);
        var fruit = family.leaves(true).defaultBlockState().setValue(LeavesBlock.PERSISTENT, true);
        for (var crown : crowns) {
            placeCrown(level, writable, crown, leaf, fruit, random, centerX, centerZ);
        }
        return true;
    }

    // These columns reduce in height away from the main stem. Soil and air checks let them step
    // around irregular ground without aborting the upper tree or leaving disconnected timber.
    private static void addButtress(WorldGenLevel level, WritableChunks writable, Map<BlockPos, BlockState> wood,
                                    BlockPos base, BlockState trunk, Direction side, int rise) {
        int connectedHeight = rise;
        for (int run = 1; run <= WOOD_RADIUS; run++) {
            var foot = base.relative(side, run);
            if (!writable.contains(foot) || !level.getBlockState(foot.below()).is(BlockTags.DIRT)) return;
            int height = 0;
            var along = trunk.setValue(RotatedPillarBlock.AXIS, side.getAxis());
            while (height < connectedHeight) {
                var pos = foot.above(height);
                if (!canGrowInto(level.getBlockState(pos))) break;
                wood.putIfAbsent(pos, height == 0 && run > 1 ? along : trunk);
                height++;
            }
            connectedHeight = Math.min(height, run == 1 ? rise / 3 : 1);
            if (connectedHeight == 0) return;
        }
    }

    private static boolean canGrowInto(BlockState state) {
        return state.isAir() || state.is(BlockTags.LEAVES);
    }

    private static int next(int value) {
        return (value & 1) == 0 ? value / 2 : 3 * value + 1;
    }

    private static BlockPos branch(Map<BlockPos, BlockState> wood, BlockPos start, BlockState trunk, BlockState node,
                                   Direction side, int reach) {
        var tip = start;
        var along = trunk.setValue(RotatedPillarBlock.AXIS, side.getAxis());
        for (int i = 1; i <= reach; i++) {
            tip = tip.relative(side);
            wood.put(tip, along);
            if (i == 2 && i < reach) {
                tip = tip.above();
                wood.put(tip, trunk);
            }
        }
        tip = tip.above();
        wood.put(tip, node);
        return tip;
    }

    private static void placeCrown(WorldGenLevel level, WritableChunks writable, Crown crown, BlockState leaf,
                                   BlockState fruit, RandomSource random, int centerX, int centerZ) {
        var pos = new BlockPos.MutableBlockPos();
        var tip = crown.tip();
        for (int dz = -crown.rz(); dz <= crown.rz(); dz++) {
            int z = tip.getZ() + dz;
            double vz = dz / (double) crown.rz();
            for (int dx = -crown.rx(); dx <= crown.rx(); dx++) {
                int x = tip.getX() + dx;
                boolean allowed = !CollatzForestFeature.reserved(x - centerX, z - centerZ, 0) && writable.contains(x, z);
                double vx = dx / (double) crown.rx();
                double plan = vx * vx + vz * vz;
                for (int dy = -crown.ry(); dy <= crown.ry(); dy++) {
                    double vy = (dy - 0.25) / crown.ry();
                    double distance = plan + vy * vy;
                    if (distance > 1.06 || distance > 0.72 && distance > 0.8 + random.nextDouble() * 0.26) continue;
                    var state = crown.fruiting() && dy < 0 && distance > 0.4 && random.nextInt(18) == 0 ? fruit : leaf;
                    if (!allowed) continue;
                    pos.set(x, tip.getY() + dy, z);
                    if (!level.isOutsideBuildHeight(pos) && level.getBlockState(pos).isAir()) {
                        level.setBlock(pos, state, Block.UPDATE_CLIENTS);
                    }
                }
            }
        }
    }

    private enum Form {
        UNDERSTORY(8, 0.5, 3), CANOPY(16, 0.5, 4), EMERGENT(5, 0.8, 5);

        private final int start;
        private final double scale;
        private final int crownRadius;

        Form(int start, double scale, int crownRadius) {
            this.start = start;
            this.scale = scale;
            this.crownRadius = crownRadius;
        }
    }

    private record Crown(BlockPos tip, int rx, int rz, int ry, boolean fruiting) {}

    /** Block writes can reach a neighboring generation chunk, but must not edit a saved full chunk. */
    private static final class WritableChunks {
        private final int chunkX;
        private final int chunkZ;
        private final int mask;

        private WritableChunks(WorldGenLevel level, BlockPos base) {
            chunkX = base.getX() >> 4;
            chunkZ = base.getZ() >> 4;
            int writable = 0;
            for (int dz = -1; dz <= 1; dz++) {
                for (int dx = -1; dx <= 1; dx++) {
                    if (dx == 0 && dz == 0 || !(level instanceof WorldGenRegion)
                            || !level.getChunk(chunkX + dx, chunkZ + dz).getPersistedStatus().isOrAfter(ChunkStatus.FULL)) {
                        writable |= bit(dx, dz);
                    }
                }
            }
            mask = writable;
        }

        private boolean contains(BlockPos pos) {
            return contains(pos.getX(), pos.getZ());
        }

        private boolean contains(int x, int z) {
            int dx = (x >> 4) - chunkX;
            int dz = (z >> 4) - chunkZ;
            return Math.abs(dx) <= 1 && Math.abs(dz) <= 1 && (mask & bit(dx, dz)) != 0;
        }

        private static int bit(int dx, int dz) {
            return 1 << ((dz + 1) * 3 + dx + 1);
        }
    }
}

