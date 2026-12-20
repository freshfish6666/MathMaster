package com.freshfish.mathmaster.entity;

import com.freshfish.mathmaster.init.ModItems;
import java.util.function.BooleanSupplier;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

final class SteveShieldAxe {
    private static final int BLOCKS_TO_DRAW_AXE = 2;
    private static final float REGULAR_AXE_CHANCE = .25F;

    private final SteveEntity steve;
    private ItemStack sword = ItemStack.EMPTY;
    private ItemStack axe = ItemStack.EMPTY;
    private LivingEntity observedTarget;
    private boolean blocked;
    private int consecutiveBlocks;

    SteveShieldAxe(SteveEntity steve) {
        this.steve = steve;
    }

    boolean tryDraw(LivingEntity target) {
        ItemStack hand = steve.getMainHandItem();
        if (active() || target != steve.getTarget() || !hand.is(ItemTags.SWORDS)) {
            return false;
        }
        boolean draw = consecutiveBlocks >= BLOCKS_TO_DRAW_AXE
                ? steve.getRandom().nextBoolean() : steve.getRandom().nextFloat() < REGULAR_AXE_CHANCE;
        if (!draw) {
            return false;
        }
        sword = hand;
        axe = new ItemStack(steve.isPhaseTwo() ? ModItems.LINGXU_AXE.get() : Items.DIAMOND_AXE);
        steve.setItemSlot(EquipmentSlot.MAINHAND, axe);
        return true;
    }

    boolean active() {
        return axe != ItemStack.EMPTY;
    }

    boolean holdingAxe() {
        return active() && steve.getMainHandItem() == axe && !axe.isEmpty();
    }

    void sheathe() {
        if (active() && steve.getMainHandItem() == axe) {
            steve.setItemSlot(EquipmentSlot.MAINHAND, sword);
        }
        sword = ItemStack.EMPTY;
        axe = ItemStack.EMPTY;
    }

    void saveOriginalHand(CompoundTag tag) {
        if (active() && steve.getMainHandItem() == axe) {
            tag.getList("HandItems", Tag.TAG_COMPOUND).set(0, sword.saveOptional(steve.registryAccess()));
        }
    }

    void blockedByShield(LivingEntity defender) {
        if (observedTarget == defender) {
            blocked = true;
        }
    }

    boolean trackHit(LivingEntity target, BooleanSupplier hit) {
        if (target != steve.getTarget()) {
            return hit.getAsBoolean();
        }
        float health = target.getHealth();
        float absorption = target.getAbsorptionAmount();
        observedTarget = target;
        blocked = false;
        try {
            boolean hurt = hit.getAsBoolean();
            recordContact(target, blocked && target.getHealth() >= health && target.getAbsorptionAmount() >= absorption);
            return hurt;
        } finally {
            observedTarget = null;
        }
    }

    void recordContact(LivingEntity target, boolean blocked) {
        if (target instanceof Player && target == steve.getTarget()) {
            consecutiveBlocks = blocked ? Math.min(consecutiveBlocks + 1, BLOCKS_TO_DRAW_AXE) : 0;
        }
    }

    void clearStreak() {
        consecutiveBlocks = 0;
    }
}
