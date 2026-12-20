package com.freshfish.mathmaster.entity;

import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.level.pathfinder.WalkNodeEvaluator;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

final class StevePotionUse {
    private static final String SWIFTNESS_TAG = "SteveSwiftnessPotions";
    private static final int SWIFTNESS_LIMIT = 2;
    private static final int SWIFTNESS_DURATION = 30 * 20;
    private static final int PURSUIT_TICKS = 2 * 20;
    private static final int DAMAGE_RESPONSE_TICKS = 40;
    private static final double MIN_PURSUIT_DISTANCE = 10;
    private static final double MAX_PURSUIT_HEIGHT = 3;

    private final SteveEntity steve;
    private int swiftnessLeft = SWIFTNESS_LIMIT;
    private int fireResponseUntil = -1;
    private int drowningResponseUntil = -1;
    private LivingEntity pursuitTarget;
    private int pursuitTicks;
    private int lastPursuitTick;
    private Drink drink;
    private ItemStack held = ItemStack.EMPTY;
    private ItemStack previousHand = ItemStack.EMPTY;

    StevePotionUse(SteveEntity steve) {
        this.steve = steve;
    }

    boolean active() {
        return drink != null;
    }

    ItemStack previousHand() {
        return previousHand;
    }

    void recordDamage(DamageSource source) {
        if (source.is(DamageTypeTags.IS_FIRE)) {
            fireResponseUntil = steve.tickCount + DAMAGE_RESPONSE_TICKS;
        }
        if (source.is(DamageTypeTags.IS_DROWNING)) {
            drowningResponseUntil = steve.tickCount + DAMAGE_RESPONSE_TICKS;
        }
    }

    boolean tick() {
        if (steve.isPassenger()) {
            stop();
            return false;
        }

        Drink emergency = emergencyDrink();
        boolean submerged = steve.isInLava() || steve.isUnderWater();
        if (active()) {
            boolean otherEmergency = emergency != null && (drink == Drink.SWIFTNESS || drink == Drink.MILK);
            if (!holdingDrink() || otherEmergency || (drink == Drink.MILK && submerged)) {
                stop();
            } else {
                keepMoving();
                return true;
            }
        }

        if (emergency != null && start(emergency, true)) {
            return true;
        }
        boolean needsMilk = steve.hasEffect(MobEffects.POISON) || steve.hasEffect(MobEffects.WITHER);
        if (submerged && (needsMilk || emergency != null)) {
            steve.getJumpControl().jump();
        }
        // Keep an enchanted apple's protection through minor poison. Wither
        // remains a lethal threat, even behind absorption.
        boolean keepBuffs = steve.isPhaseTwo() && steve.hasEffect(MobEffects.DAMAGE_RESISTANCE)
                && steve.getAbsorptionAmount() > 0 && !steve.hasEffect(MobEffects.WITHER);
        return needsMilk && !keepBuffs && !submerged && emergency == null && start(Drink.MILK, false);
    }

    private Drink emergencyDrink() {
        boolean needsFireResistance = !steve.hasEffect(MobEffects.FIRE_RESISTANCE);
        if (needsFireResistance && steve.isInLava()) {
            return Drink.FIRE_RESISTANCE;
        }
        if (steve.tickCount <= drowningResponseUntil && !steve.hasEffect(MobEffects.WATER_BREATHING)) {
            return Drink.WATER_BREATHING;
        }
        return needsFireResistance && steve.tickCount <= fireResponseUntil ? Drink.FIRE_RESISTANCE : null;
    }

    void resetPursuit() {
        pursuitTarget = null;
        pursuitTicks = 0;
    }

    boolean observeRoute(LivingEntity target, Path route) {
        var offset = target.position().subtract(steve.position());
        if (!steve.isPhaseTwo() || swiftnessLeft <= 0 || active() || steve.hasEffect(MobEffects.MOVEMENT_SPEED)
                || steve.isInLiquid() || offset.horizontalDistanceSqr() < MIN_PURSUIT_DISTANCE * MIN_PURSUIT_DISTANCE
                || Math.abs(offset.y) >= MAX_PURSUIT_HEIGHT || !routeApproaches(route, target)) {
            resetPursuit();
            return false;
        }

        if (pursuitTarget != target || lastPursuitTick != steve.tickCount - 1) {
            pursuitTicks = 0;
            pursuitTarget = target;
        }
        lastPursuitTick = steve.tickCount;
        pursuitTicks = Math.min(pursuitTicks + 1, PURSUIT_TICKS);
        return pursuitTicks >= PURSUIT_TICKS && steve.onGround();
    }

    boolean trySwiftness(LivingEntity target) {
        // PathNavigation can cache a path to the same cell after terrain has changed.
        pursuitTicks = 0;
        var navigation = steve.getNavigation();
        Path previous = navigation.getPath();
        navigation.stop();
        Path checked = navigation.createPath(target, 0);
        if (!routeApproaches(checked, target) || !navigation.moveTo(checked, 1.0)) {
            if (previous != null && !previous.isDone()) {
                navigation.moveTo(previous, 1.0);
            }
            return false;
        }
        return start(Drink.SWIFTNESS, false);
    }

    private boolean routeApproaches(Path route, LivingEntity target) {
        if (route == null || route.isDone() || !route.canReach()) {
            return false;
        }
        var end = route.getEndNode();
        Vec3 lastEyes = Vec3.atBottomCenterOf(new BlockPos(end.x, end.y, end.z)).add(0, steve.getEyeHeight(), 0);
        // The normal chase can accept a neighboring cell. Check that it really opens toward the opponent.
        var level = steve.level();
        if (level.clip(new ClipContext(lastEyes, target.getEyePosition(), ClipContext.Block.COLLIDER,
                ClipContext.Fluid.NONE, steve)).getType() != HitResult.Type.MISS) {
            return false;
        }

        // Paths describe the evaluator's plan. Require body clearance at the remaining waypoints.
        var bounds = steve.getBoundingBox().move(-steve.getX(), -steve.getY(), -steve.getZ()).deflate(.0001);
        for (int i = route.getNextNodeIndex(); i < route.getNodeCount(); i++) {
            Vec3 feet = route.getEntityPosAtNode(steve, i);
            BlockPos pos = BlockPos.containing(feet);
            if (!level.hasChunkAt(pos)) {
                return false;
            }
            double y = level.getBlockState(pos.below()).isAir() ? feet.y : WalkNodeEvaluator.getFloorLevel(level, pos);
            if (!level.noBlockCollision(steve, bounds.move(feet.x, y, feet.z))) {
                return false;
            }
        }
        return true;
    }

    private boolean start(Drink choice, boolean emergency) {
        if (!steve.prepareToDrink(emergency)) {
            return false;
        }

        previousHand = steve.getMainHandItem();
        drink = choice;
        held = switch (choice) {
            case FIRE_RESISTANCE -> PotionContents.createItemStack(Items.POTION, Potions.LONG_FIRE_RESISTANCE);
            case WATER_BREATHING -> PotionContents.createItemStack(Items.POTION, Potions.LONG_WATER_BREATHING);
            case MILK -> new ItemStack(Items.MILK_BUCKET);
            case SWIFTNESS -> swiftnessBottle();
        };
        steve.setItemSlot(EquipmentSlot.MAINHAND, held);
        steve.startUsingItem(InteractionHand.MAIN_HAND);
        if (!holdingDrink()) {
            stop();
            return false;
        }
        resetPursuit();
        keepMoving();
        return true;
    }

    private static ItemStack swiftnessBottle() {
        ItemStack bottle = new ItemStack(Items.POTION);
        bottle.set(DataComponents.POTION_CONTENTS,
                PotionContents.EMPTY.withEffectAdded(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, SWIFTNESS_DURATION)));
        return bottle;
    }

    private void keepMoving() {
        steve.setSprinting(false);
        steve.getNavigation().setSpeedModifier(.62);
        if (steve.isInLiquid()) {
            steve.getJumpControl().jump();
        }
    }

    private boolean holdingDrink() {
        return steve.isUsingItem() && steve.getUsedItemHand() == InteractionHand.MAIN_HAND
                && steve.getUseItem() == held && steve.getMainHandItem() == held;
    }

    boolean canFinish() {
        return holdingDrink() && (drink != Drink.MILK || (!steve.isInLava() && !steve.isUnderWater()));
    }

    void finish() {
        if (!active()) {
            return;
        }
        switch (drink) {
            case SWIFTNESS -> swiftnessLeft--;
            case FIRE_RESISTANCE -> fireResponseUntil = -1;
            case WATER_BREATHING -> drowningResponseUntil = -1;
            case MILK -> {}
        }
        restoreHand(true);
    }

    void stop() {
        if (active()) {
            restoreHand(false);
        }
    }

    void clear() {
        stop();
        fireResponseUntil = drowningResponseUntil = -1;
        resetPursuit();
    }

    private void restoreHand(boolean finished) {
        if (steve.getUseItem() == held) {
            steve.stopUsingItem();
        }
        ItemStack actual = steve.getMainHandItem();
        if (actual == held || finished && (actual.isEmpty() || actual.is(Items.GLASS_BOTTLE) || actual.is(Items.BUCKET))) {
            steve.setItemSlot(EquipmentSlot.MAINHAND, previousHand);
        }
        drink = null;
        held = previousHand = ItemStack.EMPTY;
    }

    void save(CompoundTag tag) {
        tag.putInt(SWIFTNESS_TAG, swiftnessLeft);
        if (active() && steve.getMainHandItem() == held) {
            tag.getList("HandItems", Tag.TAG_COMPOUND).set(0, previousHand.saveOptional(steve.registryAccess()));
        }
    }

    void load(CompoundTag tag) {
        swiftnessLeft = tag.contains(SWIFTNESS_TAG, Tag.TAG_ANY_NUMERIC)
                ? Mth.clamp(tag.getInt(SWIFTNESS_TAG), 0, SWIFTNESS_LIMIT) : SWIFTNESS_LIMIT;
    }

    private enum Drink {
        FIRE_RESISTANCE, WATER_BREATHING, MILK, SWIFTNESS
    }
}
