package com.freshfish.mathmaster.event;

import com.freshfish.mathmaster.MathMaster;
import com.freshfish.mathmaster.advancement.MathAdvancements;
import com.freshfish.mathmaster.entity.AlgebraCondemnedContactDamage;
import com.freshfish.mathmaster.init.ModSounds;
import com.freshfish.mathmaster.intelligence.IntelligenceManager;
import com.freshfish.mathmaster.item.RefutationShieldItem;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.common.damagesource.DamageContainer;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingShieldBlockEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/** Offhand charge is saved on the item; the short defensive window stays server-owned. */
public final class RefutationShieldHandler {
    public static final RefutationShieldHandler INSTANCE = new RefutationShieldHandler();
    public static final ResourceKey<DamageType> REFUTATION = ResourceKey.create(Registries.DAMAGE_TYPE,
            ResourceLocation.fromNamespaceAndPath(MathMaster.MODID, "refutation"));
    private static final ThreadLocal<MeleeAttack> MELEE = new ThreadLocal<>();
    private final Map<ServerPlayer, Counter> counters = new HashMap<>();

    private static final class Counter {
        final ServerLevel level;
        final ItemStack shield;
        final long until;
        boolean hit, reflected;
        Counter(ServerPlayer player, ItemStack shield) {
            level = player.serverLevel(); this.shield = shield;
            until = level.getGameTime() + RefutationShieldItem.PROTECTION_TICKS;
        }
    }

    private static final class MeleeAttack {
        final ServerPlayer player;
        final ItemStack shield;
        final ServerLevel level;
        boolean effective;
        int iq;
        MeleeAttack(ServerPlayer player, ItemStack shield) {
            this.player = player; this.shield = shield; level = player.serverLevel();
        }
    }

    private RefutationShieldHandler() {}

    public static float reflectionRate(int effectiveIq) {
        return effectiveIq < 50 ? .1F : effectiveIq < 100 ? .3F : effectiveIq < 150 ? .5F : .8F;
    }

    private static boolean held(ServerPlayer player, ItemStack shield, ServerLevel level) {
        return player.isAlive() && !player.isRemoved() && !player.isSpectator()
                && player.serverLevel() == level && player.getOffhandItem() == shield;
    }

    private Counter active(ServerPlayer player) {
        Counter counter = counters.get(player);
        if (counter == null) return null;
        if (!held(player, counter.shield, counter.level)) {
            counters.remove(player); // Interrupted windows cannot refund charge onto a different item.
            return null;
        }
        if (player.level().getGameTime() >= counter.until) {
            counters.remove(player);
            if (!counter.hit) addCharge(player, counter.shield, RefutationShieldItem.MISS_REFUND);
            return null;
        }
        return counter;
    }

    public void activate(ServerPlayer player, ItemStack shield) {
        if (active(player) != null || !(shield.getItem() instanceof RefutationShieldItem)
                || !held(player, shield, player.serverLevel())
                || player.getCooldowns().isOnCooldown(shield.getItem())
                || RefutationShieldItem.charge(shield) != RefutationShieldItem.MAX_CHARGE) return;
        RefutationShieldItem.setCharge(shield, 0);
        player.getInventory().setChanged();
        counters.put(player, new Counter(player, shield));
        player.awardStat(Stats.ITEM_USED.get(shield.getItem()));
    }

    /** Wrap the real native attack, so a sweep and nested damage callbacks cannot farm charge. */
    public static void withMeleeAttack(Player player, Runnable attack) {
        MeleeAttack previous = MELEE.get();
        MeleeAttack scope = null;
        if (previous == null && player instanceof ServerPlayer serverPlayer
                && !player.isAutoSpinAttack() && INSTANCE.active(serverPlayer) == null
                && player.getOffhandItem().getItem() instanceof RefutationShieldItem
                && held(serverPlayer, player.getOffhandItem(), serverPlayer.serverLevel()))
            scope = new MeleeAttack(serverPlayer, player.getOffhandItem());
        MELEE.set(scope);
        try {
            attack.run();
            if (scope != null && scope.effective && held(scope.player, scope.shield, scope.level)
                    && INSTANCE.active(scope.player) == null && BetterCombatSwing.claimShieldCharge(scope.player))
                addCharge(scope.player, scope.shield, scope.iq);
        } finally {
            if (previous == null) MELEE.remove(); else MELEE.set(previous);
        }
    }

    @SubscribeEvent
    public void onMeleeDamage(LivingDamageEvent.Post event) {
        MeleeAttack scope = MELEE.get();
        DamageSource source = event.getSource();
        if (scope == null || scope.effective || event.getEntity() instanceof ArmorStand
                || source.getEntity() != scope.player || source.getDirectEntity() != scope.player
                || !source.is(DamageTypeTags.IS_PLAYER_ATTACK) || source.is(REFUTATION)
                || !(event.getNewDamage() > 0 || event.getReduction(DamageContainer.Reduction.ABSORPTION) > 0)) return;
        scope.effective = true;
        scope.iq = IntelligenceManager.getEffectiveIq(scope.player);
    }

    private static void addCharge(ServerPlayer player, ItemStack shield, int amount) {
        int before = RefutationShieldItem.charge(shield);
        int after = Math.min(RefutationShieldItem.MAX_CHARGE, before + Math.max(0, amount));
        if (before == after) return;
        RefutationShieldItem.setCharge(shield, after);
        player.getInventory().setChanged();
        if (after == RefutationShieldItem.MAX_CHARGE)
            player.playNotifySound(SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, .7F, 1.4F);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onIncomingDamage(LivingIncomingDamageEvent event) {
        if (event.isCanceled() || !(event.getEntity() instanceof ServerPlayer player)
                || !(event.getAmount() > 0) || !Float.isFinite(event.getAmount())
                || event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return;
        Counter counter = active(player);
        if (counter == null) return;
        DamageSource source = event.getSource();
        // Cancel before vanilla shield/armor durability and health/absorption handling.
        counter.hit = true;
        event.setCanceled(true);
        if (counter.reflected || source.is(REFUTATION) || !frontal(player, source)
                || !(source.getEntity() instanceof LivingEntity attacker) || attacker == player
                || !attacker.isAlive() || attacker.isRemoved() || attacker.level() != player.level()) return;
        counter.reflected = true; // Commit before any nested damage callbacks; never extend the window.
        player.playNotifySound(ModSounds.REFUTATION_SHIELD_PARRY.get(), SoundSource.PLAYERS, .85F, 1F);
        if (player.isUsingItem() && player.getUsedItemHand() == InteractionHand.OFF_HAND
                && player.getUseItem() == counter.shield) player.disableShield();
        else {
            // Releasing RMB must not put a subsequently used food/weapon on shield cooldown.
            player.getCooldowns().addCooldown(counter.shield.getItem(), 100);
            player.level().broadcastEntityEvent(player, (byte)30);
        }
        float reflected = event.getAmount() * reflectionRate(IntelligenceManager.getEffectiveIq(player));
        DamageSource returned = new DamageSource(player.registryAccess().registryOrThrow(Registries.DAMAGE_TYPE)
                .getHolderOrThrow(REFUTATION), player, player);
        float before = attacker.getHealth() + attacker.getAbsorptionAmount();
        if (attacker.hurt(returned, reflected)) {
            MathAdvancements.award(player, "geometry/reflected");
            if (AlgebraCondemnedContactDamage.isCharge(source)
                    && attacker.getHealth() + attacker.getAbsorptionAmount() < before)
                MathAdvancements.award(player, "algebra/refutation");
        }
    }

    private static boolean frontal(ServerPlayer player, DamageSource source) {
        if (source.is(DamageTypeTags.BYPASSES_SHIELD)
                || source.getDirectEntity() instanceof AbstractArrow arrow && arrow.getPierceLevel() > 0) return false;
        Vec3 position = source.getSourcePosition();
        if (position == null) return false;
        // Native LivingEntity.isDamageSourceBlocked facing, without its five-tick raising delay.
        Vec3 towardPlayer = position.vectorTo(player.position());
        towardPlayer = new Vec3(towardPlayer.x, 0, towardPlayer.z).normalize();
        float yaw = -player.getYHeadRot() * Mth.DEG_TO_RAD;
        return towardPlayer.dot(new Vec3(Mth.sin(yaw), 0, Mth.cos(yaw))) < 0;
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onOrdinaryBlock(LivingShieldBlockEvent event) {
        if (event.getEntity() instanceof Player player
                && player.getUsedItemHand() != InteractionHand.OFF_HAND
                && player.getUseItem().getItem() instanceof RefutationShieldItem) event.setBlocked(false);
    }

    @SubscribeEvent public void tick(PlayerTickEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer player) active(player);
    }
    @SubscribeEvent public void death(LivingDeathEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) counters.remove(player);
        if (event.getEntity() instanceof Enemy && event.getSource().is(REFUTATION)
                && event.getSource().getEntity() instanceof ServerPlayer player) {
            ConfirmedDeathEffects.defer(event, "refutation_kill",
                    () -> MathAdvancements.award(player, "geometry/contradiction"));
        }
    }
    @SubscribeEvent public void logout(PlayerEvent.PlayerLoggedOutEvent event) { counters.remove(event.getEntity()); }
    @SubscribeEvent public void dimension(PlayerEvent.PlayerChangedDimensionEvent event) { counters.remove(event.getEntity()); }
    @SubscribeEvent public void stop(ServerStoppedEvent event) { counters.clear(); MELEE.remove(); }
}
