package com.freshfish.mathmaster.entity;

import com.freshfish.mathmaster.dimension.DigitalDimension;
import com.freshfish.mathmaster.dimension.FairyValleyLetterPopulation;
import com.freshfish.mathmaster.dimension.FairyValleyPhases;
import com.freshfish.mathmaster.init.ModEntities;
import com.freshfish.mathmaster.worldgen.FairyValleyLayout;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

public final class FairyValleyLetter extends PathfinderMob {
    public enum Form {
        QXQ(42, 21, 1.95F, 1.1F, .205), Q(14, 7, .93F, .95F, .245), X(14, 7, .84F, .73F, .29);

        private final int health, armor;
        public final float width, height;
        private final double speed;

        Form(int health, int armor, float width, float height, double speed) {
            this.health = health;
            this.armor = armor;
            this.width = width;
            this.height = height;
            this.speed = speed;
        }

        public AttributeSupplier.Builder attributes() {
            return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, health).add(Attributes.ARMOR, armor)
                    .add(Attributes.MOVEMENT_SPEED, speed).add(Attributes.FOLLOW_RANGE, 23)
                    .add(Attributes.ATTACK_DAMAGE, this == Q ? 10 : this == X ? 12 : 0);
        }
    }

    private static final EntityDataAccessor<Byte> POSE = SynchedEntityData.defineId(FairyValleyLetter.class, EntityDataSerializers.BYTE);
    private static final byte IDLE = 0, WINDUP = 1, STRIKE = 2, CONVERTING = 3;
    private static final int SPLIT_DELAY = 20, RETURN_DELAY = 10;
    private static final DustParticleOptions GEL = new DustParticleOptions(new Vector3f(.30F, .91F, .64F), 1.05F);
    private static final List<Form> SPLIT_FORMS = List.of(Form.Q, Form.X, Form.Q);
    private static final List<Form> RETURN_FORMS = List.of(Form.QXQ);
    private final Form form;
    private boolean hostile;
    private int phaseTicks;

    public FairyValleyLetter(EntityType<? extends FairyValleyLetter> type, Level level, Form form) {
        super(type, level);
        this.form = form;
        xpReward = form == Form.QXQ ? 3 : 1;
    }

    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(POSE, IDLE);
    }

    public Form form() { return form; }
    public boolean hostile() { return hostile; }
    public boolean windingUp() { return entityData.get(POSE) == WINDUP; }
    public boolean striking() { return entityData.get(POSE) == STRIKE; }
    public boolean converting() { return entityData.get(POSE) == CONVERTING; }
    @Override public AABB getBoundingBoxForCulling() { return getBoundingBox().inflate(.25, .2, .25); }

    @Override protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new AttackGoal());
        var stroll = new WaterAvoidingRandomStrollGoal(this, .94) {
            @Override public boolean canUse() { return !converting() && super.canUse(); }
        };
        stroll.setInterval(19);
        goalSelector.addGoal(4, stroll);
        goalSelector.addGoal(5, new LookAtPlayerGoal(this, Player.class, 5));
        targetSelector.addGoal(1, new NearestAttackableTargetGoal<>(this, Player.class, 8, true, false, this::validTarget));
    }

    @Override public void onAddedToLevel() {
        super.onAddedToLevel();
        if (isAlive() && level() instanceof ServerLevel server && DigitalDimension.LEVEL.equals(server.dimension())) {
            FairyValleyLetterPopulation.get(server).track(getUUID(), region());
        }
    }

    @Override public void onRemovedFromLevel() {
        super.onRemovedFromLevel();
        if (getRemovalReason() != RemovalReason.UNLOADED_TO_CHUNK && level() instanceof ServerLevel server
                && DigitalDimension.LEVEL.equals(server.dimension())) {
            FairyValleyLetterPopulation.get(server).forget(getUUID());
        }
    }

    @Override public void tick() {
        if (isAlive() && level() instanceof ServerLevel server && updatePhase(server)) return;
        super.tick();
    }

    private long region() { return FairyValleyLayout.region(getBlockX(), getBlockZ()); }

    private boolean updatePhase(ServerLevel server) {
        boolean inside = FairySpiderTank.inValley(server, blockPosition());
        long region = region();
        if (DigitalDimension.LEVEL.equals(server.dimension())) FairyValleyLetterPopulation.get(server).track(getUUID(), region);
        boolean dark = inside && FairyValleyPhases.get(server).unveiled(region);
        hostile = dark && form != Form.QXQ && server.getDifficulty() != Difficulty.PEACEFUL;
        if (getTarget() != null && !validTarget(getTarget())) {
            setTarget(null);
            getNavigation().stop();
        }
        boolean needsChange = inside && (dark == (form == Form.QXQ));
        if (!needsChange) {
            phaseTicks = 0;
            if (converting()) entityData.set(POSE, IDLE);
            return false;
        }

        getNavigation().stop();
        entityData.set(POSE, CONVERTING);
        if (phaseTicks == 0) playSound(SoundEvents.SLIME_SQUISH, .70F, dark ? .68F : 1.32F);
        int delay = form == Form.QXQ ? SPLIT_DELAY : RETURN_DELAY;
        if (++phaseTicks < delay || !onGround()) return false;
        if (form == Form.QXQ && FairyValleyLetterPopulation.get(server).count(region) + 2 > FairyValleyLetterPopulation.LIMIT) {
            phaseTicks = delay - 12;
            return false;
        }
        if (replace(server, form == Form.QXQ ? SPLIT_FORMS : RETURN_FORMS, dark)) return true;
        phaseTicks = delay - 8;
        return false;
    }

    private boolean replace(ServerLevel server, List<Form> replacements, boolean dark) {
        var children = new ArrayList<FairyValleyLetter>();
        for (Form next : replacements) {
            Vec3 feet = findSpace(server, next, children);
            if (feet == null) return false;
            FairyValleyLetter child = switch (next) {
                case QXQ -> ModEntities.FAIRY_QXQ.get().create(server);
                case Q -> ModEntities.FAIRY_LETTER_Q.get().create(server);
                case X -> ModEntities.FAIRY_LETTER_X.get().create(server);
            };
            if (child == null) return false;
            child.moveTo(feet.x, feet.y, feet.z, getYRot() + (children.size() - 1) * 35, 0);
            child.setHealth(child.getMaxHealth() * getHealth() / getMaxHealth());
            if (hasCustomName()) child.setCustomName(getCustomName());
            if (isPersistenceRequired()) child.setPersistenceRequired();
            children.add(child);
        }
        var added = new ArrayList<FairyValleyLetter>();
        for (var child : children) {
            if (!server.addFreshEntity(child)) {
                added.forEach(FairyValleyLetter::discard);
                return false;
            }
            added.add(child);
        }
        server.sendParticles(dark ? ParticleTypes.SQUID_INK : GEL, getX(), getY() + .45, getZ(), 14, .38, .15, .23, .035);
        playSound(SoundEvents.SLIME_JUMP, .82F, dark ? .65F : 1.35F);
        discard();
        return true;
    }

    private Vec3 findSpace(ServerLevel server, Form next, List<FairyValleyLetter> placed) {
        var origin = blockPosition();
        for (BlockPos column : BlockPos.spiralAround(origin, 4, Direction.EAST, Direction.SOUTH)) {
            for (int heightOffset : new int[]{0, 1, -1, 2, -2}) {
                BlockPos feet = column.above(heightOffset);
                if (FairyValleyLayout.region(feet.getX(), feet.getZ()) != region()) continue;
                Vec3 point = Vec3.atBottomCenterOf(feet);
                AABB bounds = bounds(next, point);
                if (placed.stream().anyMatch(other -> other.getBoundingBox().intersects(bounds))) continue;
                if (canStand(server, feet, next, this)) return point;
            }
        }
        return null;
    }

    private static AABB bounds(Form form, Vec3 point) {
        return AABB.ofSize(point.add(0, form.height / 2, 0), form.width, form.height, form.width);
    }

    public static boolean canStand(ServerLevel level, BlockPos feet, Form form, Entity except) {
        if (!level.hasChunkAt(feet.getX(), feet.getZ()) || !level.areEntitiesLoaded(ChunkPos.asLong(feet))
                || !FairySpiderTank.inValley(level, feet)) return false;
        var below = feet.below();
        if (!level.getBlockState(below).isFaceSturdy(level, below, Direction.UP)) return false;
        AABB box = bounds(form, Vec3.atBottomCenterOf(feet));
        return level.getWorldBorder().isWithinBounds(box)
                && level.hasChunksAt(Mth.floor(box.minX), Mth.floor(box.minZ), Mth.floor(box.maxX), Mth.floor(box.maxZ))
                && !level.containsAnyLiquid(box) && level.noCollision(except, box)
                && level.getEntitiesOfClass(LivingEntity.class, box, other -> other != except && other.isAlive()).isEmpty();
    }

    private boolean validTarget(LivingEntity enemy) {
        return hostile && enemy instanceof Player player && player.level() == level() && player.isAlive()
                && !player.isCreative() && !player.isSpectator() && FairySpiderTank.inValley(level(), player.blockPosition())
                && region() == FairyValleyLayout.region(player.getBlockX(), player.getBlockZ());
    }

    @Override public boolean doHurtTarget(Entity enemy) {
        if (!(enemy instanceof Player player) || !validTarget(player)) return false;
        return FairyValleyTank.hurtPlayer(player, damageSources().mobAttack(this),
                form == Form.Q ? 14 : 18, form == Form.Q ? 10 : 12, 5);
    }

    private final class AttackGoal extends Goal {
        private int windup, recovery, airborne, pursue;
        private Vec3 launchDirection = Vec3.ZERO;
        private boolean hit;

        AttackGoal() { setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK, Flag.JUMP)); }

        @Override public boolean canUse() { return getTarget() != null && validTarget(getTarget()); }
        @Override public boolean canContinueToUse() { return canUse(); }
        @Override public boolean requiresUpdateEveryTick() { return true; }

        @Override public void stop() {
            windup = recovery = airborne = pursue = 0;
            if (!converting()) entityData.set(POSE, IDLE);
            getNavigation().stop();
        }

        @Override public void tick() {
            if (!(getTarget() instanceof Player player) || !validTarget(player)) return;
            if (airborne > 0) {
                if (!hit && getBoundingBox().inflate(.18).intersects(player.getBoundingBox()) && hasLineOfSight(player)) {
                    hit = true;
                    doHurtTarget(player);
                }
                if (--airborne == 0 || airborne < 12 && onGround()) finishStrike(26);
                return;
            }
            if (windup > 0) {
                if (--windup == 0) strike(player);
                return;
            }
            if (recovery > 0) {
                if (--recovery == 18) entityData.set(POSE, IDLE);
                return;
            }
            getLookControl().setLookAt(player, 30F, 20F);
            double reach = form == Form.Q ? 1.42 : 3.4;
            if (onGround() && distanceToSqr(player) <= reach * reach && hasLineOfSight(player)) {
                getNavigation().stop();
                Vec3 toward = player.position().subtract(position());
                launchDirection = new Vec3(toward.x, 0, toward.z).normalize();
                float aim = (float) (Math.atan2(-launchDirection.x, launchDirection.z) * Mth.RAD_TO_DEG);
                setYRot(aim);
                setYHeadRot(aim);
                setYBodyRot(aim);
                setDeltaMovement(0, getDeltaMovement().y, 0);
                windup = form == Form.Q ? 8 : 12;
                entityData.set(POSE, WINDUP);
                playSound(form == Form.Q ? SoundEvents.SLIME_SQUISH : SoundEvents.SPIDER_AMBIENT, .62F, .76F);
            } else if (pursue-- <= 0) {
                getNavigation().moveTo(player, form == Form.Q ? 1.04 : 1.13);
                pursue = 5;
            }
        }

        private void strike(Player player) {
            entityData.set(POSE, STRIKE);
            if (form == Form.Q) {
                if (distanceToSqr(player) <= 1.66 * 1.66 && hasLineOfSight(player)) doHurtTarget(player);
                finishStrike(23);
            } else {
                double speed = distanceToSqr(player) < 1 ? .29 : .52;
                setDeltaMovement(launchDirection.x * speed, .33, launchDirection.z * speed);
                airborne = 15;
                hit = false;
            }
        }

        private void finishStrike(int ticks) {
            airborne = 0;
            recovery = ticks;
        }
    }
}
