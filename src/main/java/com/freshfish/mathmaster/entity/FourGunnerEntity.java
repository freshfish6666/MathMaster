package com.freshfish.mathmaster.entity;

import com.freshfish.mathmaster.init.ModSounds;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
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

public final class FourGunnerEntity extends Monster {
    public static final int CHARGE_TICKS = 12;
    public static final int WARNING_TICKS = 12;
    public static final int RECOIL_TICKS = 12;
    public static final int FLASH_TICKS = 6;
    public static final double RANGE = 12;
    public static final double BEAM_RADIUS = .24;
    private static final double ENGAGEMENT_RANGE = 11;
    private static final double FOLLOW_RANGE = 18;
    private static final int COOLDOWN_TICKS = 68;
    private static final EntityDataAccessor<Integer> PHASE =
            SynchedEntityData.defineId(FourGunnerEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Long> PHASE_START =
            SynchedEntityData.defineId(FourGunnerEntity.class, EntityDataSerializers.LONG);
    private static final EntityDataAccessor<Float> CANNON_YAW =
            SynchedEntityData.defineId(FourGunnerEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> CANNON_PITCH =
            SynchedEntityData.defineId(FourGunnerEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<CompoundTag> BEAM =
            SynchedEntityData.defineId(FourGunnerEntity.class, EntityDataSerializers.COMPOUND_TAG);

    public enum Phase { IDLE, CHARGE, WARNING, RECOIL }
    private static final Phase[] PHASES = Phase.values();
    private FourGunnerAim.Shot lockedShot;
    private long nextShot;
    private CompoundTag cachedBeam;
    private List<Vec3> cachedPath = List.of();

    public FourGunnerEntity(EntityType<? extends FourGunnerEntity> type, Level level) {
        super(type, level);
        xpReward = 5;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 20).add(Attributes.ARMOR, 2)
                .add(Attributes.ATTACK_DAMAGE, 5).add(Attributes.MOVEMENT_SPEED, .24)
                .add(Attributes.FOLLOW_RANGE, FOLLOW_RANGE);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(PHASE, Phase.IDLE.ordinal()).define(PHASE_START, 0L)
                .define(CANNON_YAW, 0F).define(CANNON_PITCH, 0F).define(BEAM, new CompoundTag());
    }

    public Phase cannonPhase() {
        return PHASES[entityData.get(PHASE)];
    }

    public float cannonAge(float partialTick) {
        return Math.max(0, level().getGameTime() - entityData.get(PHASE_START) + partialTick);
    }

    public float cannonPitch() {
        return entityData.get(CANNON_PITCH);
    }

    public float cannonYaw() {
        return entityData.get(CANNON_YAW);
    }

    public Vec3 cannonMuzzle(float partialTick) {
        return new FourGunnerAim.Aim(cannonYaw(), cannonPitch()).muzzle(getPosition(partialTick));
    }

    public List<Vec3> cannonPath() {
        CompoundTag tag = entityData.get(BEAM);
        if (tag != cachedBeam) {
            cachedBeam = tag;
            cachedPath = List.copyOf(FourEntity.unpackPoints(tag));
        }
        return cachedPath;
    }

    private void setPhase(Phase phase) {
        entityData.set(PHASE_START, level().getGameTime());
        entityData.set(PHASE, phase.ordinal());
    }

    private void aim(FourGunnerAim.Aim aim) {
        entityData.set(CANNON_YAW, aim.yaw());
        entityData.set(CANNON_PITCH, aim.pitch());
        faceCannon();
    }

    private void faceCannon() {
        float yaw = cannonYaw();
        setYRot(yaw);
        setYHeadRot(yaw);
        setYBodyRot(yaw);
    }

    private void resetCannon() {
        lockedShot = null;
        entityData.set(BEAM, new CompoundTag());
        setPhase(Phase.IDLE);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new CannonGoal());
        targetSelector.addGoal(1, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    @Override
    public void tick() {
        super.tick();
        if (!level().isClientSide && cannonPhase() != Phase.IDLE) {
            if (!isAlive() || isNoAi()) resetCannon();
            else faceCannon();
        }
    }

    private boolean valid(Player player, double range) {
        return BossCombat.valid(this, player, range) && !isAlliedTo(player);
    }

    private boolean canTrack(Player player) {
        return player != null && valid(player, ENGAGEMENT_RANGE) && onGround()
                && !isInWaterOrBubble() && hasLineOfSight(player);
    }

    private void fire() {
        var shot = lockedShot;
        lockedShot = null;
        // A changed barrel position or terrain cancels the flash and damage. Only the warned path can fire.
        boolean clear = position().distanceToSqr(shot.feet()) <= .125 * .125
                && FourGunnerAim.trace(this, shot.feet(), shot.aim(), shot.path().size() - 2).equals(shot.path());
        if (clear) {
            var hit = new HashSet<Player>();
            for (int i = 1; i < shot.path().size(); i++) {
                Vec3 from = shot.path().get(i - 1);
                Vec3 to = shot.path().get(i);
                for (Player player : level().getEntitiesOfClass(Player.class,
                        new AABB(from, to).inflate(BEAM_RADIUS),
                        candidate -> !hit.contains(candidate) && valid(candidate, RANGE + 2))) {
                    if (FourRailgunPath.intersects(this, from, to, player.getBoundingBox(), BEAM_RADIUS)
                            && hit.add(player))
                        player.hurt(damageSources().mobAttack(this), (float) getAttributeValue(Attributes.ATTACK_DAMAGE));
                }
            }
            playSound(ModSounds.GEOMETRY_BEAM_FIRE.get(), .67F, 1.4F);
        } else {
            entityData.set(BEAM, new CompoundTag());
        }
        nextShot = level().getGameTime() + COOLDOWN_TICKS;
        setPhase(Phase.RECOIL);
    }

    private final class CannonGoal extends Goal {
        private long nextPath;
        private Player target;

        CannonGoal() {
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            return getTarget() instanceof Player player && valid(player, FOLLOW_RANGE);
        }

        @Override
        public boolean canContinueToUse() {
            return cannonPhase() != Phase.IDLE || canUse();
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void tick() {
            Phase phase = cannonPhase();
            if (phase == Phase.IDLE) {
                if (getTarget() instanceof Player player) pursue(player);
                return;
            }
            getNavigation().stop();
            setSpeed(0);
            setDeltaMovement(0, getDeltaMovement().y, 0);
            float age = cannonAge(0);
            switch (phase) {
                case CHARGE -> {
                    if (!canTrack(target)) {
                        cancel();
                    } else if (age < CHARGE_TICKS) {
                        aim(FourGunnerAim.toward(position(), target.getBoundingBox().getCenter()));
                    } else {
                        lockedShot = FourGunnerAim.choose(FourGunnerEntity.this, target);
                        target = null;
                        if (lockedShot.path().isEmpty()) {
                            cancel();
                        } else {
                            aim(lockedShot.aim());
                            entityData.set(BEAM, FourEntity.packPoints(lockedShot.path()));
                            setPhase(Phase.WARNING);
                        }
                    }
                }
                case WARNING -> {
                    if (!onGround() || isInWaterOrBubble()) cancel();
                    else if (age >= WARNING_TICKS) fire();
                }
                case RECOIL -> {
                    if (age >= RECOIL_TICKS) resetCannon();
                }
                default -> { }
            }
        }

        private void pursue(Player player) {
            getLookControl().setLookAt(player, 30, 30);
            if (canTrack(player)) {
                getNavigation().stop();
                if (level().getGameTime() >= nextShot) {
                    target = player;
                    aim(FourGunnerAim.toward(position(), player.getBoundingBox().getCenter()));
                    setPhase(Phase.CHARGE);
                    playSound(ModSounds.GEOMETRY_BEAM_CHARGE.get(), .5F, 1.35F);
                }
            } else if (level().getGameTime() >= nextPath) {
                nextPath = level().getGameTime() + 10;
                getNavigation().moveTo(player, 1);
            }
        }

        private void cancel() {
            nextShot = level().getGameTime() + 20;
            target = null;
            resetCannon();
        }

        @Override
        public void stop() {
            if (cannonPhase() != Phase.IDLE) cancel();
            getNavigation().stop();
            nextPath = 0;
        }
    }
}
