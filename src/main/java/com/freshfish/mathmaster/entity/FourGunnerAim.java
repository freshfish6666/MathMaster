package com.freshfish.mathmaster.entity;

import java.util.LinkedHashSet;
import java.util.List;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

final class FourGunnerAim {
    private static final double SHOULDER_HEIGHT = 1.501 - 2D / 16;
    private static final double SHOULDER_OFFSET = 5D / 16;
    private static final double BARREL_LENGTH = 12.4 / 16;
    private static final double WALL_PROBE_DISTANCE = 8;
    private static final double SURFACE_MARGIN = .003;

    record Aim(float yaw, float pitch) {
        Vec3 direction() { return Vec3.directionFromRotation(pitch, yaw); }

        Vec3 muzzle(Vec3 feet) {
            return shoulder(feet, yaw).add(direction().scale(BARREL_LENGTH));
        }
    }

    record Shot(Aim aim, Vec3 feet, List<Vec3> path) {}

    private record Wall(Vec3 normal, double plane) {
        double distance(Vec3 point) { return point.dot(normal) - plane; }
    }

    private FourGunnerAim() {}

    static Aim toward(Vec3 feet, Vec3 point) {
        Vec3 delta = point.subtract(feet.add(0, SHOULDER_HEIGHT, 0));
        float yaw = yaw(delta);
        // The muzzle pivots about the right shoulder, so correct for its lateral offset.
        for (int i = 0; i < 3; i++) {
            delta = point.subtract(shoulder(feet, yaw));
            yaw = yaw(delta);
        }
        return new Aim(yaw, (float) (-Math.atan2(delta.y, delta.horizontalDistance()) * Mth.RAD_TO_DEG));
    }

    private static float yaw(Vec3 delta) {
        return (float) (-Math.atan2(delta.x, delta.z) * Mth.RAD_TO_DEG);
    }

    private static Vec3 shoulder(Vec3 feet, float yaw) {
        return feet.add(0, SHOULDER_HEIGHT, 0)
                .add(Vec3.directionFromRotation(0, yaw + 90).scale(SHOULDER_OFFSET));
    }

    static Shot choose(FourGunnerEntity owner, Player target) {
        Vec3 feet = owner.position();
        Vec3 center = target.getBoundingBox().getCenter();
        Vec3 origin = feet.add(0, SHOULDER_HEIGHT, 0);
        var walls = new LinkedHashSet<Wall>();
        // Probe nearby wall planes at three points along the engagement.
        for (double t : new double[]{0, .35, .7}) {
            Vec3 probe = origin.lerp(center, t);
            for (Direction direction : Direction.Plane.HORIZONTAL) {
                Vec3 axis = Vec3.atLowerCornerOf(direction.getNormal());
                var hit = FourRailgunPath.clip(owner, probe, probe.add(axis.scale(WALL_PROBE_DISTANCE)));
                if (!hit.inside() && hit.face() == direction.getOpposite()) {
                    Vec3 normal = axis.reverse();
                    walls.add(new Wall(normal, hit.point().dot(normal)));
                }
            }
        }
        Shot best = null;
        double bestLength = Double.POSITIVE_INFINITY;
        for (Wall wall : walls) {
            double targetSide = wall.distance(center);
            if (targetSide <= SURFACE_MARGIN || wall.distance(origin) <= SURFACE_MARGIN) continue;
            Vec3 mirrored = center.subtract(wall.normal().scale(2 * targetSide));
            Aim aim = toward(feet, mirrored);
            List<Vec3> path = trace(owner, feet, aim, 1);
            if (path.size() != 3 || Math.abs(wall.distance(path.get(1))) > SURFACE_MARGIN) continue;
            var box = target.getBoundingBox();
            if (FourRailgunPath.intersects(owner, path.get(0), path.get(1), box, FourGunnerEntity.BEAM_RADIUS)
                    || !FourRailgunPath.intersects(owner, path.get(1), path.get(2), box, FourGunnerEntity.BEAM_RADIUS))
                continue;
            double length = path.get(0).distanceTo(path.get(1)) + path.get(1).distanceTo(center);
            if (length < bestLength) {
                best = new Shot(aim, feet, path);
                bestLength = length;
            }
        }
        if (best != null) return best;
        Aim direct = toward(feet, center);
        return new Shot(direct, feet, trace(owner, feet, direct, 0));
    }

    static List<Vec3> trace(FourGunnerEntity owner, Vec3 feet, Aim aim, int reflections) {
        Vec3 muzzle = aim.muzzle(feet);
        if (FourRailgunPath.straightEnd(owner, shoulder(feet, aim.yaw()), muzzle).distanceToSqr(muzzle)
                > SURFACE_MARGIN * SURFACE_MARGIN) return List.of();
        return FourRailgunPath.trace(owner, muzzle, aim.direction(), FourGunnerEntity.RANGE, reflections);
    }
}
