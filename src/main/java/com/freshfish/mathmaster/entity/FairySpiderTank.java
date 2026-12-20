package com.freshfish.mathmaster.entity;

import com.freshfish.mathmaster.dimension.DigitalDimension;
import com.freshfish.mathmaster.dimension.FairyValleyPhases;
import com.freshfish.mathmaster.worldgen.FairyValleyLayout;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceKey;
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
import net.minecraft.world.entity.ai.goal.LeapAtTargetGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

public final class FairySpiderTank extends PathfinderMob {
    public static final float WIDTH = 1.8F, HEIGHT = 1.15F;
    public static final double BORE_Y = .7995, MUZZLE_Z = .9425;
    private static final int LASER_RANGE = 7, CHARGE_TICKS = 10;
    private static final DustParticleOptions LASER = new DustParticleOptions(new Vector3f(1F, .20F, .23F), .8F);
    private static final EntityDataAccessor<Boolean> DARK = SynchedEntityData.defineId(FairySpiderTank.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> POUNCING = SynchedEntityData.defineId(FairySpiderTank.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Float> TURRET = SynchedEntityData.defineId(FairySpiderTank.class, EntityDataSerializers.FLOAT);
    private int laserDelay, chargeTicks;
    private float laserYaw, oldVisualYaw, visualYaw;
    private boolean aiming, pounceHit;

    public FairySpiderTank(EntityType<? extends FairySpiderTank> type, Level level) {
        super(type, level);
        xpReward = 2;
        laserDelay = 32 + random.nextInt(43);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 20).add(Attributes.ARMOR, 12)
                .add(Attributes.ATTACK_DAMAGE, 4).add(Attributes.MOVEMENT_SPEED, .245)
                .add(Attributes.FOLLOW_RANGE, 20);
    }

    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DARK, false).define(POUNCING, false).define(TURRET, 0F);
    }

    public boolean darkLook() { return entityData.get(DARK); }

    private boolean onBackSide(ServerLevel server) {
        return inValley(server, blockPosition()) && FairyValleyPhases.get(server).unveiled(
                FairyValleyLayout.region(getBlockX(), getBlockZ()));
    }

    @Override protected ResourceKey<LootTable> getDefaultLootTable() {
        var normal = super.getDefaultLootTable();
        return level() instanceof ServerLevel level && onBackSide(level)
                ? ResourceKey.create(Registries.LOOT_TABLE, normal.location().withSuffix("_reverse")) : normal;
    }

    public boolean pouncing() { return entityData.get(POUNCING); }
    public float visualTurretYaw(float partialTick) { return Mth.rotLerp(partialTick, oldVisualYaw, visualYaw); }
    @Override public AABB getBoundingBoxForCulling() { return getBoundingBox().inflate(.45, .2, .45); }

    @Override protected void registerGoals() {
        goalSelector.addGoal(1, new FloatGoal(this));
        goalSelector.addGoal(2, new SpiderLeap());
        goalSelector.addGoal(3, new MeleeAttackGoal(this, 1.15, true));
        goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, .8));
        goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 7));
        goalSelector.addGoal(7, new RandomLookAroundGoal(this));
        targetSelector.addGoal(1, new NearestAttackableTargetGoal<>(this, Player.class, 6, true, false, this::validTarget));
    }

    public static boolean inValley(Level level, BlockPos pos) {
        return DigitalDimension.LEVEL.equals(level.dimension()) && pos.getY() >= 88
                && level.getBiome(pos).is(FairyValleyLayout.BIOME);
    }

    private boolean validTarget(LivingEntity entity) {
        return darkLook() && level().getDifficulty() != Difficulty.PEACEFUL && entity instanceof Player player
                && player.isAlive() && !player.isCreative() && !player.isSpectator() && player.level() == level()
                && inValley(level(), player.blockPosition()) && FairyValleyLayout.region(getBlockX(), getBlockZ())
                == FairyValleyLayout.region(player.getBlockX(), player.getBlockZ());
    }

    @Override public void tick() {
        if (level() instanceof ServerLevel server) {
            entityData.set(DARK, onBackSide(server));
            if (getTarget() != null && !validTarget(getTarget())) {
                setTarget(null);
                getNavigation().stop();
            }
        }
        super.tick();
        if (level().isClientSide) {
            oldVisualYaw = visualYaw;
            visualYaw = Mth.approachDegrees(visualYaw, entityData.get(TURRET), 24F);
        } else if (isAlive() && pouncing() && !pounceHit && getTarget() instanceof Player player
                && getBoundingBox().inflate(.12).intersects(player.getBoundingBox()) && hasLineOfSight(player)) {
            pounceHit = doHurtTarget(player);
        }
    }

    @Override public boolean doHurtTarget(Entity entity) {
        return entity instanceof LivingEntity living && validTarget(living) && super.doHurtTarget(entity);
    }

    @Override protected void customServerAiStep() {
        if (!(level() instanceof ServerLevel level)) return;
        if (getTarget() == null || !validTarget(getTarget())) {
            if (aiming) laserDelay = 25 + random.nextInt(25);
            aiming = false;
            chargeTicks = 0;
            turnTurret(yBodyRot);
            return;
        }
        if (!aiming) {
            turnTurret(yBodyRot);
            if (laserDelay > 0) { laserDelay--; return; }
            if (distanceToSqr(getTarget()) > 11 * 11) return;
            if (!level.getEntitiesOfClass(FairySpiderTank.class, getBoundingBox().inflate(9),
                    other -> other != this && other.isAlive() && other.aiming).isEmpty()) {
                laserDelay = 8 + random.nextInt(9);
                return;
            }
            laserYaw = random.nextFloat() * 360F - 180F;
            aiming = true;
        }
        turnTurret(laserYaw);
        if (Math.abs(Mth.wrapDegrees(entityData.get(TURRET) - laserYaw)) > .1F) return;
        if (chargeTicks++ == 0) playSound(SoundEvents.AMETHYST_BLOCK_CHIME, .75F, .75F);
        Vec3 direction = Vec3.directionFromRotation(0, laserYaw);
        Vec3 muzzle = position().add(0, BORE_Y, 0).add(direction.scale(MUZZLE_Z));
        level.sendParticles(LASER, muzzle.x, muzzle.y, muzzle.z, 2, .045, .045, .045, 0);
        if (chargeTicks < CHARGE_TICKS) return;
        fireLaser(level, muzzle, direction);
        aiming = false;
        chargeTicks = 0;
        laserDelay = 55 + random.nextInt(41);
    }

    private void turnTurret(float yaw) {
        entityData.set(TURRET, Mth.wrapDegrees(Mth.approachDegrees(entityData.get(TURRET), yaw, 16F)));
    }

    private void fireLaser(ServerLevel level, Vec3 muzzle, Vec3 direction) {
        Vec3 end = muzzle.add(direction.scale(LASER_RANGE));
        Vec3 block = level.clip(new ClipContext(position().add(0, BORE_Y, 0), end,
                ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this)).getLocation();
        double reach = Math.max(0, block.subtract(muzzle).dot(direction));
        Player hit = null;
        var corridor = new AABB(muzzle, muzzle.add(direction.scale(reach))).inflate(.12);
        for (var player : level.getEntitiesOfClass(Player.class, corridor, this::validTarget)) {
            AABB hitbox = player.getBoundingBox().inflate(.12);
            var point = hitbox.contains(muzzle) ? muzzle : hitbox.clip(muzzle, muzzle.add(direction.scale(reach))).orElse(null);
            if (point == null || muzzle.distanceTo(point) >= reach) continue;
            reach = muzzle.distanceTo(point);
            hit = player;
        }
        if (hit != null) FairyValleyTank.hurtPlayer(hit, damageSources().mobAttack(this), 7, 5, 3);
        for (double distance = 0; distance < reach; distance += .26) {
            Vec3 spark = muzzle.add(direction.scale(distance));
            level.sendParticles(LASER, spark.x, spark.y, spark.z, 1, .015, .015, .015, 0);
        }
        Vec3 impact = muzzle.add(direction.scale(reach));
        level.sendParticles(ParticleTypes.ELECTRIC_SPARK, impact.x, impact.y, impact.z, 5, .07, .07, .07, .035);
        playSound(SoundEvents.BEACON_ACTIVATE, .65F, 1.65F);
    }

    private final class SpiderLeap extends LeapAtTargetGoal {
        SpiderLeap() { super(FairySpiderTank.this, .38F); }

        @Override public boolean canUse() {
            return getTarget() != null && validTarget(getTarget()) && super.canUse();
        }

        @Override public void start() {
            super.start();
            entityData.set(POUNCING, true);
            pounceHit = false;
            playSound(SoundEvents.IRON_GOLEM_STEP, .45F, 1.35F);
        }

        @Override public void stop() {
            super.stop();
            entityData.set(POUNCING, false);
        }
    }
}
