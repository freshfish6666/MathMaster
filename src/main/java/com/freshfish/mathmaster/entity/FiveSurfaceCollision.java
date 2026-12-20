package com.freshfish.mathmaster.entity;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** One-way upper surface participates in vanilla movement, step/sneak and server validation queries. */
public final class FiveSurfaceCollision {
    private FiveSurfaceCollision() {}
    public static List<VoxelShape> append(Level level, Entity rider, AABB area, List<VoxelShape> original) {
        if (rider == null || rider instanceof FiveEntity || rider.isSpectator() || rider.noPhysics || !rider.isAlive()) return original;
        List<VoxelShape> result = null;
        // Entity section storage indexes centers; a 50-wide body needs a wider lookup even near its edge.
        for (FiveEntity five : level.getEntitiesOfClass(FiveEntity.class, area.inflate(25,4,25), Entity::isAlive)) {
            double top = five.platformTopY();
            if (rider.getY() < top - 1.0E-5) continue; // Never pull a swimming or underside player through the body.
            for (AABB plate : five.backPlates()) if (plate.intersects(area)) {
                if (result == null) result = new ArrayList<>(original);
                result.add(Shapes.create(plate));
            }
        }
        return result == null ? original : result;
    }
}
