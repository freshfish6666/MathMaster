package com.freshfish.mathmaster.entity;

import java.util.EnumSet;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.Vec3;

public final class FourCloneEntity extends Monster {
    private static final String OWNER_TAG = "MathMasterFourOwner";
    private UUID ownerId;
    private UUID recentAttacker;
    private long recentlyHitUntil;

    public FourCloneEntity(EntityType<? extends FourCloneEntity> type, Level level) {
        super(type, level);
        xpReward = 0;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 20D)
                .add(Attributes.MOVEMENT_SPEED, .26D)
                .add(Attributes.ATTACK_DAMAGE, 4D)
                .add(Attributes.FOLLOW_RANGE, FourDuel.TARGET_RANGE + FourSummon.SPAWN_RADIUS);
    }

    void assign(FourEntity owner, Player target) {
        ownerId = owner.getUUID();
        setTarget(target);
    }

    boolean belongsTo(FourEntity owner) { return owner.getUUID().equals(ownerId); }

    Player recentAttacker() {
        return recentAttacker != null && level().getGameTime() < recentlyHitUntil
                ? level().getPlayerByUUID(recentAttacker) : null;
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        boolean hit = super.hurt(source, amount);
        if (hit && !level().isClientSide && ownerId != null && source.getEntity() instanceof Player player) {
            recentAttacker = player.getUUID();
            recentlyHitUntil = level().getGameTime() + 40;
        }
        return hit;
    }

    @Override
    public void die(DamageSource source) {
        boolean wasDead = dead;
        super.die(source);
        if (!wasDead && dead) {
            FourEntity four = owner();
            if (four == null) return;
            Player attacker = source.getEntity() instanceof Player player ? player : recentAttacker();
            four.onCloneDeath(this, attacker);
        }
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new ScreenOwnerGoal());
        goalSelector.addGoal(2, new MeleeAttackGoal(this, 1D, true));
        targetSelector.addGoal(1, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    private FourEntity owner() {
        return ownerId != null && level() instanceof ServerLevel level
                && level.getEntity(ownerId) instanceof FourEntity four && four.isAlive() ? four : null;
    }

    @Override
    public boolean doHurtTarget(Entity target) {
        FourEntity four = owner();
        return (four == null || !four.isChangingForm()) && super.doHurtTarget(target);
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (ownerId != null) tag.putUUID(OWNER_TAG, ownerId);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        ownerId = tag.hasUUID(OWNER_TAG) ? tag.getUUID(OWNER_TAG) : null;
    }

    private final class ScreenOwnerGoal extends Goal {
        private long nextCheck;
        private Path path;
        private Player player;

        private ScreenOwnerGoal() {
            setFlags(EnumSet.of(Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            long now = level().getGameTime();
            if (now < nextCheck) return false;
            nextCheck = now + 10;
            if (!(getTarget() instanceof Player target)) return false;
            Vec3 position = screenPosition(target);
            if (position == null) return false;
            path = getNavigation().createPath(BlockPos.containing(position), 0);
            player = target;
            return path != null && path.canReach();
        }

        @Override
        public boolean canContinueToUse() {
            return getTarget() == player && !getNavigation().isDone() && screenPosition(player) != null;
        }

        @Override
        public void start() {
            getNavigation().moveTo(path, 1.12D);
        }

        @Override
        public void stop() {
            getNavigation().stop();
            path = null;
            player = null;
        }

        private Vec3 screenPosition(Player target) {
            FourEntity four = owner();
            if (four == null || !target.isAlive() || target.isCreative() || target.isSpectator()
                    || distanceToSqr(target) <= 2.3 * 2.3 || four.distanceToSqr(target) > 32 * 32) return null;
            Vec3 line = target.position().subtract(four.position());
            double length = line.horizontalDistance();
            if (length < 2.5 || Math.abs(line.y) > 3) return null;
            double along = (getX() - four.getX()) * line.x + (getZ() - four.getZ()) * line.z;
            double across = (getX() - four.getX()) * line.z - (getZ() - four.getZ()) * line.x;
            if (along > 0 && along < length * length && Math.abs(across) <= length * 1.1) return null;
            return four.position().add(line.scale(1 - 1.5 / length));
        }
    }
}
