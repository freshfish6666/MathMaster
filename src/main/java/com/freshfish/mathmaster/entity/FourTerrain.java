package com.freshfish.mathmaster.entity;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.Vec3;

/** Scores places to stop. Passability still belongs to the normal navigation and collision checks. */
final class FourTerrain {
    private static final int FULL_FOOTING = 10;
    private static final int OPEN_FOOTING = FULL_FOOTING + 5;
    private static final double MAX_MOVE_SQUARED = 12;

    private FourTerrain() {}

    static boolean fullFooting(FourEntity owner, Vec3 feet) {
        var floor = BlockPos.containing(feet.x, feet.y - .06, feet.z);
        var level = owner.level();
        return Math.abs(feet.y - floor.getY() - 1) < .06 && level.hasChunkAt(floor)
                && level.getBlockState(floor).isCollisionShapeFullBlock(level, floor);
    }

    static int score(FourEntity owner, Vec3 feet) {
        int score = fullFooting(owner, feet) ? FULL_FOOTING : 0;
        var center = BlockPos.containing(feet);
        for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) {
            if (x == 0 && z == 0) continue;
            Vec3 neighbor = new Vec3(center.getX() + x + .5, feet.y, center.getZ() + z + .5);
            if (fullFooting(owner, neighbor) && clear(owner, neighbor)) score++;
        }
        return score;
    }

    static boolean openFooting(FourEntity owner) { return score(owner, owner.position()) >= OPEN_FOOTING; }

    static Path pathToBetterGround(FourEntity owner, Predicate<BlockPos> canStop) {
        Vec3 from = owner.position();
        int current = score(owner, from);
        if (current >= OPEN_FOOTING) return null;
        var options = new ArrayList<Candidate>();
        for (BlockPos pos : BlockPos.withinManhattan(owner.blockPosition(), 3, 1, 3)) {
            Vec3 feet = Vec3.atBottomCenterOf(pos);
            double distance = feet.distanceToSqr(from);
            if (distance < .5 || distance > MAX_MOVE_SQUARED || !fullFooting(owner, feet)
                    || !clear(owner, feet)) continue;
            int quality = score(owner, feet);
            if (quality >= current + 3 && canStop.test(pos)) options.add(new Candidate(pos.immutable(), quality, distance));
        }
        options.sort(Comparator.comparingInt(Candidate::quality).reversed().thenComparingDouble(Candidate::distance));
        for (int i = 0; i < Math.min(options.size(), 4); i++) {
            Path path = owner.getNavigation().createPath(options.get(i).pos(), 0);
            if (path != null && path.canReach()) return path;
        }
        return null;
    }

    private static boolean clear(FourEntity owner, Vec3 feet) {
        var box = owner.getBoundingBox().move(feet.subtract(owner.position())).deflate(.001);
        var level = owner.level();
        return level.hasChunksAt(BlockPos.containing(box.minX, box.minY, box.minZ),
                        BlockPos.containing(box.maxX, box.maxY, box.maxZ))
                && level.getWorldBorder().isWithinBounds(box)
                && !level.getBlockCollisions(owner, box).iterator().hasNext();
    }

    private record Candidate(BlockPos pos, int quality, double distance) {}
}
