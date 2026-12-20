package com.freshfish.mathmaster.entity;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

final class FourRailgunPath {
    static final double RANGE = 65;
    static final int REFLECTIONS = 6;
    private static final double ARMED_RANGE = 75;
    private static final int ARMED_REFLECTIONS = 8;
    private static final double EPSILON = .001;

    record Contact(Vec3 point, Direction face, boolean inside) {}

    private FourRailgunPath() {}

    static List<Vec3> trace(FourEntity caster, Vec3 origin, Vec3 direction) {
        return trace(caster, origin, direction, range(caster), caster.isArmedForm() ? ARMED_REFLECTIONS : REFLECTIONS);
    }

    static List<Vec3> trace(Entity caster, Vec3 origin, Vec3 direction, double range, int maxReflections) {
        if (direction.lengthSqr() < .5) return List.of();
        direction = direction.normalize();
        var points = new ArrayList<Vec3>();
        points.add(origin);
        Vec3 start = origin;
        Vec3 offset = Vec3.ZERO;
        double remaining = range;
        for (int reflections = 0; remaining > EPSILON; reflections++) {
            Vec3 end = start.add(direction.scale(remaining));
            Contact hit = clip(caster, start.add(offset), end);
            double distance = start.distanceTo(hit.point());
            if (hit.inside() || distance <= EPSILON * .5) break;
            points.add(hit.point());
            remaining -= distance;
            if (hit.face() == null || reflections == maxReflections) break;
            Vec3 normal = Vec3.atLowerCornerOf(hit.face().getNormal());
            direction = direction.subtract(normal.scale(2 * direction.dot(normal)));
            start = hit.point();
            // Move the next ray off the hit surface without creating a gap in the path.
            offset = direction.scale(EPSILON);
        }
        return points.size() > 1 ? List.copyOf(points) : List.of();
    }

    static Contact clip(Entity caster, Vec3 from, Vec3 to) {
        var level = caster.level();
        var context = new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, caster);
        return BlockGetter.traverseBlocks(from, to, context, (clip, pos) -> {
            if (!level.hasChunkAt(pos)) {
                var bounds = new AABB(pos);
                Vec3 edge = bounds.contains(from) ? from : bounds.clip(from, to).orElse(from);
                return new Contact(edge, null, false);
            }
            var state = level.getBlockState(pos);
            var hit = clip.getBlockShape(state, level, pos).clip(from, to, pos);
            return hit == null ? null : new Contact(hit.getLocation(), hit.getDirection(), hit.isInside());
        }, ignored -> new Contact(to, null, false));
    }

    static Vec3 straightEnd(Entity caster, Vec3 from, Vec3 to) {
        return clip(caster, from, to).point();
    }

    static void damage(FourEntity caster, List<Vec3> points) {
        var hit = new HashSet<Player>();
        double damageRange = range(caster) + 3;
        for (int i = 1; i < points.size(); i++) {
            Vec3 from = points.get(i - 1);
            Vec3 to = points.get(i);
            for (Player player : caster.level().getEntitiesOfClass(Player.class,
                    new AABB(from, to).inflate(FourRailgun.BEAM_RADIUS),
                    candidate -> !hit.contains(candidate) && BossCombat.valid(caster, candidate, damageRange))) {
                if (intersects(caster, from, to, player.getBoundingBox(), FourRailgun.BEAM_RADIUS) && hit.add(player)) {
                    FourArcMark.hurtEnergy(caster, player, caster.damageSources().mobAttack(caster),
                            caster.isArmedForm() ? FourDamage.ARMED_RAILGUN : FourDamage.RAILGUN);
                }
            }
        }
    }

    private static double range(FourEntity caster) {
        return caster.isArmedForm() ? ARMED_RANGE : RANGE;
    }

    static boolean intersects(Entity caster, Vec3 from, Vec3 to, AABB box, double radius) {
        Vec3 onRay = contactOnRay(from, to, box, radius);
        if (onRay == null) return false;
        Vec3 onBox = closest(box, onRay);
        return onRay.equals(onBox) || clip(caster, onRay, onBox).point().distanceToSqr(onBox) < EPSILON * EPSILON;
    }

    static boolean intersectsIgnoringBlocks(Vec3 from, Vec3 to, AABB box, double radius) {
        return contactOnRay(from, to, box, radius) != null;
    }

    private static Vec3 contactOnRay(Vec3 from, Vec3 to, AABB box, double radius) {
        Vec3 delta = to.subtract(from);
        double length = delta.length();
        if (length == 0) return null;
        Vec3 direction = delta.scale(1 / length);
        Vec3 center = box.getCenter();
        double along = center.subtract(from).dot(direction);
        double projection = (Math.abs(direction.x) * box.getXsize()
                + Math.abs(direction.y) * box.getYsize() + Math.abs(direction.z) * box.getZsize()) * .5;
        if (along + projection < 0 || along - projection > length) return null;

        // The distance to a box is convex along a segment. Find the closest point
        // using the sign of its derivative.
        double low = 0, high = length;
        for (int i = 0; i < 22; i++) {
            double middle = (low + high) * .5;
            Vec3 point = from.add(direction.scale(middle));
            if (point.subtract(closest(box, point)).dot(direction) > 0) high = middle;
            else low = middle;
        }
        double margin = Math.min(EPSILON * 2, length * .25);
        Vec3 onRay = from.add(direction.scale(Math.clamp((low + high) * .5, margin, length - margin)));
        return onRay.distanceToSqr(closest(box, onRay)) <= radius * radius ? onRay : null;
    }

    private static Vec3 closest(AABB box, Vec3 point) {
        return new Vec3(Math.clamp(point.x, box.minX, box.maxX), Math.clamp(point.y, box.minY, box.maxY),
                Math.clamp(point.z, box.minZ, box.maxZ));
    }
}
