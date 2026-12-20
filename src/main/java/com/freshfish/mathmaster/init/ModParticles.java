package com.freshfish.mathmaster.init;

import com.freshfish.mathmaster.MathMaster;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.Registries;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModParticles {
    public static final DeferredRegister<ParticleType<?>> TYPES =
            DeferredRegister.create(Registries.PARTICLE_TYPE, MathMaster.MODID);
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> WRAITH_SMOKE =
            TYPES.register("wraith_smoke", () -> new SimpleParticleType(false));
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> WRAITH_SEAM =
            TYPES.register("wraith_seam", () -> new SimpleParticleType(false));

    private ModParticles() {}
}
