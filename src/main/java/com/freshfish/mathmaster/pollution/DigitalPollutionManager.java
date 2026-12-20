package com.freshfish.mathmaster.pollution;

import com.freshfish.mathmaster.advancement.MathAdvancements;
import com.freshfish.mathmaster.axiom.AxiomDefinition;
import com.freshfish.mathmaster.axiom.AxiomEffectManager;
import com.freshfish.mathmaster.init.ModAttachments;
import com.freshfish.mathmaster.init.ModEntities;
import com.freshfish.mathmaster.event.ConfirmedDeathEffects;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;

public final class DigitalPollutionManager {
    private DigitalPollutionManager() {}

    public static int capacity(LivingEntity entity) {
        return entity instanceof ServerPlayer player && player.getData(ModAttachments.FOUR_POWER)
                ? DigitalPollutionData.EMPOWERED_MAX_VALUE
                : DigitalPollutionData.MAX_VALUE;
    }

    public static boolean isHigh(LivingEntity entity) {
        return entity.getData(ModAttachments.DIGITAL_POLLUTION).getValue()
                >= DigitalPollutionData.highThreshold(capacity(entity));
    }

    public static void add(LivingEntity entity, int amount) {
        if (amount <= 0 || entity.level().isClientSide() || !entity.isAlive() || entity.isRemoved()) {
            return;
        }

        DigitalPollutionData data = entity.getData(ModAttachments.DIGITAL_POLLUTION);
        int capacity = capacity(entity);
        if (data.getValue() < capacity && entity instanceof ServerPlayer player) {
            int identityLevel = AxiomEffectManager.getEquippedLevel(player, AxiomDefinition.ADDITIVE_IDENTITY);
            if (data.consumeIdentityShield(identityLevel)) {
                player.displayClientMessage(
                        net.minecraft.network.chat.Component.translatable("message.mathmaster.axiom.identity.blocked"),
                        true
                );
                return;
            }
        }
        int before = data.getValue();
        data.add(amount, capacity);
        int threshold = DigitalPollutionData.highThreshold(capacity);
        if (entity instanceof ServerPlayer player && before < threshold && data.getValue() >= threshold) {
            MathAdvancements.award(player, "pollution/trouble");
        }
        if (data.getValue() >= capacity) {
            // Vanilla blocks even genericKill until the client acknowledges dimension travel.
            // Keep the persisted threshold; DigitalPollutionHandler retries it after protection ends.
            if (entity instanceof ServerPlayer player && player.isChangingDimension()) {
                return;
            }
            if (!data.beginDeathAttempt(entity.level().getGameTime())) return;
            var genericKill = entity.damageSources().genericKill();
            var lethalDamage = entity instanceof ServerPlayer
                    ? new DigitalPollutionDamageSource(
                            genericKill.typeHolder(),
                            entity.getRandom().nextInt(DigitalPollutionDamageSource.MESSAGE_VARIANT_COUNT)
                    )
                    : genericKill;
            boolean confirmedDeath;
            try {
                confirmedDeath = ConfirmedDeathEffects.hurtAndConfirm(entity, lethalDamage, Float.MAX_VALUE);
            } finally {
                data.endDeathAttempt();
            }
            // Clear/transform only after native hurt/die and all cancellation listeners have returned.
            if (!confirmedDeath) return;
            data.reset();
            PollutionAdvancements.awardDeath(entity);
            if (!(entity instanceof ServerPlayer) && entity.level() instanceof ServerLevel level) {
                var nine = ModEntities.NINE.get().create(level);
                if (nine != null) {
                    nine.moveTo(
                            entity.getX(),
                            entity.getY(),
                            entity.getZ(),
                            entity.getYRot(),
                            entity.getXRot()
                    );
                    level.addFreshEntity(nine);
                }
            }
        }
    }

    public static void reduce(ServerPlayer player, int amount) {
        reduceAndCount(player, amount);
    }

    /** Actual points removed, so capped rewards never charge for wasted purification. */
    public static int reduceAndCount(ServerPlayer player, int amount) {
        var data = player.getData(ModAttachments.DIGITAL_POLLUTION);
        int before = data.getValue();
        if (amount <= 0 || before == 0) return 0;
        int minimum = AxiomEffectManager.getEquippedLevel(player, AxiomDefinition.ADDITIVE_IDENTITY) > 0 ? 1 : 0;
        data.reduce(amount, minimum);
        return before - data.getValue();
    }

    public static void tryAddFromKill(ServerPlayer player, boolean isEight) {
        float chance = isEight ? 0.02F : 0.01F;
        if (player.getRandom().nextFloat() < chance) {
            add(player, 1);
        }
    }

    public static void tryAddFromAttack(ServerPlayer player, boolean isEight) {
        tryAddFromAttack(player, isEight ? 8 : 9);
    }

    public static void tryAddFromAttack(ServerPlayer player, int digitalNumber) {
        float chance = switch (digitalNumber) {
            case 9 -> 0.10F;
            case 8 -> 0.15F;
            case 7 -> 0.20F;
            case 6 -> 0.25F;
            default -> 0.0F;
        };
        if (chance == 0.0F) {
            return;
        }
        if (player.getRandom().nextFloat() < chance) {
            add(player, 10 - digitalNumber);
        }
    }
}
