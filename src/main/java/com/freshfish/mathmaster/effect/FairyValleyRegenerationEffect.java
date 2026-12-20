package com.freshfish.mathmaster.effect;

import com.freshfish.mathmaster.dimension.FairyValleyEcology;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;

public final class FairyValleyRegenerationEffect extends MobEffect {
    public FairyValleyRegenerationEffect() {
        super(MobEffectCategory.BENEFICIAL, 0xEBA7BC);
    }

    @Override public boolean shouldApplyEffectTickThisTick(int tick, int amplifier) {
        return tick % 25 == 0;
    }

    @Override public boolean applyEffectTick(LivingEntity entity, int amplifier) {
        if (entity.level() instanceof ServerLevel level && FairyValleyEcology.isFairytale(level, entity)) {
            var potion = entity.getEffect(MobEffects.REGENERATION);
            if ((potion == null || potion.getAmplifier() < 1) && entity.getHealth() < entity.getMaxHealth()) entity.heal(1);
        }
        return true;
    }
}
