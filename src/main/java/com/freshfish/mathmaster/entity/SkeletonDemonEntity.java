package com.freshfish.mathmaster.entity;

import net.minecraft.sounds.SoundEvent;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Entity;
import com.freshfish.mathmaster.init.ModEntities;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.ai.navigation.FlyingPathNavigation;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.monster.RangedAttackMob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import com.freshfish.mathmaster.entity.ai.SkeletonDemonFlightGoal;
import com.freshfish.mathmaster.entity.ai.SkeletonDemonMoveControl;

/** Flying skeleton archer; encounter spawning and rewards are configured separately. */
public final class SkeletonDemonEntity extends Monster implements RangedAttackMob {
    public static final int DRAW_TICKS = 40;
    public static final int REST_TICKS = 20;
    public static final double FLIGHT_SPEED = .1; // 2 blocks/second at 20 TPS.
    public static final float NORMAL_ARROW_DAMAGE = 20F / 3F;
    public SkeletonDemonEntity(EntityType<? extends SkeletonDemonEntity> type, Level level) {
        super(type, level);
        moveControl = new SkeletonDemonMoveControl(this);
        setNoGravity(true);
        setPersistenceRequired();
        setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.BOW));
        setDropChance(EquipmentSlot.MAINHAND, 0);
        xpReward = 0;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 20)
                .add(Attributes.ARMOR, 5).add(Attributes.FOLLOW_RANGE, 16)
                .add(Attributes.MOVEMENT_SPEED, FLIGHT_SPEED).add(Attributes.FLYING_SPEED, FLIGHT_SPEED);
    }

    @Override protected void registerGoals() {
        goalSelector.addGoal(1, new SkeletonDemonFlightGoal(this));
    }

    @Override protected PathNavigation createNavigation(Level level) {
        FlyingPathNavigation navigation = new FlyingPathNavigation(this, level);
        navigation.setCanOpenDoors(false);
        navigation.setCanPassDoors(false);
        navigation.setCanFloat(true);
        return navigation;
    }

    @Override public void travel(Vec3 input) {
        if (!isNoGravity() || isPassenger()) { super.travel(input); return; }
        // Collision-respecting flight; the move control caps AI thrust, including ascent.
        move(MoverType.SELF, getDeltaMovement());
        setDeltaMovement(getDeltaMovement().scale(.85));
        calculateEntityAnimation(false);
    }

    @Override public void performRangedAttack(LivingEntity target, float strength) {
        if (level().isClientSide || !target.isAlive() || target instanceof AlgebraCondemnedEntity
                || !getMainHandItem().is(Items.BOW)) return;
        SkeletonDemonArrow arrow = new SkeletonDemonArrow(level(), this, getMainHandItem());
        double dx = target.getX() - getX(), dz = target.getZ() - getZ();
        double horizontal = Math.sqrt(dx * dx + dz * dz);
        double dy = target.getY(1.0 / 3.0) - arrow.getY();
        arrow.shoot(dx, dy + horizontal * .2, dz, 1.6F, 4F);
        arrow.setCritArrow(false);
        if (level().addFreshEntity(arrow)) {
            playSound(SoundEvents.SKELETON_SHOOT, 1F, 1F / (getRandom().nextFloat() * .4F + .8F));
        }
    }

    @Override public boolean canAttack(LivingEntity target) {
        return !(target instanceof AlgebraCondemnedEntity) && super.canAttack(target);
    }
    @Override public boolean canAttackType(EntityType<?> type) {
        return type != ModEntities.ALGEBRA_CONDEMNED.get() && super.canAttackType(type);
    }
    @Override public void push(Entity entity) {
        if (!(entity instanceof AlgebraCondemnedEntity)) super.push(entity);
    }
    @Override public boolean canCollideWith(Entity entity) {
        return !(entity instanceof AlgebraCondemnedEntity) && super.canCollideWith(entity);
    }

    @Override public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        // The modeling build saved movement=0/armor=0. Migrate that exact placeholder pair
        // without healing the entity, removing equipment or overwriting customized attributes.
        if (getAttribute(Attributes.MOVEMENT_SPEED).getBaseValue() == 0
                && getAttribute(Attributes.ARMOR).getBaseValue() == 0) {
            getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(FLIGHT_SPEED);
            getAttribute(Attributes.ARMOR).setBaseValue(5);
        }
        stopUsingItem(); setAggressive(false);
    }

    @Override public boolean causeFallDamage(float distance, float multiplier, DamageSource source) { return false; }
    @Override public AABB getBoundingBoxForCulling() {
        // Keep wide wings visible at the screen edge without enlarging collision or damage bounds.
        return getBoundingBox().inflate(1.2, .5, 1.2);
    }
    @Override protected SoundEvent getAmbientSound() { return SoundEvents.SKELETON_AMBIENT; }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return SoundEvents.SKELETON_HURT; }
    @Override protected SoundEvent getDeathSound() { return SoundEvents.SKELETON_DEATH; }
}
