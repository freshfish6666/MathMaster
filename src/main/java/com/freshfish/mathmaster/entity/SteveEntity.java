package com.freshfish.mathmaster.entity;

import com.freshfish.mathmaster.dimension.DigitalDimension;
import com.freshfish.mathmaster.entity.SteveCombatTactics.Action;
import com.freshfish.mathmaster.init.ModBlocks;
import com.freshfish.mathmaster.worldgen.CollatzForestLayout;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.Rotations;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.ai.navigation.GroundPathNavigation;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.pathfinder.PathFinder;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.level.pathfinder.PathfindingContext;
import net.minecraft.world.level.pathfinder.WalkNodeEvaluator;
import net.minecraft.world.phys.Vec3;

public final class SteveEntity extends PathfinderMob {
    public static final int PLACE_TICKS = 5;
    public static final int WIND_CHARGE_TICKS = 8;
    private static final double REACH_MULTIPLIER = 0.8;
    private static final int SPECIAL_RECOVERY_TICKS = 10;
    private static final float[] GOLDEN_APPLE_HEALTH_THRESHOLDS = {.50F, .35F, .20F};
    private static final int GOLDEN_APPLE_LIMIT = GOLDEN_APPLE_HEALTH_THRESHOLDS.length;
    private static final String GOLDEN_APPLES_TAG = "SteveGoldenApples";
    private static final String APPLE_PISTON_SPENT_TAG = "SteveApplePistonSpent";
    private static final String ENCHANTED_APPLE_SPENT = "SteveEnchantedAppleSpent";
    private static final String ENCHANTED_APPLE_REMAINING = "SteveEnchantedAppleRemaining";

    private static final EntityDataAccessor<Long> SWORD_START =
            SynchedEntityData.defineId(SteveEntity.class, EntityDataSerializers.LONG);
    private static final EntityDataAccessor<Byte> SWORD_ATTACK =
            SynchedEntityData.defineId(SteveEntity.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Byte> SWORD_STEP_SIDE =
            SynchedEntityData.defineId(SteveEntity.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Byte> SWORD_ABORT_AGE =
            SynchedEntityData.defineId(SteveEntity.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Float> SPIN_START_YAW =
            SynchedEntityData.defineId(SteveEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Integer> PROJECTILE_BLINK =
            SynchedEntityData.defineId(SteveEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Long> APPLE_PISTON_START =
            SynchedEntityData.defineId(SteveEntity.class, EntityDataSerializers.LONG);
    private static final EntityDataAccessor<Byte> COMBAT_PHASE =
            SynchedEntityData.defineId(SteveEntity.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Long> PHASE_TRANSITION_START =
            SynchedEntityData.defineId(SteveEntity.class, EntityDataSerializers.LONG);
    private static final byte PHASE_ONE = 0;
    private static final byte TRANSITION = 1;
    private static final byte PHASE_TWO = 2;
    private static final String PHASE_ONE_EQUIPMENT = "StevePhaseOneEquipment";
    private static final String PHASE_TWO_TAG = "StevePhaseTwo";
    private static final String TRANSITION_TAG = "StevePhaseTransition";
    private static final EntityDataAccessor<Boolean> MACE_DIVING =
            SynchedEntityData.defineId(SteveEntity.class, EntityDataSerializers.BOOLEAN);

    private static final EntityDataAccessor<Integer> FISHING_HOOK =
            SynchedEntityData.defineId(SteveEntity.class, EntityDataSerializers.INT);

    private static final EntityDataAccessor<Float> ROLL_SLASH_YAW =
            SynchedEntityData.defineId(SteveEntity.class, EntityDataSerializers.FLOAT);

    private static final EntityDataAccessor<Rotations> DISPENSER_AIM =
            SynchedEntityData.defineId(SteveEntity.class, EntityDataSerializers.ROTATIONS);
    private static final EntityDataAccessor<Long> DISPENSER_LAST_SHOT =
            SynchedEntityData.defineId(SteveEntity.class, EntityDataSerializers.LONG);
    private static final EntityDataAccessor<Byte> FOOTWORK =
            SynchedEntityData.defineId(SteveEntity.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Long> FOOTWORK_START =
            SynchedEntityData.defineId(SteveEntity.class, EntityDataSerializers.LONG);
    private static final SteveFootwork.Move[] FOOTWORK_MOVES = SteveFootwork.Move.values();
    private static final EntityDataAccessor<Long> STICKY_START =
            SynchedEntityData.defineId(SteveEntity.class, EntityDataSerializers.LONG);
    private static final EntityDataAccessor<Float> STICKY_LIMIT =
            SynchedEntityData.defineId(SteveEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Long> TACTICAL_START =
            SynchedEntityData.defineId(SteveEntity.class, EntityDataSerializers.LONG);

    private final SteveSwordCounter swordCounter = new SteveSwordCounter(this);
    private final SteveRollSlash rollSlash = new SteveRollSlash(this);
    private final SteveDispenserVolley dispenserVolley = new SteveDispenserVolley(this);
    private final SteveShieldAxe shieldAxe = new SteveShieldAxe(this);
    private final SteveProjectileCounter projectileCounter = new SteveProjectileCounter(this);
    private final SteveWaterClutch waterClutch = new SteveWaterClutch(this);
    private final StevePlankPursuit plankPursuit = new StevePlankPursuit(this);
    private final SteveMining mining = new SteveMining(this);
    private final SteveDropPursuit dropPursuit = new SteveDropPursuit(this);
    private final SteveApplePiston applePiston = new SteveApplePiston(this);
    private final SteveStickyPiston stickyPiston = new SteveStickyPiston(this);
    private final StevePotionUse potionUse = new StevePotionUse(this);
    private final StevePearlUse pearlUse = new StevePearlUse(this);
    private final SteveFishingRod fishingRod = new SteveFishingRod(this);
    private final SteveMaceUse maceUse = new SteveMaceUse(this);
    private final SteveWindCharge windCharge = new SteveWindCharge(this);
    private final SteveFieldUse fieldUse = new SteveFieldUse(this);
    private final StevePhaseTransition phaseTransition = new StevePhaseTransition(this);
    private final SteveCombatTactics tactics = new SteveCombatTactics();
    private final SteveFootwork footwork = new SteveFootwork(this, tactics);
    private final Set<UUID> rewardParticipants = new HashSet<>();
    private int goldenApples = GOLDEN_APPLE_LIMIT;
    private boolean applePistonSpent;
    private boolean enchantedAppleSpent;
    private int lowHealthSince = -1;
    private int escapeUntil;
    @Nullable
    private ItemStack eatingApple;
    private ItemStack handBeforeApple = ItemStack.EMPTY;
    private Item lastMainHandItem = Items.AIR;
    private LivingEntity swordTarget;
    private int nextSwordContact;
    private int nextSpecialAttackTick;
    private Vec3 swordStep = Vec3.ZERO;
    private Rotations lastDispenserAim = new Rotations(0, 0, 0);
    private Rotations previousDispenserAim = lastDispenserAim;
    private long lastDispenserAnimation = Long.MIN_VALUE;
    private int dispenserAimTick;
    private float previousGuard;
    private float guard;

    public SteveEntity(EntityType<? extends SteveEntity> type, Level level) {
        super(type, level);
        if (!level.isClientSide) {
            equipPhaseOneGear(true);
        }
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes()
                .add(Attributes.FOLLOW_RANGE, 32.0)
                .add(Attributes.MOVEMENT_SPEED, 0.1F)
                .add(Attributes.ATTACK_DAMAGE, 1.0)
                .add(Attributes.ATTACK_SPEED)
                .add(Attributes.ENTITY_INTERACTION_RANGE);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(SWORD_START, -1L);
        builder.define(SWORD_ATTACK, (byte) 0);
        builder.define(SWORD_STEP_SIDE, (byte) 0);
        builder.define(SWORD_ABORT_AGE, (byte) -1);
        builder.define(SPIN_START_YAW, 0.0F);
        builder.define(PROJECTILE_BLINK, 0);
        builder.define(APPLE_PISTON_START, -1L);
        builder.define(COMBAT_PHASE, PHASE_ONE);
        builder.define(PHASE_TRANSITION_START, 0L);
        builder.define(MACE_DIVING, false);
        builder.define(FISHING_HOOK, -1);
        builder.define(ROLL_SLASH_YAW, 0.0F);
        builder.define(DISPENSER_AIM, new Rotations(0, 0, 0));
        builder.define(DISPENSER_LAST_SHOT, -1L);
        builder.define(FOOTWORK, (byte) 0);
        builder.define(FOOTWORK_START, -1L);
        builder.define(STICKY_START, Long.MIN_VALUE);
        builder.define(STICKY_LIMIT, 1F);
        builder.define(TACTICAL_START, -1L);
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (level().isClientSide && PROJECTILE_BLINK.equals(key) && lerpSteps > 0) {
            // The tracker sends the new position before its dirty entity data.
            setPos(lerpTargetX(), lerpTargetY(), lerpTargetZ());
            setRot(lerpTargetYRot(), lerpTargetXRot());
            lerpSteps = 0;
            setOldPosAndRot();
        }
        if (level().isClientSide && DISPENSER_AIM.equals(key)) {
            long animation = swordAnimationStart();
            Rotations aim = entityData.get(DISPENSER_AIM);
            previousDispenserAim = animation == lastDispenserAnimation ? lastDispenserAim : aim;
            lastDispenserAim = aim;
            lastDispenserAnimation = animation;
            dispenserAimTick = tickCount;
        }
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new ChasePlayerGoal());
        targetSelector.addGoal(0, new ForestPlayerTargetGoal());
    }

    @Override
    protected PathNavigation createNavigation(Level level) {
        return new ForestNavigation(this, level);
    }

    @Override
    public boolean canAttack(LivingEntity target) {
        return !isPhaseTransitioning() && target instanceof Player player && !player.isFakePlayer()
                && target.level() == level()
                && super.canAttack(target) && !isAlliedTo(target)
                && isInForest(level(), blockPosition()) && isInForest(level(), target.blockPosition());
    }

    boolean canSensePlayer(@Nullable LivingEntity target) {
        double range = getAttributeValue(Attributes.FOLLOW_RANGE);
        return target != null && horizontalDistanceToSqr(target) <= range * range
                && canAttack(target) && canAttackType(target.getType());
    }

    private double horizontalDistanceToSqr(LivingEntity target) {
        return Mth.lengthSquared(target.getX() - getX(), target.getZ() - getZ());
    }

    @Override
    public void setTarget(@Nullable LivingEntity target) {
        LivingEntity previous = getTarget();
        super.setTarget(target);
        if (previous != getTarget()) {
            if (fieldUse != null) fieldUse.clear();
            if (windCharge != null) windCharge.clear();
            if (stickyPiston != null && stickyPiston.active()) {
                stickyPiston.stop();
            }
            if (tactics != null) {
                resetObservations();
            }
            if (shieldAxe != null) {
                cancelAxeAttack();
                clearShieldStreak();
            }
            if (projectileCounter != null) {
                projectileCounter.clearMeleeSlam();
            }
        }
    }

    private void resetObservations() {
        footwork.reset();
        escapeUntil = 0;
        tactics.reset();
        pearlUse.resetPursuit();
        potionUse.resetPursuit();
        dispenserVolley.resetPursuit();
    }

    @Override
    protected void blockedByShield(LivingEntity defender) {
        super.blockedByShield(defender);
        shieldAxe.blockedByShield(defender);
    }

    @Override
    public boolean isWithinMeleeAttackRange(LivingEntity target) {
        return isWithinReachFrom(target, getEyePosition());
    }

    double meleeReach() {
        return getAttributeValue(Attributes.ENTITY_INTERACTION_RANGE) * REACH_MULTIPLIER;
    }

    boolean isWithinReachFrom(LivingEntity target, Vec3 eye) {
        double reach = meleeReach();
        return target.getBoundingBox().distanceToSqr(eye) < reach * reach;
    }

    @Override
    public void setSpeed(float speed) {
        super.setSpeed(speed);
        // The navigation speed feeds the movement attribute. Use full forward input like a sprinting player.
        if (speed > 0.0F) {
            setZza(1.0F);
        }
    }

    @Override
    protected float getFlyingSpeed() {
        return isSprinting() ? 0.026F : super.getFlyingSpeed();
    }

    @Override
    public void tick() {
        if (isPhaseTransitioning()) {
            if (level() instanceof ServerLevel level) {
                phaseTransition.tick(level);
            }
            super.tick();
            return;
        }
        if (level().isClientSide) {
            previousGuard = guard;
            guard = Mth.approach(guard, isAggressive() ? 1.0F : 0.0F, 0.2F);
        } else {
            if (shieldAxe.active() && (swordAge(0) < 0 || !shieldAxe.holdingAxe())) {
                cancelAxeAttack();
            }
            waterClutch.tick();
            if (isNoAi() || isDeadOrDying()) {
                footwork.reset();
                tactics.reset();
                fieldUse.clear();
                windCharge.clear();
                maceUse.clear();
                pearlUse.clearCombat();
                fishingRod.clear();
                rollSlash.clear();
                dispenserVolley.clear();
                shieldAxe.sheathe();
                shieldAxe.clearStreak();
                plankPursuit.stop();
                mining.stop();
                dropPursuit.stop();
                projectileCounter.stopSlam();
                projectileCounter.clearMeleeSlam();
                applePiston.stop();
                stickyPiston.stop();
                if (!eatingEnchantedApple() || isDeadOrDying()) stopEatingApple();
                potionUse.clear();
            } else {
                if (level() instanceof ServerLevel level) {
                    pearlUse.tick(level);
                    windCharge.tick(level);
                    fieldUse.tick(level);
                    fishingRod.tick(level);
                    rollSlash.validate(level);
                    dispenserVolley.validate();
                }
                stickyPiston.tick();
                if (eatingEnchantedApple() && getMainHandItem() != eatingApple) {
                    // An external equipment replacement must not leave an orphaned action.
                    stopEatingApple();
                }
                if (!wantsEnchantedApple()) {
                    lowHealthSince = -1;
                } else if (lowHealthSince < 0) {
                    lowHealthSince = tickCount;
                }
                if (!eatingEnchantedApple() && !stickyPiston.active() && !fieldUse.active()
                        && !windCharge.active() && !potionUse.tick() && !isPhaseTwo()) {
                    updateAppleUse();
                }
            }
            Item heldItem = getMainHandItem().getItem();
            if (heldItem != lastMainHandItem) {
                attackStrengthTicker = 0;
                lastMainHandItem = heldItem;
            } else {
                attackStrengthTicker++;
            }
            if (isNoAi() || isDeadOrDying()) {
                if (swordAge(0) >= 0) {
                    entityData.set(SWORD_START, -1L);
                }
                swordTarget = null;
                swordCounter.clear();
            } else if (swordAge(0) < 0) {
                projectileCounter.stopSlam();
                swordTarget = null;
                swordCounter.finishCompletedAttack();
            } else if (swordAttack().isCounter() && !swordCounter.armed()) {
                entityData.set(SWORD_START, -1L);
                swordCounter.finish();
            }
        }
        ItemStack handBeforeMovement = getMainHandItem();
        ItemStack offhandBeforeMovement = getOffhandItem();
        super.tick();
        if (level() instanceof ServerLevel level) {
            rollSlash.afterTravel(level);
            dispenserVolley.afterTravel(level);
            if (plankPursuit.active()) {
                plankPursuit.afterTravel();
            }
            if (dropPursuit.active()) {
                dropPursuit.afterTravel();
            }
            if (projectileCounter.slamming()) {
                projectileCounter.afterTravel();
            }
        }
        if (!level().isClientSide && isAlive() && !isNoAi() && swordAttack() == SteveSwordAttack.SPIN) {
            int age = (int) swordAge(0);
            if (age >= 0) {
                swordCounter.afterTravel(age);
            }
        }
        // LivingEntity checks equipment before AI and travel. Use its cache and
        // attribute updates for late swaps as well, including the return to sword.
        if (!level().isClientSide && !isRemoved()
                && (getMainHandItem() != handBeforeMovement || getOffhandItem() != offhandBeforeMovement)) {
            detectEquipmentUpdates();
        }
    }

    @Override
    public void travel(Vec3 input) {
        if (isPhaseTransitioning()) {
            return;
        }
        if (!level().isClientSide && projectileCounter.slamming()) {
            projectileCounter.driveSlam();
        } else if (!level().isClientSide && dispenserVolley.active()) {
            if (!dispenserVolley.drive()) {
                super.travel(Vec3.ZERO);
            }
        } else if (level() instanceof ServerLevel level && rollSlash.active()) {
            if (!rollSlash.drive(level)) {
                super.travel(Vec3.ZERO);
            }
        } else if (!level().isClientSide && fishingRod.pullingSteve()) {
            fishingRod.pullSteve();
        } else if (!level().isClientSide && plankPursuit.active()) {
            plankPursuit.drive();
            super.travel(Vec3.ZERO);
        } else if (!level().isClientSide && dropPursuit.active()) {
            dropPursuit.drive();
            super.travel(Vec3.ZERO);
        } else if (!level().isClientSide && maceUse.holdingMace()) {
            super.travel(maceUse.airInput());
        } else if (!level().isClientSide && (windCharge.active() || fieldUse.active())) {
            super.travel(Vec3.ZERO);
        } else if (!level().isClientSide && footwork.active()) {
            footwork.drive();
            super.travel(Vec3.ZERO);
        } else if (!level().isClientSide && (eatingApple != null || applePiston.active() || stickyPiston.active()
                || pearlUse.windingUp() || fishingRod.active())) {
            super.travel(Vec3.ZERO);
        } else {
            super.travel(input);
        }
    }

    @Override
    public void move(MoverType type, Vec3 movement) {
        boolean trackFall = !isPhaseTransitioning() && type == MoverType.SELF && !level().isClientSide
                && !projectileCounter.slamming() && !fishingRod.pullingSteve() && !dispenserVolley.active()
                && !eatingEnchantedApple();
        if (trackFall) {
            if (isPhaseTwo()) {
                Vec3 contact = maceUse.findContact(movement);
                if (contact != null) {
                    if (contact.lengthSqr() > 1.0E-7) {
                        super.move(type, contact);
                    }
                    if (maceUse.trySmash()) {
                        return;
                    }
                    movement = movement.subtract(contact);
                }
            }
            waterClutch.beforeMove(movement, maceUse.waitingForSmash() || maceUse.holdingMace());
        }
        super.move(type, movement);
        if (trackFall) {
            waterClutch.afterMove();
            if (isPhaseTwo()) {
                maceUse.afterMove();
            }
        }
    }

    @Override
    public HumanoidArm getMainArm() {
        // The rod, pearl origin, piston offhand and tool poses all use this side.
        return HumanoidArm.RIGHT;
    }

    public boolean holdsClutchBucket() {
        ItemStack item = getMainHandItem();
        return item.is(Items.WATER_BUCKET) || item.is(Items.BUCKET);
    }

    public boolean holdsPursuitPlank() {
        ItemStack held = getMainHandItem();
        return held.is(ModBlocks.COLLATZ_PLANKS.get().asItem())
                || held.is(ModBlocks.PURPLE_COLLATZ_PLANKS.get().asItem())
                || held.is(ModBlocks.BLUE_COLLATZ_PLANKS.get().asItem());
    }

    public boolean holdsMiningTool() {
        boolean chopping = swordAttack() == SteveSwordAttack.AXE_CHOP && swordAge(0) >= 0;
        return !chopping && SteveMining.isTool(getMainHandItem());
    }

    public boolean isEatingGoldenApple() {
        return isUsingItem() && getUsedItemHand() == InteractionHand.MAIN_HAND
                && (getMainHandItem().is(Items.GOLDEN_APPLE) || getMainHandItem().is(Items.ENCHANTED_GOLDEN_APPLE));
    }

    public boolean isDrinkingPotion() {
        return isUsingItem() && getUsedItemHand() == InteractionHand.MAIN_HAND
                && getMainHandItem().getUseAnimation() == UseAnim.DRINK;
    }

    boolean prepareToDrink(boolean emergency) {
        if (!isAlive() || isNoAi() || isPhaseTransitioning() || isPassenger()
                || fieldUse.active() || windCharge.active()
                || eatingEnchantedApple() || stickyPiston.active()
                || waterClutch.isActive() || projectileCounter.slamming()
                || (!emergency && pearlUse.hasPearlInFlight()) || fishingRod.active()
                || maceUse.waitingForSmash() || maceUse.holdingMace()
                || swordAge(0) >= 0 || (!onGround() && !isInLiquid())) {
            return false;
        }
        if (emergency) {
            applePiston.stop();
            stopEatingApple();
        }
        if (isUsingItem() || applePiston.active()) {
            return false;
        }
        footwork.stop();
        plankPursuit.stop();
        mining.stop();
        dropPursuit.stop();
        setShiftKeyDown(false);
        return true;
    }

    public float applePistonAge(float partialTick) {
        long start = entityData.get(APPLE_PISTON_START);
        return start < 0 ? -1 : Math.max(0, level().getGameTime() - start + partialTick);
    }

    public float stickyPistonAge(float partialTick) {
        long start = entityData.get(STICKY_START);
        return start == Long.MIN_VALUE ? -1 : Math.max(0, level().getGameTime() - start + partialTick);
    }

    void setStickyPistonAge(int age) {
        entityData.set(STICKY_START, age < 0 ? Long.MIN_VALUE : level().getGameTime() - age);
    }

    public float stickyPistonLimit() {
        return entityData.get(STICKY_LIMIT);
    }

    void setStickyPistonLimit(float limit) {
        entityData.set(STICKY_LIMIT, Mth.clamp(limit, 0F, 1F));
    }

    void strikeStickyPiston(LivingEntity player) {
        strikeAndRecord(player, SteveSwordAttack.SINGLE);
    }

    void onCreatedSpace(LivingEntity player) {
        if (player == getTarget()) escapeUntil = tickCount + 24;
    }

    void startTacticalPose() {
        entityData.set(TACTICAL_START, level().getGameTime());
    }

    void endTacticalPose() {
        entityData.set(TACTICAL_START, -1L);
    }

    public float tacticalPoseAge(float partialTick) {
        long start = entityData.get(TACTICAL_START);
        return start < 0 ? -1 : Math.max(0, level().getGameTime() - start + partialTick);
    }

    private boolean eatingEnchantedApple() {
        return eatingApple != null && isPhaseTwo();
    }

    private boolean wantsEnchantedApple() {
        return isPhaseTwo() && !enchantedAppleSpent && getHealth() < getMaxHealth() * .5F;
    }

    private boolean startEnchantedApple(int remaining) {
        footwork.stop();
        getNavigation().stop();
        setSprinting(false);
        handBeforeApple = getMainHandItem();
        eatingApple = new ItemStack(Items.ENCHANTED_GOLDEN_APPLE);
        setItemSlot(EquipmentSlot.MAINHAND, eatingApple);
        startUsingItem(InteractionHand.MAIN_HAND);
        if (getUseItem() != eatingApple) {
            stopEatingApple();
            return false;
        }
        if (remaining > 0) useItemRemaining = Math.min(remaining, useItemRemaining);
        return true;
    }

    @Override
    public ItemStack eat(Level level, ItemStack stack, FoodProperties food) {
        if (stack == eatingApple && stack.is(Items.ENCHANTED_GOLDEN_APPLE)) {
            // Feed only this bite through vanilla's effect merge with shorter durations.
            // In particular, an existing longer fire-resistance potion must survive.
            var effects = food.effects().stream().map(entry -> {
                var effect = entry.effect();
                return new FoodProperties.PossibleEffect(() -> new MobEffectInstance(effect.getEffect(),
                        effect.getDuration() / 4, effect.getAmplifier()), entry.probability());
            }).toList();
            food = new FoodProperties(food.nutrition(), food.saturation(), food.canAlwaysEat(),
                    food.eatSeconds(), food.usingConvertsTo(), effects);
        }
        return super.eat(level, stack, food);
    }

    void markApplePistonStart() {
        applePistonSpent = true;
        entityData.set(APPLE_PISTON_START, level().getGameTime());
    }

    void clearApplePistonStart() {
        entityData.set(APPLE_PISTON_START, -1L);
    }

    private void updateAppleUse() {
        boolean pushing = applePiston.active() && applePiston.tick();
        if (eatingApple != null) {
            if (!isEatingGoldenApple() || getMainHandItem() != eatingApple || isPassenger()) {
                stopEatingApple();
            } else if (!pushing && !applePistonSpent) {
                applePiston.start();
            }
            return;
        }
        if (pushing || goldenApples <= 0 || !readyOnFoot() || isPassenger() || isUsingItem() || waterClutch.isActive()
                || swordAge(0) >= 0 || projectileCounter.slamming() || dropPursuit.active()) {
            return;
        }
        float nextThreshold = GOLDEN_APPLE_HEALTH_THRESHOLDS[GOLDEN_APPLE_LIMIT - goldenApples];
        if (getHealth() >= getMaxHealth() * nextThreshold) {
            return;
        }
        footwork.stop();
        plankPursuit.stop();
        mining.stop();
        getNavigation().stop();
        setSprinting(false);
        setDeltaMovement(0, getDeltaMovement().y, 0);
        if (!applePistonSpent && applePiston.start()) {
            return;
        }
        if (tickCount >= escapeUntil && fieldUse.tryScreen(getTarget(), tactics.motion())) return;
        handBeforeApple = getMainHandItem();
        eatingApple = new ItemStack(Items.GOLDEN_APPLE);
        setItemSlot(EquipmentSlot.MAINHAND, eatingApple);
        startUsingItem(InteractionHand.MAIN_HAND);
        if (!isEatingGoldenApple()) {
            stopEatingApple();
        }
    }

    @Override
    protected void completeUsingItem() {
        if (potionUse.active()) {
            if (potionUse.canFinish()) {
                super.completeUsingItem();
                potionUse.finish();
            } else {
                potionUse.stop();
            }
            return;
        }

        ItemStack apple = eatingApple;
        boolean enchanted = eatingEnchantedApple();
        super.completeUsingItem();
        if (apple != null) {
            if (enchanted && apple.isEmpty()) {
                enchantedAppleSpent = true;
            } else if (apple.isEmpty()) {
                goldenApples--;
                applePistonSpent = false;
            }
            stopEatingApple();
        }
    }

    @Override
    public void stopUsingItem() {
        if (!level().isClientSide && isAlive() && !isRemoved() && eatingEnchantedApple()
                && getUseItem() == eatingApple && getMainHandItem() == eatingApple
                && !eatingApple.isEmpty() && getUseItemRemainingTicks() > 0) {
            return;
        }
        super.stopUsingItem();
    }

    private void stopEatingApple() {
        if (eatingApple == null) {
            return;
        }
        if (getUseItem() == eatingApple) {
            super.stopUsingItem();
        }
        if (getMainHandItem() == eatingApple || getMainHandItem().isEmpty()) {
            setItemSlot(EquipmentSlot.MAINHAND, handBeforeApple);
        }
        eatingApple = null;
        handBeforeApple = ItemStack.EMPTY;
    }

    boolean hasPursuitSword() {
        return plankPursuit.active() || mining.active() || shieldAxe.active() || pearlUse.windingUp()
                || maceUse.holdingMace()
                || eatingApple != null && handBeforeApple.is(ItemTags.SWORDS)
                || potionUse.previousHand().is(ItemTags.SWORDS) || getMainHandItem().is(ItemTags.SWORDS);
    }

    void sheathePlanksForMining() {
        plankPursuit.stop();
    }

    boolean wouldTakeFallDamage(float distance) {
        return calculateFallDamage(distance, 1.0F) > 0;
    }

    void sheatheForWaterClutch() {
        fieldUse.clear();
        windCharge.clear();
        footwork.stop();
        stickyPiston.stop();
        maceUse.sheathe();
        pearlUse.cancelWindup();
        fishingRod.clear();
        rollSlash.clear();
        dispenserVolley.clear();
        shieldAxe.sheathe();
        potionUse.stop();
        applePiston.stop();
        stopEatingApple();
        plankPursuit.stop();
        mining.stop();
        dropPursuit.stop();
        entityData.set(SWORD_START, -1L);
        swordTarget = null;
        swordCounter.finish();
        getNavigation().stop();
        setSprinting(false);
    }

    public boolean isPhaseTransitioning() {
        return entityData.get(COMBAT_PHASE) == TRANSITION;
    }

    public boolean isPhaseTwo() {
        return entityData.get(COMBAT_PHASE) == PHASE_TWO;
    }

    public float phaseTransitionAge(float partialTick) {
        return isPhaseTransitioning()
                ? Math.max(0, level().getGameTime() - entityData.get(PHASE_TRANSITION_START) + partialTick) : -1;
    }

    void markPhaseTransition(long start) {
        entityData.set(PHASE_TRANSITION_START, start);
        entityData.set(COMBAT_PHASE, TRANSITION);
    }

    void finishPhaseTransition() {
        entityData.set(COMBAT_PHASE, PHASE_TWO);
    }

    @Override
    public boolean isEffectiveAi() {
        return !isPhaseTransitioning() && super.isEffectiveAi();
    }

    @Override
    public boolean isPushable() {
        return !isPhaseTransitioning() && super.isPushable();
    }

    @Override
    public double getAttributeValue(Holder<Attribute> attribute) {
        // Vanilla reads this for the initial hit, the separate sprint/enchantment
        // knockback after hurt() and the mace shockwave. Never reset motion in hurt():
        // doing so would also erase Steve's own steps, launch and wind burst.
        if (attribute == Attributes.KNOCKBACK_RESISTANCE && swordCounter != null && !level().isClientSide
                && isAlive() && !isNoAi() && !isPassenger() && !isPhaseTransitioning() && bracedForAction()) {
            return 1.0;
        }
        return super.getAttributeValue(attribute);
    }

    private boolean bracedForAction() {
        if (fieldUse.active() || windCharge.windingUp() || pearlUse.windingUp() || fishingRod.windingUp()
                || applePiston.pushPending() || stickyPiston.pushPending()
                || swordCounter.bracingForGuard()) return true;
        float age = swordAge(0);
        if (age < 0 || swordAbortAge() >= 0) return false;
        SteveSwordAttack attack = swordAttack();
        return switch (attack) {
            case SINGLE, DOUBLE, SIDE_STEP, AXE_CHOP, LIFT_SWEEP -> age <= attack.followThroughTick();
            case GUARD -> age <= SteveSwordAttack.GUARD_RAISED_TICK;
            case ROLL_SLASH -> age <= attack.contactTick();
            default -> false;
        };
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (isPhaseTransitioning()) {
            return StevePhaseTransition.canBypass(source) && super.hurt(source, amount);
        }
        if (projectileCounter.onProjectileDamage(source)) {
            return false;
        }
        float health = getHealth();
        float absorption = getAbsorptionAmount();
        boolean hurt = super.hurt(source, amount);
        // A lethal phase-one hit leaves exactly one HP for the transition, even if health was already lower.
        if (hurt && !level().isClientSide
                && (getHealth() < health || getAbsorptionAmount() < absorption || isPhaseTransitioning())) {
            footwork.stop();
            ServerPlayer attacker = SteveSwordCounter.meleePlayer(source);
            if (source.getEntity() instanceof ServerPlayer player && !player.isFakePlayer()
                    && !player.isCreative() && !player.isSpectator()) {
                rewardParticipants.add(player.getUUID());
                if (attacker != null) SteveMimic.hit(attacker);
            }
            if (isAlive() && !isPhaseTransitioning()) {
                potionUse.recordDamage(source);
                if (attacker != null) {
                    tactics.recordPressure(attacker, tickCount);
                    rollSlash.onMeleeHit(attacker);
                }
            }
        }
        return hurt;
    }

    Set<UUID> rewardParticipants() {
        return rewardParticipants;
    }

    private boolean swordCanYield() {
        int age = (int) swordAge(0);
        return age < 0 || swordAbortAge() >= 0 || swordAttack().canYieldToEvasion(age);
    }

    boolean canDodgeProjectile() {
        return isAlive() && !isNoAi() && !isPassenger() && !isPhaseTransitioning()
                && !fieldUse.active() && !windCharge.active() && !potionUse.active()
                && !projectileCounter.slamming() && !waterClutch.isActive()
                && !maceUse.waitingForSmash() && !maceUse.holdingMace()
                && !pearlUse.hasPearlInFlight() && !pearlUse.windingUp()
                && !dispenserVolley.active() && !rollSlash.active() && !fishingRod.active()
                && !applePiston.active() && !stickyPiston.active() && eatingApple == null && swordCanYield();
    }

    void teleportForProjectile(Vec3 destination) {
        fieldUse.clear();
        windCharge.clear();
        footwork.stop();
        // Only real displacement cancels the old contact. Cosmetic in-place
        // dodges leave the existing windup and held item alone.
        swordTarget = null;
        swordStep = Vec3.ZERO;
        entityData.set(SWORD_START, -1L);
        swordCounter.finish();
        maceUse.clear();
        pearlUse.cancelWindup();
        fishingRod.clear();
        rollSlash.clear();
        dispenserVolley.clear();
        cancelAxeAttack();
        potionUse.stop();
        applePiston.stop();
        waterClutch.cancel();
        plankPursuit.stop();
        mining.stop();
        dropPursuit.stop();
        getNavigation().stop();
        setSprinting(false);
        teleportTo(destination.x, destination.y, destination.z);
        setDeltaMovement(Vec3.ZERO);
        resetFallDistance();
        entityData.set(PROJECTILE_BLINK, entityData.get(PROJECTILE_BLINK) + 1);
    }

    SteveProjectileCounter projectileCounter() {
        return projectileCounter;
    }

    StevePearlUse pearlUse() {
        return pearlUse;
    }

    SteveWindCharge windCharge() {
        return windCharge;
    }

    SteveFishingRod fishingRod() {
        return fishingRod;
    }

    @Nullable
    public SteveFishingHook getFishingHook() {
        int id = entityData.get(FISHING_HOOK);
        return id >= 0 && level().getEntity(id) instanceof SteveFishingHook hook && !hook.isRemoved() ? hook : null;
    }

    void setFishingHook(@Nullable SteveFishingHook hook) {
        entityData.set(FISHING_HOOK, hook == null ? -1 : hook.getId());
    }

    boolean canPrepareRodCast() {
        return canStartRangedWindup() && !pearlUse.hasPearlInFlight() && tickCount >= escapeUntil;
    }

    void playRodAnimation(SteveSwordAttack pose) {
        swordTarget = null;
        playSwordAnimation(pose, 0);
    }

    void clearRodAnimation() {
        if (swordAttack() == SteveSwordAttack.ROD_CAST || swordAttack() == SteveSwordAttack.ROD_REEL) {
            entityData.set(SWORD_START, -1L);
        }
    }

    SteveMaceUse maceUse() {
        return maceUse;
    }

    public boolean isMaceDiving() {
        return entityData.get(MACE_DIVING);
    }

    void setMaceDiving(boolean diving) {
        entityData.set(MACE_DIVING, diving);
    }

    boolean canTrackMaceDrop() {
        return isPhaseTwo() && isAlive() && !isNoAi() && !isPassenger() && !isInLiquid()
                && !eatingEnchantedApple() && !stickyPiston.active() && !fieldUse.active()
                && !isFallFlying() && !onClimbable() && !projectileCounter.slamming() && !fishingRod.active()
                && !rollSlash.active() && !dispenserVolley.active() && (!swordAttack().isCounter() || swordAge(0) < 0);
    }

    boolean hasMaceHand() {
        return hasPursuitSword() || waterClutch.isActive();
    }

    void prepareMaceStrike() {
        pearlUse.cancelWindup();
        cancelAxeAttack();
        waterClutch.cancel();
        potionUse.stop();
        plankPursuit.stop();
        mining.stop();
        dropPursuit.stop();
        getNavigation().stop();
    }

    void startMaceSwing() {
        swordCounter.finish();
        swordTarget = null;
        attackStrengthTicker = 0;
        playSwordAnimation(SteveSwordAttack.MACE_SMASH, 0);
    }

    void endMaceSwing() {
        if (swordAttack() == SteveSwordAttack.MACE_SMASH) {
            entityData.set(SWORD_START, -1L);
        }
    }

    boolean canStartDispenserVolley() {
        return canStartRangedWindup() && !dispenserVolley.active() && !pearlUse.hasPearlInFlight()
                && !maceUse.holdingMace() && !rollSlash.active();
    }

    void startDispenserVolley() {
        swordTarget = null;
        entityData.set(DISPENSER_LAST_SHOT, -1L);
        playSwordAnimation(SteveSwordAttack.DISPENSER_VOLLEY, 0);
    }

    void faceDispenserVolley(float yaw, float pitch) {
        setYRot(yaw);
        setYBodyRot(yaw);
        setYHeadRot(yaw);
        setXRot(pitch);
        entityData.set(DISPENSER_AIM, new Rotations(pitch, yaw, 0));
    }

    void markDispenserShot() {
        entityData.set(DISPENSER_LAST_SHOT, level().getGameTime());
    }

    void endDispenserVolley() {
        if (swordAttack() == SteveSwordAttack.DISPENSER_VOLLEY) {
            entityData.set(SWORD_START, -1L);
        }
    }

    public boolean holdsVolleyDispenser() {
        return getMainHandItem().is(Items.DISPENSER) && swordAttack() == SteveSwordAttack.DISPENSER_VOLLEY
                && swordAge(0) >= 0;
    }

    public Rotations dispenserAim(float partialTick) {
        if (!level().isClientSide || lastDispenserAnimation != swordAnimationStart()) {
            return entityData.get(DISPENSER_AIM);
        }
        float blend = Mth.clamp(tickCount - dispenserAimTick + partialTick, 0, 1);
        return new Rotations(Mth.lerp(blend, previousDispenserAim.getX(), lastDispenserAim.getX()),
                Mth.rotLerp(blend, previousDispenserAim.getY(), lastDispenserAim.getY()), 0);
    }

    public float dispenserRecoil(float partialTick) {
        long shot = entityData.get(DISPENSER_LAST_SHOT);
        return shot < 0 ? 0 : Mth.clamp(1 - (level().getGameTime() - shot + partialTick)
                / SteveDispenserVolley.SHOT_INTERVAL, 0, 1);
    }

    boolean canStartRangedWindup() {
        return isPhaseTwo() && isAlive() && !isNoAi() && readyOnFoot() && !isPassenger() && !isInLiquid()
                && !fieldUse.active() && !windCharge.active()
                && !stickyPiston.active() && eatingApple == null
                && !isUsingItem() && !waterClutch.isActive() && !projectileCounter.slamming()
                && swordAge(0) < 0 && !mining.active() && !dropPursuit.active()
                && !fishingRod.active() && !dispenserVolley.active()
                && !maceUse.waitingForSmash() && (!plankPursuit.active() || plankPursuit.betweenSteps())
                && (getMainHandItem().is(ItemTags.SWORDS) || plankPursuit.active());
    }

    boolean readyOnFoot() {
        // A grounded entity may already have an upward impulse from a hit
        // earlier in this tick. Do not spend a cooldown just before takeoff.
        return getDeltaMovement().y <= .04 && hasThrowSupport();
    }

    boolean hasThrowSupport() {
        // travel(Vec3.ZERO) can clear onGround for one tick on a solid floor.
        return onGround() || !level().noBlockCollision(this, getBoundingBox().deflate(.001).move(0, -.05, 0));
    }

    void stopForRangedWindup() {
        footwork.stop();
        plankPursuit.stop();
        getNavigation().stop();
        setSprinting(false);
        setDeltaMovement(0, getDeltaMovement().y, 0);
    }

    void startPearlThrow() {
        swordTarget = null;
        playSwordAnimation(SteveSwordAttack.PEARL_THROW, 0);
    }

    void cancelPearlThrowAnimation() {
        if (swordAttack() == SteveSwordAttack.PEARL_THROW) {
            entityData.set(SWORD_START, -1L);
        }
    }

    void landFromPearl(Vec3 destination, LivingEntity target) {
        landFromPearl(destination, target, true);
    }

    void landFromPearl(Vec3 destination, LivingEntity target, boolean allowSweep) {
        // A pearl is a committed move while airborne. An emergency (clutch,
        // smash or drink) can supersede it without being canceled on arrival.
        if (waterClutch.isActive() || maceUse.waitingForSmash() || maceUse.holdingMace()
                || isUsingItem() || !canSensePlayer(target) || !getMainHandItem().is(ItemTags.SWORDS)
                || (swordAge(0) >= 0 && swordAttack() != SteveSwordAttack.PEARL_THROW)) {
            return;
        }
        teleportForProjectile(destination);
        setOnGround(true);
        playSound(SoundEvents.PLAYER_TELEPORT, 1, 1);
        if (allowSweep) tryStartLiftSweep(target);
    }

    void tryStartLiftSweep(LivingEntity target) {
        if (canAttack(target) && isWithinMeleeAttackRange(target) && hasLineOfSight(target)
                && getMainHandItem().is(ItemTags.SWORDS)) {
            float yaw = yawTo(target);
            setYRot(yaw);
            setYBodyRot(yaw);
            setYHeadRot(yaw);
            beginSwordAttack(target, SteveSwordAttack.LIFT_SWEEP, 0, Vec3.ZERO);
        }
    }

    @Override
    public void die(DamageSource source) {
        if (level() instanceof ServerLevel level) {
            if (isPhaseTransitioning()) {
                if (!StevePhaseTransition.canBypass(source)) {
                    return;
                }
                phaseTransition.release();
                finishPhaseTransition();
            } else if (!isPhaseTwo() && !StevePhaseTransition.canBypass(source)) {
                stopCombatActions();
                phaseTransition.start(level);
                return;
            }
            stopCombatActions();
        }
        super.die(source);
    }

    private void stopCombatActions() {
        fieldUse.clear();
        windCharge.clear();
        stickyPiston.stop();
        footwork.reset();
        tactics.reset();
        maceUse.clear();
        pearlUse.clearCombat();
        fishingRod.clear();
        rollSlash.clear();
        dispenserVolley.clear();
        shieldAxe.sheathe();
        shieldAxe.clearStreak();
        potionUse.clear();
        applePiston.stop();
        stopEatingApple();
        projectileCounter.stopSlam();
        projectileCounter.clearMeleeSlam();
        waterClutch.cancel();
        plankPursuit.stop();
        mining.stop();
        dropPursuit.stop();
        swordCounter.clear();
        swordTarget = null;
        swordStep = Vec3.ZERO;
        entityData.set(SWORD_START, -1L);
        setTarget(null);
        setAggressive(false);
        getNavigation().stop();
        stopUsingItem();
    }

    @Override
    public void onRemovedFromLevel() {
        if (!level().isClientSide) {
            fieldUse.clear();
            windCharge.clear();
            stickyPiston.stop();
            footwork.reset();
            tactics.reset();
            maceUse.clear();
            pearlUse.clearCombat();
            fishingRod.clear();
            rollSlash.clear();
            dispenserVolley.clear();
            cancelAxeAttack();
            clearShieldStreak();
            potionUse.clear();
            applePiston.stop();
            stopEatingApple();
            projectileCounter.stopSlam();
            projectileCounter.clearMeleeSlam();
            waterClutch.cancel();
            plankPursuit.stop();
            mining.stop();
            dropPursuit.stop();
        }
        super.onRemovedFromLevel();
    }

    SteveSwordCounter swordCounter() {
        return swordCounter;
    }

    SteveShieldAxe shieldAxe() {
        return shieldAxe;
    }

    private void clearShieldStreak() {
        shieldAxe.clearStreak();
        swordCounter.forgetWindOpponent();
    }

    private void cancelAxeAttack() {
        if (shieldAxe.active()) {
            shieldAxe.sheathe();
            swordTarget = null;
            entityData.set(SWORD_START, -1L);
        }
    }

    public float spinYaw(float age) {
        return entityData.get(SPIN_START_YAW) + SteveSwordAttack.spinDegrees(age);
    }

    public float guardAmount(float partialTick) {
        return Mth.lerp(partialTick, previousGuard, guard);
    }

    public SteveFootwork.Move footworkMove() {
        int index = Math.abs(entityData.get(FOOTWORK));
        return index < FOOTWORK_MOVES.length ? FOOTWORK_MOVES[index] : SteveFootwork.Move.NONE;
    }

    public float footworkAge(float partialTick) {
        long start = entityData.get(FOOTWORK_START);
        if (start < 0) return -1;
        return Mth.clamp(level().getGameTime() - start + partialTick, 0, footworkMove().duration());
    }

    public int footworkSide() {
        return footworkMove() == SteveFootwork.Move.SIDESTEP ? Integer.signum(entityData.get(FOOTWORK)) : 0;
    }

    void markFootwork(SteveFootwork.Move move, int side) {
        entityData.set(FOOTWORK, (byte) (side < 0 ? -move.ordinal() : move.ordinal()));
        entityData.set(FOOTWORK_START, move == SteveFootwork.Move.NONE ? -1L : level().getGameTime());
    }

    void reverseFootwork(int side) {
        entityData.set(FOOTWORK, (byte) (side * SteveFootwork.Move.SIDESTEP.ordinal()));
    }

    public SteveSwordAttack swordAttack() {
        return SteveSwordAttack.fromId(entityData.get(SWORD_ATTACK));
    }

    public int swordStepSide() {
        return entityData.get(SWORD_STEP_SIDE);
    }

    public int swordAbortAge() {
        return entityData.get(SWORD_ABORT_AGE);
    }

    public long swordAnimationStart() {
        return entityData.get(SWORD_START);
    }

    public float swordAge(float partialTick) {
        long start = swordAnimationStart();
        if (start < 0) {
            return -1;
        }
        float age = Math.max(0, level().getGameTime() - start + partialTick);
        int abortAge = swordAbortAge();
        int end = abortAge < 0 ? swordAttack().durationTicks() : abortAge + SteveSwordAttack.EARLY_RECOVERY_TICKS;
        return age < end ? age : -1;
    }

    private float chargeTicks() {
        return (float) (1.0 / getAttributeValue(Attributes.ATTACK_SPEED) * 20.0);
    }

    private void chooseSwordAttack(LivingEntity target, Vec3 targetMotion) {
        if (!getMainHandItem().is(ItemTags.SWORDS)) {
            return;
        }
        if (onGround() && tickCount >= nextSpecialAttackTick) {
            Vec3 forward = new Vec3(target.getX() - getX(), 0, target.getZ() - getZ()).normalize();
            Vec3 right = new Vec3(-forward.z, 0, forward.x);
            double across = targetMotion.dot(right);
            nextSpecialAttackTick = tickCount + SPECIAL_RECOVERY_TICKS;
            if (Math.abs(across) >= .075 && Math.abs(across) > Math.abs(targetMotion.dot(forward))
                    && targetMotion.horizontalDistanceSqr() < .55 * .55) {
                int side = across > 0 ? 1 : -1;
                Vec3 step = right.scale(.72 * side).add(forward.scale(.25));
                if (canStep(step)) {
                    startSwordAttack(target, SteveSwordAttack.SIDE_STEP, side, step);
                    return;
                }
            } else if (getRandom().nextFloat() < .35F && tactics.commitToDouble()) {
                int side = getMainArm() == HumanoidArm.RIGHT ? 1 : -1;
                Vec3 step = right.scale(.42 * side).add(forward.scale(.48));
                if (canStep(step)) {
                    startSwordAttack(target, SteveSwordAttack.DOUBLE, side, step);
                } else {
                    startSwordAttack(target, SteveSwordAttack.DOUBLE, 0, Vec3.ZERO);
                }
                return;
            }
        }

        // Mining and bridging can return the sword during this very AI pass.
        // Their charge and equipment attributes cannot fund a new single cut.
        if (getMainHandItem().is(lastMainHandItem)
                && attackStrengthTicker + SteveSwordAttack.SINGLE.contactTick() >= chargeTicks()) {
            startSwordAttack(target, SteveSwordAttack.SINGLE, 0, Vec3.ZERO);
        }
    }

    private void startSwordAttack(LivingEntity target, SteveSwordAttack attack, int side, Vec3 step) {
        if (shieldAxe.tryDraw(target)) {
            attack = SteveSwordAttack.AXE_CHOP;
            side = 0;
            step = Vec3.ZERO;
        }
        beginSwordAttack(target, attack, side, step);
    }

    private void beginSwordAttack(LivingEntity target, SteveSwordAttack attack, int side, Vec3 step) {
        swordTarget = target;
        nextSwordContact = attack.contactTick();
        swordStep = step;
        if (attack != SteveSwordAttack.SINGLE) {
            nextSpecialAttackTick = tickCount + attack.durationTicks() + SPECIAL_RECOVERY_TICKS;
        }
        playSwordAnimation(attack, side);
    }

    void startCounterAnimation(SteveSwordAttack attack) {
        cancelAxeAttack();
        stopEatingApple();
        swordTarget = null;
        if (attack == SteveSwordAttack.SPIN) {
            entityData.set(SPIN_START_YAW, Mth.wrapDegrees(getYRot()));
        }
        playSwordAnimation(attack, 0);
    }

    boolean canStartRollSlash() {
        return isAlive() && !isNoAi() && !isPhaseTransitioning() && !isPassenger() && !isInLiquid()
                && !fieldUse.active() && !windCharge.active()
                && !stickyPiston.active()
                && !onClimbable() && !isFallFlying() && !isUsingItem() && eatingApple == null
                && !waterClutch.isActive() && !applePiston.active() && !projectileCounter.slamming()
                && !pearlUse.hasPearlInFlight() && !fishingRod.active() && !maceUse.holdingMace()
                && !dispenserVolley.active() && !plankPursuit.active() && !mining.active()
                && !dropPursuit.active() && !maceUse.waitingForSmash() && swordCounter.armed()
                && swordCanYield();
    }

    void startRollSlash(float yaw) {
        swordCounter.finishCompletedAttack();
        swordTarget = null;
        swordStep = Vec3.ZERO;
        getNavigation().stop();
        setSprinting(false);
        faceRollSlash(yaw);
        playSwordAnimation(SteveSwordAttack.ROLL_SLASH, 0);
    }

    void faceRollSlash(float yaw) {
        entityData.set(ROLL_SLASH_YAW, yaw);
        setYRot(yaw);
        setYBodyRot(yaw);
        setYHeadRot(yaw);
    }

    public float rollSlashYaw() {
        return entityData.get(ROLL_SLASH_YAW);
    }

    void releaseRollSlash() {
        attackStrengthTicker = 0;
        swing(InteractionHand.MAIN_HAND);
    }

    void endRollSlash() {
        if (swordAttack() == SteveSwordAttack.ROLL_SLASH) {
            entityData.set(SWORD_START, -1L);
        }
    }

    private void playSwordAnimation(SteveSwordAttack attack, int side) {
        footwork.stop();
        entityData.set(SWORD_ATTACK, (byte) attack.ordinal());
        entityData.set(SWORD_STEP_SIDE, (byte) side);
        entityData.set(SWORD_ABORT_AGE, (byte) -1);
        entityData.set(SWORD_START, level().getGameTime());
    }

    private boolean holdForSword(SteveSwordAttack attack, int age) {
        if (swordAbortAge() >= 0 || age > attack.followThroughTick()) {
            return false;
        }
        if (attack == SteveSwordAttack.DOUBLE && age >= SteveSwordAttack.FIRST_FOLLOW_THROUGH_TICK
                && age < SteveSwordAttack.RETURN_DRAW_TICK && !canContinueDouble(age)) {
            swordTarget = null;
            entityData.set(SWORD_ABORT_AGE, (byte) age);
            return false;
        }
        return true;
    }

    private boolean canContinueDouble(int age) {
        if (swordTarget == null || !canAttack(swordTarget) || !getSensing().hasLineOfSight(swordTarget)) {
            return false;
        }
        if (isWithinMeleeAttackRange(swordTarget)) {
            return true;
        }

        float progress = stepEase(SteveSwordAttack.DOUBLE.stepProgress(age - 1));
        Vec3 remaining = swordStep.scale(1 - progress);
        return remaining.lengthSqr() > 1.0E-5 && canStep(remaining)
                && isWithinReachFrom(swordTarget, getEyePosition().add(remaining));
    }

    private void advanceSword(SteveSwordAttack attack, int age) {
        LivingEntity target = swordTarget;
        if (target == null) {
            return;
        }

        if (age < nextSwordContact && canAttack(target)) {
            getLookControl().setLookAt(target, 30.0F, 30.0F);
            turnToward(target);
            advanceStep(attack, age);
        }
        if (age >= nextSwordContact) {
            boolean firstContact = nextSwordContact == attack.contactTick();
            boolean landed = strikeAndRecord(target, attack);
            if (firstContact && attack == SteveSwordAttack.DOUBLE) {
                nextSwordContact = SteveSwordAttack.RETURN_CONTACT_TICK;
            } else if (firstContact && attack == SteveSwordAttack.LIFT_SWEEP && landed) {
                nextSwordContact = SteveSwordAttack.SWEEP_CONTACT_TICK;
            } else {
                swordTarget = null;
                if (firstContact && attack == SteveSwordAttack.LIFT_SWEEP) {
                    entityData.set(SWORD_ABORT_AGE, (byte) age);
                }
            }
        }
    }

    private void advanceStep(SteveSwordAttack attack, int age) {
        double fraction = stepEase(attack.stepProgress(age)) - stepEase(attack.stepProgress(age - 1));
        Vec3 step = swordStep.scale(fraction);
        if (step.lengthSqr() < 1.0E-6) {
            return;
        }
        if (canStep(step)) {
            double verticalSpeed = getDeltaMovement().y;
            move(MoverType.SELF, step.add(0, -.02, 0));
            // The step's floor contact should not consume the gravity used by the normal travel tick.
            Vec3 motion = getDeltaMovement();
            setDeltaMovement(motion.x, verticalSpeed, motion.z);
        } else {
            swordStep = Vec3.ZERO;
        }
    }

    private boolean canStep(Vec3 step) {
        return onGround()
                && isInForest(level(), BlockPos.containing(position().add(step)))
                && level().noCollision(this, getBoundingBox().expandTowards(step))
                && hasStepSupport(step.scale(.5))
                && hasStepSupport(step);
    }

    private boolean hasStepSupport(Vec3 step) {
        return !level().noBlockCollision(this, getBoundingBox().move(step).deflate(.12).move(0, -.20, 0));
    }

    private static float stepEase(float progress) {
        return progress * progress * (3 - 2 * progress);
    }

    private boolean strikeAndRecord(LivingEntity target, SteveSwordAttack attack) {
        float health = target.getHealth();
        float absorption = target.getAbsorptionAmount();
        boolean landed = strike(target, attack);
        boolean damaged = target.getHealth() < health || target.getAbsorptionAmount() < absorption;
        tactics.recordContact(target, tickCount, damaged);
        projectileCounter.recordMeleeContact(target, damaged);
        return landed;
    }

    private boolean strike(LivingEntity target, SteveSwordAttack attack) {
        boolean ready = attack != SteveSwordAttack.SINGLE || attackStrengthTicker >= chargeTicks();
        attackStrengthTicker = 0;
        swing(InteractionHand.MAIN_HAND);
        boolean inReach = ready && canAttack(target) && isWithinMeleeAttackRange(target)
                && hasLineOfSight(target)
                && Math.abs(Mth.wrapDegrees(yawTo(target) - getYRot())) <= 55.0F;
        if (attack == SteveSwordAttack.AXE_CHOP) {
            shieldAxe.clearStreak();
            if (inReach && shieldAxe.holdingAxe()) {
                // The player's shield uses the live axe for the native cooldown at contact.
                return doHurtTarget(target);
            }
        } else if (inReach && getMainHandItem().is(ItemTags.SWORDS)) {
            boolean landed;
            if (attack == SteveSwordAttack.LIFT_SWEEP) {
                landed = strikeLiftSweep(target, nextSwordContact == attack.contactTick());
            } else {
                landed = shieldAxe.trackHit(target, () -> doHurtTarget(target));
            }
            if (landed) {
                return true;
            }
        } else {
            shieldAxe.recordContact(target, false);
        }
        playSound(SoundEvents.PLAYER_ATTACK_NODAMAGE, 0.85F, 1.0F);
        return false;
    }

    private boolean strikeLiftSweep(LivingEntity target, boolean uppercut) {
        float health = target.getHealth();
        float absorption = target.getAbsorptionAmount();
        var damage = new LiftSweepDamage(this);
        float amount = uppercut ? 2.0F : 8.0F;
        if (!shieldAxe.trackHit(target, () -> target.hurt(damage, amount))
                || (target.getHealth() >= health && target.getAbsorptionAmount() >= absorption)) {
            return false;
        }
        playSound(uppercut ? SoundEvents.PLAYER_ATTACK_STRONG : SoundEvents.PLAYER_ATTACK_SWEEP, 1, 1);
        if (target.isAlive()) {
            Vec3 old = target.getDeltaMovement();
            if (uppercut) {
                double lift = .37 * (1 - target.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE));
                target.setDeltaMovement(old.x, Math.max(old.y, lift), old.z);
                target.hasImpulse = true;
            } else {
                target.knockback(.56, getX() - target.getX(), getZ() - target.getZ());
                Vec3 push = target.getDeltaMovement();
                target.setDeltaMovement(push.x, Math.min(push.y, Math.max(old.y, .18)), push.z);
            }
            target.hurtMarked = true;
        }
        return target.isAlive();
    }

    private static final class LiftSweepDamage extends DamageSource {
        LiftSweepDamage(SteveEntity steve) {
            super(steve.damageSources().mobAttack(steve).typeHolder(), steve);
        }

        @Override
        public boolean is(TagKey<DamageType> tag) {
            return tag.equals(DamageTypeTags.NO_KNOCKBACK) || super.is(tag);
        }
    }

    float yawTo(LivingEntity target) {
        return (float) (Mth.atan2(target.getZ() - getZ(), target.getX() - getX()) * Mth.RAD_TO_DEG) - 90.0F;
    }

    void turnToward(LivingEntity target) {
        turnToward(target.position());
    }

    void turnToward(Vec3 position) {
        float direction = (float) (Mth.atan2(position.z - getZ(), position.x - getX()) * Mth.RAD_TO_DEG) - 90.0F;
        float yaw = Mth.approachDegrees(getYRot(), direction, 30.0F);
        setYRot(yaw);
        setYBodyRot(yaw);
    }

    @Override
    protected void playAttackSound() {
        playSound(SoundEvents.PLAYER_ATTACK_STRONG, 1.0F, 1.0F);
    }

    @Override
    public boolean shouldShowName() {
        return true;
    }

    @Override
    public boolean removeWhenFarAway(double distanceToClosestPlayer) {
        return false;
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putBoolean(PHASE_ONE_EQUIPMENT, true);
        StevePowerOrb.writePlayers(tag, "RewardParticipants", rewardParticipants);
        if (isPhaseTwo()) {
            tag.putBoolean(PHASE_TWO_TAG, true);
        } else if (isPhaseTransitioning()) {
            tag.put(TRANSITION_TAG, phaseTransition.save());
        }
        shieldAxe.saveOriginalHand(tag);
        waterClutch.saveOriginalHand(tag);
        plankPursuit.saveOriginalHand(tag);
        mining.saveOriginalHand(tag);
        applePiston.saveOriginalHand(tag);
        stickyPiston.save(tag);
        potionUse.save(tag);
        pearlUse.save(tag);
        windCharge.save(tag);
        fieldUse.save(tag);
        fishingRod.save(tag);
        rollSlash.save(tag);
        dispenserVolley.save(tag);
        maceUse.saveOriginalHand(tag);
        tag.putBoolean(APPLE_PISTON_SPENT_TAG, applePistonSpent);
        tag.putInt(GOLDEN_APPLES_TAG, goldenApples);
        tag.putBoolean(ENCHANTED_APPLE_SPENT, enchantedAppleSpent);
        if (eatingEnchantedApple()) tag.putInt(ENCHANTED_APPLE_REMAINING, getUseItemRemainingTicks());
        if (eatingApple != null && getMainHandItem() == eatingApple) {
            tag.getList("HandItems", Tag.TAG_COMPOUND).set(0, handBeforeApple.saveOptional(registryAccess()));
        }
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        fieldUse.clear();
        windCharge.clear();
        stickyPiston.stop();
        lowHealthSince = -1;
        escapeUntil = 0;
        footwork.reset();
        tactics.reset();
        maceUse.clear();
        pearlUse.clearCombat();
        fishingRod.clear();
        rollSlash.clear();
        dispenserVolley.clear();
        cancelAxeAttack();
        clearShieldStreak();
        projectileCounter.clearMeleeSlam();
        potionUse.clear();
        applePiston.stop();
        stopEatingApple();
        super.readAdditionalSaveData(tag);
        if (!level().isClientSide) {
            StevePowerOrb.readPlayers(tag, "RewardParticipants", rewardParticipants);
            goldenApples = tag.contains(GOLDEN_APPLES_TAG, Tag.TAG_ANY_NUMERIC)
                    ? Mth.clamp(tag.getInt(GOLDEN_APPLES_TAG), 0, GOLDEN_APPLE_LIMIT) : GOLDEN_APPLE_LIMIT;
            applePistonSpent = tag.getBoolean(APPLE_PISTON_SPENT_TAG);
            enchantedAppleSpent = tag.getBoolean(ENCHANTED_APPLE_SPENT);
            stickyPiston.load(tag);
            potionUse.load(tag);
            pearlUse.load(tag);
            windCharge.load(tag);
            fieldUse.load(tag);
            fishingRod.load(tag);
            rollSlash.load(tag);
            dispenserVolley.load(tag);
            if (tag.getBoolean(PHASE_TWO_TAG)) {
                finishPhaseTransition();
                phaseTransition.setMaxHealth();
                if (!enchantedAppleSpent && tag.getInt(ENCHANTED_APPLE_REMAINING) > 0 && isAlive()) {
                    startEnchantedApple(tag.getInt(ENCHANTED_APPLE_REMAINING));
                }
            } else if (tag.contains(TRANSITION_TAG, Tag.TAG_COMPOUND)) {
                phaseTransition.load(tag.getCompound(TRANSITION_TAG));
            } else {
                entityData.set(COMBAT_PHASE, PHASE_ONE);
                equipPhaseOneGear(!tag.getBoolean(PHASE_ONE_EQUIPMENT));
            }
        }
    }

    private void equipPhaseOneGear(boolean fillEmpty) {
        if (fillEmpty) {
            equipIfEmpty(EquipmentSlot.MAINHAND, Items.DIAMOND_SWORD);
        }
        equipPhaseOneArmor(EquipmentSlot.HEAD, Items.DIAMOND_HELMET, fillEmpty);
        equipPhaseOneArmor(EquipmentSlot.CHEST, Items.DIAMOND_CHESTPLATE, fillEmpty);
        equipPhaseOneArmor(EquipmentSlot.LEGS, Items.DIAMOND_LEGGINGS, fillEmpty);
        equipPhaseOneArmor(EquipmentSlot.FEET, Items.DIAMOND_BOOTS, fillEmpty);
    }

    private void equipPhaseOneArmor(EquipmentSlot slot, Item item, boolean fillEmpty) {
        if (fillEmpty) {
            equipIfEmpty(slot, item);
        }
        ItemStack armor = getItemBySlot(slot);
        if (armor.is(item)) {
            var registry = registryAccess().registryOrThrow(Registries.ENCHANTMENT);
            EnchantmentHelper.updateEnchantments(armor, enchantments -> {
                enchantments.set(registry.getHolderOrThrow(Enchantments.PROTECTION), 5);
                enchantments.set(registry.getHolderOrThrow(Enchantments.UNBREAKING), 3);
                enchantments.set(registry.getHolderOrThrow(Enchantments.FIRE_PROTECTION), 4);
                enchantments.set(registry.getHolderOrThrow(Enchantments.BLAST_PROTECTION), 4);
            });
        }
    }

    private void equipIfEmpty(EquipmentSlot slot, Item item) {
        if (getItemBySlot(slot).isEmpty()) {
            setItemSlot(slot, new ItemStack(item));
            setDropChance(slot, 0.0F);
        }
    }

    public static boolean isInForest(Level level, BlockPos pos) {
        return DigitalDimension.LEVEL.equals(level.dimension()) && level.getBiome(pos).is(CollatzForestLayout.BIOME);
    }

    private static final class ForestNavigation extends GroundPathNavigation {
        private ForestNavigation(SteveEntity steve, Level level) {
            super(steve, level);
        }

        @Override
        protected PathFinder createPathFinder(int maxVisitedNodes) {
            nodeEvaluator = new WalkNodeEvaluator() {
                @Override
                public PathType getPathTypeOfMob(PathfindingContext context, int x, int y, int z, Mob mob) {
                    if (mob.getTarget() != null && !isInForest(mob.level(), new BlockPos(x, y, z))) {
                        return PathType.BLOCKED;
                    }
                    return super.getPathTypeOfMob(context, x, y, z, mob);
                }
            };
            nodeEvaluator.setCanPassDoors(true);
            return new PathFinder(nodeEvaluator, maxVisitedNodes);
        }
    }

    private final class ForestPlayerTargetGoal extends NearestAttackableTargetGoal<Player> {
        private ForestPlayerTargetGoal() {
            super(SteveEntity.this, Player.class, 6, false, false, null);
        }

        @Override
        protected void findTarget() {
            target = null;
            double nearest = Double.POSITIVE_INFINITY;
            for (Player player : level().players()) {
                double gap = horizontalDistanceToSqr(player);
                if (gap < nearest && canSensePlayer(player)) {
                    nearest = gap;
                    target = player;
                }
            }
        }

        @Override
        public boolean canContinueToUse() {
            return canSensePlayer(getTarget());
        }
    }

    private final class ChasePlayerGoal extends Goal {
        private int ticksUntilRepath;
        private Vec3 pathedTargetPosition;
        private Vec3 lastPathPosition;
        private int pathStallTicks;
        private boolean hadRoute;

        private ChasePlayerGoal() {
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            LivingEntity target = getTarget();
            return projectileCounter.slamming() || rollSlash.active() || dispenserVolley.active()
                    || swordCounter.isReady() || canSensePlayer(target);
        }

        @Override
        public boolean canContinueToUse() {
            return swordAge(0) >= 0 || canUse();
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void tick() {
            LivingEntity target = getTarget();
            boolean valid = canSensePlayer(target);
            boolean visible = valid && getSensing().hasLineOfSight(target);
            if (valid) {
                tactics.observe(SteveEntity.this, target, visible);
            } else {
                tactics.reset();
            }
            // Observe before any action can consume this tick. Visibility is
            // continuous even while a committed move owns the hands.
            dispenserVolley.observe(target, visible);
            if (isAggressive() != valid) {
                setAggressive(valid);
            }

            if (projectileCounter.slamming() || rollSlash.active() || dispenserVolley.active()
                    || fieldUse.active() || windCharge.active()
                    || waterClutch.isActive() || eatingApple != null || stickyPiston.active()
                    || applePiston.active() || pearlUse.windingUp() || fishingRod.active() || maceUse.holdingMace()) {
                stopPursuit();
                return;
            }
            if (potionUse.active()) {
                return;
            }
            int age = (int) swordAge(0);
            SteveSwordAttack attack = swordAttack();
            if (age >= 0 && attack.isCounter()) {
                stopPursuit();
                swordCounter.prepareMovement(attack, age);
                return;
            }
            if (age >= 0 && holdForSword(attack, age)) {
                stopPursuit();
                advanceSword(attack, age);
                return;
            }

            boolean free = age < 0 && !pearlUse.hasPearlInFlight() && !maceUse.waitingForSmash();
            boolean inReach = visible && isWithinMeleeAttackRange(target);
            if (free && visible && pearlUse.tryEvade(target, tactics.motion())) {
                stopPursuit();
                return;
            }
            if (free && valid && isPhaseTwo() && !footwork.active() && !plankPursuit.active()
                    && !mining.active() && !dropPursuit.active() && tryAppleOrStickyPiston(target, visible)) {
                stopPursuit();
                return;
            }
            if (free && ((valid && projectileCounter.tryStartMeleeSlam(target)) || pearlUse.tryRetaliation())) {
                stopPursuit();
                return;
            }
            if (mining.tick(target)) {
                stopPursuit();
                return;
            }
            if (plankPursuit.active()) {
                if (valid && !inReach && plankPursuit.building()) {
                    pearlUse.observeRoute(target, tactics.motion(), visible, true);
                    if (free && plankPursuit.betweenSteps() && choosePursuit(target, visible, true, false)) {
                        return;
                    }
                }
                if (plankPursuit.tick(target)) {
                    stopPursuit();
                    return;
                }
            }
            if (free && !dropPursuit.active() && swordCounter.tryGuard()) {
                stopPursuit();
                return;
            }
            if (!valid) {
                footwork.stop();
                dropPursuit.stop();
                stopPursuit();
                return;
            }

            getLookControl().setLookAt(target, 30.0F, 30.0F);
            if (free && visible && !dropPursuit.active() && !footwork.active() && !wantsEnchantedApple()
                    && (fieldUse.tryIntercept(target, tactics.motion())
                    || isPhaseTwo() && !inReach && tactics.canLineUpJump() && windCharge.tryStart(target, false))) {
                stopPursuit();
                return;
            }
            if (free && !dropPursuit.active() && footwork.tick(target, visible, wantsEnchantedApple())) {
                stopPursuit();
                return;
            }
            if (inReach && !dropPursuit.active()) {
                stopPursuit();
                turnToward(target);
                if (free) {
                    chooseSwordAttack(target, tactics.motion());
                }
                return;
            }
            if (dropPursuit.active() || free && getY() - target.getY() >= 4) {
                if (dropPursuit.tick(target, tactics.trend())) {
                    stopPursuit();
                    return;
                }
                dropPursuit.stop();
            }
            if (free && (mining.walkThroughExit() || mining.trySupport(target))) {
                stopPursuit();
                return;
            }
            pursue(target, visible);
            PathNavigation navigation = getNavigation();
            boolean blocked = pathHasStopped(navigation);
            if (isPhaseTwo()) {
                pearlUse.observeRoute(target, tactics.motion(), visible, blocked);
                boolean speed = !blocked && !horizontalCollision && potionUse.observeRoute(target, navigation.getPath());
                if (free && choosePursuit(target, visible, blocked, speed)) {
                    return;
                }
            }
            if (free && (plankPursuit.considerGround(target, blocked)
                    || blocked && dropPursuit.tick(target, tactics.trend())
                    || mining.tryOpening(target, blocked || horizontalCollision)
                    || plankPursuit.consider(target, blocked))) {
                stopPursuit();
            }
        }

        private boolean tryAppleOrStickyPiston(LivingEntity target, boolean visible) {
            if (!readyOnFoot() || isPassenger() || isInLiquid() || isUsingItem()
                    || !getMainHandItem().is(ItemTags.SWORDS)) return false;
            boolean needsSpace = wantsEnchantedApple();
            double gap = horizontalDistanceToSqr(target);
            boolean inRange = SteveStickyPiston.inRange(gap);
            // Take a real opening first. If none appears, do not postpone eating indefinitely.
            if (needsSpace && (tickCount < escapeUntil || !visible || tactics.consuming()
                    || getHealth() <= getMaxHealth() * .25F || lowHealthSince >= 0 && tickCount - lowHealthSince >= 40)) {
                return startEnchantedApple(0);
            }
            if (needsSpace && !inRange) {
                return fieldUse.tryScreen(target, tactics.motion()) || startEnchantedApple(0);
            }
            if (!visible || !inRange || swordCounter.isReady() && !needsSpace) return false;
            boolean close = SteveStickyPiston.isPushRange(gap);
            if (needsSpace && close && tactics.underPressure() && windCharge.tryStart(target, true)) return true;
            if (!tactics.wantsPiston(close, needsSpace)) return false;
            if (stickyPiston.start(target, close)) return true;
            return needsSpace && fieldUse.tryScreen(target, tactics.motion());
        }

        private boolean choosePursuit(LivingEntity target, boolean visible, boolean blocked, boolean speed) {
            if (!isPhaseTwo()) {
                return false;
            }
            EnumSet<Action> offers = EnumSet.noneOf(Action.class);
            if (fishingRod.canCast(target, visible)) offers.add(Action.ROD);
            if (pearlUse.offerPursuit(target)) offers.add(Action.PEARL);
            if (dispenserVolley.offerVolley()) offers.add(Action.VOLLEY);
            if (speed) offers.add(Action.SWIFTNESS);

            // A blocked trajectory or low ceiling can invalidate the winner.
            // Reuse the other offers without spending another random draw.
            Action choice;
            while ((choice = tactics.choose(SteveEntity.this, blocked, offers)) != Action.CHASE) {
                boolean started = switch (choice) {
                    case ROD -> fishingRod.cast(target, blocked);
                    case PEARL -> pearlUse.startPursuit(target);
                    case VOLLEY -> dispenserVolley.tryVolley();
                    case SWIFTNESS -> potionUse.trySwiftness(target);
                    case CHASE -> false;
                };
                if (started) {
                    tactics.committed(choice);
                    if (choice != Action.SWIFTNESS) {
                        stopPursuit();
                    }
                    return true;
                }
                offers.remove(choice);
            }
            return false;
        }

        private boolean pathHasStopped(PathNavigation navigation) {
            Vec3 current = position();
            if (lastPathPosition == null || current.subtract(lastPathPosition).horizontalDistanceSqr() > .02 * .02) {
                pathStallTicks = 0;
            } else {
                pathStallTicks++;
            }
            lastPathPosition = current;
            // A partial native route can still walk Steve to a better foothold.
            return navigation.isDone() || navigation.getPath() == null
                    || pathStallTicks >= 5 && (!navigation.getPath().canReach() || horizontalCollision);
        }

        private void pursue(LivingEntity target, boolean canSee) {
            PathNavigation navigation = getNavigation();
            if (ticksUntilRepath > 0) {
                ticksUntilRepath--;
            }
            boolean moved = pathedTargetPosition == null || target.distanceToSqr(pathedTargetPosition) >= 1.0;
            boolean stalled = pathStallTicks >= 5 && horizontalCollision;
            if ((hadRoute && navigation.isDone() && moved)
                    || (ticksUntilRepath == 0 && (navigation.isDone() || moved || stalled))) {
                if (stalled) {
                    // Avoid PathNavigation returning the same blocked route to an unchanged target.
                    navigation.stop();
                }
                pathedTargetPosition = target.position();
                hadRoute = navigation.moveTo(target, 1.0);
                ticksUntilRepath = hadRoute ? 6 : 12;
            }

            double gap = Math.sqrt(target.getBoundingBox().distanceToSqr(getEyePosition())) - meleeReach();
            // Shorten the last step when Steve can see an opponent just outside striking distance.
            double pace = canSee ? Mth.lerp(Mth.clamp(gap / 0.8, 0.0, 1.0), 0.62, 1.0) : 1.0;
            navigation.setSpeedModifier(pace);
            boolean moving = !navigation.isDone();
            if (isSprinting() != moving) {
                setSprinting(moving);
            }
        }

        @Override
        public void stop() {
            setAggressive(false);
            resetObservations();
            plankPursuit.stop();
            mining.stop();
            dropPursuit.stop();
            stopPursuit();
        }

        private void stopPursuit() {
            getNavigation().stop();
            ticksUntilRepath = 0;
            hadRoute = false;
            pathedTargetPosition = null;
            lastPathPosition = null;
            pathStallTicks = 0;
            if (isSprinting()) {
                setSprinting(false);
            }
        }
    }
}
