package com.freshfish.mathmaster.worldgen;

import com.freshfish.mathmaster.MathMaster;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.AABB;

public final class FractalCityLayout {
    public static final ResourceLocation BIOME = ResourceLocation.fromNamespaceAndPath(MathMaster.MODID, "fractal_city");
    public static final int DISTRICT_CHUNKS = 7;
    public static final int TEMPLATE_Y = 97;
    public static final int STREET_Y = TEMPLATE_Y + 4;
    private static final int CELL_CHUNKS = 56;
    private static final int CENTRE_CHUNK = CELL_CHUNKS / 2;
    private static final int CELL_BLOCKS = CELL_CHUNKS * 16;
    private static final int DISTRICT_RADIUS = DISTRICT_CHUNKS / 2;
    private static final int DISTRICT_SIDE = DISTRICT_CHUNKS * 16;
    private static final int MIN_X = (CENTRE_CHUNK - DISTRICT_CHUNKS - DISTRICT_RADIUS) * 16;
    private static final int MIN_Z = (CENTRE_CHUNK - DISTRICT_RADIUS) * 16;
    private static final int CITY_SIDE = 2 * DISTRICT_SIDE;
    private static final int CITY_TOP = STREET_Y + 62;
    private static final int APRON = 21;
    private static final int FOOTHILL_END = 80;
    static final int PERIOD = CELL_BLOCKS;
    static final int CENTER_X = MIN_X + CITY_SIDE / 2;
    static final int CENTER_Z = MIN_Z + CITY_SIDE / 2;

    private FractalCityLayout() {}

    static int distanceToCity(int x, int z) {
        return Math.max(edgeDistance(x, CENTER_X), edgeDistance(z, CENTER_Z));
    }

    private static int edgeDistance(int block, int center) {
        return Math.abs(Math.floorMod(block - center + PERIOD / 2, PERIOD) - PERIOD / 2) - CITY_SIDE / 2;
    }

    /** Shape the foothills without moving the hard exclusion or the outer limit used to site wonders. */
    static double reliefFreedom(int x, int z, long key) {
        int dx = edgeDistance(x, CENTER_X), dz = edgeDistance(z, CENTER_Z);
        int distance = Math.max(dx, dz);
        if (distance <= APRON) return 0;
        if (distance >= FOOTHILL_END) return 1;
        double phase = (key >>> 32) * (Math.TAU * 0x1.0p-32);
        double phase2 = (key & 0xffffffffL) * (Math.TAU * 0x1.0p-32);
        double erosion = 0.54 * Math.sin(x * 0.024 + z * 0.031 + phase)
                + 0.21 * Math.sin(z * 0.069 - x * 0.054 + phase2);
        return transition(dx - APRON, dz - APRON, FOOTHILL_END - APRON, erosion);
    }

    public static BlockPos cityOrigin(ChunkPos district) {
        return new BlockPos(Math.floorDiv(district.x, CELL_CHUNKS) * CELL_BLOCKS + MIN_X, TEMPLATE_Y,
                Math.floorDiv(district.z, CELL_CHUNKS) * CELL_BLOCKS + MIN_Z);
    }

    public static boolean containsCity(BlockPos origin, BlockPos feet) {
        int x = feet.getX() - origin.getX();
        int z = feet.getZ() - origin.getZ();
        return x >= 0 && x < CITY_SIDE && z >= 0 && z < CITY_SIDE
                && feet.getY() >= TEMPLATE_Y && feet.getY() < CITY_TOP;
    }

    /** The actual four districts. The wider spawn-count area includes the terrain apron. */
    public static AABB cityInterior(BlockPos origin) {
        return new AABB(origin.getX(), TEMPLATE_Y, origin.getZ(),
                origin.getX() + CITY_SIDE, CITY_TOP, origin.getZ() + CITY_SIDE);
    }

    public static AABB cityBounds(BlockPos point) {
        var origin = cityOrigin(new ChunkPos(point));
        return new AABB(origin.getX() - APRON, STREET_Y - 1, origin.getZ() - APRON,
                origin.getX() + CITY_SIDE + APRON, STREET_Y + 61, origin.getZ() + CITY_SIDE + APRON);
    }

    public static double weight(int x, int z) {
        int localX = Math.floorMod(x, CELL_BLOCKS);
        int localZ = Math.floorMod(z, CELL_BLOCKS);
        int dx = Math.max(MIN_X - localX, localX - (MIN_X + CITY_SIDE - 1));
        int dz = Math.max(MIN_Z - localZ, localZ - (MIN_Z + CITY_SIDE - 1));
        int distance = Math.max(dx, dz);
        if (distance <= 0) return 1;
        if (distance >= APRON) return 0;
        // World coordinates keep successive cities from repeating the same outline.
        // The biome boundary stays inset from the spawn cap bounds even after quart sampling.
        double erosion = 0.39 + 0.42 * Math.sin(x * 0.035 + z * 0.029)
                + 0.13 * Math.sin(z * 0.119 - x * 0.071);
        return 1 - transition(dx, dz, APRON, erosion);
    }

    private static double transition(int dx, int dz, int width, double erosion) {
        double edge = Math.max(dx, dz) / (double) width;
        // Round exposed corners, tapering the correction to zero at the outer square.
        double radius = Math.hypot(Math.max(0, dx), Math.max(0, dz)) / width;
        double t = edge + (radius - edge) * (1 - edge);
        // |erosion| < 1 keeps the interior strictly between 0 and 1 for placement checks.
        t += erosion * t * (1 - t);
        return t * t * (3 - 2 * t);
    }

    public static boolean isResidentialColumn(int x, int z) {
        int localX = Math.floorMod(x, CELL_BLOCKS) - MIN_X;
        int localZ = Math.floorMod(z, CELL_BLOCKS) - MIN_Z;
        return localX >= 0 && localX < CITY_SIDE && localZ >= DISTRICT_SIDE && localZ < CITY_SIDE;
    }

    public static String district(ChunkPos start) {
        int signedX = Math.floorMod(start.x, CELL_CHUNKS) - CENTRE_CHUNK;
        int signedZ = Math.floorMod(start.z, CELL_CHUNKS) - CENTRE_CHUNK;
        if ((signedX != -DISTRICT_CHUNKS && signedX != 0) || (signedZ != 0 && signedZ != DISTRICT_CHUNKS)) return null;
        if (signedZ == 0) return signedX == 0 ? "station" : "workshop";
        return signedX == 0 ? "inverted" : "courtyard";
    }
}
