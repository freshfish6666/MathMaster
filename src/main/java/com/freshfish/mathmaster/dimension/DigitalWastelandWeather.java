package com.freshfish.mathmaster.dimension;

import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;

/** The local weather follows the game clock and the biome seed already sent by vanilla. */
public final class DigitalWastelandWeather {
    private static final int SURFACE_MIN_Y = 76;
    private static final int CYCLE_TICKS = 7200;
    private static final int THUNDER_DELAY = 26;

    private DigitalWastelandWeather() {}

    public static long cycle(long gameTime) {
        return Math.floorDiv(gameTime, CYCLE_TICKS);
    }

    @Nullable
    public static Period period(long biomeSeed, long cycle) {
        var random = RandomSource.create(biomeSeed ^ (cycle * 0x9E3779B97F4A7C15L + 0x44FA78DCFE9E3127L));
        int roll = random.nextInt(12);
        if (roll < 3) return null;
        Kind kind = roll < 8 ? Kind.ASH : roll < 11 ? Kind.DRY_THUNDER : Kind.BLOOD_RAIN;
        long start = cycle * CYCLE_TICKS + 1200 + random.nextInt(3601);
        int duration = kind.minTicks + random.nextInt(kind.extraTicks + 1);
        double windAngle = random.nextDouble() * Math.TAU;
        return new Period(kind, start, duration, Math.cos(windAngle), Math.sin(windAngle));
    }

    public static boolean isWasteland(Level level, BlockPos pos) {
        return DigitalDimension.LEVEL.equals(level.dimension()) && pos.getY() >= SURFACE_MIN_Y
                && level.hasChunkAt(pos.getX(), pos.getZ()) && level.getBiome(pos).is(DigitalDimension.WASTELAND_BIOME);
    }

    public static boolean isExposed(Level level, BlockPos pos) {
        return isWasteland(level, pos)
                && pos.getY() >= level.getHeight(Heightmap.Types.MOTION_BLOCKING, pos.getX(), pos.getZ());
    }

    public enum Kind {
        ASH(1100, 400, 75, 110, -1, -1),
        DRY_THUNDER(280, 200, 42, 65, 64, 192),
        BLOOD_RAIN(500, 300, 62, 100, 28, -1);

        private final int minTicks;
        private final int extraTicks;
        private final int fadeIn;
        private final int fadeOut;
        private final int firstFlash;
        private final int secondFlash;

        Kind(int minTicks, int extraTicks, int fadeIn, int fadeOut, int firstFlash, int secondFlash) {
            this.minTicks = minTicks;
            this.extraTicks = extraTicks;
            this.fadeIn = fadeIn;
            this.fadeOut = fadeOut;
            this.firstFlash = firstFlash;
            this.secondFlash = secondFlash;
        }
    }

    public record Period(Kind kind, long start, int duration, double windX, double windZ) {
        public float strength(float age) {
            return smooth(age / kind.fadeIn) * smooth((duration - age) / kind.fadeOut);
        }

        public float fallingStrength(float age) {
            return switch (kind) {
                case ASH -> strength(age) * smooth((age - 30) / 46.0F);
                case BLOOD_RAIN -> strength(age) * smooth((age - 64) / 38.0F);
                case DRY_THUNDER -> 0;
            };
        }

        public float flash(float age) {
            return Math.max(flashAt(age, kind.firstFlash), flashAt(age, kind.secondFlash));
        }

        public boolean thunderBetween(long previous, long now) {
            return crosses(previous, now, kind.firstFlash) || crosses(previous, now, kind.secondFlash);
        }

        private boolean crosses(long previous, long now, int flash) {
            long thunder = start + flash + THUNDER_DELAY;
            return flash >= 0 && previous < thunder && thunder <= now;
        }

        private static float flashAt(float age, int offset) {
            float elapsed = age - offset;
            return offset < 0 || elapsed < 0 || elapsed >= 7 ? 0 : 1.0F - elapsed / 7.0F;
        }

        private static float smooth(float fraction) {
            float t = Mth.clamp(fraction, 0.0F, 1.0F);
            return t * t * (3 - 2 * t);
        }
    }
}
