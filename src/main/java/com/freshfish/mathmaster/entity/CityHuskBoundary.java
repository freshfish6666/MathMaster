package com.freshfish.mathmaster.entity;

import com.freshfish.mathmaster.worldgen.FractalCityLayout;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Use the bound city's interior even if an outside force pushes the husk toward another cell. */
final class CityHuskBoundary {
    private CityHuskBoundary() {}

    static boolean contains(CityHusk husk, AABB body) {
        if (husk.homeCity() == null) return false;
        AABB city = FractalCityLayout.cityInterior(husk.homeCity());
        return body.minX >= city.minX && body.maxX <= city.maxX
                && body.minY >= city.minY && body.maxY <= city.maxY
                && body.minZ >= city.minZ && body.maxZ <= city.maxZ;
    }

    // Also handles direct repositioning and step-up corrections applied after the initial move.
    static Vec3 position(CityHusk husk, double x, double y, double z) {
        if (husk.homeCity() == null) return new Vec3(x, y, z);
        AABB city = FractalCityLayout.cityInterior(husk.homeCity());
        double half = husk.getBbWidth() * .5;
        return new Vec3(Mth.clamp(x, city.minX + half, city.maxX - half),
                Mth.clamp(y, city.minY, city.maxY - husk.getBbHeight()),
                Mth.clamp(z, city.minZ + half, city.maxZ - half));
    }

    // Clip before any terrain changes. Leave motion parallel to the boundary intact.
    static Vec3 limit(CityHusk husk, Vec3 motion) {
        if (husk.homeCity() == null || husk.level().isClientSide()) return motion;
        AABB city = FractalCityLayout.cityInterior(husk.homeCity());
        AABB body = husk.getBoundingBox();
        double x = Mth.clamp(motion.x, city.minX - body.minX, city.maxX - body.maxX);
        double y = Mth.clamp(motion.y, city.minY - body.minY, city.maxY - body.maxY);
        double z = Mth.clamp(motion.z, city.minZ - body.minZ, city.maxZ - body.maxZ);
        if (x == motion.x && y == motion.y && z == motion.z) return motion;
        Vec3 velocity = husk.getDeltaMovement();
        husk.setDeltaMovement(x == motion.x ? velocity.x : 0, y == motion.y ? velocity.y : 0,
                z == motion.z ? velocity.z : 0);
        return new Vec3(x, y, z);
    }
}
