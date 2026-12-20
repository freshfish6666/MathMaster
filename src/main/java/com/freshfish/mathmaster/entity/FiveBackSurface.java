package com.freshfish.mathmaster.entity;

import java.util.List;
import net.minecraft.world.phys.AABB;

/** World-unit back strips shared by visible geometry, collision, placement and future checkpoints. */
public final class FiveBackSurface {
    public static final double HEIGHT = 3.0, HALF_SIZE = 23.5;
    public record Strip(double halfX, double minZ, double maxZ) {}
    public static final List<Strip> STRIPS = List.of(new Strip(18.5,-23.5,-19.5), new Strip(22,-19.5,-14),
            new Strip(23.5,-14,14), new Strip(22,14,19.5), new Strip(18.5,19.5,23.5));
    private FiveBackSurface() {}
    public static boolean contains(double x, double z) {
        return STRIPS.stream().anyMatch(s -> Math.abs(x) <= s.halfX && z >= s.minZ && z <= s.maxZ);
    }
    public static List<AABB> plates(double x, double y, double z) {
        return STRIPS.stream().map(s -> new AABB(x-s.halfX,y+HEIGHT-.25,z+s.minZ,x+s.halfX,y+HEIGHT,z+s.maxZ)).toList();
    }
    public static List<AABB> plates(double x,double y,double z,boolean quarterTurn) {
        if(!quarterTurn)return plates(x,y,z);
        return STRIPS.stream().map(s -> new AABB(x+s.minZ,y+HEIGHT-.25,z-s.halfX,x+s.maxZ,y+HEIGHT,z+s.halfX)).toList();
    }
}
