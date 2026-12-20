package com.freshfish.mathmaster.entity;

import com.freshfish.mathmaster.advancement.MathAdvancements;
import com.freshfish.mathmaster.advancement.ScaffoldWitness;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.common.damagesource.DamageContainer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import com.freshfish.mathmaster.entity.ai.AlgebraCondemnedFlightGoal;
import com.freshfish.mathmaster.entity.ai.AlgebraCondemnedMoveControl;
import net.minecraft.world.entity.ai.navigation.FlyingPathNavigation;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.level.pathfinder.PathType;
import net.neoforged.neoforge.common.NeoForgeMod;
import net.neoforged.neoforge.fluids.FluidType;

/** Suspended Boss with an independent entrance/phase performance channel. */
public final class AlgebraCondemnedEntity extends PathfinderMob {
    public static final float WIDTH = 1.85F;
    public static final float HEIGHT = 4F;
    /** Legacy source constant; combat now uses the per-skill values in AlgebraCondemnedDamage. */
    @Deprecated public static final float TEMPORARY_ATTACK_DAMAGE = 2F;
    public static final int ROAR_DURATION = 60, ROAR_SLOWNESS_DURATION = 100;
    public static final double ROAR_RADIUS = 16;
    public static final double FLIGHT_SPEED = .1;
    public static final double FLIGHT_ACQUIRE_RADIUS = 40, FLIGHT_RELEASE_RADIUS = 48;
    // Acquiring/retaining a flight target does not expand the existing skill-start range.
    public static final double SKILL_TARGET_RADIUS = 24;
    public static final double FLIGHT_ORBIT_RADIUS = 8, FLIGHT_HEIGHT = 2;
    public static final int REST_DESCENT_TICKS = 15, CHARGE_REST_TICKS = 40;
    public static final int SENTENCE_REST_TICKS = 60;
    public static final float ROAR_DAMAGE_MULTIPLIER = .2F;
    public static final double REST_DESCENT = 1.5;
    private static final long ROAR_IDLE = Long.MIN_VALUE;
    // Start/end only; clients interpolate against world time, including late tracking.
    private static final EntityDataAccessor<Long> ROAR_START = SynchedEntityData.defineId(
            AlgebraCondemnedEntity.class, EntityDataSerializers.LONG);
    private static final EntityDataAccessor<CompoundTag> CHARGE = SynchedEntityData.defineId(
            AlgebraCondemnedEntity.class, EntityDataSerializers.COMPOUND_TAG);
    // Append after existing accessors to preserve roar/charge synchronization indices.
    private static final EntityDataAccessor<Long> FIREBALL_START = SynchedEntityData.defineId(
            AlgebraCondemnedEntity.class, EntityDataSerializers.LONG);
    // Append phase state; keep existing roar, charge and fireball data indices intact.
    private static final EntityDataAccessor<Boolean> SECOND_PHASE = SynchedEntityData.defineId(
            AlgebraCondemnedEntity.class, EntityDataSerializers.BOOLEAN);
    // Third phase is appended; the second-phase flag stays true for inherited skills and old saves.
    private static final EntityDataAccessor<Boolean> THIRD_PHASE = SynchedEntityData.defineId(
            AlgebraCondemnedEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Long> SENTENCE_START = SynchedEntityData.defineId(
            AlgebraCondemnedEntity.class, EntityDataSerializers.LONG);
    // Append transient rest timing; previous accessor indices and saved fields remain intact.
    private static final EntityDataAccessor<Long> CHARGE_REST_START = SynchedEntityData.defineId(
            AlgebraCondemnedEntity.class, EntityDataSerializers.LONG);
    private static final EntityDataAccessor<Integer> REST_HOLD_TICKS = SynchedEntityData.defineId(
            AlgebraCondemnedEntity.class, EntityDataSerializers.INT);
    private boolean phaseRoarPending;
    private boolean entrancePlayed, legacySave, resumeRoar;
    private boolean freshNeedsNoGravity, freshNeedsPersistence;
    private int roarRemaining;
    private float flightBlend, flightBlendOld;
    private final Set<UUID> roarAffected = new HashSet<>();
    private final Set<UUID> contributors = new HashSet<>();
    private final AlgebraCondemnedContactDamage contactDamage = new AlgebraCondemnedContactDamage(this);
    private final BossCombat combat = new BossCombat();
    private final AlgebraCondemnedSkills skills = new AlgebraCondemnedSkills(this);
    private final AlgebraCondemnedCharge charge = new AlgebraCondemnedCharge(this);
    private final AlgebraCondemnedFireballSkill fireball = new AlgebraCondemnedFireballSkill(this);
    private final AlgebraCondemnedOrbitFireballs orbitFireballs = new AlgebraCondemnedOrbitFireballs(this);
    private final AlgebraCondemnedSentenceServed sentenceServed = new AlgebraCondemnedSentenceServed(this);
    private final net.minecraft.server.level.ServerBossEvent bossBar = new net.minecraft.server.level.ServerBossEvent(
            getDisplayName(), net.minecraft.world.BossEvent.BossBarColor.RED,
            net.minecraft.world.BossEvent.BossBarOverlay.PROGRESS) {
        @Override public UUID getId() { return AlgebraCondemnedEntity.this.getUUID(); }
    };
    private final Set<net.minecraft.server.level.ServerPlayer> barTrackers = new HashSet<>();
    private long audioMixTick = Long.MIN_VALUE;
    private int audioBlastCount;
    private boolean clientDeathConfirmed;
    public boolean clientDeathConfirmed() { return clientDeathConfirmed; }
    @Override public void handleEntityEvent(byte event) {
        if (event == 3 && level().isClientSide) clientDeathConfirmed = true;
        super.handleEntityEvent(event);
    }

    /** Runtime-only balance for short cues sharing one Boss; never changes another Boss's audio. */
    float shortAudioGain(AlgebraCondemnedAudio.Cue cue) {
        long now = level().getGameTime();
        if (audioMixTick != now) { audioMixTick = now; audioBlastCount = 0; }
        boolean blast = cue == AlgebraCondemnedAudio.Cue.FIREBALL_EXPLODE
                || cue == AlgebraCondemnedAudio.Cue.ORBIT_EXPLODE;
        float gain = blast ? (float)(1 / Math.sqrt(++audioBlastCount)) : 1F;
        return gain * (isRoaring() ? .55F : 1F);
    }

    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(ROAR_START, ROAR_IDLE);
        builder.define(CHARGE, new CompoundTag());
        builder.define(FIREBALL_START, Long.MIN_VALUE);
        builder.define(SECOND_PHASE, false);
        builder.define(THIRD_PHASE, false);
        builder.define(SENTENCE_START, Long.MIN_VALUE);
        builder.define(CHARGE_REST_START, Long.MIN_VALUE);
        builder.define(REST_HOLD_TICKS, CHARGE_REST_TICKS);
    }

    /** Called only for new level joins, including /summon with custom NBT. */
    public void prepareFreshSpawn() {
        if (legacySave) { entrancePlayed = resumeRoar; legacySave = false; }
        // Vanilla /summon loads an almost empty NBT and clears constructor flags.
        // Restore absent defaults only for fresh joins; respect explicit flags and existing saves.
        if (freshNeedsNoGravity) setNoGravity(true);
        if (freshNeedsPersistence) setPersistenceRequired();
        freshNeedsNoGravity = freshNeedsPersistence = false;
    }

    /** Reusable phase-transition performance; never selects or resets an ordinary attack. */
    public boolean startRoar() {
        if (level().isClientSide || !isAlive() || roarRemaining > 0) return false;
        charge.cancel();
        fireball.cancel();
        sentenceServed.cancel();
        stopChargeRest();
        entrancePlayed = true;
        roarRemaining = ROAR_DURATION;
        roarAffected.clear();
        getNavigation().stop();
        setDeltaMovement(Vec3.ZERO);
        entityData.set(ROAR_START, level().getGameTime());
        return true;
    }

    public float roarElapsed(float partial) {
        long start = entityData.get(ROAR_START);
        if (start == ROAR_IDLE || !isAlive()) return -1;
        return Mth.clamp((float)(level().getGameTime() - start) + partial, 0, ROAR_DURATION);
    }

    public boolean isRoaring() {
        float elapsed = roarElapsed(0);
        return elapsed >= 0 && elapsed < ROAR_DURATION;
    }
    /** Existing synchronized starts drive cancellable client audio; no extra wire/save fields. */
    public long audioStart(AlgebraCondemnedAudio.Cue cue) {
        return switch (cue) {
            case ROAR -> isRoaring() ? entityData.get(ROAR_START) : Long.MIN_VALUE;
            case CHARGE_WINDUP -> chargePhase() == 1 ? chargePath().start() : Long.MIN_VALUE;
            case FIREBALL_WINDUP -> isChargingFireball() ? entityData.get(FIREBALL_START) : Long.MIN_VALUE;
            case SENTENCE_WINDUP -> isChargingSentenceServed() ? entityData.get(SENTENCE_START) : Long.MIN_VALUE;
            default -> Long.MIN_VALUE;
        };
    }

    /** Shared spherical feet-position boundary for both server effects and client shake. */
    public boolean isWithinRoarRange(Player player) {
        return player.level() == level() && player.isAlive()
                && distanceToSqr(player) <= ROAR_RADIUS * ROAR_RADIUS;
    }

    @Override public void tick() {
        // Arm/resume before vanilla AI/travel, so the first entrance tick cannot drift.
        if (!level().isClientSide && isAlive()) {
            if (resumeRoar) {
                resumeRoar = false;
                entityData.set(ROAR_START, level().getGameTime() - (ROAR_DURATION - roarRemaining));
            }
            if (!entrancePlayed) startRoar();
            updatePhase();
        }
        if (!level().isClientSide) {
            if (entityData.get(CHARGE_REST_START) != Long.MIN_VALUE
                    && (!isAlive() || isNoAi() || isPassenger() || !isNoGravity() || isRoaring()
                    || chargeRestElapsed(0) >= restTotalTicks())) stopChargeRest();
            sentenceServed.beforeTick();
            charge.beforeTick();
            fireball.beforeTick();
            AlgebraCondemnedTerrain.breakTouching(this, getBoundingBox());
        }
        super.tick();
        if (!level().isClientSide) {
            combat.tick(this, FLIGHT_RELEASE_RADIUS);
            if (!contributors.isEmpty() && getHealth() >= getMaxHealth()) contributors.clear();
            updateBossBar();
        }
        if (!level().isClientSide) { fireball.afterTick(); sentenceServed.afterTick(); }
        flightBlendOld = flightBlend;
        flightBlend = Mth.clamp(flightBlend + (canFlyNormally() ? .125F : -.125F), 0, 1);
        if (level().isClientSide) {
            AlgebraCondemnedPhaseEffects.tick(this);
            return;
        }
        if (!isAlive()) { stopRoar(); fireball.cancel(); sentenceServed.cancel(); skills.cancelSummon(); orbitFireballs.cancel(); return; }
        contactDamage.tick();
        orbitFireballs.tick();
        skills.tick();
        if (roarRemaining <= 0) return;
        roarRemaining = ROAR_DURATION - (int)(level().getGameTime() - entityData.get(ROAR_START));
        if (roarRemaining <= 0) { stopRoar(); return; }
        // Once per player per roar, including entering late; do not refresh 5s every tick.
        for (Player player : level().players()) {
            if (isWithinRoarRange(player) && roarAffected.add(player.getUUID())) {
                player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN,
                        ROAR_SLOWNESS_DURATION, 1), this);
            }
        }
    }

    private void updateBossBar() {
        bossBar.setName(getDisplayName());
        bossBar.setProgress(getMaxHealth() > 0 ? Mth.clamp(getHealth() / getMaxHealth(), 0, 1) : 0);
        bossBar.setVisible(isAlive() && !isRemoved());
        for (var viewer : barTrackers) {
            if (isAlive() && !isRemoved() && viewer.isAlive() && viewer.level() == level()
                    && distanceToSqr(viewer) <= FLIGHT_RELEASE_RADIUS * FLIGHT_RELEASE_RADIUS) bossBar.addPlayer(viewer);
            else bossBar.removePlayer(viewer);
        }
    }
    @Override public void startSeenByPlayer(net.minecraft.server.level.ServerPlayer player) {
        super.startSeenByPlayer(player);
        barTrackers.add(player);
        updateBossBar();
    }
    @Override public void stopSeenByPlayer(net.minecraft.server.level.ServerPlayer player) {
        super.stopSeenByPlayer(player);
        barTrackers.remove(player);
        bossBar.removePlayer(player);
    }
    @Override public void remove(Entity.RemovalReason reason) {
        if (!level().isClientSide && skills != null) {
            skills.cancelSummon(); orbitFireballs.cancel(); charge.cancel(); fireball.cancel();
            sentenceServed.cancel(); stopChargeRest(); setTarget(null);
        }
        if (bossBar != null) bossBar.removeAllPlayers();
        if (barTrackers != null) barTrackers.clear();
        super.remove(reason);
    }

    private void stopRoar() {
        roarRemaining = 0;
        resumeRoar = false;
        roarAffected.clear();
        entityData.set(ROAR_START, ROAR_IDLE);
    }

    public boolean isSecondPhase() { return entityData.get(SECOND_PHASE); }
    public boolean isThirdPhase() { return entityData.get(THIRD_PHASE); }

    private void updatePhase() {
        // Strict 2/3 boundary, including custom max-health attributes; healing never rolls back.
        if (!isSecondPhase() && (double)getHealth() * 3 < (double)getMaxHealth() * 2) {
            entityData.set(SECOND_PHASE, true);
            phaseRoarPending = true;
        }
        if (!isThirdPhase() && (double)getHealth() * 3 < (double)getMaxHealth()) {
            entityData.set(THIRD_PHASE, true);
            phaseRoarPending = true;
        }
        // Crossing both thresholds at once uses one destination-phase roar, not two back-to-back.
        // A threshold crossed during the entrance waits for its completion, even if healed meanwhile.
        if (phaseRoarPending && roarRemaining > 0 && !isRoaring()) stopRoar();
        if (phaseRoarPending && startRoar()) phaseRoarPending = false;
    }

    public boolean canFlyNormally() {
        return isAlive() && isNoGravity() && !isNoAi() && !isPassenger() && !isRoaring()
                && chargePhase() == 0 && !isChargingFireball() && !isChargingSentenceServed() && !isRestingAfterCharge();
    }
    public boolean hasEngagedPlayers() { return combat.engaged(); }
    Player pickAttackTarget(java.util.function.Predicate<Player> condition) {
        boolean tracking = BossCombat.valid(this, getTarget(), FLIGHT_RELEASE_RADIUS);
        return BossCombat.randomTarget(this, SKILL_TARGET_RADIUS,
                p -> condition.test(p) && (tracking || hasLineOfSight(p)));
    }
    void startChargeRest() {
        if (!canFlyNormally() || !isSecondPhase()) return;
        startRest(CHARGE_REST_TICKS);
    }
    void startSentenceRest() {
        if (!canFlyNormally()) return;
        startRest(SENTENCE_REST_TICKS);
    }
    private void startRest(int holdTicks) {
        getNavigation().stop();
        setDeltaMovement(Vec3.ZERO);
        setXRot(0);
        entityData.set(REST_HOLD_TICKS, holdTicks);
        entityData.set(CHARGE_REST_START, level().getGameTime());
        AlgebraCondemnedAudio.Cue.REST.play(this);
    }
    private void stopChargeRest() {
        entityData.set(CHARGE_REST_START, Long.MIN_VALUE);
    }
    public float chargeRestElapsed(float partial) {
        long start = entityData.get(CHARGE_REST_START);
        return start == Long.MIN_VALUE ? -1 : (float)(level().getGameTime() - start) + partial;
    }
    public boolean isRestingAfterCharge() {
        float elapsed = chargeRestElapsed(0);
        return isAlive() && elapsed >= 0 && elapsed < restTotalTicks();
    }
    public int restTotalTicks() { return REST_DESCENT_TICKS + entityData.get(REST_HOLD_TICKS); }
    public int chargePhase() { return entityData.get(CHARGE).getInt("Phase"); }
    public AlgebraCondemnedCharge.Path chargePath() {
        return chargePhase() == 0 ? null : AlgebraCondemnedCharge.Path.read(entityData.get(CHARGE));
    }
    void syncCharge(CompoundTag tag) { entityData.set(CHARGE, tag); }
    public boolean startCharge(Player target) { return !level().isClientSide && charge.start(target); }
    boolean startChainedCharge(Player target, int consecutiveCharges) {
        return !level().isClientSide && charge.start(target, consecutiveCharges);
    }
    void onChargeCompleted(Player target, int consecutiveCharges) { skills.onChargeCompleted(target, consecutiveCharges); }
    public boolean startFireball(Player target) { return !level().isClientSide && fireball.start(target); }
    public boolean startOrbitFireballs(Player target) { return orbitFireballs.start(target); }
    public boolean hasOrbitFireballs() { return orbitFireballs.isActive(); }
    public boolean isChargingFireball() { return isAlive() && entityData.get(FIREBALL_START) != Long.MIN_VALUE; }
    void syncFireball(long start) { entityData.set(FIREBALL_START, start); }
    public boolean startSentenceServed(Player target) { return sentenceServed.start(target); }
    public boolean isChargingSentenceServed() { return isAlive() && entityData.get(SENTENCE_START)!=Long.MIN_VALUE; }
    void syncSentenceServed(long start) { entityData.set(SENTENCE_START,start); }
    public float sentenceProgress(float partial) {
        return !isChargingSentenceServed() ? 0 : Mth.clamp((float)(level().getGameTime()-entityData.get(SENTENCE_START)+partial)
                / AlgebraCondemnedSentenceServed.WINDUP_TICKS,0,1);
    }
    public Vec3 sentenceCenter() { return getBoundingBox().getCenter(); }

    /** Approximate exposed core center in the accepted four-block model, rotated with the body. */
    public Vec3 fireballChest() {
        double yaw = yBodyRot * Mth.DEG_TO_RAD;
        return position().add(-Math.sin(yaw) * .4, 2.15, Math.cos(yaw) * .4);
    }

    /** Client-only visual envelope; movement/rotation use vanilla entity synchronization. */
    public float flightBlend(float partial) { return Mth.lerp(partial, flightBlendOld, flightBlend); }

    @Override public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putBoolean("AlgebraEntrancePlayed", entrancePlayed);
        tag.putInt("AlgebraRoarRemaining", roarRemaining);
        ListTag affected = new ListTag();
        for (UUID id : roarAffected) affected.add(NbtUtils.createUUID(id));
        tag.put("AlgebraRoarAffected", affected);
        if (!contributors.isEmpty()) {
            ListTag players = new ListTag();
            for (UUID id : contributors) players.add(NbtUtils.createUUID(id));
            tag.put("AlgebraContributors", players);
        }
        tag.putBoolean("AlgebraSecondPhase", isSecondPhase());
        tag.putBoolean("AlgebraThirdPhase", isThirdPhase());
        tag.putBoolean("AlgebraPhaseRoarPending", phaseRoarPending);
        combat.save(tag);
    }

    @Override public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        combat.load(tag);
        freshNeedsNoGravity = !tag.contains("NoGravity", Tag.TAG_BYTE);
        freshNeedsPersistence = !tag.contains("PersistenceRequired", Tag.TAG_BYTE);
        legacySave = !tag.contains("AlgebraEntrancePlayed", Tag.TAG_BYTE);
        // Existing static Boss saves stay quiet; a genuinely fresh /summon is armed on join.
        entrancePlayed = legacySave || tag.getBoolean("AlgebraEntrancePlayed");
        roarRemaining = Mth.clamp(tag.getInt("AlgebraRoarRemaining"), 0, ROAR_DURATION);
        roarAffected.clear();
        for (Tag id : tag.getList("AlgebraRoarAffected", Tag.TAG_INT_ARRAY)) {
            if (id instanceof net.minecraft.nbt.IntArrayTag array && array.getAsIntArray().length == 4)
                roarAffected.add(NbtUtils.loadUUID(id));
        }
        contributors.clear();
        for (Tag id : tag.getList("AlgebraContributors", Tag.TAG_INT_ARRAY)) {
            if (id instanceof net.minecraft.nbt.IntArrayTag array && array.size() == 4)
                contributors.add(NbtUtils.loadUUID(id));
        }
        resumeRoar = roarRemaining > 0;
        if (resumeRoar) entrancePlayed = true;
        entityData.set(ROAR_START, ROAR_IDLE);
        stopChargeRest();
        charge.cancel();
        fireball.cancel();
        sentenceServed.resetAfterLoad();
        entityData.set(THIRD_PHASE, tag.getBoolean("AlgebraThirdPhase"));
        entityData.set(SECOND_PHASE, isThirdPhase() || tag.getBoolean("AlgebraSecondPhase"));
        skills.resetAfterLoad();
        orbitFireballs.resetAfterLoad();
        phaseRoarPending = isSecondPhase() && tag.getBoolean("AlgebraPhaseRoarPending");
    }

    public AlgebraCondemnedEntity(EntityType<? extends AlgebraCondemnedEntity> type, Level level) {
        super(type, level);
        moveControl = new AlgebraCondemnedMoveControl(this);
        setPathfindingMalus(PathType.LAVA, 0);
        setPathfindingMalus(PathType.DAMAGE_FIRE, 0);
        setPathfindingMalus(PathType.DANGER_FIRE, 0);
        setNoGravity(true);
        setPersistenceRequired();
        xpReward = 0;
    }

    public static AttributeSupplier.Builder createAttributes() {
        // Default combat attributes; keep ordinary saved/custom overrides intact.
        return PathfinderMob.createMobAttributes().add(Attributes.MAX_HEALTH, 300).add(Attributes.ARMOR, 30)
                .add(Attributes.MOVEMENT_SPEED, 0).add(Attributes.KNOCKBACK_RESISTANCE, 1);
    }

    @Override protected void registerGoals() {
        goalSelector.addGoal(1, new AlgebraCondemnedFlightGoal(this));
    }
    @Override protected PathNavigation createNavigation(Level level) {
        FlyingPathNavigation navigation = new FlyingPathNavigation(this, level);
        navigation.setCanOpenDoors(false);
        navigation.setCanPassDoors(false);
        navigation.setCanFloat(false);
        return navigation;
    }
    @Override public boolean isPushedByFluid(FluidType type) {
        return type != NeoForgeMod.LAVA_TYPE.value() && super.isPushedByFluid(type);
    }

    @Override public void updateFluidHeightAndDoFluidPushing() {
        super.updateFluidHeightAndDoFluidPushing();
        // NeoForge uses this map for lava drag and Mob's +0.3 liquid jump. Ignore lava
        // immersion after disabling its flow above, so neither can alter a locked charge.
        forgeFluidTypeHeight.removeDouble(NeoForgeMod.LAVA_TYPE.value());
    }

    @Override public void travel(Vec3 input) {
        if (isRestingAfterCharge() && !isPassenger()) {
            setDeltaMovement(Vec3.ZERO);
            // Lower gently before the skill-specific hold; never excavate the landing floor.
            if (!level().isClientSide && chargeRestElapsed(0) < REST_DESCENT_TICKS) {
                Vec3 step = new Vec3(0, -REST_DESCENT / REST_DESCENT_TICKS, 0);
                AABB swept = getBoundingBox().expandTowards(step);
                if (AlgebraCondemnedTerrain.loadedAndInside(this, swept)
                        && level().noCollision(this, swept)
                        && level().getBlockStates(swept).allMatch(s -> AlgebraCondemnedTerrain.flightFluidPassable(s.getFluidState())))
                    super.move(MoverType.SELF, step);
            }
            calculateEntityAnimation(false);
            return;
        }
        if ((isRoaring() || isChargingFireball() || isChargingSentenceServed()) && !isPassenger()) {
            if (!level().isClientSide && isChargingFireball()) fireball.faceTarget();
            setDeltaMovement(Vec3.ZERO);
            calculateEntityAnimation(false);
            return;
        }
        if (!isNoGravity() || isPassenger()) { super.travel(input); return; }
        if (chargePhase() != 0) {
            // Vanilla LookControl resets pitch during AI; restore the dive tangent after it runs.
            if (!level().isClientSide) charge.orientForTravel();
            Vec3 before = position(), velocity = getDeltaMovement();
            move(MoverType.SELF, velocity);
            if (!level().isClientSide) charge.afterMove(velocity, position().subtract(before));
            calculateEntityAnimation(false);
            return;
        }
        move(MoverType.SELF, getDeltaMovement());
        setDeltaMovement(getDeltaMovement().scale(.8));
        calculateEntityAnimation(false);
    }
    @Override public void move(MoverType type, Vec3 movement) {
        if (level().isClientSide || noPhysics || !isAlive() || isNoAi() || isPassenger()) {
            super.move(type, movement); return;
        }
        // Small steps bound terrain contact and prevent a fast dive from skipping player bodies.
        int steps = Math.max(1, (int)Math.ceil(movement.length() / .25));
        if (steps > 32) { super.move(type, movement); return; }
        Vec3 step = movement.scale(1.0 / steps);
        for (int i = 0; i < steps; i++) {
            AABB swept = getBoundingBox().expandTowards(step);
            if (!AlgebraCondemnedTerrain.loadedAndInside(this, swept)) break;
            AlgebraCondemnedTerrain.breakTouching(this, swept);
            super.move(type, step);
            if (chargePhase() == 2) contactDamage.tick();
        }
    }
    @Override public boolean isPushable() { return false; }
    @Override public boolean isInWall() { return AlgebraCondemnedTerrain.inWall(this); }
    @Override protected void doPush(Entity entity) {
        // Player contact has one authoritative launch; vanilla passive pushes would accumulate.
        if (!(entity instanceof Player) && !(entity instanceof SkeletonDemonEntity)) super.doPush(entity);
    }
    @Override public void push(Entity entity) {
        if (!(entity instanceof SkeletonDemonEntity)) super.push(entity);
    }
    @Override public boolean canCollideWith(Entity entity) {
        return !(entity instanceof SkeletonDemonEntity) && super.canCollideWith(entity);
    }
    @Override public boolean hurt(DamageSource source, float amount) {
        // Covers direct attacks and third-party arrows owned by any skeleton demon as well.
        if (source.getEntity() instanceof SkeletonDemonEntity
                || source.getDirectEntity() instanceof SkeletonDemonArrow) return false;
        // Entrance and phase roars share this reduction; native armor/events still run normally.
        boolean accepted = super.hurt(source, isRoaring() ? amount * ROAR_DAMAGE_MULTIPLIER : amount);
        if (accepted && amount > 0) combat.damaged();
        return accepted;
    }

    // The final health loss is reported before die(); a canceled death must not pay out.
    @Override public void onDamageTaken(DamageContainer damage) {
        super.onDamageTaken(damage);
        if (damage.getNewDamage() > 0 && damage.getSource().getEntity() instanceof ServerPlayer player
                && !player.isSpectator() && !player.isFakePlayer()) contributors.add(player.getUUID());
    }

    @Override public void die(DamageSource source) {
        boolean wasDead = dead;
        super.die(source);
        if (wasDead || !dead || isAlive() || !(level() instanceof ServerLevel level)) return;
        for (UUID id : contributors) MathAdvancements.award(level.getServer(), id, "algebra/release");
        ScaffoldWitness.onBossDeath(this, contributors);
        contributors.clear();
    }

    @Override public boolean causeFallDamage(float distance, float multiplier, DamageSource source) { return false; }
    @Override public boolean removeWhenFarAway(double distance) { return false; }
    @Override public AABB getBoundingBoxForCulling() {
        // The broad wings are decorative; retain a single central collision/damage body.
        if (isRoaring()) return new AABB(getX()-5, getY()-.1, getZ()-4, getX()+5, getY()+6, getZ()+4);
        return new AABB(getX()-4, getY()-.2, getZ()-4, getX()+4, getY()+5, getZ()+4);
    }
}
