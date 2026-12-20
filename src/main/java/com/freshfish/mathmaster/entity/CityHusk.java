package com.freshfish.mathmaster.entity;

import com.freshfish.mathmaster.MathMaster;
import com.freshfish.mathmaster.dimension.DigitalDimension;
import com.freshfish.mathmaster.init.ModAttachments;
import com.freshfish.mathmaster.init.ModSounds;
import com.freshfish.mathmaster.worldgen.FractalCityLayout;
import java.util.Comparator;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.Difficulty;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

public final class CityHusk extends PathfinderMob {
    public enum Move {
        NONE, RUSH, STAGGER, SWEEP, QUAKE, FLASH, PRECISE_FLASH;
        private static final Move[] BY_ID = values();
    }

    public static final float MODEL_SCALE = 1.5F;
    public static final float MODEL_HEIGHT = 2.8F * MODEL_SCALE;
    public static final float MODEL_DUCK_HEIGHT = 3.8F;
    public static final float WIDTH = 1.7F;
    public static final float HEIGHT = 3.2F;
    public static final float EYE_HEIGHT = 2.08F * MODEL_SCALE;
    public static final float FOOTFALL_RANGE = 20;
    public static final int WINDUP_TICKS = 12;
    public static final int ATTACK_TICKS = WINDUP_TICKS + 16;
    public static final int RUSH_WINDUP = 16, STAGGER_TICKS = 40;
    public static final int SWEEP_WINDUP = 16, SWEEP_FRAMES = 4, SWEEP_END = SWEEP_WINDUP + SWEEP_FRAMES + 16;
    public static final int QUAKE_WINDUP = 24, QUAKE_RADIUS = 8, QUAKE_END = QUAKE_WINDUP + QUAKE_RADIUS + 20;
    public static final int FLASH_TICKS = 40, PRECISION_TICKS = 120;
    public static final int DISASSEMBLE_TICKS = 12;
    public static final int DEBRIS_TRAVEL_TICKS = 10;
    public static final int REBUILD_TICKS = 16;
    private static final EntityDataAccessor<Long> ATTACK_START =
            SynchedEntityData.defineId(CityHusk.class, EntityDataSerializers.LONG);
    private static final EntityDataAccessor<Byte> MOVE =
            SynchedEntityData.defineId(CityHusk.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Long> MOVE_START =
            SynchedEntityData.defineId(CityHusk.class, EntityDataSerializers.LONG);
    private static final EntityDataAccessor<Integer> WALK_DISTANCE =
            SynchedEntityData.defineId(CityHusk.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Long> LAST_FOOTFALL =
            SynchedEntityData.defineId(CityHusk.class, EntityDataSerializers.LONG);
    private static final EntityDataAccessor<Integer> REASSEMBLY_FRAME =
            SynchedEntityData.defineId(CityHusk.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Long> WAKE_START =
            SynchedEntityData.defineId(CityHusk.class, EntityDataSerializers.LONG);
    private static final EntityDataAccessor<Long> HUNT_START =
            SynchedEntityData.defineId(CityHusk.class, EntityDataSerializers.LONG);
    private static final EntityDataAccessor<Long> ZERO_START =
            SynchedEntityData.defineId(CityHusk.class, EntityDataSerializers.LONG);
    public static final int ZERO_TICKS = 120;
    private static final int ROAR_TICKS = 20;
    static final int LOCK_TICKS = 400;
    public static final int WAKE_TICKS = 100;
    private static final double DETECTION_CONE = Math.cos(50 * Mth.DEG_TO_RAD);
    private static final double SWING_CONE = Math.cos(45 * Mth.DEG_TO_RAD);
    private static final double SWING_REACH = 1.35;
    static final float HEALTH = 500;
    private static final double ARMOR = 30;
    private static final double ATTACK = 20;
    private static final AttributeModifier HARD_SLAM = new AttributeModifier(
            ResourceLocation.fromNamespaceAndPath(MathMaster.MODID, "city_husk_hard_slam"), 4,
            AttributeModifier.Operation.ADD_VALUE);
    private static final double MOVEMENT = .30;
    private static final double STEP_HEIGHT = 1.0;
    private static final double PATH_RANGE = 32;
    private static final String ACTIVE_VERSION = "CityHuskCombat";

    private final CityHuskNavigation pursuit = new CityHuskNavigation(this);
    private final CityHuskCharge charge = new CityHuskCharge(this);
    private final CityHuskAreaAttack area = new CityHuskAreaAttack(this);
    private final CityHuskReassembly reassembly = new CityHuskReassembly(this);
    private BlockPos city;
    private boolean summoned;
    private long lockUntil;
    private float strikeYaw;
    private int roarDelay = 110;
    private float renderedStep, previousRenderedStep;
    private float renderedMotion, previousRenderedMotion;
    private boolean gaitInitialized;

    public CityHusk(EntityType<? extends CityHusk> type, Level level) {
        super(type, level);
        moveControl = CityHuskNavigation.steering(this);
        getNavigation().setMaxVisitedNodesMultiplier(14F);
    }

    public static AttributeSupplier.Builder createCityHuskAttributes() {
        return createMobAttributes()
                .add(Attributes.MAX_HEALTH, HEALTH).add(Attributes.ARMOR, ARMOR)
                .add(Attributes.ATTACK_DAMAGE, ATTACK).add(Attributes.MOVEMENT_SPEED, MOVEMENT)
                .add(Attributes.FOLLOW_RANGE, PATH_RANGE).add(Attributes.KNOCKBACK_RESISTANCE, .85)
                .add(Attributes.STEP_HEIGHT, STEP_HEIGHT);
    }

    @Override
    protected PathNavigation createNavigation(Level level) {
        return CityHuskNavigation.ground(this, level);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(ATTACK_START, -1L);
        builder.define(MOVE, (byte) Move.NONE.ordinal());
        builder.define(MOVE_START, -1L);
        builder.define(WALK_DISTANCE, CityHuskGait.INITIAL_DISTANCE);
        builder.define(LAST_FOOTFALL, -1L);
        builder.define(REASSEMBLY_FRAME, -1);
        builder.define(WAKE_START, -1L);
        builder.define(HUNT_START, -1L);
        builder.define(ZERO_START, -1L);
    }

    BlockPos homeCity() {
        return city;
    }

    boolean citySummoned() {
        return summoned;
    }

    boolean fullHunt() {
        return summoned && level() instanceof ServerLevel level && CityHuskResidents.get(level).encounter(city).hunting();
    }

    public Move move() {
        return Move.BY_ID[entityData.get(MOVE)];
    }

    public long moveStart() {
        return entityData.get(MOVE_START);
    }

    void showMove(Move move) {
        if (move == move()) return;
        entityData.set(MOVE, (byte)move.ordinal());
        entityData.set(MOVE_START, move == Move.NONE ? -1L : level().getGameTime());
    }

    boolean interruptForFlash(ServerPlayer player) {
        boolean precise = (charge.rushWindup() || area.slamWindup()) && inFront(getYRot(), player, SWING_CONE);
        // Abort the attack but keep the city's multiplayer lock. No delayed impact on recovery.
        cancelAttack();
        reassembly.cancel();
        stopApproach();
        showMove(precise ? Move.PRECISE_FLASH : Move.FLASH);
        return precise;
    }

    void endFlash() {
        if (move() == Move.FLASH || move() == Move.PRECISE_FLASH) showMove(Move.NONE);
    }

    void awaken(BlockPos home, float health) {
        city = home;
        summoned = true;
        setHealth(health);
        setPersistenceRequired();
        entityData.set(WAKE_START, level().getGameTime());
    }

    public int wakingTicks() {
        long start = entityData.get(WAKE_START);
        return start < 0 ? -1 : Math.clamp(level().getGameTime() - start, 0, WAKE_TICKS - 1);
    }

    private void interruptAction() {
        clearTarget();
        reassembly.cancel();
        stopApproach();
        setDeltaMovement(Vec3.ZERO);
    }

    private void stopApproach() {
        pursuit.stop();
        getMoveControl().setWantedPosition(getX(), getY(), getZ(), 0);
        resetRoarDelay();
    }

    void startHunt() {
        interruptAction();
        entityData.set(HUNT_START, level().getGameTime());
    }

    public int huntRoarTicks() {
        return elapsed(HUNT_START, ROAR_TICKS);
    }

    void beginZero(long start) {
        interruptAction();
        entityData.set(WAKE_START, -1L);
        entityData.set(HUNT_START, -1L);
        entityData.set(ZERO_START, start);
    }

    public int zeroTicks() {
        return elapsed(ZERO_START, ZERO_TICKS);
    }

    public boolean awaitingZero() {
        return level().getGameTime() < entityData.get(ZERO_START);
    }

    private int elapsed(EntityDataAccessor<Long> key, int duration) {
        long start = entityData.get(key);
        long time = level().getGameTime() - start;
        return start >= 0 && time >= 0 && time < duration ? (int) time : -1;
    }

    private boolean retiring() {
        return entityData.get(ZERO_START) >= 0;
    }

    public long attackStart() {
        return entityData.get(ATTACK_START);
    }

    public long lastFootfall() {
        return entityData.get(LAST_FOOTFALL);
    }

    public int reassemblyFrame() {
        return entityData.get(REASSEMBLY_FRAME);
    }

    void setReassemblyFrame(int frame) {
        entityData.set(REASSEMBLY_FRAME, frame);
    }

    public boolean isScattered() {
        int frame = reassemblyFrame();
        return retiring() || wakingTicks() >= 0 || frame >= DISASSEMBLE_TICKS && frame < DISASSEMBLE_TICKS + DEBRIS_TRAVEL_TICKS;
    }

    @Override
    public boolean isPickable() {
        return !isScattered() && super.isPickable();
    }

    @Override
    public boolean isPushable() {
        return !isScattered() && super.isPushable();
    }

    @Override
    protected void pushEntities() {
        if (!isScattered()) super.pushEntities();
    }

    public float walkingDistance(float partialTick) {
        return gaitInitialized ? Mth.lerp(partialTick, previousRenderedStep, renderedStep) : entityData.get(WALK_DISTANCE);
    }

    public float walkingMotion(float partialTick) {
        return Mth.lerp(partialTick, previousRenderedMotion, renderedMotion);
    }

    @Override
    public void onAddedToLevel() {
        super.onAddedToLevel();
        if (level() instanceof ServerLevel level && level.dimension().equals(DigitalDimension.LEVEL)) {
            var origin = FractalCityLayout.cityOrigin(chunkPosition());
            if (city == null && FractalCityLayout.containsCity(origin, blockPosition())) city = origin;
            if (city != null && isAlive()) {
                var index = CityHuskResidents.get(level);
                if (summoned && !index.encounter(city).owns(this)) {
                    discard();
                    return;
                }
                setPos(getX(), getY(), getZ());
                index.track(this, city);
            }
        }
    }

    @Override
    public void onRemovedFromLevel() {
        if (summoned && city != null && level() instanceof ServerLevel level && isAlive()) {
            var index = CityHuskResidents.get(level);
            index.encounter(city).rememberHealth(index, this);
        }
        if (city != null && level() instanceof ServerLevel level && getRemovalReason() != null
                && (getRemovalReason().shouldDestroy() || getRemovalReason() == RemovalReason.CHANGED_DIMENSION)) {
            CityHuskResidents.get(level).forget(level, getUUID());
        }
        super.onRemovedFromLevel();
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putBoolean(ACTIVE_VERSION, true);
        charge.saveCooldowns(tag);
        reassembly.saveCooldown(tag);
        area.saveCooldowns(tag);
        if (move() == Move.PRECISE_FLASH) tag.putBoolean("PrecisionFlash", true);
        if (city != null) tag.putLong("HomeCity", city.asLong());
        if (summoned) {
            tag.putBoolean("SummonedByCity", true);
            tag.putLong("WakeStart", entityData.get(WAKE_START));
            if (huntRoarTicks() >= 0) tag.putLong("HuntStart", entityData.get(HUNT_START));
        }
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        charge.loadCooldowns(tag);
        reassembly.loadCooldown(tag);
        area.loadCooldowns(tag);
        Long flash = getExistingDataOrNull(ModAttachments.CAMERA_FLASH_AT);
        if (flash != null) {
            showMove(tag.getBoolean("PrecisionFlash") ? Move.PRECISE_FLASH : Move.FLASH);
            entityData.set(MOVE_START, flash);
            if (!CameraFlash.stunned(this)) endFlash();
        }
        if (tag.contains("HomeCity")) city = BlockPos.of(tag.getLong("HomeCity"));
        summoned = city != null && tag.getBoolean("SummonedByCity");
        if (summoned && tag.contains("WakeStart")) entityData.set(WAKE_START, tag.getLong("WakeStart"));
        if (summoned && tag.contains("HuntStart")) entityData.set(HUNT_START, tag.getLong("HuntStart"));
        if (!tag.getBoolean(ACTIVE_VERSION) && tag.hasUUID("UUID")) {
            float healthFraction = getHealth() / getMaxHealth();
            getAttribute(Attributes.MAX_HEALTH).setBaseValue(HEALTH);
            getAttribute(Attributes.ARMOR).setBaseValue(ARMOR);
            getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(ATTACK);
            getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(MOVEMENT);
            getAttribute(Attributes.FOLLOW_RANGE).setBaseValue(PATH_RANGE);
            getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(.85);
            getAttribute(Attributes.STEP_HEIGHT).setBaseValue(STEP_HEIGHT);
            setHealth(healthFraction * getMaxHealth());
            setNoAi(false);
        }
    }

    @Override
    public boolean removeWhenFarAway(double distance) {
        return false;
    }

    @Override
    public AABB getBoundingBoxForCulling() {
        // The raised fists extend above the lintel, and a sideways sweep overhangs the shoulders.
        double reach = move() == Move.SWEEP ? 2.35 : 1.7;
        double lift = move() == Move.QUAKE ? 1.2 : 0;
        return getBoundingBox().inflate(reach, .7, reach).expandTowards(0, MODEL_HEIGHT - HEIGHT + lift, 0);
    }

    @Override
    protected void playStepSound(BlockPos pos, BlockState state) {
        // The distance clock owns the audible foot contacts.
    }

    @Override
    protected void playMuffledStepSound(BlockState state, BlockPos pos) {
        // Layered terrain sounds would fall between the animated contacts.
    }

    @Override
    public void tick() {
        Vec3 previous = position();
        super.tick();
        double distance = position().subtract(previous).horizontalDistance();
        if (level().isClientSide()) {
            tickRenderedGait(distance);
            return;
        }
        if (!isAlive() || isNoAi() || isPassenger()) {
            cancelAttack();
            reassembly.cancel();
        }
        if (!(level() instanceof ServerLevel level) || city == null || !isAlive() || isRemoved()) return;
        if (retiring()) return;
        var index = CityHuskResidents.get(level);
        if (summoned) index.encounter(city).rememberHealth(index, this);
        if (tickCount % 20 == 0 || ChunkPos.asLong(BlockPos.containing(previous)) != chunkPosition().toLong()) {
            index.track(this, city);
        }
        if (isNoAi() || reassembly.isActive() || wakingTicks() >= 0 || huntRoarTicks() >= 0) return;
        if (onGround() && distance > .001 && distance < 1.5) {
            int old = entityData.get(WALK_DISTANCE);
            int next = old + (int)Math.round(distance * CityHuskGait.UNITS_PER_BLOCK);
            entityData.set(WALK_DISTANCE, next % CityHuskGait.CYCLE);
            if (next / CityHuskGait.STEP_UNITS != old / CityHuskGait.STEP_UNITS) {
                entityData.set(LAST_FOOTFALL, level.getGameTime());
                float side = CityHuskGait.leftSupports(next) ? .67F : -.67F;
                Vec3 foot = position().add(new Vec3(side, 0, .54).yRot(-getYRot() * Mth.DEG_TO_RAD));
                if (!isSilent()) {
                    level.playSound(null, foot.x, foot.y, foot.z, ModSounds.CITY_HUSK_STEP.get(),
                            SoundSource.HOSTILE, isAggressive() ? 2.8F : 2.45F, .94F + random.nextFloat() * .12F);
                }
            }
        }
        if (--roarDelay <= 0) {
            if (level.players().stream().anyMatch(player -> eligible(player) && distanceToSqr(player) <= 26 * 26)) {
                playSound(ModSounds.CITY_HUSK_GROWL.get(), 1.1F, .92F + random.nextFloat() * .12F);
                resetRoarDelay();
            } else {
                roarDelay = 30;
            }
        }
    }

    private void tickRenderedGait(double blocks) {
        int serverStep = entityData.get(WALK_DISTANCE);
        if (!gaitInitialized || blocks >= 1.5) {
            renderedStep = serverStep;
            renderedMotion = 0;
            gaitInitialized = true;
        }
        previousRenderedStep = renderedStep;
        previousRenderedMotion = renderedMotion;
        float effort = onGround() && isAlive() && !isNoAi() && blocks < 1.5
                ? Mth.clamp((float)blocks / .055F, 0, 1) : 0;
        renderedMotion += (effort - renderedMotion) * (effort > renderedMotion ? .48F : .34F);
        if (effort > 0) {
            renderedStep += (float)blocks * CityHuskGait.UNITS_PER_BLOCK;
            float cycle = CityHuskGait.CYCLE;
            float error = serverStep - renderedStep;
            error -= (float)Math.floor(error / cycle + .5F) * cycle;
            // Position interpolation can trail the server. Preserve world travel and correct only large phase errors.
            float correction = Math.max(0, Math.abs(error) - .23F * CityHuskGait.UNITS_PER_BLOCK);
            renderedStep += Math.copySign(Math.min(64F, correction), error);
            if (renderedStep >= cycle) {
                renderedStep -= cycle;
                previousRenderedStep -= cycle;
            }
        }
    }

    private void resetRoarDelay() {
        roarDelay = 200 + random.nextInt(181);
    }

    @Override
    public void setPos(double x, double y, double z) {
        if (city == null || level().isClientSide()) {
            super.setPos(x, y, z);
            return;
        }
        Vec3 feet = CityHuskBoundary.position(this, x, y, z);
        super.setPos(feet.x, feet.y, feet.z);
    }

    @Override
    public float maxUpStep() {
        float step = super.maxUpStep();
        if (city == null) return step;
        return (float)Math.clamp(FractalCityLayout.cityInterior(city).maxY - getBoundingBox().maxY, 0, step);
    }

    @Override
    public boolean canUsePortal(boolean allowPassengers) {
        return city == null && super.canUsePortal(allowPassengers);
    }

    @Override
    public boolean canChangeDimensions(Level oldLevel, Level newLevel) {
        return city == null && super.canChangeDimensions(oldLevel, newLevel);
    }

    @Override
    public void move(MoverType type, Vec3 motion) {
        motion = CityHuskBoundary.limit(this, motion);
        if (level() instanceof ServerLevel level && type == MoverType.SELF && city != null && isAlive() && !isNoAi()
                && !isPassenger() && !charge.isActive() && !area.isActive() && !reassembly.isActive()
                && attackStart() < 0 && zza > .001F
                && (onGround() || motion.y > 0) && motion.horizontalDistanceSqr() > .0001) {
            CityHuskTerrain.clearStep(level, this, motion);
        }
        super.move(type, motion);
    }

    @Override
    public void travel(Vec3 input) {
        if (retiring() || wakingTicks() >= 0 || huntRoarTicks() >= 0) {
            setDeltaMovement(Vec3.ZERO);
            return;
        }
        if (level() instanceof ServerLevel && (reassembly.isActive() || area.isActive())) {
            double vertical = getDeltaMovement().y;
            // Roar, flash and charge leave zero velocity. Vanilla only reports a grounded
            // collision for downward travel. Probe the floor so a missing floor still cancels.
            if (area.isActive() && onGround() && vertical == 0) vertical = -.01;
            setDeltaMovement(0, vertical, 0);
            super.travel(Vec3.ZERO);
            return;
        }
        if (level() instanceof ServerLevel level && charge.isActive()) {
            if (isAlive() && !isNoAi() && !isPassenger()) {
                charge.travel(level);
                return;
            }
            charge.cancel();
        }
        super.travel(input);
    }

    @Override
    protected void customServerAiStep() {
        if (!(level() instanceof ServerLevel level) || city == null || retiring()) return;
        long now = level.getGameTime();
        boolean justWoke = wakingTicks() >= 0;
        if (justWoke) {
            if (now - entityData.get(WAKE_START) < WAKE_TICKS) return;
            entityData.set(WAKE_START, -1L);
            if (entityData.get(HUNT_START) < 0) CityHuskResidents.get(level).encounter(city).signal(level, 10);
        }
        if (huntRoarTicks() >= 0) return;
        boolean justRoared = entityData.get(HUNT_START) >= 0;
        if (justRoared) entityData.set(HUNT_START, -1L);
        if (reassembly.isActive()) {
            reassembly.tick(level);
            if (reassembly.isActive()) return;
        }
        var target = getTarget() instanceof ServerPlayer player ? player : null;
        if (!eligible(target)) {
            // Losing the opener interrupts a windup, but cannot pull back an outgoing wave.
            if (area.released() || charge.staggered()) {
                setTarget(null);
                setAggressive(false);
            } else clearTarget();
            target = null;
        }
        if (charge.isActive()) return;
        if (area.isActive()) {
            area.tick(level, target);
            return;
        }
        var encounter = summoned ? CityHuskResidents.get(level).encounter(city) : null;
        if (encounter != null && encounter.hunting()) {
            if (attackStart() < 0) {
                var next = encounter.target(level, this, target);
                if (next != null && next != target) lockOn(next, now, !justWoke && !justRoared);
                target = next;
            }
            if (target == null) return;
        } else if (target == null || now >= lockUntil) {
            var found = level.players().stream().filter(player -> eligible(player) && player != getTarget()
                            && distanceToSqr(player) <= 25 && inFront(yBodyRot, player, DETECTION_CONE) && hasLineTo(player))
                    .min(Comparator.comparingDouble(player -> distanceToSqr(player))).orElse(null);
            if (found != null) {
                lockOn(found, now, true);
                target = found;
            } else if (target != null && distanceToSqr(target) > 144) {
                clearTarget();
                target = null;
            }
        }
        if (target != null) {
            if (attackStart() >= 0) tickAttack(target, now);
            else if (charge.tryStart(level, target) || encounter != null && encounter.hunting() && area.tryStart(level, target)) {
                reassembly.resetProgress();
                stopApproach();
            } else if (canStrike(target)) startAttack(target, now);
            else if (!tryReassembly(level, target)) pursuit.approach(level, target, true);
            return;
        }
        var nearby = level.players().stream().filter(this::eligible)
                .min(Comparator.comparingDouble(player -> distanceToSqr(player))).orElse(null);
        if (nearby == null) {
            reassembly.resetProgress();
            pursuit.stop();
            return;
        }
        // A wandering city resident may follow the streets, but cannot blink to an unseen player.
        if (summoned) {
            pursuit.roam(level, nearby);
            return;
        }
        boolean needsApproach = distanceToSqr(nearby) > 14 * 14
                || Math.abs(getY() - nearby.getY()) > 1.6 || !hasLineTo(nearby);
        if (needsApproach && tryReassembly(level, nearby)) return;
        if (!needsApproach) reassembly.resetProgress();
        pursuit.approach(level, nearby, false);
    }

    private boolean tryReassembly(ServerLevel level, ServerPlayer player) {
        if (!reassembly.tryStart(level, player)) return false;
        stopApproach();
        return true;
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (retiring()) return false;
        if (isScattered() && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return false;
        if (city != null && source.getEntity() instanceof ServerPlayer attacker
                && (attacker.level() != level() || !inCity(attacker.blockPosition()))) return false;
        float health = getHealth();
        boolean accepted = super.hurt(source, amount);
        if (summoned && accepted && isAlive() && level() instanceof ServerLevel level) {
            var index = CityHuskResidents.get(level);
            var encounter = index.encounter(city);
            encounter.rememberHealth(index, this);
            if (encounter.hunting()) return true;
        }
        if (accepted && getHealth() < health && isAlive() && !isNoAi() && source.getEntity() instanceof ServerPlayer attacker
                && eligible(attacker) && attacker != getTarget()) {
            long now = level().getGameTime();
            var target = getTarget() instanceof ServerPlayer player ? player : null;
            if (!eligible(target) || (now >= lockUntil && !charge.isActive() && !reassembly.isActive())) lockOn(attacker, now, true);
        }
        return accepted;
    }

    @Override
    public void die(DamageSource source) {
        super.die(source);
        // LivingDeathEvent can be cancelled. Sleep, discard and chunk unload are not victories.
        if (summoned && dead && level() instanceof ServerLevel level) {
            var index = CityHuskResidents.get(level);
            index.encounter(city).defeated(index, this);
        }
    }

    boolean eligible(ServerPlayer player) {
        return city != null && player != null && player.level() == level()
                && CityHuskResidents.eligible(player, city);
    }

    boolean inCity(BlockPos pos) {
        return FractalCityLayout.containsCity(city, pos);
    }

    private void lockOn(ServerPlayer player, long now, boolean roar) {
        if (!reassembly.isActive()) reassembly.resetProgress();
        cancelAttack();
        pursuit.stop();
        setTarget(player);
        if (getTarget() == player) CityHuskEncounter.assist(this, player);
        lockUntil = now + LOCK_TICKS;
        setAggressive(true);
        if (roar) playSound(ModSounds.CITY_HUSK_ROAR.get(), 1.6F, .96F + random.nextFloat() * .08F);
        resetRoarDelay();
    }

    private void cancelAttack() {
        charge.cancel();
        area.cancel();
        entityData.set(ATTACK_START, -1L);
    }

    private void clearTarget() {
        if (getTarget() == null && !isAggressive() && attackStart() < 0 && !charge.isActive() && !area.isActive()) return;
        cancelAttack();
        reassembly.cancel();
        setTarget(null);
        setAggressive(false);
        pursuit.stop();
    }

    private boolean canStrike(ServerPlayer player) {
        var bounds = player.getBoundingBox();
        // The arms keep their original reach when the collision box is narrowed.
        var own = getBoundingBox().inflate(.5, 0, .5);
        double dx = Math.max(0, Math.max(bounds.minX - own.maxX, own.minX - bounds.maxX));
        double dz = Math.max(0, Math.max(bounds.minZ - own.maxZ, own.minZ - bounds.maxZ));
        return Math.abs(getY() - player.getY()) <= 1.6 && dx * dx + dz * dz <= SWING_REACH * SWING_REACH
                && hasLineTo(player);
    }

    private void startAttack(ServerPlayer player, long now) {
        reassembly.resetProgress();
        pursuit.stop();
        getMoveControl().setWantedPosition(getX(), getY(), getZ(), 0);
        strikeYaw = yawTo(player);
        face(strikeYaw);
        entityData.set(ATTACK_START, now);
    }

    private void tickAttack(ServerPlayer target, long now) {
        face(strikeYaw);
        long elapsed = now - attackStart();
        if (elapsed == WINDUP_TICKS) {
            playSound(SoundEvents.IRON_GOLEM_ATTACK, 1.2F, .67F);
            if (canStrike(target) && inFront(strikeYaw, target, SWING_CONE)) strike(target);
        }
        if (elapsed >= ATTACK_TICKS) entityData.set(ATTACK_START, -1L);
    }

    private void strike(ServerPlayer target) {
        if (level().getDifficulty() != Difficulty.HARD) {
            doHurtTarget(target);
            return;
        }
        // Vanilla difficulty scales the boosted 24-point attack to 36 against players.
        var damage = getAttribute(Attributes.ATTACK_DAMAGE);
        damage.addTransientModifier(HARD_SLAM);
        try {
            doHurtTarget(target);
        } finally {
            damage.removeModifier(HARD_SLAM);
        }
    }

    boolean hitPlayer(ServerPlayer target, float damage) {
        return eligible(target) && target.hurt(damageSources().mobAttack(this), damage);
    }

    void face(float yaw) {
        setYRot(yaw);
        setYHeadRot(yaw);
        setYBodyRot(yaw);
    }

    float yawTo(ServerPlayer player) {
        return (float) (Mth.atan2(player.getZ() - getZ(), player.getX() - getX()) * Mth.RAD_TO_DEG) - 90F;
    }

    private boolean inFront(float yaw, ServerPlayer player, double cone) {
        double dx = player.getX() - getX();
        double dz = player.getZ() - getZ();
        double distance = Math.hypot(dx, dz);
        float radians = yaw * Mth.DEG_TO_RAD;
        return distance < .001 || -Mth.sin(radians) * dx + Mth.cos(radians) * dz >= cone * distance;
    }

    private boolean hasLineTo(ServerPlayer player) {
        return clearRay(getEyePosition(), player.getEyePosition())
                || clearRay(position().add(0, 1.4, 0), player.getBoundingBox().getCenter());
    }

    private boolean clearRay(Vec3 from, Vec3 to) {
        return level().clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this))
                .getType() == HitResult.Type.MISS;
    }
}
