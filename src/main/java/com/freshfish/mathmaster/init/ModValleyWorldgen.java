package com.freshfish.mathmaster.init;

import com.freshfish.mathmaster.MathMaster;
import com.freshfish.mathmaster.worldgen.CaveSeamFeature;
import com.freshfish.mathmaster.worldgen.CollatzForestFeature;
import com.freshfish.mathmaster.worldgen.CollatzForestLayout;
import com.freshfish.mathmaster.worldgen.DigitalCaves;
import com.freshfish.mathmaster.worldgen.DigitalColumnCache;
import com.freshfish.mathmaster.worldgen.DigitalOreFeature;
import com.freshfish.mathmaster.worldgen.DigitalRelief;
import com.freshfish.mathmaster.worldgen.DigitalStrata;
import com.freshfish.mathmaster.worldgen.FairyValleyDensity;
import com.freshfish.mathmaster.worldgen.FairyValleyPatchFeature;
import com.freshfish.mathmaster.worldgen.FairyValleyTreeFeature;
import com.freshfish.mathmaster.worldgen.FractalCityDensity;
import com.freshfish.mathmaster.worldgen.SubterraneanSea;
import com.freshfish.mathmaster.worldgen.SubterraneanStrata;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.levelgen.DensityFunction;
import net.minecraft.world.level.levelgen.SurfaceRules;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;
import java.util.function.Supplier;

public final class ModValleyWorldgen {
    private static final DeferredRegister<MapCodec<? extends DensityFunction>> DENSITY =
            DeferredRegister.create(Registries.DENSITY_FUNCTION_TYPE, MathMaster.MODID);
    private static final DeferredRegister<MapCodec<? extends SurfaceRules.RuleSource>> MATERIALS =
            DeferredRegister.create(Registries.MATERIAL_RULE, MathMaster.MODID);
    private static final DeferredRegister<Feature<?>> FEATURES =
            DeferredRegister.create(Registries.FEATURE, MathMaster.MODID);
    private static final DeferredRegister<ParticleType<?>> PARTICLES =
            DeferredRegister.create(Registries.PARTICLE_TYPE, MathMaster.MODID);
    public static final Supplier<SimpleParticleType> BLOOD_DRIP =
            PARTICLES.register("fairy_valley_blood_drip", () -> new SimpleParticleType(false));
    public static final Supplier<SimpleParticleType> CANARD_PLUME =
            PARTICLES.register("canard_plume", () -> new SimpleParticleType(false));
    public static final Supplier<SimpleParticleType> WASTELAND_ASH =
            PARTICLES.register("wasteland_ash", () -> new SimpleParticleType(false));

    static {
        DENSITY.register("fairy_valley", FairyValleyDensity.CODEC::codec);
        DENSITY.register("fractal_city", FractalCityDensity.CODEC::codec);
        DENSITY.register("collatz_forest", CollatzForestLayout.Density.CODEC::codec);
        DENSITY.register("digital_relief", DigitalRelief.CODEC::codec);
        DENSITY.register("digital_caves", DigitalCaves.CODEC::codec);
        DENSITY.register("subterranean_height", SubterraneanSea.Height.CODEC::codec);
        DENSITY.register("digital_column_cache", DigitalColumnCache.CODEC::codec);
        MATERIALS.register("subterranean_strata", SubterraneanStrata.CODEC::codec);
        MATERIALS.register("digital_strata", DigitalStrata.CODEC::codec);
        FEATURES.register("cave_seams", CaveSeamFeature::new);
        FEATURES.register("digital_ores", DigitalOreFeature::new);
        FEATURES.register("fairy_valley_tree", FairyValleyTreeFeature::new);
        FEATURES.register("fairy_valley_patch", FairyValleyPatchFeature::new);
        FEATURES.register("collatz_forest", CollatzForestFeature::new);
    }

    private ModValleyWorldgen() {}

    public static void register(IEventBus modBus) {
        DENSITY.register(modBus);
        MATERIALS.register(modBus);
        FEATURES.register(modBus);
        PARTICLES.register(modBus);
    }
}
