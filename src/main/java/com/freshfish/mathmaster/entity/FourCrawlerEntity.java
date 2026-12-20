package com.freshfish.mathmaster.entity;

import java.util.EnumSet;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public final class FourCrawlerEntity extends Monster {
    public static final float WIDTH = .95F;
    public static final float HEIGHT = .85F;
    public static final int WINDUP_TICKS = 10;
    public static final int RECOVERY_TICKS = 20;
    private static final int AIM_TICKS = 6;
    private static final int MAX_FLIGHT_TICKS = 14;
    private static final int COOLDOWN_TICKS = 60;
    private static final double RANGE = 5;
    private static final double FOLLOW_RANGE = 14;
    private static final EntityDataAccessor<Integer> STANCE =
            SynchedEntityData.defineId(FourCrawlerEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Long> STANCE_START =
            SynchedEntityData.defineId(FourCrawlerEntity.class, EntityDataSerializers.LONG);

    public enum Stance { CRAWL, WINDUP, POUNCE, RECOVER }
    private static final Stance[] STANCES = Stance.values();
    private long nextPounce;
    private float lockedYaw;
    private double launchDistance;
    private boolean attemptedHit;

    public FourCrawlerEntity(EntityType<? extends FourCrawlerEntity> type, Level level) {
        super(type, level);
        xpReward = 4;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 16)
                .add(Attributes.MOVEMENT_SPEED, .27)
                .add(Attributes.ATTACK_DAMAGE, 5)
                .add(Attributes.FOLLOW_RANGE, FOLLOW_RANGE);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(STANCE, Stance.CRAWL.ordinal()).define(STANCE_START, 0L);
    }

    public Stance stance() {
        return STANCES[entityData.get(STANCE)];
    }

    public float stanceAge(float partialTick) {
        return Math.max(0, level().getGameTime() - entityData.get(STANCE_START) + partialTick);
    }

    private void enter(Stance stance) {
        entityData.set(STANCE, stance.ordinal());
        entityData.set(STANCE_START, level().getGameTime());
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new PounceGoal());
        goalSelector.addGoal(2, new ApproachGoal());
        targetSelector.addGoal(1, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    @Override
    public void tick() {
        Vec3 before = position();
        super.tick();
        if (level().isClientSide || !isAlive()) return;
        if (isNoAi()) {
            if (stance() != Stance.CRAWL) enter(Stance.CRAWL);
            return;
        }
        if (stance() != Stance.POUNCE) return;
        face(lockedYaw);
        if (!attemptedHit) checkPounceHit(before, position());
        if (onGround() || horizontalCollision || isInWaterOrBubble() || stanceAge(0) >= MAX_FLIGHT_TICKS) {
            recover();
        }
    }

    private boolean validPlayer(Player player) {
        return player.isAlive() && !player.isCreative() && !player.isSpectator()
                && player.level() == level() && !isAlliedTo(player);
    }

    private void checkPounceHit(Vec3 from, Vec3 to) {
        double radius = getBbWidth() * .5;
        AABB search = getBoundingBox().expandTowards(from.subtract(to)).inflate(.01);
        Player first = null;
        double closest = Double.POSITIVE_INFINITY;
        for (Player player : level().getEntitiesOfClass(Player.class, search, this::validPlayer)) {
            AABB box = player.getBoundingBox().inflate(radius, 0, radius);
            AABB feet = new AABB(box.minX, box.minY - getBbHeight(), box.minZ, box.maxX, box.maxY, box.maxZ);
            Vec3 hit = feet.contains(from) ? from : feet.clip(from, to).orElse(null);
            if (hit == null || !hasLineOfSight(player)) continue;
            double distance = from.distanceToSqr(hit);
            if (distance < closest) {
                first = player;
                closest = distance;
            }
        }
        if (first != null) {
            attemptedHit = true;
            doHurtTarget(first);
        }
    }

    private void face(float yaw) {
        setYRot(yaw);
        setYHeadRot(yaw);
        setYBodyRot(yaw);
    }

    private void brace() {
        getNavigation().stop();
        setSpeed(0);
        setDeltaMovement(0, getDeltaMovement().y, 0);
    }

    private void recover() {
        brace();
        nextPounce = level().getGameTime() + COOLDOWN_TICKS;
        enter(Stance.RECOVER);
    }

    private final class PounceGoal extends Goal {
        private Player target;

        PounceGoal() {
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK, Flag.JUMP));
        }

        @Override
        public boolean canUse() {
            return stance() == Stance.CRAWL && onGround() && !isInWaterOrBubble()
                    && level().getGameTime() >= nextPounce && getTarget() instanceof Player player
                    && validPlayer(player) && distanceToSqr(player) <= RANGE * RANGE
                    && Math.abs(player.getY() - getY()) <= 1 && hasLineOfSight(player);
        }

        @Override
        public boolean canContinueToUse() {
            return stance() != Stance.CRAWL;
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void start() {
            target = (Player) getTarget();
            attemptedHit = false;
            aim();
            brace();
            enter(Stance.WINDUP);
            playSound(SoundEvents.SPIDER_AMBIENT, .55F, .72F);
        }

        @Override
        public void tick() {
            float age = stanceAge(0);
            switch (stance()) {
                case WINDUP -> {
                    brace();
                    if (!onGround() || isInWaterOrBubble() || (age < AIM_TICKS &&
                            (!validPlayer(target) || !hasLineOfSight(target) || distanceToSqr(target) > 36))) {
                        recover();
                        return;
                    }
                    if (age < AIM_TICKS) aim();
                    else face(lockedYaw);
                    if (age >= WINDUP_TICKS) {
                        Vec3 direction = Vec3.directionFromRotation(0, lockedYaw);
                        double speed = .56 + .09 * launchDistance;
                        setDeltaMovement(direction.x * speed, .35, direction.z * speed);
                        hasImpulse = true;
                        enter(Stance.POUNCE);
                    }
                }
                case RECOVER -> {
                    brace();
                    if (age >= RECOVERY_TICKS) enter(Stance.CRAWL);
                }
                default -> { }
            }
        }

        @Override
        public void stop() {
            if (stance() != Stance.CRAWL) {
                nextPounce = level().getGameTime() + COOLDOWN_TICKS;
                brace();
                enter(Stance.CRAWL);
            }
            target = null;
        }

        private void aim() {
            Vec3 offset = target.position().subtract(position());
            launchDistance = Math.min(RANGE, offset.horizontalDistance());
            lockedYaw = launchDistance > .01
                    ? (float) (Mth.atan2(offset.z, offset.x) * Mth.RAD_TO_DEG) - 90F : getYRot();
            face(lockedYaw);
        }
    }

    private final class ApproachGoal extends Goal {
        private long nextPath;

        ApproachGoal() {
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            return getTarget() instanceof Player player && validPlayer(player);
        }

        @Override
        public void tick() {
            var target = getTarget();
            if (target == null) return;
            getLookControl().setLookAt(target, 30F, 30F);
            if (distanceToSqr(target) <= RANGE * RANGE && hasLineOfSight(target)
                    && Math.abs(target.getY() - getY()) <= 1) {
                getNavigation().stop();
            } else if (level().getGameTime() >= nextPath) {
                nextPath = level().getGameTime() + 6;
                getNavigation().moveTo(target, 1);
            }
        }

        @Override
        public void stop() {
            getNavigation().stop();
            nextPath = 0;
        }
    }
}
