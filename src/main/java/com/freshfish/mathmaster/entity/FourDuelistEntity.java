package com.freshfish.mathmaster.entity;

import com.freshfish.mathmaster.init.ModEntities;
import java.util.EnumSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

public final class FourDuelistEntity extends Monster {
    public static final int WINDUP_TICKS = 14;
    public static final int RELEASE_TICKS = 5;
    public static final int STAB_TICKS = 9;
    private static final int TRACK_TICKS = 8;
    private static final int THROW_COOLDOWN = 26;
    private static final int STAB_HIT_TICK = 5;
    private static final int STAB_COOLDOWN = 30;
    private static final double FOLLOW_RANGE = 18;
    private static final double STAB_REACH = 2.25;
    private static final String AWAY_WEAPON = "MathMasterAwayTrident";
    private static final EntityDataAccessor<Integer> PHASE =
            SynchedEntityData.defineId(FourDuelistEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Long> PHASE_START =
            SynchedEntityData.defineId(FourDuelistEntity.class, EntityDataSerializers.LONG);

    public enum Phase { IDLE, WINDUP, RELEASE, STAB }
    private static final Phase[] PHASES = Phase.values();
    private FourDuelistTrident projectile;
    private ItemStack awayWeapon = ItemStack.EMPTY;
    private long nextThrow;
    private long nextStab;
    private float aimYaw;

    public FourDuelistEntity(EntityType<? extends FourDuelistEntity> type, Level level) {
        super(type, level);
        if (!level.isClientSide) {
            setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.TRIDENT));
            setDropChance(EquipmentSlot.MAINHAND, 0);
        }
    }

    @Override
    protected int getBaseExperienceReward() {
        // The trident alternates between equipment and a projectile during combat.
        return 6;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 24).add(Attributes.MOVEMENT_SPEED, .26)
                .add(Attributes.ARMOR, 2).add(Attributes.FOLLOW_RANGE, FOLLOW_RANGE);
    }

    @Override
    public HumanoidArm getMainArm() {
        return HumanoidArm.RIGHT;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(PHASE, Phase.IDLE.ordinal()).define(PHASE_START, 0L);
    }

    public Phase tridentPhase() {
        return PHASES[entityData.get(PHASE)];
    }

    public float tridentAge(float partialTick) {
        return Math.max(0, level().getGameTime() - entityData.get(PHASE_START) + partialTick);
    }

    private void setPhase(Phase phase) {
        entityData.set(PHASE_START, level().getGameTime());
        entityData.set(PHASE, phase.ordinal());
    }

    private boolean hasTrident() {
        return getMainHandItem().is(Items.TRIDENT);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new TridentGoal());
        targetSelector.addGoal(1, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide || !isAlive()) return;
        if (projectile != null && (projectile.isRemoved() || projectile.level() != level())) finishReturn(projectile);
        if (tridentPhase() == Phase.IDLE) return;
        if (isNoAi()) setPhase(Phase.IDLE);
        else faceAim();
    }

    boolean validTarget(Player player) {
        return BossCombat.valid(this, player, FOLLOW_RANGE) && !isAlliedTo(player);
    }

    Vec3 tridentHand() {
        return position().add(0, 1.2, 0).add(Vec3.directionFromRotation(0, getYRot() + 90).scale(.34))
                .add(Vec3.directionFromRotation(0, getYRot()).scale(.22));
    }

    boolean owns(FourDuelistTrident trident) {
        return projectile == trident;
    }

    void finishReturn(FourDuelistTrident trident) {
        if (!owns(trident)) return;
        projectile = null;
        if (isAlive() && getMainHandItem().isEmpty()) setItemSlot(EquipmentSlot.MAINHAND, awayWeapon);
        awayWeapon = ItemStack.EMPTY;
        nextThrow = level().getGameTime() + THROW_COOLDOWN;
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (!awayWeapon.isEmpty()) tag.put(AWAY_WEAPON, awayWeapon.save(registryAccess()));
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (projectile == null && tag.contains(AWAY_WEAPON) && getMainHandItem().isEmpty()) {
            var stack = ItemStack.parseOptional(registryAccess(), tag.getCompound(AWAY_WEAPON));
            if (stack.is(Items.TRIDENT)) setItemSlot(EquipmentSlot.MAINHAND, stack);
        }
    }

    private void faceAim() {
        setYRot(aimYaw);
        setYBodyRot(aimYaw);
        setYHeadRot(aimYaw);
    }

    private void aimAt(Player player) {
        Vec3 delta = player.position().subtract(position());
        aimYaw = (float) (-Mth.atan2(delta.x, delta.z) * Mth.RAD_TO_DEG);
        faceAim();
    }

    private Vec3 launchOrigin() {
        return getEyePosition().add(0, -.1, 0);
    }

    private boolean throwTrident(Vec3 direction) {
        ItemStack hand = getMainHandItem();
        if (projectile != null || !hand.is(Items.TRIDENT)) return false;
        var thrown = ModEntities.FOUR_DUELIST_TRIDENT.get().create(level());
        if (thrown == null) return false;
        thrown.launch(this, launchOrigin(), direction);
        if (!level().addFreshEntity(thrown) || !thrown.isAddedToLevel()
                || !isAlive() || getMainHandItem() != hand) {
            thrown.discard();
            return false;
        }
        awayWeapon = hand;
        projectile = thrown;
        setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
        playSound(SoundEvents.TRIDENT_THROW.value(), .85F, 1.06F);
        stepBack();
        return true;
    }

    private void stepBack() {
        Vec3 back = Vec3.directionFromRotation(0, aimYaw).scale(-.5);
        BlockPos floor = BlockPos.containing(position().add(back).add(0, -.05, 0));
        if (level().hasChunkAt(floor) && level().getBlockState(floor).isFaceSturdy(level(), floor, Direction.UP)
                && level().noCollision(this, getBoundingBox().move(back))) {
            Vec3 step = back.scale(.4);
            setDeltaMovement(step.x, getDeltaMovement().y, step.z);
            hasImpulse = true;
        }
    }

    private final class TridentGoal extends Goal {
        private Player target;
        private Vec3 throwDirection = Vec3.ZERO;
        private long nextPath;

        TridentGoal() {
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            return getTarget() instanceof Player player && validTarget(player);
        }

        @Override
        public boolean canContinueToUse() {
            return tridentPhase() != Phase.IDLE || canUse();
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void tick() {
            var phase = tridentPhase();
            if (phase == Phase.IDLE) {
                if (getTarget() instanceof Player player) approach(player);
                return;
            }
            getNavigation().stop();
            setSpeed(0);
            float age = tridentAge(0);
            if (phase == Phase.RELEASE) {
                if (age >= RELEASE_TICKS) reset();
                return;
            }
            setDeltaMovement(0, getDeltaMovement().y, 0);
            if (!onGround() || isInWaterOrBubble() || !hasTrident()) {
                reset();
                return;
            }
            if (phase == Phase.WINDUP) {
                if (age < TRACK_TICKS) {
                    if (!validTarget(target) || !hasLineOfSight(target)) reset();
                    else trackThrow();
                } else if (age >= WINDUP_TICKS) {
                    if (throwTrident(throwDirection)) setPhase(Phase.RELEASE);
                    else {
                        nextThrow = level().getGameTime() + 20;
                        reset();
                    }
                }
            } else {
                if (age == STAB_HIT_TICK && validTarget(target) && distanceToSqr(target) <= STAB_REACH * STAB_REACH
                        && hasLineOfSight(target)) {
                    target.hurt(damageSources().mobAttack(FourDuelistEntity.this), 4);
                }
                if (age >= STAB_TICKS) reset();
            }
        }

        private void approach(Player player) {
            getLookControl().setLookAt(player, 30, 30);
            if (projectile != null) {
                getNavigation().stop();
                return;
            }
            long now = level().getGameTime();
            double range = distanceToSqr(player);
            if (hasTrident() && onGround() && !isInWaterOrBubble() && hasLineOfSight(player)) {
                if (range <= STAB_REACH * STAB_REACH && now >= nextStab) {
                    target = player;
                    aimAt(player);
                    nextStab = now + STAB_COOLDOWN;
                    getNavigation().stop();
                    setPhase(Phase.STAB);
                    return;
                }
                if (range >= 16 && range <= 12 * 12) {
                    getNavigation().stop();
                    if (now >= nextThrow) {
                        target = player;
                        trackThrow();
                        setPhase(Phase.WINDUP);
                    }
                    return;
                }
            }
            if (now >= nextPath) {
                nextPath = now + 10;
                getNavigation().moveTo(player, 1);
            }
        }

        private void trackThrow() {
            aimAt(target);
            Vec3 offset = target.getBoundingBox().getCenter().subtract(launchOrigin());
            throwDirection = offset.add(0, offset.horizontalDistance() * .14, 0);
        }

        private void reset() {
            target = null;
            setPhase(Phase.IDLE);
        }

        @Override
        public void stop() {
            reset();
            getNavigation().stop();
            nextPath = 0;
        }
    }
}
