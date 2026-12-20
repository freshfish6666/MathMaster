package com.freshfish.mathmaster.dimension;

import java.util.function.BooleanSupplier;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.MobCategory;

public final class DigitalSpawnLimits {
    private static final int WASTELAND_DIVISOR = 5;
    private static final float WASTELAND_DENSITY_FACTOR = 0.4F;
    private static final ThreadLocal<MobCategory> CHECKING = new ThreadLocal<>();

    private DigitalSpawnLimits() {}

    public static boolean tryWastelandSpawn(RandomSource random) {
        return random.nextInt(WASTELAND_DIVISOR) == 0;
    }

    static boolean keepWastelandCandidate(RandomSource random) {
        return random.nextFloat() < WASTELAND_DENSITY_FACTOR;
    }

    // Both the vanilla world cap and its per-player cap query the category during this check.
    public static boolean check(MobCategory category, BooleanSupplier vanillaCheck) {
        var previous = CHECKING.get();
        CHECKING.set(category);
        try {
            return vanillaCheck.getAsBoolean();
        } finally {
            if (previous == null) CHECKING.remove();
            else CHECKING.set(previous);
        }
    }

    public static int limit(MobCategory category, int vanillaLimit) {
        if (CHECKING.get() != category) return vanillaLimit;
        return switch (category) {
            case MONSTER -> Math.round((vanillaLimit / WASTELAND_DIVISOR) * WASTELAND_DENSITY_FACTOR);
            case CREATURE -> (vanillaLimit - FairyValleyTankSpawns.FLOWER_LOCAL_LIMIT) * 2 + FairyValleyTankSpawns.FLOWER_LOCAL_LIMIT;
            default -> vanillaLimit;
        };
    }
}
