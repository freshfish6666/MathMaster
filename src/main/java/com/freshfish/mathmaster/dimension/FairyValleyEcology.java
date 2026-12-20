package com.freshfish.mathmaster.dimension;

import com.freshfish.mathmaster.MathMaster;
import com.freshfish.mathmaster.entity.FairyValleyFlower;
import com.freshfish.mathmaster.event.ConfirmedDeathEffects;
import com.freshfish.mathmaster.init.ModMobEffects;
import com.freshfish.mathmaster.worldgen.FairyValleyLayout;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

@EventBusSubscriber(modid = MathMaster.MODID)
public final class FairyValleyEcology {
    private static final TagKey<EntityType<?>> RESIDENTS = TagKey.create(Registries.ENTITY_TYPE,
            ResourceLocation.fromNamespaceAndPath(MathMaster.MODID, "fairy_valley_residents"));
    private static final String PROJECTILE_ROLLED = "MathMasterFairyValleyRolled";
    private static final ThreadLocal<MeleeAttack> ATTACK = new ThreadLocal<>();

    private FairyValleyEcology() {}

    public static boolean isFairytale(ServerLevel level, LivingEntity entity) {
        return FairyValleyPhases.isInValley(level, entity.blockPosition())
                && !FairyValleyPhases.get(level).unveiled(FairyValleyLayout.region(entity.getBlockX(), entity.getBlockZ()));
    }

    @SubscribeEvent
    public static void regeneration(EntityTickEvent.Post event) {
        if (!(event.getEntity() instanceof LivingEntity entity) || !entity.isAlive()
                || !(entity.level() instanceof ServerLevel level)) return;
        var effect = ModMobEffects.FAIRY_VALLEY_REGENERATION;
        boolean hasAura = entity.hasEffect(effect);
        if (!hasAura && (!DigitalDimension.LEVEL.equals(level.dimension()) || (entity.tickCount + entity.getId()) % 10 != 0)) return;
        if (isFairytale(level, entity)) {
            if (!hasAura) entity.addEffect(new MobEffectInstance(effect, MobEffectInstance.INFINITE_DURATION, 1, true, false, true));
        } else if (hasAura) entity.removeEffect(effect);
    }

    public static void withMeleeRoll(ServerPlayer player, Runnable attack) {
        var previous = ATTACK.get();
        ATTACK.set(new MeleeAttack(player));
        try {
            attack.run();
        } finally {
            if (previous == null) ATTACK.remove();
            else ATTACK.set(previous);
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void protectDormantFlower(LivingDamageEvent.Pre event) {
        // After armor and enchantments, before absorption and the awakening in Post.
        if (event.getEntity() instanceof FairyValleyFlower flower && !flower.isBossForm()
                && event.getNewDamage() > 0 && !event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            event.setNewDamage(event.getNewDamage() * 0.05F);
        }
    }

    @SubscribeEvent
    public static void reactToAttack(LivingDamageEvent.Post event) {
        var target = event.getEntity();
        var source = event.getSource();
        if (!(source.getEntity() instanceof ServerPlayer player) || !(target.level() instanceof ServerLevel level)
                || event.getNewDamage() <= 0 || !target.getType().is(RESIDENTS)
                || !FairyValleyPhases.isInValley(level, target.blockPosition())) return;
        boolean melee = source.getDirectEntity() == player && source.is(DamageTypes.PLAYER_ATTACK);
        if (!melee && !(source.getDirectEntity() instanceof Projectile)) return;
        long region = FairyValleyLayout.region(target.getBlockX(), target.getBlockZ());
        var phases = FairyValleyPhases.get(level);
        var flower = target instanceof FairyValleyFlower littleFlower ? littleFlower : null;
        if (phases.unveiled(region)) {
            if (flower != null && player.isAlive() && !player.isCreative() && !player.isSpectator()) {
                flower.awakenForValley(level, region, player);
            }
            return;
        }
        if (melee) {
            var attack = ATTACK.get();
            if (attack != null && attack.player == player) {
                if (attack.rolled) return;
                attack.rolled = true;
            }
        } else if (source.getDirectEntity() instanceof Projectile projectile) {
            if (projectile.getPersistentData().getBoolean(PROJECTILE_ROLLED)) return;
            projectile.getPersistentData().putBoolean(PROJECTILE_ROLLED, true);
        }

        boolean flipped = flower != null ? phases.rollFlowerHit(level, region, flower.getUUID()) : level.random.nextInt(100) < 10;
        if (flipped) phases.unveil(level, region, player, flower);
    }

    @SubscribeEvent
    public static void flowerDeath(LivingDeathEvent event) {
        if (event.getEntity() instanceof FairyValleyFlower flower && flower.level() instanceof ServerLevel level
                && DigitalDimension.LEVEL.equals(level.dimension())) {
            boolean playerKilled = event.getSource().getEntity() instanceof ServerPlayer;
            ConfirmedDeathEffects.defer(event, "fairy_valley_flower_death", () -> flower.confirmValleyDeath(level, playerKilled));
        }
    }

    private static final class MeleeAttack {
        private final ServerPlayer player;
        private boolean rolled;

        private MeleeAttack(ServerPlayer player) { this.player = player; }
    }
}
