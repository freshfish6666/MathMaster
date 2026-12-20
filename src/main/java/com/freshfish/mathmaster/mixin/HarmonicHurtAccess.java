package com.freshfish.mathmaster.mixin;

import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(LivingEntity.class)
public interface HarmonicHurtAccess {
    @Accessor("lastHurt") float mathmaster$getLastHurt();
    @Accessor("lastHurt") void mathmaster$setLastHurt(float value);

    @Accessor("DATA_HEALTH_ID")
    static EntityDataAccessor<Float> mathmaster$getHealthData() {
        throw new AssertionError();
    }
}
