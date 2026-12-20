package com.freshfish.mathmaster.imprint;

import com.freshfish.mathmaster.MathMaster;
import com.freshfish.mathmaster.api.MathMasterApi;
import com.freshfish.mathmaster.init.ModAttachments;
import com.freshfish.mathmaster.pollution.DigitalPollutionDamageSource;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.ItemAttributeModifierEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

import java.util.List;

@EventBusSubscriber(modid = MathMaster.MODID)
public final class ImprintEffects {
    private static final int INSIGHT_COOLDOWN = 8 * 20;
    private static final int GUARD_DURATION = 10 * 20;

    private ImprintEffects() {}

    @SubscribeEvent
    public static void addModifiers(ItemAttributeModifierEvent event) {
        ItemStack item = event.getItemStack();
        EquipmentImprint imprint = EquipmentImprint.of(item);
        if (imprint == null || !imprint.active()) return;
        EquipmentSlot slot = ImprintAffix.slot(item);
        List<ImprintAffix> pool = ImprintAffix.pool(item);
        if (pool.isEmpty()) return;
        for (ImprintAffix affix : imprint.affixes()) {
            if (!affix.isAttribute() || !pool.contains(affix)) continue;
            ResourceLocation id = ResourceLocation.fromNamespaceAndPath(MathMaster.MODID,
                    "imprint/" + slot.getSerializedName() + "/" + affix.getSerializedName());
            event.addModifier(affix.attribute(), new AttributeModifier(id, affix.value(imprint.multiplier()),
                    affix.operation()), EquipmentSlotGroup.bySlot(slot));
        }
    }

    @SubscribeEvent
    public static void addTooltip(ItemTooltipEvent event) {
        EquipmentImprint imprint = EquipmentImprint.of(event.getItemStack());
        if (imprint == null) return;
        event.getToolTip().add(imprint.active()
                ? Component.translatable("imprint.mathmaster.tooltip.active", imprint.multiplier()).withStyle(ChatFormatting.AQUA)
                : Component.translatable("imprint.mathmaster.tooltip.dormant").withStyle(ChatFormatting.GRAY));
        for (ImprintAffix affix : imprint.affixes()) {
            if (!imprint.active()) {
                event.getToolTip().add(affix.label().copy().withStyle(ChatFormatting.GRAY));
            } else if (!affix.isAttribute()) {
                event.getToolTip().add(Component.translatable("imprint.mathmaster.tooltip." + affix.getSerializedName(),
                        affix.valueLabel(imprint.multiplier())).withStyle(ChatFormatting.AQUA));
            }
        }
    }

    public static boolean meleeHit(Player attacker, Entity target, DamageSource source, float damage) {
        if (!(attacker instanceof ServerPlayer player) || !(target instanceof LivingEntity) || damage <= 0
                || player.isAutoSpinAttack() || player.getAttackStrengthScale(0.5F) < 1 || !source.is(DamageTypes.PLAYER_ATTACK)
                || source.getDirectEntity() != player) return target.hurt(source, damage);

        int multiplier = EquipmentImprint.activeMultiplier(player, EquipmentSlot.MAINHAND, ImprintAffix.INSIGHT_WEAKNESS);
        if (multiplier == 0 || !MathMasterApi.hasSuccessfullyInsighted(player, target.getType())) {
            return target.hurt(source, damage);
        }
        CombatState state = player.getData(ModAttachments.IMPRINT_COMBAT);
        long now = clock(player);
        if (now < state.nextInsight || state.insightHit != null) return target.hurt(source, damage);

        // Scope the bonus to this primary hit. The damage event adds it after IQ scaling.
        InsightHit attack = new InsightHit(target, source, (float) ImprintAffix.INSIGHT_WEAKNESS.value(multiplier));
        state.insightHit = attack;
        try {
            boolean hit = target.hurt(source, damage);
            if (hit && attack.applied) state.nextInsight = now + INSIGHT_COOLDOWN;
            return hit;
        } finally {
            state.insightHit = null;
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void applyInsightWeakness(LivingIncomingDamageEvent event) {
        DamageSource source = event.getSource();
        if (!(source.getDirectEntity() instanceof ServerPlayer player) || !player.hasData(ModAttachments.IMPRINT_COMBAT)) return;
        InsightHit attack = player.getData(ModAttachments.IMPRINT_COMBAT).insightHit;
        if (attack == null || attack.applied || attack.target != event.getEntity() || attack.source != source
                || !Float.isFinite(event.getAmount()) || event.getAmount() <= 0) return;
        event.setAmount(event.getAmount() + attack.bonus);
        attack.applied = true;
    }

    public static void onAxiomCast(ServerPlayer player) {
        if (!player.isAlive()) return;
        int multiplier = EquipmentImprint.activeMultiplier(player, EquipmentSlot.CHEST, ImprintAffix.AXIOM_GUARD);
        if (multiplier == 0) return;
        CombatState state = player.getData(ModAttachments.IMPRINT_COMBAT);
        long now = clock(player);
        if (now < state.nextGuard) return;
        state.guardChest = player.getItemBySlot(EquipmentSlot.CHEST);
        state.guardMultiplier = multiplier;
        state.guardExpires = now + GUARD_DURATION;
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void guard(LivingDamageEvent.Pre event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !player.hasData(ModAttachments.IMPRINT_COMBAT)
                || !Float.isFinite(event.getNewDamage()) || event.getNewDamage() <= 0
                || event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)
                || event.getSource() instanceof DigitalPollutionDamageSource) return;
        CombatState state = player.getData(ModAttachments.IMPRINT_COMBAT);
        long now = clock(player);
        if (state.guardChest.isEmpty() || state.guardChest != player.getItemBySlot(EquipmentSlot.CHEST)
                || now >= state.guardExpires || now < state.nextGuard) return;

        event.setNewDamage(Math.max(0, event.getNewDamage() - (float) ImprintAffix.AXIOM_GUARD.value(state.guardMultiplier)));
        state.guardChest = ItemStack.EMPTY;
        state.nextGuard = now + GUARD_DURATION;
    }

    private static long clock(ServerPlayer player) {
        return player.server.overworld().getGameTime();
    }

    private static final class InsightHit {
        private final Entity target;
        private final DamageSource source;
        private final float bonus;
        private boolean applied;

        private InsightHit(Entity target, DamageSource source, float bonus) {
            this.target = target;
            this.source = source;
            this.bonus = bonus;
        }
    }

    public static final class CombatState {
        private long nextInsight;
        private InsightHit insightHit;
        private long nextGuard;
        private long guardExpires;
        private ItemStack guardChest = ItemStack.EMPTY;
        private int guardMultiplier;
    }
}
