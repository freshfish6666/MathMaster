package com.freshfish.mathmaster.pollution;

import com.freshfish.mathmaster.init.ModBlocks;
import java.util.Arrays;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.AABB;

/** Six-neighbor reverse routes to the closest free cells, rather than assigned shell positions. */
final class EndStoneRoutes {
    private static final int RANGE = PollutedEndStoneMovement.RANGE;
    private static final int SIDE = RANGE * 2 + 1, PLANE = SIDE * SIDE, SIZE = SIDE * PLANE;
    private static final Direction[] DIRECTIONS = Direction.values();
    private final BlockPos origin;
    private final byte[] cells = new byte[SIZE]; // 0 blocked/unloaded, 1 empty, 2 our stone.
    private final int[] distance = new int[SIZE];
    private final double[] goalScore = new double[SIZE];
    private final AABB targetBox;

    EndStoneRoutes(ServerLevel level, ServerPlayer player) {
        targetBox = player.getBoundingBox();
        origin = player.blockPosition().offset(-RANGE, -RANGE, -RANGE);
        Arrays.fill(distance, -1);
        for (int i = 0; i < SIZE; i++) {
            BlockPos pos = position(i);
            if (pos.getY() < level.getMinBuildHeight() || pos.getY() >= level.getMaxBuildHeight()
                    || !level.getWorldBorder().isWithinBounds(pos)
                    || player.position().distanceToSqr(pos.getX() + .5, pos.getY() + .5, pos.getZ() + .5) > RANGE * RANGE
                    || level.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4) == null) continue;
            var state = level.getBlockState(pos);
            if (state.isAir() && state.getFluidState().isEmpty()) cells[i] = 1;
            else if (state.is(ModBlocks.DIGITALLY_POLLUTED_END_STONE.get())) cells[i] = 2;
        }
        // Separate sealed components: an unreachable air pocket must not attract stones through walls.
        boolean[] visited = new boolean[SIZE];
        int[] component = new int[SIZE], queue = new int[SIZE];
        for (int root = 0; root < SIZE; root++) {
            if (cells[root] != 1 || visited[root]) continue;
            int count = 1, read = 0;
            component[0] = root; visited[root] = true;
            double closest = Double.POSITIVE_INFINITY;
            while (read < count) {
                int node = component[read++];
                closest = Math.min(closest, score(position(node), targetBox));
                for (Direction direction : DIRECTIONS) {
                    int next = neighbor(node, direction);
                    if (next >= 0 && cells[next] == 1 && !visited[next]) {
                        visited[next] = true; component[count++] = next;
                    }
                }
            }
            int head = 0, tail = 0;
            for (int n = 0; n < count; n++) {
                int node = component[n]; goalScore[node] = closest;
                if (cells[node] == 1 && score(position(node), targetBox) <= closest + 1.e-8) {
                    distance[node] = 0; queue[tail++] = node;
                }
            }
            while (head < tail) {
                int node = queue[head++];
                for (Direction direction : DIRECTIONS) {
                    int next = neighbor(node, direction);
                    if (next >= 0 && cells[next] == 1 && distance[next] < 0) {
                        distance[next] = distance[node] + 1; queue[tail++] = next;
                    }
                }
            }
        }
    }

    BlockPos next(ServerLevel level, BlockPos from) {
        int node = index(from);
        if (node < 0) return null;
        BlockPos best = null;
        int bestDistance = Integer.MAX_VALUE;
        double bestGoal = Double.POSITIVE_INFINITY;
        double bestScore = Double.POSITIVE_INFINITY;
        for (Direction direction : DIRECTIONS) {
            int index = neighbor(node, direction);
            if (index < 0 || cells[index] != 1 || distance[index] < 0) continue;
            BlockPos pos = from.relative(direction);
            // Route through actual air, including around paused/settled stones. Buried stones wait for a gap.
            if (level.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4) == null
                    || !level.getBlockState(pos).isAir()) continue;
            double score = score(pos, targetBox);
            if (goalScore[index] < bestGoal - 1.e-8 || Math.abs(goalScore[index] - bestGoal) < 1.e-8
                    && (distance[index] < bestDistance || distance[index] == bestDistance && score < bestScore)) {
                best = pos; bestGoal = goalScore[index]; bestDistance = distance[index]; bestScore = score;
            }
        }
        return score(from, targetBox) <= bestGoal + 1.e-8 ? null : best;
    }

    static double score(BlockPos pos, AABB box) {
        double x = Math.max(Math.max(box.minX - pos.getX() - .5, pos.getX() + .5 - box.maxX), 0);
        double y = Math.max(Math.max(box.minY - pos.getY() - .5, pos.getY() + .5 - box.maxY), 0);
        double z = Math.max(Math.max(box.minZ - pos.getZ() - .5, pos.getZ() + .5 - box.maxZ), 0);
        return x * x + y * y + z * z;
    }

    private int index(BlockPos pos) {
        int x = pos.getX() - origin.getX(), y = pos.getY() - origin.getY(), z = pos.getZ() - origin.getZ();
        return x < 0 || x >= SIDE || y < 0 || y >= SIDE || z < 0 || z >= SIDE ? -1 : x + z * SIDE + y * PLANE;
    }
    private BlockPos position(int index) { return origin.offset(index % SIDE, index / PLANE, index / SIDE % SIDE); }
    private static int neighbor(int index, Direction direction) {
        int x = index % SIDE, y = index / PLANE, z = index / SIDE % SIDE;
        return switch (direction) {
            case WEST -> x > 0 ? index - 1 : -1;
            case EAST -> x < SIDE - 1 ? index + 1 : -1;
            case DOWN -> y > 0 ? index - PLANE : -1;
            case UP -> y < SIDE - 1 ? index + PLANE : -1;
            case NORTH -> z > 0 ? index - SIDE : -1;
            case SOUTH -> z < SIDE - 1 ? index + SIDE : -1;
        };
    }
}
