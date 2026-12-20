package com.freshfish.mathmaster.entity;

import javax.annotation.Nullable;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ProjectileWeaponItem;
import net.minecraft.world.phys.Vec3;

/** Owns the hand while a placement is telegraphed. Never retarget a committed cell. */
final class SteveFieldUse {
    private final SteveEntity steve;
    private final SteveFieldcraft fieldcraft;
    private SteveFieldcraft.Plan plan;
    private LivingEntity opponent;
    private ItemStack sword = ItemStack.EMPTY;
    private ItemStack held = ItemStack.EMPTY;
    private boolean beforeFood;
    private int retryAt;

    SteveFieldUse(SteveEntity steve) {
        this.steve = steve;
        fieldcraft = new SteveFieldcraft(steve);
    }

    boolean active() {
        return plan != null;
    }

    boolean tryScreen(@Nullable LivingEntity target, Vec3 motion) {
        return target != null && tryPlace(target, motion, true);
    }

    boolean tryIntercept(LivingEntity target, Vec3 motion) {
        return (target.isSprinting() || !target.onGround()) && motion.lengthSqr() >= .001
                && tryPlace(target, motion, false);
    }

    private boolean tryPlace(LivingEntity target, Vec3 motion, boolean eating) {
        if (active() || steve.tickCount < retryAt || !(steve.level() instanceof ServerLevel level)
                || !steve.getMainHandItem().is(ItemTags.SWORDS)
                || steve.isPassenger() || steve.isInLiquid() || steve.isUsingItem()) return false;
        Vec3 offset = target.position().subtract(steve.position());
        double gap = offset.horizontalDistanceSqr();
        if (gap < 1.5 * 1.5 || !eating && gap > 6.5 * 6.5 || !steve.canSensePlayer(target)) return false;

        // Already projectile-immune. A wall breaks sight and forces a pursuer to go around.
        boolean closing = gap <= 8 * 8 && offset.multiply(1, 0, 1).normalize().dot(motion) < -.08;
        boolean cover = eating && gap >= 9 && (closing && gap > 4.5 * 4.5
                || target.isHolding(stack -> stack.getItem() instanceof ProjectileWeaponItem || stack.is(Items.TRIDENT)));
        var candidate = cover ? fieldcraft.planCover(level, target) : null;
        if (candidate == null && (!eating || gap <= 4.5 * 4.5)) {
            candidate = fieldcraft.planWeb(level, target, motion, eating);
        }
        if (candidate == null) return false;

        steve.stopForRangedWindup();
        opponent = target;
        plan = candidate;
        beforeFood = eating;
        sword = steve.getMainHandItem();
        held = plan.item();
        steve.setItemSlot(EquipmentSlot.MAINHAND, held);
        steve.startTacticalPose();
        aim();
        return true;
    }

    private void aim() {
        Vec3 point = plan.first().getCenter();
        steve.turnToward(point);
        steve.getLookControl().setLookAt(point.x, point.y, point.z, 35, 35);
    }

    void tick(ServerLevel level) {
        if (!active()) return;
        if (steve.getMainHandItem() != held || !steve.hasThrowSupport() || steve.isPassenger()
                || steve.isInLiquid() || steve.getTarget() != opponent || !steve.canSensePlayer(opponent)) {
            clear();
            return;
        }
        aim();
        if (steve.tacticalPoseAge(0) < SteveEntity.PLACE_TICKS) return;
        if (fieldcraft.place(level, plan)) steve.swing(InteractionHand.MAIN_HAND);
        // Eat even if the player dodged or blocked the placement during the tell.
        if (beforeFood) steve.onCreatedSpace(opponent);
        clear();
    }

    void clear() {
        if (!active()) return;
        if (steve.getMainHandItem() == held) steve.setItemSlot(EquipmentSlot.MAINHAND, sword);
        steve.endTacticalPose();
        retryAt = steve.tickCount + (beforeFood ? 40 : 10);
        plan = null;
        opponent = null;
        held = sword = ItemStack.EMPTY;
    }

    void save(CompoundTag tag) {
        fieldcraft.save(tag);
        if (active() && steve.getMainHandItem() == held) {
            tag.getList("HandItems", Tag.TAG_COMPOUND).set(0, sword.saveOptional(steve.registryAccess()));
        }
    }

    void load(CompoundTag tag) {
        retryAt = 0;
        fieldcraft.load(tag);
    }
}
