package com.freshfish.mathmaster.entity;

import com.freshfish.mathmaster.MathMaster;
import com.freshfish.mathmaster.network.FourDialoguePayload;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.util.LandRandomPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForgeMod;
import net.neoforged.neoforge.common.damagesource.DamageContainer;
import net.neoforged.neoforge.fluids.FluidType;

/** Placeable Digit Four with ambient movement and first-form combat. */
public final class FourEntity extends PathfinderMob {
    public static final float WIDTH = .9F;
    public static final float HEIGHT = 3F;
    public static final int SUMMON_VISUAL_TICKS = 12;

    private static final EntityDataAccessor<Boolean> RESTING =
            SynchedEntityData.defineId(FourEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> ARMED_FORM =
            SynchedEntityData.defineId(FourEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Integer> RAILGUN_FRAME =
            SynchedEntityData.defineId(FourEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<CompoundTag> RAILGUN_PATH =
            SynchedEntityData.defineId(FourEntity.class, EntityDataSerializers.COMPOUND_TAG);
    private static final EntityDataAccessor<Integer> DUEL_MOTION =
            SynchedEntityData.defineId(FourEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> SUMMON_FRAME =
            SynchedEntityData.defineId(FourEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<CompoundTag> SUMMON_VISUAL =
            SynchedEntityData.defineId(FourEntity.class, EntityDataSerializers.COMPOUND_TAG);
    private static final EntityDataAccessor<Integer> AERIAL_FRAME =
            SynchedEntityData.defineId(FourEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> PORTAL_FRAME =
            SynchedEntityData.defineId(FourEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<CompoundTag> PORTAL_AIM =
            SynchedEntityData.defineId(FourEntity.class, EntityDataSerializers.COMPOUND_TAG);
    private static final EntityDataAccessor<Float> PORTAL_YAW =
            SynchedEntityData.defineId(FourEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> PORTAL_PITCH =
            SynchedEntityData.defineId(FourEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Integer> PLASMA_FRAME =
            SynchedEntityData.defineId(FourEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> PLASMA_SHATTER_SIZE =
            SynchedEntityData.defineId(FourEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Integer> SOUL_PALM_FRAME =
            SynchedEntityData.defineId(FourEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> CLAW_FRAME =
            SynchedEntityData.defineId(FourEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> CLAW_TARGET =
            SynchedEntityData.defineId(FourEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> CLAW_YAW =
            SynchedEntityData.defineId(FourEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Integer> TRANSFORMATION_FRAME =
            SynchedEntityData.defineId(FourEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> TRIDENT_FRAME =
            SynchedEntityData.defineId(FourEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> TRIDENT_YAW =
            SynchedEntityData.defineId(FourEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Integer> TRIDENT_WAVE_AGE =
            SynchedEntityData.defineId(FourEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<CompoundTag> TRIDENT_WAVE =
            SynchedEntityData.defineId(FourEntity.class, EntityDataSerializers.COMPOUND_TAG);
    private static final EntityDataAccessor<Integer> THRUST_FRAME =
            SynchedEntityData.defineId(FourEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> THRUST_YAW =
            SynchedEntityData.defineId(FourEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> THRUST_ROUTE =
            SynchedEntityData.defineId(FourEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> THRUST_TRAVELED =
            SynchedEntityData.defineId(FourEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Integer> TEMPEST_FRAME =
            SynchedEntityData.defineId(FourEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<CompoundTag> TEMPEST_CENTER =
            SynchedEntityData.defineId(FourEntity.class, EntityDataSerializers.COMPOUND_TAG);
    private static final EntityDataAccessor<CompoundTag> TEMPEST_BATCHES =
            SynchedEntityData.defineId(FourEntity.class, EntityDataSerializers.COMPOUND_TAG);
    private static final EntityDataAccessor<Integer> VOLLEY_FRAME =
            SynchedEntityData.defineId(FourEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<CompoundTag> VOLLEY_SHOTS =
            SynchedEntityData.defineId(FourEntity.class, EntityDataSerializers.COMPOUND_TAG);
    private static final EntityDataAccessor<Integer> PARRY_FRAME =
            SynchedEntityData.defineId(FourEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<CompoundTag> SWAP_VISUAL =
            SynchedEntityData.defineId(FourEntity.class, EntityDataSerializers.COMPOUND_TAG);
    private static final EntityDataAccessor<Integer> SLAM_FRAME =
            SynchedEntityData.defineId(FourEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<CompoundTag> SLAM_SITE =
            SynchedEntityData.defineId(FourEntity.class, EntityDataSerializers.COMPOUND_TAG);
    private static final EntityDataAccessor<Integer> DISC_CAST =
            SynchedEntityData.defineId(FourEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<CompoundTag> DISCS =
            SynchedEntityData.defineId(FourEntity.class, EntityDataSerializers.COMPOUND_TAG);
    private static final EntityDataAccessor<Boolean> HALL_WAITING =
            SynchedEntityData.defineId(FourEntity.class, EntityDataSerializers.BOOLEAN);
    private static final String IDLE_ANCHOR_TAG = "MathMasterIdleAnchor";
    private static final String ARMED_FORM_TAG = "MathMasterArmedForm";
    private static final String AERIAL_IN_FLIGHT_TAG = "MathMasterAerialInFlight";
    private static final String ARMOR_UPDATED_TAG = "MathMasterArmorUpdated";
    private static final double IDLE_RADIUS_SQUARED = 36;
    private static final double KNOCKBACK_RESISTANCE = .9D;
    private static final double MAX_HEALTH = 400D;
    private static final double ARMOR = 30D;
    private static final double BOSS_BAR_RANGE = 32;
    private static final int FIRST_RECOVERY_TICK = 30 * 20 + 1;
    private static final AttributeModifier IDLE_PACE = new AttributeModifier(
            ResourceLocation.fromNamespaceAndPath(MathMaster.MODID, "four_idle_pace"),
            .16D, AttributeModifier.Operation.ADD_VALUE);
    private static final AttributeModifier CHASE_PACE = new AttributeModifier(
            ResourceLocation.fromNamespaceAndPath(MathMaster.MODID, "four_chase_pace"),
            .22D, AttributeModifier.Operation.ADD_VALUE);

    private enum IdleActivity { WAITING, STROLLING, RESTING }

    private BlockPos idleAnchor;
    private IdleActivity idleActivity = IdleActivity.WAITING;
    private int activityTicks = 36;
    private boolean hasStrolled;
    private final FourMotion motion = new FourMotion();
    private final FourRailgun railgun = new FourRailgun(this);
    private final FourAerial aerial = new FourAerial(this, railgun);
    private final FourDuel duel = new FourDuel(this, railgun);
    private final FourTransformation transformation = new FourTransformation(this, duel);
    private final FourHallChallenge hallChallenge = new FourHallChallenge(this);
    private final BossCombat combat = new BossCombat(FIRST_RECOVERY_TICK);
    private final ServerBossEvent bossBar = new ServerBossEvent(getDisplayName(),
            BossEvent.BossBarColor.PINK, BossEvent.BossBarOverlay.PROGRESS) {
        @Override public UUID getId() { return FourEntity.this.getUUID(); }
    };
    private final Set<ServerPlayer> barTrackers = new HashSet<>();
    private boolean resolvingHit;
    private boolean readingSave;
    private float previousRestProgress;
    private float restProgress;
    private CompoundTag cachedPortalData;
    private List<FourPortal.View> cachedPortalGates = List.of();
    private CompoundTag cachedRailgunData;
    private List<Vec3> cachedRailgunPath = List.of();
    private CompoundTag cachedTridentData;
    private FourTrident.Wave cachedTridentWave;
    private CompoundTag cachedTempestBatches;
    private List<FourTempest.Batch> tempestVisual = List.of();
    private CompoundTag cachedVolleyShots;
    private List<FourVolley.View> volleyVisual = List.of();
    private CompoundTag cachedDiscs;
    private List<FourDisc.View> discVisuals = List.of();

    public FourEntity(EntityType<? extends FourEntity> type, Level level) {
        super(type, level);
        setPersistenceRequired();
        xpReward = 0;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return PathfinderMob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, MAX_HEALTH)
                .add(Attributes.MOVEMENT_SPEED, 0D)
                .add(Attributes.FOLLOW_RANGE, 32D)
                .add(Attributes.ARMOR, ARMOR)
                .add(Attributes.KNOCKBACK_RESISTANCE, KNOCKBACK_RESISTANCE);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(RESTING, false);
        builder.define(ARMED_FORM, false);
        builder.define(RAILGUN_FRAME, 0);
        builder.define(RAILGUN_PATH, new CompoundTag());
        builder.define(DUEL_MOTION, FourDuel.INACTIVE);
        builder.define(SUMMON_FRAME, 0);
        builder.define(SUMMON_VISUAL, new CompoundTag());
        builder.define(AERIAL_FRAME, 0);
        builder.define(PORTAL_FRAME, 0);
        builder.define(PORTAL_AIM, new CompoundTag());
        builder.define(PORTAL_YAW, 0F);
        builder.define(PORTAL_PITCH, 0F);
        builder.define(PLASMA_FRAME, 0);
        builder.define(PLASMA_SHATTER_SIZE, .5F);
        builder.define(SOUL_PALM_FRAME, 0);
        builder.define(CLAW_FRAME, 0);
        builder.define(CLAW_TARGET, 0);
        builder.define(CLAW_YAW, 0F);
        builder.define(TRANSFORMATION_FRAME, 0);
        builder.define(TRIDENT_FRAME, 0);
        builder.define(TRIDENT_YAW, 0F);
        builder.define(TRIDENT_WAVE_AGE, -1);
        builder.define(TRIDENT_WAVE, new CompoundTag());
        builder.define(THRUST_FRAME, 0);
        builder.define(THRUST_YAW, 0F);
        builder.define(THRUST_ROUTE, 0F);
        builder.define(THRUST_TRAVELED, 0F);
        builder.define(TEMPEST_FRAME, 0);
        builder.define(TEMPEST_CENTER, new CompoundTag());
        builder.define(TEMPEST_BATCHES, new CompoundTag());
        builder.define(VOLLEY_FRAME, 0);
        builder.define(VOLLEY_SHOTS, new CompoundTag());
        builder.define(PARRY_FRAME, 0);
        builder.define(SWAP_VISUAL, new CompoundTag());
        builder.define(SLAM_FRAME, 0);
        builder.define(SLAM_SITE, new CompoundTag());
        builder.define(DISC_CAST, 0);
        builder.define(DISCS, new CompoundTag());
        builder.define(HALL_WAITING, false);
    }

    FourHallChallenge hallChallenge() { return hallChallenge; }

    public boolean awaitsHallChallenge() { return entityData.get(HALL_WAITING); }

    void setAwaitingHallChallenge(boolean waiting) {
        entityData.set(HALL_WAITING, waiting);
        setNoAi(waiting);
        setNoGravity(waiting);
        if (waiting) {
            setTarget(null);
            setDeltaMovement(Vec3.ZERO);
        }
    }

    public void handleHallDialogue(ServerPlayer player, FourDialoguePayload.Select selection) {
        hallChallenge.select(player, selection);
    }

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (!awaitsHallChallenge() || !isAlive()) return super.mobInteract(player, hand);
        if (player instanceof ServerPlayer serverPlayer) hallChallenge.open(serverPlayer);
        return InteractionResult.sidedSuccess(level().isClientSide);
    }

    @Override public boolean canBeLeashed() { return !awaitsHallChallenge() && super.canBeLeashed(); }

    @Override public boolean isInvulnerableTo(DamageSource source) {
        return awaitsHallChallenge() || super.isInvulnerableTo(source);
    }

    public boolean isResting() {
        return entityData.get(RESTING);
    }

    public boolean isArmedForm() {
        return entityData.get(ARMED_FORM);
    }

    // One extra recovery tick in every five while the first form is under pressure.
    int attackCooldownStep() {
        float max = getMaxHealth();
        float health = getHealth();
        return !isArmedForm() && health >= max * .5F && health <= max * .75F && tickCount % 5 == 0 ? 2 : 1;
    }

    @Override
    public void setHealth(float health) {
        super.setHealth(health);
        if (hallChallenge != null && !readingSave && getHealth() >= getMaxHealth()) hallChallenge.fullRecovery();
        if (!level().isClientSide && !resolvingHit && !readingSave) tryTransformation(null);
    }

    private void tryTransformation(LivingEntity attacker) {
        if (transformation != null && isAlive() && !awaitsHallChallenge() && !isArmedForm() && !isChangingForm()
                && getHealth() < getMaxHealth() * .5F) {
            transformation.start(attacker);
        }
    }

    public int transformationStage() { return entityData.get(TRANSFORMATION_FRAME) / FourTransformation.STRIDE; }

    public int transformationAge() { return entityData.get(TRANSFORMATION_FRAME) % FourTransformation.STRIDE; }

    public boolean isChangingForm() { return transformationStage() != 0; }

    public boolean isFighting() {
        return isAlive() && !isRemoved() && (duelMotion() != FourDuel.INACTIVE || isChangingForm());
    }

    void setTransformationFrame(int value) { entityData.set(TRANSFORMATION_FRAME, value); }

    public int tridentFrame() { return entityData.get(TRIDENT_FRAME); }

    public int thrustFrame() { return entityData.get(THRUST_FRAME); }

    public int slamStage() { return (entityData.get(SLAM_FRAME) & ~FourSlam.QUICK_FLAG) / FourSlam.STRIDE; }

    public int slamFrame() { return entityData.get(SLAM_FRAME) % FourSlam.STRIDE; }

    public boolean slamQuick() { return (entityData.get(SLAM_FRAME) & FourSlam.QUICK_FLAG) != 0; }

    void setSlamFrame(int frame) { entityData.set(SLAM_FRAME, frame); }

    public Vec3 slamSite() {
        var data = entityData.get(SLAM_SITE);
        return data.isEmpty() ? null : new Vec3(data.getDouble("X"), data.getDouble("Y"), data.getDouble("Z"));
    }

    void setSlamSite(Vec3 site) {
        var data = new CompoundTag();
        if (site != null) {
            data.putDouble("X", site.x);
            data.putDouble("Y", site.y);
            data.putDouble("Z", site.z);
        }
        entityData.set(SLAM_SITE, data);
    }

    public int tempestStage() { return entityData.get(TEMPEST_FRAME) / FourTempest.STRIDE; }

    public int volleyFrame() { return entityData.get(VOLLEY_FRAME) >> 5; }

    public int discFrame() { return entityData.get(DISC_CAST) >> 2; }

    public int discSide() { return (entityData.get(DISC_CAST) & 1) == 0 ? -1 : 1; }

    public boolean discDouble() { return (entityData.get(DISC_CAST) & 2) != 0; }

    void setDiscCast(int frame) { entityData.set(DISC_CAST, frame); }

    void setDiscs(List<FourDisc.View> discs) {
        var rows = new ListTag();
        for (var disc : discs) {
            var entry = packPoints(List.of(disc.origin()));
            entry.putFloat("Yaw", disc.yaw());
            entry.putByte("Side", (byte) disc.side());
            entry.putLong("At", disc.released());
            rows.add(entry);
        }
        var tag = new CompoundTag();
        tag.put("Discs", rows);
        entityData.set(DISCS, tag);
    }

    public List<FourDisc.View> discs() {
        var tag = entityData.get(DISCS);
        if (tag != cachedDiscs) {
            var rows = tag.getList("Discs", Tag.TAG_COMPOUND);
            var discs = new ArrayList<FourDisc.View>(rows.size());
            for (int i = 0; i < rows.size(); i++) {
                var entry = rows.getCompound(i);
                var points = unpackPoints(entry);
                if (!points.isEmpty()) discs.add(new FourDisc.View(points.getFirst(), entry.getFloat("Yaw"),
                        entry.getByte("Side"), entry.getLong("At")));
            }
            cachedDiscs = tag;
            discVisuals = List.copyOf(discs);
        }
        return discVisuals;
    }

    public int volleyCount() { return entityData.get(VOLLEY_FRAME) & 31; }

    void setVolleyFrame(int frame, int count) { entityData.set(VOLLEY_FRAME, (frame << 5) | count); }

    public int parryStage() { return entityData.get(PARRY_FRAME) / FourParry.STRIDE; }

    public int parryFrame() { return entityData.get(PARRY_FRAME) % FourParry.STRIDE; }

    void setParryFrame(int frame) { entityData.set(PARRY_FRAME, frame); }

    void setVolleyShots(List<FourVolley.View> shots) {
        var tag = new CompoundTag();
        var list = new ListTag();
        for (var shot : shots) {
            var entry = packPoints(List.of(shot.origin(), shot.direction()));
            entry.putInt("At", shot.fire());
            entry.putFloat("Limit", shot.limit());
            list.add(entry);
        }
        tag.put("Shots", list);
        entityData.set(VOLLEY_SHOTS, tag);
    }

    public List<FourVolley.View> volleyShots() {
        var tag = entityData.get(VOLLEY_SHOTS);
        if (tag != cachedVolleyShots) {
            var list = tag.getList("Shots", Tag.TAG_COMPOUND);
            var shots = new ArrayList<FourVolley.View>(list.size());
            for (int i = 0; i < list.size(); i++) {
                var entry = list.getCompound(i);
                var points = unpackPoints(entry);
                if (points.size() == 2) shots.add(new FourVolley.View(
                        entry.getInt("At"), points.getFirst(), points.getLast(), entry.getFloat("Limit")));
            }
            cachedVolleyShots = tag;
            volleyVisual = List.copyOf(shots);
        }
        return volleyVisual;
    }

    public int tempestFrame() { return entityData.get(TEMPEST_FRAME) % FourTempest.STRIDE; }

    public Vec3 tempestCenter() {
        var tag = entityData.get(TEMPEST_CENTER);
        return new Vec3(tag.getDouble("X"), tag.getDouble("Y"), tag.getDouble("Z"));
    }

    public float tempestHeading() { return entityData.get(TEMPEST_CENTER).getFloat("Yaw"); }

    void setTempestCenter(Vec3 origin, float yaw) {
        var tag = new CompoundTag();
        tag.putDouble("X", origin.x);
        tag.putDouble("Y", origin.y);
        tag.putDouble("Z", origin.z);
        tag.putFloat("Yaw", yaw);
        entityData.set(TEMPEST_CENTER, tag);
    }

    void setTempestFrame(int frame) { entityData.set(TEMPEST_FRAME, frame); }

    void setTempestBatches(List<FourTempest.Batch> batches) {
        var tag = new CompoundTag();
        var list = new ListTag();
        for (var batch : batches) {
            var entry = packPoints(batch.sites());
            entry.putInt("At", batch.strikeAt());
            list.add(entry);
        }
        tag.put("Batches", list);
        entityData.set(TEMPEST_BATCHES, tag);
    }

    public List<FourTempest.Batch> tempestBatches() {
        var tag = entityData.get(TEMPEST_BATCHES);
        if (tag != cachedTempestBatches) {
            var list = tag.getList("Batches", Tag.TAG_COMPOUND);
            var batches = new ArrayList<FourTempest.Batch>(list.size());
            for (int i = 0; i < list.size(); i++) {
                var entry = list.getCompound(i);
                batches.add(new FourTempest.Batch(entry.getInt("At"), List.copyOf(unpackPoints(entry))));
            }
            cachedTempestBatches = tag;
            tempestVisual = List.copyOf(batches);
        }
        return tempestVisual;
    }

    public float thrustYaw() { return entityData.get(THRUST_YAW); }

    public float thrustRoute() { return entityData.get(THRUST_ROUTE); }

    public float thrustTraveled() { return entityData.get(THRUST_TRAVELED); }

    void setThrust(int frame, float yaw, float route, float traveled) {
        entityData.set(THRUST_YAW, yaw);
        entityData.set(THRUST_ROUTE, route);
        entityData.set(THRUST_TRAVELED, traveled);
        entityData.set(THRUST_FRAME, frame);
    }

    public float tridentYaw() { return entityData.get(TRIDENT_YAW); }

    public int tridentWaveAge() { return entityData.get(TRIDENT_WAVE_AGE); }

    void setTridentCast(int frame, float yaw) {
        entityData.set(TRIDENT_YAW, yaw);
        entityData.set(TRIDENT_FRAME, frame);
    }

    void setTridentWave(FourTrident.Wave wave, int age) {
        if (age <= 0) {
            var data = new CompoundTag();
            if (wave != null) {
                data = packPoints(List.of(wave.origin()));
                data.putFloat("Yaw", wave.yaw());
                data.putFloat("Range", wave.limit());
            }
            entityData.set(TRIDENT_WAVE, data);
        }
        entityData.set(TRIDENT_WAVE_AGE, age);
    }

    public FourTrident.Wave tridentWave() {
        var data = entityData.get(TRIDENT_WAVE);
        if (data != cachedTridentData) {
            var points = unpackPoints(data);
            cachedTridentWave = points.isEmpty() ? null
                    : new FourTrident.Wave(points.getFirst(), data.getFloat("Yaw"), data.getFloat("Range"));
            cachedTridentData = data;
        }
        return cachedTridentWave;
    }

    void finishArming() { entityData.set(ARMED_FORM, true); }

    void playSkillSound(SoundEvent sound, float volume) {
        playSkillSound(sound, volume, position());
    }

    void playSkillSound(SoundEvent sound, float volume, Vec3 origin) {
        if (!isSilent()) {
            level().playSound(null, origin.x, origin.y, origin.z, sound, SoundSource.HOSTILE, volume, 1F);
        }
    }

    void onCloneDeath(FourCloneEntity clone, Player attacker) { duel.onCloneDeath(clone, attacker); }

    void stopForTransformation() {
        stopForDuelMotion();
        railgun.reset();
        aerial.reset();
        entityData.set(SUMMON_VISUAL, new CompoundTag());
    }

    @Override
    public void onDamageTaken(DamageContainer damage) {
        super.onDamageTaken(damage);
        if (damage.getNewDamage() > 0 && damage.getSource().getEntity() instanceof ServerPlayer player)
            hallChallenge.recordDamage(player);
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (awaitsHallChallenge()) return false;
        if (isChangingForm() && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return false;
        if (!level().isClientSide && amount > 0 && !isInvulnerableTo(source) && duel.blockParry(source)) return false;
        int stage = plasmaStage();
        if ((stage == FourPlasma.RISE || stage == FourPlasma.CHARGE)
                && (source.is(DamageTypeTags.IS_PROJECTILE) || source.getDirectEntity() instanceof Projectile)) return false;
        float before = getHealth();
        boolean alreadyResolving = resolvingHit;
        resolvingHit = true;
        boolean hurt;
        try {
            hurt = super.hurt(source, amount);
        } finally {
            resolvingHit = alreadyResolving;
        }
        if (!level().isClientSide && !alreadyResolving && hurt && isAlive()) {
            combat.damaged();
            tryTransformation(source.getEntity() instanceof LivingEntity attacker ? attacker : null);
            if (!isChangingForm()) duel.plasmaDamage(before - getHealth());
        }
        return hurt;
    }

    @Override
    public void move(MoverType type, Vec3 movement) {
        if (awaitsHallChallenge() || transformationStage() >= FourTransformation.COLUMN) return;
        super.move(type, movement);
    }

    @Override protected boolean isAffectedByFluids() { return !isInLiquid(); }

    @Override public boolean isPushedByFluid(FluidType type) {
        return type != NeoForgeMod.WATER_TYPE.value() && type != NeoForgeMod.LAVA_TYPE.value()
                && super.isPushedByFluid(type);
    }

    @Override
    public void travel(Vec3 input) {
        if (!isInLiquid() || FourDuel.leapDirection(duelMotion()) != 0) {
            super.travel(input);
            return;
        }
        if (isControlledByLocalInstance()) {
            Vec3 step = getDeltaMovement();
            move(MoverType.SELF, step);
            var feet = blockPosition();
            var fluid = level().getFluidState(feet);
            // Preserve the upward stroke when crossing out of the liquid. In liquid the AI supplies each step.
            boolean emerging = step.y > 0 && (fluid.isEmpty() || getY() >= feet.getY() + fluid.getHeight(level(), feet));
            setDeltaMovement(emerging ? step : Vec3.ZERO);
            resetFallDistance();
        }
        calculateEntityAnimation(true);
    }

    boolean hasCombatSupport() { return onGround() || isInLiquid(); }

    boolean finishDescent(double takeoffY) {
        if (onGround()) return true;
        if (!isInLiquid()) return false;
        double remaining = getY() - takeoffY;
        setDeltaMovement(0, remaining > .06 ? -Math.min(remaining, .36) : 0, 0);
        return remaining <= .06;
    }

    @Override
    public boolean isPushable() {
        return !awaitsHallChallenge() && !isChangingForm() && super.isPushable();
    }

    public int plasmaStage() { return entityData.get(PLASMA_FRAME) / FourPlasma.STRIDE; }

    public int plasmaFrame() { return entityData.get(PLASMA_FRAME) % FourPlasma.STRIDE; }

    public float plasmaShatterSize() { return entityData.get(PLASMA_SHATTER_SIZE); }

    void setPlasmaFrame(int value) { entityData.set(PLASMA_FRAME, value); }

    void setPlasmaShatterSize(float value) { entityData.set(PLASMA_SHATTER_SIZE, value); }

    public int soulPalmFrame() { return entityData.get(SOUL_PALM_FRAME); }

    void setSoulPalmFrame(int value) { entityData.set(SOUL_PALM_FRAME, value); }

    public int clawStage() { return Math.abs(entityData.get(CLAW_FRAME)) / 128; }

    public int clawAge() { return Math.abs(entityData.get(CLAW_FRAME)) % 128; }

    public boolean clawRight() { return entityData.get(CLAW_FRAME) > 0; }

    public int clawTarget() { return entityData.get(CLAW_TARGET); }

    public float clawYaw() { return entityData.get(CLAW_YAW); }

    void setClaw(int stage, int age, boolean right, float yaw, int target) {
        entityData.set(CLAW_FRAME, (stage * 128 + age) * (right ? 1 : -1));
        entityData.set(CLAW_YAW, yaw);
        entityData.set(CLAW_TARGET, target);
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (level().isClientSide && SOUL_PALM_FRAME.equals(key) && soulPalmFrame() == FourSoulPalm.BLINK + 1) {
            // The movement packet precedes the blink frame. Snap its pending position at the flash.
            moveTo(lerpTargetX(), lerpTargetY(), lerpTargetZ(), lerpTargetYRot(), lerpTargetXRot());
            lerpSteps = 0;
            setYBodyRot(getYRot());
            yBodyRotO = getYRot();
        }
    }

    @Override
    public void knockback(double strength, double x, double z) {
        Vec3 before = getDeltaMovement();
        super.knockback(strength, x, z);
        Vec3 after = getDeltaMovement();
        // A grounded hit nudges Four sideways without putting an active cast in the air.
        if (onGround() && after.y != before.y) setDeltaMovement(after.x, before.y, after.z);
    }

    public float getRestProgress(float partialTick) {
        return Mth.lerp(partialTick, previousRestProgress, restProgress);
    }

    public FourMotion.Pose getMotionPose(float partialTick) {
        return motion.sample(partialTick);
    }

    public int railgunFrame() {
        return entityData.get(RAILGUN_FRAME);
    }

    public int summonFrame() {
        return entityData.get(SUMMON_FRAME);
    }

    public int portalFrame() { return entityData.get(PORTAL_FRAME); }

    public boolean isPortalHandBusy() { return FourPortal.usesHand(portalFrame() - 1, isArmedForm()); }

    void setPortalFrame(int frame) { entityData.set(PORTAL_FRAME, frame); }

    public float portalAimYaw() { return entityData.get(PORTAL_YAW); }

    public float portalAimPitch() { return entityData.get(PORTAL_PITCH); }

    void setPortalAngles(float yaw, float pitch) {
        entityData.set(PORTAL_YAW, yaw);
        entityData.set(PORTAL_PITCH, pitch);
    }

    void setPortalGates(List<FourPortal.View> gates) {
        var entries = new ListTag();
        for (var gate : gates) {
            var entry = packPoints(List.of(gate.origin(), gate.direction()));
            entry.putInt("Opened", gate.openedAt());
            entry.putFloat("Limit", gate.limit());
            entries.add(entry);
        }
        var data = new CompoundTag();
        if (!entries.isEmpty()) data.put("Gates", entries);
        entityData.set(PORTAL_AIM, data);
    }

    public List<FourPortal.View> portalGates() {
        var data = entityData.get(PORTAL_AIM);
        if (data != cachedPortalData) {
            var entries = data.getList("Gates", Tag.TAG_COMPOUND);
            var gates = new ArrayList<FourPortal.View>(entries.size());
            for (int i = 0; i < entries.size(); i++) {
                var entry = entries.getCompound(i);
                var points = unpackPoints(entry);
                if (points.size() == 2) gates.add(new FourPortal.View(points.getFirst(), points.getLast(),
                        entry.getInt("Opened"), entry.getFloat("Limit")));
            }
            cachedPortalGates = List.copyOf(gates);
            cachedPortalData = data;
        }
        return cachedPortalGates;
    }

    float portalTorsoTurn() {
        return portalFrame() == 0 ? 0 : FourPortal.torsoTurn(portalFrame() - 1, isArmedForm());
    }

    void setSummonFrame(int frame) {
        entityData.set(SUMMON_FRAME, frame);
    }

    boolean isRailgunBracing() {
        int frame = railgunFrame();
        var timing = FourRailgun.timing(isArmedForm());
        return frame > 0 && frame <= timing.fire() + timing.recovery();
    }

    int duelMotion() {
        return entityData.get(DUEL_MOTION);
    }

    void setDuelMotion(int motion) {
        entityData.set(DUEL_MOTION, motion);
    }

    public boolean isDuelLeaping() {
        return FourDuel.leapDirection(duelMotion()) != 0 || isAerialFlying();
    }

    public int aerialStage() { return entityData.get(AERIAL_FRAME) / FourAerial.FRAME_STRIDE; }

    public int aerialFrame() { return entityData.get(AERIAL_FRAME) % FourAerial.FRAME_STRIDE; }

    void setAerialFrame(int value) { entityData.set(AERIAL_FRAME, value); }

    public boolean isAerialFlying() {
        int stage = aerialStage();
        return stage >= FourAerial.RISE && stage <= FourAerial.FALL;
    }

    boolean startAerial(Player target, int closeTicks) { return aerial.start(target, closeTicks); }

    boolean tickAerial() { return aerial.tick(); }

    public boolean isDuelWalking() {
        return FourDuel.isWalking(duelMotion());
    }

    void setRailgunFrame(int frame) {
        entityData.set(RAILGUN_FRAME, frame);
    }

    void setRailgunPath(List<Vec3> path) {
        entityData.set(RAILGUN_PATH, packPoints(path.size() < 2 ? List.of() : path));
    }

    void showSummonSites(List<Vec3> sites) {
        if (sites.isEmpty()) return;
        var data = packPoints(sites);
        data.putLong("Start", level().getGameTime());
        entityData.set(SUMMON_VISUAL, data);
    }

    public float summonVisualAge(float partialTick) {
        return visualAge(entityData.get(SUMMON_VISUAL), partialTick);
    }

    private float visualAge(CompoundTag data, float partialTick) {
        if (!data.contains("Start", Tag.TAG_LONG)) return -1;
        return Math.max(0, level().getGameTime() - data.getLong("Start") + partialTick);
    }

    public List<Vec3> summonVisualSites() {
        return unpackPoints(entityData.get(SUMMON_VISUAL));
    }

    public int summonVisualDuration() { return isArmedForm() ? FourSummon.ARMED_VISUAL_TICKS : SUMMON_VISUAL_TICKS; }

    void showSwapSites(Vec3 from, Vec3 to, boolean exchanged) {
        var data = packPoints(List.of(from, to));
        data.putLong("Start", level().getGameTime());
        data.putBoolean("Exchanged", exchanged);
        entityData.set(SWAP_VISUAL, data);
    }

    void clearSwapSites() { entityData.set(SWAP_VISUAL, new CompoundTag()); }

    public float swapVisualAge(float partialTick) { return visualAge(entityData.get(SWAP_VISUAL), partialTick); }

    public boolean swapVisualExchanged() { return entityData.get(SWAP_VISUAL).getBoolean("Exchanged"); }

    public List<Vec3> swapVisualSites() { return unpackPoints(entityData.get(SWAP_VISUAL)); }

    public List<Vec3> railgunPath() {
        var data = entityData.get(RAILGUN_PATH);
        if (data != cachedRailgunData) {
            cachedRailgunPath = List.copyOf(unpackPoints(data));
            cachedRailgunData = data;
        }
        return cachedRailgunPath;
    }

    static CompoundTag packPoints(List<Vec3> positions) {
        var data = new CompoundTag();
        if (!positions.isEmpty()) {
            var points = new ListTag();
            for (Vec3 point : positions) {
                var tag = new CompoundTag();
                tag.putDouble("x", point.x);
                tag.putDouble("y", point.y);
                tag.putDouble("z", point.z);
                points.add(tag);
            }
            data.put("Points", points);
        }
        return data;
    }

    static List<Vec3> unpackPoints(CompoundTag data) {
        var points = data.getList("Points", Tag.TAG_COMPOUND);
        if (points.isEmpty()) return List.of();
        var path = new ArrayList<Vec3>(points.size());
        for (int i = 0; i < points.size(); i++) {
            CompoundTag point = points.getCompound(i);
            path.add(new Vec3(point.getDouble("x"), point.getDouble("y"), point.getDouble("z")));
        }
        return path;
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide) {
            previousRestProgress = restProgress;
            restProgress = Mth.clamp(restProgress + (isResting() ? 1F / 14 : -1F / 14), 0F, 1F);
            int strafe = FourDuel.strafeSign(duelMotion());
            boolean walking = hasCombatSupport() && !isResting() && (canIdle() || FourDuel.isWalking(duelMotion()));
            boolean plasmaAir = plasmaStage() >= FourPlasma.RISE && plasmaStage() <= FourPlasma.FALL;
            motion.tick(getX(), getZ(), walking, strafe, isAerialFlying() || plasmaAir ? 1 : FourDuel.leapDirection(duelMotion()),
                    duelMotion() == FourDuel.LEAP_PLANT || aerialStage() == FourAerial.STOMP,
                    duelMotion() == FourDuel.CHASE ? 1 : duelMotion() == FourDuel.BACKSTEP ? -1 : 0);
        } else {
            if (awaitsHallChallenge()) {
                hallChallenge.waitAtThrone();
                return;
            }
            // The threshold can also change through a maximum-health modifier.
            tryTransformation(null);
            if (isChangingForm()) {
                combat.damaged();
                updateBossBar();
                transformation.tick();
                return;
            }
            if (idleActivity != IdleActivity.WAITING && !canIdle()) pauseIdle(36);
            if (summonVisualAge(0) >= summonVisualDuration() + 2) entityData.set(SUMMON_VISUAL, new CompoundTag());
            if (swapVisualAge(0) >= FourSwap.BURST_TICKS + 2) clearSwapSites();
            railgun.tick();
            duel.tick();
            float recoveryCeiling = getMaxHealth() * (isArmedForm() ? .5F : 1F);
            combat.tickRecovery(this, isFighting() || duel.hasCombatTarget(), recoveryCeiling);
            updateBossBar();
        }
    }

    private void updateBossBar() {
        boolean alive = isAlive() && !isRemoved() && !awaitsHallChallenge();
        bossBar.setName(getDisplayName());
        bossBar.setProgress(Mth.clamp(getHealth() / getMaxHealth(), 0F, 1F));
        bossBar.setColor(isArmedForm() ? BossEvent.BossBarColor.PURPLE : BossEvent.BossBarColor.PINK);
        bossBar.setVisible(alive);
        for (var viewer : barTrackers) {
            if (alive && viewer.isAlive() && viewer.level() == level()
                    && distanceToSqr(viewer) <= BOSS_BAR_RANGE * BOSS_BAR_RANGE) bossBar.addPlayer(viewer);
            else bossBar.removePlayer(viewer);
        }
    }

    @Override public void startSeenByPlayer(ServerPlayer player) {
        super.startSeenByPlayer(player);
        barTrackers.add(player);
        updateBossBar();
    }

    @Override public void stopSeenByPlayer(ServerPlayer player) {
        super.stopSeenByPlayer(player);
        barTrackers.remove(player);
        bossBar.removePlayer(player);
    }

    @Override
    protected float tickHeadTurn(float yaw, float animationStep) {
        if (!isRailgunBracing() && duelMotion() == FourDuel.INACTIVE) return super.tickHeadTurn(yaw, animationStep);
        setYBodyRot(getYRot());
        return animationStep;
    }

    @Override
    protected void customServerAiStep() {
        if (!canIdle()) return;
        if (idleActivity == IdleActivity.STROLLING) {
            if (--activityTicks <= 0 || getNavigation().isDone() || !withinIdleArea(blockPosition())) {
                pauseIdle(28 + random.nextInt(36));
            }
            return;
        }
        boolean settled = onGround() && getNavigation().isDone()
                && getDeltaMovement().horizontalDistanceSqr() < .0004;
        if (idleActivity == IdleActivity.RESTING) {
            if (!settled || !FourTerrain.fullFooting(this, position()) || --activityTicks <= 0) pauseIdle(28 + random.nextInt(36));
            return;
        }
        if (!settled || --activityTicks > 0) return;

        // A displacement beyond the walking area, such as a teleport,
        // establishes a new center. All ordinary path nodes stay inside it.
        if (idleAnchor == null || !withinIdleArea(blockPosition())) idleAnchor = blockPosition();
        boolean fullFooting = FourTerrain.fullFooting(this, position());
        boolean chooseRest = fullFooting && hasStrolled && FourTerrain.openFooting(this) && random.nextInt(3) == 0;
        if (chooseRest || !startStroll()) {
            if (!fullFooting) {
                pauseIdle(24);
                return;
            }
            entityData.set(RESTING, true);
            idleActivity = IdleActivity.RESTING;
            activityTicks = 72 + random.nextInt(36);
        }
    }

    private boolean canIdle() {
        return canAct() && !isInLiquid() && getTarget() == null && duelMotion() == FourDuel.INACTIVE
                && aerialStage() == FourAerial.IDLE && plasmaStage() == FourPlasma.IDLE
                && !isPortalHandBusy() && tridentFrame() == 0 && thrustFrame() == 0
                && tempestStage() == 0 && volleyFrame() == 0 && parryStage() == 0 && slamStage() == 0
                && discFrame() == 0 && !isRailgunBracing();
    }

    private boolean canAct() {
        return isAlive() && !awaitsHallChallenge() && !isChangingForm() && !isNoAi()
                && !isPassenger() && !isLeashed();
    }

    boolean canDuel() {
        return canPursue() && !isArmedForm();
    }

    boolean canPursue() {
        return canAct() && level().getDifficulty() != Difficulty.PEACEFUL;
    }

    boolean canStartDuelAction() {
        return canDuel() && hasCombatSupport();
    }

    @Override
    public boolean causeFallDamage(float distance, float multiplier, DamageSource source) {
        int plasma = plasmaStage();
        int tempest = tempestStage();
        return !isChangingForm() && !isAerialFlying() && (plasma < FourPlasma.RISE || plasma > FourPlasma.FALL)
                && (tempest < FourTempest.RISE || tempest > FourTempest.FALL)
                && (slamStage() < FourSlam.RISE || slamStage() > FourSlam.DIVE) && slamStage() != FourSlam.FALL
                && super.causeFallDamage(distance, multiplier, source);
    }

    void prepareDuelCast() {
        if (!FourDuel.isWalking(duelMotion()) && FourDuel.leapDirection(duelMotion()) == 0) stopForDuelMotion();
    }

    void startChaseWalk() {
        getAttribute(Attributes.MOVEMENT_SPEED).addOrUpdateTransientModifier(CHASE_PACE);
    }

    void stopChaseWalk() {
        getNavigation().stop();
        getMoveControl().strafe(0, 0);
        getAttribute(Attributes.MOVEMENT_SPEED).removeModifier(CHASE_PACE.id());
    }

    void stopForDuelMotion() {
        pauseIdle(36);
        getNavigation().stop();
        setXxa(0);
        setZza(0);
        setDeltaMovement(0, getDeltaMovement().y, 0);
    }

    private boolean withinIdleArea(BlockPos pos) {
        return idleAnchor != null && idleAnchor.distSqr(pos) <= IDLE_RADIUS_SQUARED
                && Math.abs(pos.getY() - idleAnchor.getY()) <= 1;
    }

    private boolean startStroll() {
        var path = FourTerrain.pathToBetterGround(this, this::withinIdleArea);
        if (path == null) {
            var destination = LandRandomPos.getPos(this, 5, 1, pos -> withinIdleArea(pos)
                    ? FourTerrain.score(this, Vec3.atBottomCenterOf(pos)) + getWalkTargetValue(pos)
                    : Double.NEGATIVE_INFINITY);
            if (destination == null || destination.distanceToSqr(position()) < 1.44) return false;
            path = getNavigation().createPath(destination.x, destination.y, destination.z, 0);
        }
        if (path == null || !path.canReach()) return false;
        for (int i = 0; i < path.getNodeCount(); i++) {
            if (!withinIdleArea(path.getNodePos(i))) return false;
        }

        var speed = getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed == null) return false;
        // Existing display entities save a zero base speed. Keep that value
        // intact and give the stroll a temporary pace.
        boolean useIdlePace = speed.getBaseValue() == 0 && speed.getModifiers().isEmpty();
        if ((!useIdlePace && speed.getValue() <= 0) || !getNavigation().moveTo(path, .82D)) return false;
        if (useIdlePace) speed.addTransientModifier(IDLE_PACE);
        idleActivity = IdleActivity.STROLLING;
        activityTicks = 110;
        hasStrolled = true;
        return true;
    }

    private void pauseIdle(int delay) {
        if (idleActivity == IdleActivity.STROLLING) {
            getNavigation().stop();
            var speed = getAttribute(Attributes.MOVEMENT_SPEED);
            if (speed != null) speed.removeModifier(IDLE_PACE.id());
        }
        entityData.set(RESTING, false);
        idleActivity = IdleActivity.WAITING;
        activityTicks = delay;
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (idleAnchor != null) tag.put(IDLE_ANCHOR_TAG, NbtUtils.writeBlockPos(idleAnchor));
        if (isArmedForm() || isChangingForm()) tag.putBoolean(ARMED_FORM_TAG, true);
        if (isAerialFlying()) tag.putBoolean(AERIAL_IN_FLIGHT_TAG, true);
        tag.putBoolean(ARMOR_UPDATED_TAG, true);
        duel.saveChaseCooldowns(tag);
        duel.savePlasma(tag);
        hallChallenge.save(tag);
        combat.save(tag);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        readingSave = true;
        try {
            super.readAdditionalSaveData(tag);
        } finally {
            readingSave = false;
        }
        idleAnchor = NbtUtils.readBlockPos(tag, IDLE_ANCHOR_TAG).orElse(null);
        if (!level().isClientSide) {
            var health = getAttribute(Attributes.MAX_HEALTH);
            if (health.getBaseValue() == 20D) {
                float fraction = getHealth() / getMaxHealth();
                health.setBaseValue(MAX_HEALTH);
                super.setHealth(fraction * getMaxHealth());
            }
            var resistance = getAttribute(Attributes.KNOCKBACK_RESISTANCE);
            if (resistance.getBaseValue() == 1D) resistance.setBaseValue(KNOCKBACK_RESISTANCE);
            var armor = getAttribute(Attributes.ARMOR);
            if (!tag.getBoolean(ARMOR_UPDATED_TAG) && armor.getBaseValue() == 0D) armor.setBaseValue(ARMOR);
            if (tag.getBoolean(ARMED_FORM_TAG) || getHealth() < getMaxHealth() * .5F) finishArming();
            if (railgunFrame() > 0) railgun.reset();
            entityData.set(SUMMON_VISUAL, new CompoundTag());
            clearSwapSites();
            if (tag.getBoolean(AERIAL_IN_FLIGHT_TAG) && isAlive()) aerial.restoreDescent();
            else aerial.reset();
            duel.clear();
            duel.loadChaseCooldowns(tag);
            duel.loadPlasma(tag);
            pauseIdle(36);
            hasStrolled = false;
            hallChallenge.read(tag);
            combat.load(tag);
        }
    }

    @Override public boolean doHurtTarget(Entity target) { return false; }

    @Override
    public void remove(RemovalReason reason) {
        if (!level().isClientSide) {
            hallChallenge.closeAll();
            duel.cancelClaw();
            bossBar.removeAllPlayers();
            barTrackers.clear();
        }
        super.remove(reason);
    }

    @Override public boolean removeWhenFarAway(double distance) { return false; }
}
