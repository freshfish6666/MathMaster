package com.freshfish.mathmaster.worldgen;

import com.freshfish.mathmaster.dimension.DigitalDimension;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.SplittableRandom;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.RegistryOps;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.KeyDispatchDataCodec;
import net.minecraft.world.level.levelgen.DensityFunction;
import net.minecraft.world.level.levelgen.DensityFunction.NoiseHolder;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.synth.NormalNoise;

import static com.freshfish.mathmaster.worldgen.DigitalGeography.fade;

/** One pair of rock boundaries per column, used both by the noise router and SURFACE. */
public final class SubterraneanSea {
    private static final ResourceKey<NormalNoise.NoiseParameters> CEILING = noise("ceiling");
    private static final ResourceKey<NormalNoise.NoiseParameters> MASS = noise("ceiling_mass");
    private static final ResourceKey<NormalNoise.NoiseParameters> JOINT = noise("ceiling_joint");
    private static final ResourceKey<NormalNoise.NoiseParameters> SEABED = noise("seabed");
    private static final ResourceKey<NormalNoise.NoiseParameters> SHOALS = noise("shoals");

    private static ResourceKey<NormalNoise.NoiseParameters> noise(String name) {
        return ResourceKey.create(Registries.NOISE, DigitalDimension.ID.withPath("digital/" + name));
    }

    // Resolve the same named noise fields for either boundary. RandomState supplies the world seed.
    public record Height(boolean roof, NoiseHolder ceiling, NoiseHolder mass, NoiseHolder joint,
                         NoiseHolder seabed, NoiseHolder shoals) implements DensityFunction.SimpleFunction {
        public static final KeyDispatchDataCodec<Height> CODEC = KeyDispatchDataCodec.of(
                RecordCodecBuilder.mapCodec(instance -> instance.group(
                        Codec.BOOL.fieldOf("roof").forGetter(Height::roof),
                        RegistryOps.<NormalNoise.NoiseParameters, Height>retrieveElement(CEILING),
                        RegistryOps.<NormalNoise.NoiseParameters, Height>retrieveElement(MASS),
                        RegistryOps.<NormalNoise.NoiseParameters, Height>retrieveElement(JOINT),
                        RegistryOps.<NormalNoise.NoiseParameters, Height>retrieveElement(SEABED),
                        RegistryOps.<NormalNoise.NoiseParameters, Height>retrieveElement(SHOALS)
                ).apply(instance, (roof, ceiling, mass, joint, seabed, shoals) -> new Height(roof,
                        new NoiseHolder(ceiling), new NoiseHolder(mass), new NoiseHolder(joint),
                        new NoiseHolder(seabed), new NoiseHolder(shoals)))));

        @Override
        public DensityFunction mapAll(Visitor visitor) {
            return visitor.apply(new Height(roof, visitor.visitNoise(ceiling), visitor.visitNoise(mass),
                    visitor.visitNoise(joint), visitor.visitNoise(seabed), visitor.visitNoise(shoals)));
        }

        @Override
        public double compute(FunctionContext context) {
            if (ceiling.noise() == null) return roof ? 41.5 : -44.5;
            var sea = sampler(ceiling.noise(), mass.noise(), joint.noise(), seabed.noise(), shoals.noise());
            var column = sea.column(context.blockX(), context.blockZ());
            // Positive density is solid. Keep both end blocks, including a one-block reef tip.
            return roof ? column.roof - 0.5 : column.floor + 0.5;
        }

        @Override public double minValue() { return roof ? 8.5 : -56.5; }
        @Override public double maxValue() { return roof ? 47.5 : 17.5; }
        @Override public KeyDispatchDataCodec<Height> codec() { return CODEC; }
    }

    private static final ThreadLocal<SubterraneanSea> WORKER = new ThreadLocal<>();
    private final NormalNoise ceiling, mass, joint, seabed, shoals;
    private final long seed;
    // A 16x16 chunk and its one-column rim fit without collisions. No level or chunk references.
    private final Column[] columns = new Column[32 * 32];
    private final Reef[] reefs = new Reef[16];
    private static final int REGION = 384;

    record Column(int x, int z, int roof, int floor) {}

    private SubterraneanSea(NormalNoise ceiling, NormalNoise mass, NormalNoise joint,
                            NormalNoise seabed, NormalNoise shoals) {
        this.ceiling = ceiling;
        this.mass = mass;
        this.joint = joint;
        this.seabed = seabed;
        this.shoals = shoals;
        seed = DigitalGeography.key(seabed);
    }

    static SubterraneanSea forSurface(RandomState state) {
        return sampler(state.getOrCreateNoise(CEILING), state.getOrCreateNoise(MASS), state.getOrCreateNoise(JOINT),
                state.getOrCreateNoise(SEABED), state.getOrCreateNoise(SHOALS));
    }

    private static SubterraneanSea sampler(NormalNoise ceiling, NormalNoise mass, NormalNoise joint,
                                           NormalNoise seabed, NormalNoise shoals) {
        var sea = WORKER.get();
        if (sea == null || sea.ceiling != ceiling || sea.mass != mass || sea.joint != joint
                || sea.seabed != seabed || sea.shoals != shoals) {
            sea = new SubterraneanSea(ceiling, mass, joint, seabed, shoals);
            WORKER.set(sea);
        }
        return sea;
    }

    NormalNoise joints() { return joint; }

    Column column(int x, int z) {
        int index = (x & 31) | ((z & 31) << 5);
        Column cached = columns[index];
        if (cached != null && cached.x == x && cached.z == z) return cached;
        double grain = joint.getValue(x * 5.3, 47, z * 5.3);
        double warp = joint.getValue(x, 0, z);
        int floor = floor(x, z, warp, grain);
        int roof = Math.max(roof(x, z, warp, grain), floor + 9);
        return columns[index] = new Column(x, z, roof, floor);
    }

    private int roof(int x, int z, double warp, double grain) {
        double high = 42 + 10 * ceiling.getValue(x * 2.3, 0, z * 2.3) + 4 * warp;
        double axis = Math.abs(mass.getValue(x * 1.6, 0, z * 1.6) + 0.16 * warp);
        double cape = fade(-0.28, 0.34, mass.getValue(x * 0.75, 227, z * 0.75));
        double ridge = fade(0.26, 0.05, axis) * (0.28 + 0.72 * cape);
        double jointing = joint.getValue(x * 2.45, -73, z * 2.45);
        double teeth = fade(-0.22, 0.48, jointing + 0.26 * grain);
        double lower = high - ridge * (14 + 8 * teeth) - 10 * fade(0.61, 0.96, ridge) * teeth;
        return Math.clamp(terrace(lower + 2.6 * grain, 4, 0.66), 9, 48);
    }

    private int floor(int x, int z, double warp, double grain) {
        double basin = seabed.getValue(x * 1.8, 0, z * 1.8);
        double bed = -44 + 10 * basin + 5 * warp + 1.6 * grain;
        double rise = shoals.getValue(x * 3.1, 0, z * 3.1) + 0.18 * warp;
        double bank = -42 + 25 * fade(0.23, 0.62, rise) + 8 * fade(0.6, 0.9, rise) + 3 * warp;
        bed = Math.max(bed, Math.min(-6, bank) - 11 * fade(0.37, 0.11, rise));

        // Cut the centre of a winding contour, lifting its shoulders before they drop off.
        double axis = Math.abs(seabed.getValue(x * 2.1, -181, z * 2.1) + 0.08 * warp);
        double strength = fade(-0.24, 0.14, shoals.getValue(x * 2, 317, z * 2));
        double edge = fade(0.26, 0.10, axis) * strength;
        bed += Math.min(14, -7 - bed) * edge;
        double trench = strength * (0.56 * fade(0.115, 0.043, axis) + 0.44 * fade(0.065, 0.014, axis));
        bed += (-57 + 2 * warp - bed) * trench;
        int level = Math.clamp(terrace(bed, 3, 0.54), -57, -6);
        return reef(x, z).raise(x, z, level, warp, grain);
    }

    private static int terrace(double height, int step, double amount) {
        double base = step * Math.floor(height / step);
        double delta = height - base;
        return (int) Math.round(height + amount * (step * fade(0.29, 0.71, delta / step) - delta));
    }

    private Reef reef(int x, int z) {
        int rx = Math.floorDiv(x, REGION), rz = Math.floorDiv(z, REGION);
        int index = (rx & 3) | ((rz & 3) << 2);
        Reef reef = reefs[index];
        if (reef == null || reef.rx != rx || reef.rz != rz) {
            var random = new SplittableRandom(seed ^ (rx * 341873128712L) ^ (rz * 132897987541L));
            double angle = random.nextDouble(2 * Math.PI);
            // The entire shelf stays inside its region. Neighbouring regions never need to be loaded.
            reef = new Reef(rx, rz, rx * REGION + random.nextInt(80, REGION - 80),
                    rz * REGION + random.nextInt(80, REGION - 80), Math.cos(angle), Math.sin(angle),
                    random.nextDouble(0.85, 1.13), random.nextInt(13, 18));
            reefs[index] = reef;
        }
        return reef;
    }

    private record Reef(int rx, int rz, int x, int z, double cos, double sin, double size, int height) {
        int raise(int px, int pz, int bed, double warp, double grain) {
            int dx = px - x, dz = pz - z;
            if (Math.max(Math.abs(dx), Math.abs(dz)) >= 76) return bed;
            double u = (dx * cos + dz * sin) / size;
            double v = (dz * cos - dx * sin) / size;
            double radius = Math.hypot((u - 9) / 51, v / 33) + 0.07 * warp + 0.024 * grain;
            if (radius >= 1) return bed;
            double platform = -12 + 8 * fade(0.88, 0.36, radius) + 2 * warp;
            double floor = bed + (Math.max(bed, Math.min(-2, platform)) - bed) * fade(1, 0.62, radius);
            // Successive gaps, radii and heights contract together. Let the last tips sink into the sea.
            double along = 0, scale = 1;
            for (int i = 0; i < 5; i++) {
                double a = Math.abs(u - along + warp * scale) / (8 * scale);
                double b = Math.abs(v - 2 * Math.sin(i * 1.65) + grain * scale) / (7 * scale);
                double r = Math.max(Math.max(a, b), 0.74 * (a + b)) + 0.08 * grain;
                if (r < 1.6) {
                    double summit = height * scale * (1 - 0.25 * r - 0.33 * fade(0.39, 0.71, r)
                            - 0.4 * fade(0.71, 1.02, r));
                    floor = Math.max(floor, summit + 1.8 * grain * scale - 9 * Math.max(0, r - 0.94));
                }
                along += 16 * scale;
                scale *= 0.63;
            }
            return Math.clamp((int) Math.round(floor), -57, 17);
        }
    }
}
