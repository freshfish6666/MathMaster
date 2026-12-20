package com.freshfish.mathmaster.entity;

import com.freshfish.mathmaster.advancement.MathAdvancements;
import com.freshfish.mathmaster.dimension.DigitalDimension;
import com.freshfish.mathmaster.dimension.FairyValleyPhases;
import com.freshfish.mathmaster.worldgen.FairyValleyLayout;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.IntArrayTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.damagesource.DamageContainer;

public final class FairyValleyFlower extends PathfinderMob {
    public static final float WIDTH = 1.32F, HEIGHT = 1.51F;
    private static final double RANGE = 24;
    private static final double WAKE_RANGE = 12;
    private static final int CHECK_INTERVAL = 5;
    private static final float CONTACT_DAMAGE = 10F;
    private static final double BASE_ARMOR = 20;
    private static final String ARMOR_UPDATED_TAG = "MathMasterArmorUpdated";
    private static final float BOSS_HEIGHT = 12;
    private static final double BOSS_MODEL_RADIUS = 6.25;
    private static final EntityDimensions BOSS_DIMENSIONS = EntityDimensions.fixed(3.6F, BOSS_HEIGHT).withEyeHeight(8.5F);
    private static final EntityDataAccessor<Boolean> BOSS_FORM = SynchedEntityData.defineId(FairyValleyFlower.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Long> SWEEP_START = SynchedEntityData.defineId(FairyValleyFlower.class, EntityDataSerializers.LONG);
    private static final EntityDataAccessor<Float> SWEEP_YAW = SynchedEntityData.defineId(FairyValleyFlower.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Boolean> SWEEP_REVERSED = SynchedEntityData.defineId(FairyValleyFlower.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Long> PETAL_SPIN_START = SynchedEntityData.defineId(FairyValleyFlower.class, EntityDataSerializers.LONG);
    private static final EntityDataAccessor<Float> PETAL_SPIN_YAW = SynchedEntityData.defineId(FairyValleyFlower.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Long> ULTIMATE_START = SynchedEntityData.defineId(FairyValleyFlower.class, EntityDataSerializers.LONG);
    private static final EntityDataAccessor<Float> ULTIMATE_YAW = SynchedEntityData.defineId(FairyValleyFlower.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<CompoundTag> ULTIMATE_LEAVES = SynchedEntityData.defineId(FairyValleyFlower.class, EntityDataSerializers.COMPOUND_TAG);
    private static final EntityDataAccessor<CompoundTag> RED_TIDE_REACH = SynchedEntityData.defineId(FairyValleyFlower.class, EntityDataSerializers.COMPOUND_TAG);
    private static final EntityDataAccessor<Integer> ULTIMATE_LOAD = SynchedEntityData.defineId(FairyValleyFlower.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Long> LEAF_SLASH_START = SynchedEntityData.defineId(FairyValleyFlower.class, EntityDataSerializers.LONG);
    private static final EntityDataAccessor<Float> LEAF_SLASH_YAW = SynchedEntityData.defineId(FairyValleyFlower.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Integer> LEAF_FIRST_SIDE = SynchedEntityData.defineId(FairyValleyFlower.class, EntityDataSerializers.INT);
    private final FairyValleyFlowerSweep sweep = new FairyValleyFlowerSweep();
    private final FairyValleyFlowerPetalSpin petalSpin = new FairyValleyFlowerPetalSpin();
    private final FairyValleyFlowerSpikeCast spikeCast = new FairyValleyFlowerSpikeCast();
    private final FairyValleyFlowerMusicCast musicCast = new FairyValleyFlowerMusicCast();
    private final FairyValleyFlowerUltimate ultimate = new FairyValleyFlowerUltimate();
    private final ServerBossEvent bossBar = new ServerBossEvent(getDisplayName(),
            BossEvent.BossBarColor.PURPLE, BossEvent.BossBarOverlay.PROGRESS);
    private Long bossRegion;
    private final Set<UUID> contributors = new HashSet<>();
    private Long trackedRegion;
    private BlockPos checkedPosition;
    private long nextGroundSearch;

    public FairyValleyFlower(EntityType<? extends FairyValleyFlower> type, Level level) {
        super(type, level);
        setNoGravity(true);
        bossBar.setVisible(false);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 500).add(Attributes.ARMOR, BASE_ARMOR)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1).add(Attributes.MOVEMENT_SPEED, 0);
    }

    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(BOSS_FORM, false);
        builder.define(SWEEP_START, -1L);
        builder.define(SWEEP_YAW, 0F);
        builder.define(SWEEP_REVERSED, false);
        builder.define(PETAL_SPIN_START, -1L);
        builder.define(PETAL_SPIN_YAW, 0F);
        builder.define(ULTIMATE_START, -1L).define(ULTIMATE_YAW, 0F).define(ULTIMATE_LOAD, 0);
        builder.define(ULTIMATE_LEAVES, new CompoundTag()).define(RED_TIDE_REACH, new CompoundTag());
        builder.define(LEAF_SLASH_START, -1L).define(LEAF_SLASH_YAW, 0F).define(LEAF_FIRST_SIDE, -1);
    }

    public boolean isBossForm() { return entityData.get(BOSS_FORM); }

    @Override protected int getBaseExperienceReward() {
        return isBossForm() ? 50 : 5;
    }

    @Override protected ResourceKey<LootTable> getDefaultLootTable() {
        var normal = super.getDefaultLootTable();
        return isBossForm() ? ResourceKey.create(Registries.LOOT_TABLE, normal.location().withSuffix("_boss")) : normal;
    }

    public long sweepStarted() { return entityData.get(SWEEP_START); }
    public float sweepYaw() { return entityData.get(SWEEP_YAW); }
    public boolean sweepReversed() { return entityData.get(SWEEP_REVERSED); }
    public long petalSpinStarted() { return entityData.get(PETAL_SPIN_START); }
    public float petalSpinYaw() { return entityData.get(PETAL_SPIN_YAW); }
    public long leafSlashStarted() { return entityData.get(LEAF_SLASH_START); }
    public float leafSlashYaw() { return entityData.get(LEAF_SLASH_YAW); }
    public int leafFirstSide() { return entityData.get(LEAF_FIRST_SIDE); }
    public long ultimateStarted() { return entityData.get(ULTIMATE_START); }
    public float ultimateYaw() { return entityData.get(ULTIMATE_YAW); }
    public int ultimateLoad() { return entityData.get(ULTIMATE_LOAD); }
    public int[] ultimateLeaves() { return entityData.get(ULTIMATE_LEAVES).getIntArray("Value"); }
    public int[] redTideReach() { return entityData.get(RED_TIDE_REACH).getIntArray("Value"); }

    void setUltimateLoad(int count) { entityData.set(ULTIMATE_LOAD, count); }
    void setUltimateLeaves(int[] leaves) { entityData.set(ULTIMATE_LEAVES, tagArray(leaves)); }
    void setRedTideReach(int[] ranges) { entityData.set(RED_TIDE_REACH, tagArray(ranges)); }

    private static CompoundTag tagArray(int[] values) {
        var tag = new CompoundTag();
        tag.putIntArray("Value", values);
        return tag;
    }

    void beginUltimate(long now, float aim) {
        setUltimateLoad(0);
        aimUltimate(aim);
        entityData.set(ULTIMATE_START, now);
    }

    void aimUltimate(float aim) {
        entityData.set(ULTIMATE_YAW, aim);
        setYRot(aim);
        setYBodyRot(aim);
        setYHeadRot(aim);
    }

    void endUltimate() {
        entityData.set(ULTIMATE_START, -1L);
        setUltimateLeaves(new int[0]);
        setRedTideReach(new int[0]);
        setUltimateLoad(0);
    }

    @Override public boolean isInvulnerableTo(DamageSource source) {
        long began = ultimateStarted();
        if (began >= 0 && level().getGameTime() - began < FairyValleyFlowerUltimate.END
                && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return true;
        return super.isInvulnerableTo(source);
    }

    FairyValleyFlowerPetalSpin petalSpin() { return petalSpin; }
    boolean ownsMusicBox(UUID id) { return isBossForm() && musicCast.owns(id); }
    void musicBoxDestroyed(FairyFlowerMusicBox box, long now, boolean playerKilled) {
        musicCast.boxDestroyed(box, now, playerKilled);
    }

    void beginPetalSpin(ServerLevel level, long now) {
        entityData.set(PETAL_SPIN_YAW, getYRot());
        entityData.set(PETAL_SPIN_START, now);
        petalSpin.tick(this, level, 0);
    }

    void endPetalSpin() {
        entityData.set(PETAL_SPIN_START, -1L);
        petalSpin.reset();
    }

    void beginLeafSlash(long now, float yaw, int firstSide) {
        entityData.set(LEAF_SLASH_YAW, yaw);
        entityData.set(LEAF_FIRST_SIDE, firstSide);
        entityData.set(LEAF_SLASH_START, now);
    }

    void endLeafSlash() { entityData.set(LEAF_SLASH_START, -1L); }

    void beginSweep(long now, float yaw, boolean reversed) {
        updateSweepYaw(yaw);
        entityData.set(SWEEP_REVERSED, reversed);
        entityData.set(SWEEP_START, now);
    }

    void updateSweepYaw(float yaw) { entityData.set(SWEEP_YAW, yaw); }

    void endSweep() { entityData.set(SWEEP_START, -1L); }

    float faceSweepTarget(ServerPlayer player) {
        float aim = (float) (Mth.atan2(getX() - player.getX(), player.getZ() - getZ()) * Mth.RAD_TO_DEG);
        float yaw = Mth.wrapDegrees(Mth.approachDegrees(getYRot(), aim, 7));
        setYRot(yaw);
        setYBodyRot(yaw);
        setYHeadRot(yaw);
        return Math.abs(Mth.wrapDegrees(aim - yaw));
    }

    @Override public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (BOSS_FORM.equals(key)) refreshDimensions();
    }

    @Override protected EntityDimensions getDefaultDimensions(Pose pose) {
        return isBossForm() ? BOSS_DIMENSIONS : super.getDefaultDimensions(pose);
    }

    @Override public AABB getBoundingBoxForCulling() {
        if (!isBossForm()) return super.getBoundingBoxForCulling();
        var bounds = bossModelBounds();
        if (ultimateStarted() >= 0) return bounds.inflate(FairyFlowerRedTide.REACH, 4, FairyFlowerRedTide.REACH);
        if (petalSpinStarted() >= 0) return bounds.inflate(1.5, 0, 1.5).expandTowards(0, 2, 0);
        if (sweepStarted() >= 0) return bounds.inflate(1.5, 0, 1.5).expandTowards(0, -3, 0);
        return bounds;
    }

    @Override protected Component getTypeName() {
        return isBossForm() ? Component.translatable("entity.mathmaster.fairy_flower.boss") : super.getTypeName();
    }

    @Override public void setCustomName(Component name) {
        super.setCustomName(name);
        bossBar.setName(getDisplayName());
    }

    @Override public void startSeenByPlayer(ServerPlayer player) {
        super.startSeenByPlayer(player);
        if (bossBar.isVisible()) updateBossBarProgress();
        // Track viewers while hidden so a flower can awaken for players already in range.
        bossBar.addPlayer(player);
    }

    @Override public void stopSeenByPlayer(ServerPlayer player) {
        super.stopSeenByPlayer(player);
        bossBar.removePlayer(player);
    }

    private void updateBossBarVisibility() {
        boolean visible = isBossForm() && isAlive();
        if (visible) {
            bossBar.setName(getDisplayName());
            updateBossBarProgress();
        }
        bossBar.setVisible(visible);
    }

    private void updateBossBarProgress() {
        bossBar.setProgress(Mth.clamp(getHealth() / getMaxHealth(), 0, 1));
    }

    @Override public boolean canChangeDimensions(Level oldLevel, Level newLevel) {
        return !isBossForm() && super.canChangeDimensions(oldLevel, newLevel);
    }

    public Awakening awaken(ServerPlayer player) {
        var level = player.serverLevel();
        if (!isAlive() || level != level()) return Awakening.UNAVAILABLE;
        if (isBossForm()) return Awakening.ALREADY_AWAKE;
        if (!canRootAt(level, position())) return Awakening.BLOCKED;
        updateValleyPresence(level);
        if (trackedRegion != null && !FairyValleyPhases.get(level).canAwaken(trackedRegion)) return Awakening.VALLEY_LIMIT;
        becomeBoss(level, trackedRegion, player);
        return Awakening.AWAKENED;
    }

    public void awakenForValley(ServerLevel level, long region, ServerPlayer player) {
        if (isBossForm() || !isAlive() || isRemoved() || trackedRegion == null || trackedRegion != region
                || FairyValleyLayout.region(getBlockX(), getBlockZ()) != region
                || !FairyValleyPhases.isInValley(level, blockPosition())) return;
        var phases = FairyValleyPhases.get(level);
        if (!phases.unveiled(region) || !phases.canAwaken(region)) return;
        if (!canRootAt(level, position())) {
            // Retry the current footprint immediately, but scan up to 60 alternatives at most once per second.
            if (level.getGameTime() < nextGroundSearch) return;
            nextGroundSearch = level.getGameTime() + 20;
            Vec3 openGround = nearbyOpenGround(level, region);
            if (openGround == null) return;
            setPos(openGround);
        }
        becomeBoss(level, region, player);
    }

    private void becomeBoss(ServerLevel level, Long region, ServerPlayer player) {
        if (player != null) {
            float yaw = (float) (Mth.atan2(getX() - player.getX(), player.getZ() - getZ()) * Mth.RAD_TO_DEG);
            setYRot(yaw);
            setYBodyRot(yaw);
            setYHeadRot(yaw);
        }
        bossRegion = region;
        entityData.set(BOSS_FORM, true);
        updateBossBarVisibility();
        if (region != null) FairyValleyPhases.get(level).lockForFlower(level, region, getUUID(), player);
    }

    private boolean canRootAt(ServerLevel level, Vec3 point) {
        var bounds = BOSS_DIMENSIONS.makeBoundingBox(point);
        return level.getWorldBorder().isWithinBounds(bounds)
                && level.hasChunksAt(Mth.floor(bounds.minX), Mth.floor(bounds.minZ), Mth.floor(bounds.maxX), Mth.floor(bounds.maxZ))
                && level.noBlockCollision(this, bounds) && !level.containsAnyLiquid(bounds);
    }

    private Vec3 nearbyOpenGround(ServerLevel level, long region) {
        for (int radius : new int[]{2, 4, 8, 12, 16}) {
            for (int i = 0; i < 12; i++) {
                double bearing = i * Math.TAU / 12;
                int x = getBlockX() + (int) Math.round(radius * Math.cos(bearing));
                int z = getBlockZ() + (int) Math.round(radius * Math.sin(bearing));
                if (FairyValleyLayout.region(x, z) != region) continue;
                var chunk = level.getChunkSource().getChunkNow(x >> 4, z >> 4);
                if (chunk == null) continue;
                var ground = new BlockPos(x, chunk.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x & 15, z & 15), z);
                var feet = ground.above();
                var point = Vec3.atBottomCenterOf(feet);
                if (FairyValleyPhases.isInValley(level, feet) && level.getBlockState(ground).isFaceSturdy(level, ground, Direction.UP)
                        && canRootAt(level, point) && level.getEntitiesOfClass(FairyValleyFlower.class,
                        BOSS_DIMENSIONS.makeBoundingBox(point), other -> other != this && other.isAlive()).isEmpty()) return point;
            }
        }
        return null;
    }

    private AABB bossModelBounds() {
        return new AABB(getX() - BOSS_MODEL_RADIUS, getY(), getZ() - BOSS_MODEL_RADIUS,
                getX() + BOSS_MODEL_RADIUS, getY() + BOSS_HEIGHT, getZ() + BOSS_MODEL_RADIUS);
    }

    // This runs before the Post hook can turn a dormant flower into a boss.
    @Override public void onDamageTaken(DamageContainer damage) {
        super.onDamageTaken(damage);
        if (isBossForm() && damage.getNewDamage() > 0 && damage.getSource().getEntity() instanceof ServerPlayer player
                && !player.isSpectator() && !player.isFakePlayer()) contributors.add(player.getUUID());
    }

    @Override public void die(DamageSource source) {
        boolean wasDead = dead;
        super.die(source);
        if (!wasDead && dead && !isAlive() && isBossForm() && !source.is(DamageTypes.GENERIC_KILL)
                && !source.is(DamageTypes.FELL_OUT_OF_WORLD) && level() instanceof ServerLevel level) {
            for (UUID id : contributors) MathAdvancements.award(level.getServer(), id, "digital/flower");
            contributors.clear();
        }
    }

    @Override public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt(ARMOR_UPDATED_TAG, 2);
        if (isBossForm()) {
            tag.putBoolean("BossForm", true);
            if (!contributors.isEmpty()) {
                var ids = new ListTag();
                for (UUID id : contributors) ids.add(NbtUtils.createUUID(id));
                tag.put("Contributors", ids);
            }
            if (bossRegion != null) tag.putLong("BossRegion", bossRegion);
            tag.put("MusicBoxes", musicCast.save());
            tag.putLong("UltimateNextCast", ultimate.saveCooldown());
        }
    }

    @Override public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        bossRegion = tag.contains("BossRegion", Tag.TAG_LONG) ? tag.getLong("BossRegion") : null;
        entityData.set(BOSS_FORM, tag.getBoolean("BossForm") || bossRegion != null);
        contributors.clear();
        if (isBossForm()) {
            for (var entry : tag.getList("Contributors", Tag.TAG_INT_ARRAY)) {
                if (entry instanceof IntArrayTag id && id.size() == 4) contributors.add(NbtUtils.loadUUID(id));
            }
        }
        musicCast.load(tag.getCompound("MusicBoxes"));
        ultimate.loadCooldown(tag.getLong("UltimateNextCast"));
        if (!level().isClientSide) {
            var armor = getAttribute(Attributes.ARMOR);
            // Existing NBT uses no marker for 0 armor and a true byte for 10 armor.
            int armorVersion = tag.getInt(ARMOR_UPDATED_TAG);
            double base = armor.getBaseValue();
            if ((armorVersion == 0 && base == 0) || (armorVersion == 1 && base == 10)) {
                armor.setBaseValue(BASE_ARMOR);
            }
            // A saved valley boss must validate its lock on the server thread before showing its bar.
            if (!DigitalDimension.LEVEL.equals(level().dimension())) updateBossBarVisibility();
        }
    }

    @Override public void onAddedToLevel() {
        super.onAddedToLevel();
        if (isAlive() && level() instanceof ServerLevel level) {
            updateValleyPresence(level);
            updateBossBarVisibility();
        }
    }

    private void updateValleyPresence(ServerLevel level) {
        if (!DigitalDimension.LEVEL.equals(level.dimension())) return;
        var phases = FairyValleyPhases.get(level);
        if (bossRegion != null && !phases.hasBoss(bossRegion, getUUID())) returnToSmallForm(level);
        checkedPosition = blockPosition();
        Long region = bossRegion;
        if (region == null && FairyValleyPhases.isInValley(level, checkedPosition)) {
            region = FairyValleyLayout.region(getBlockX(), getBlockZ());
        }
        if (Objects.equals(region, trackedRegion)) return;
        if (trackedRegion != null) phases.untrackFlower(level, trackedRegion, this, true, false);
        trackedRegion = region;
        if (region == null) return;
        phases.trackFlower(region, this);
        if (isBossForm() && bossRegion == null) {
            if (phases.canAwaken(region)) {
                bossRegion = region;
                phases.lockForFlower(level, region, getUUID(), null);
            } else {
                returnToSmallForm(level);
            }
        }
    }

    private void returnToSmallForm(ServerLevel level) {
        contributors.clear();
        bossRegion = null;
        entityData.set(BOSS_FORM, false);
        musicCast.forEachLoadedBox(level, box -> FairyFlowerEffectCleanup.discardAfterTick(level, box));
        musicCast.load(new CompoundTag());
        ultimate.loadCooldown(0);
    }

    public void confirmValleyDeath(ServerLevel level, boolean playerKilled) {
        if (trackedRegion == null) return;
        FairyValleyPhases.get(level).untrackFlower(level, trackedRegion, this, true, playerKilled);
        trackedRegion = null;
    }

    @Override public void onRemovedFromLevel() {
        super.onRemovedFromLevel();
        if (!(level() instanceof ServerLevel level)) return;
        bossBar.removeAllPlayers();
        spikeCast.untrack(level);
        if (ultimateStarted() >= 0) ultimate.cancel(this, level.getGameTime());
        var reason = getRemovalReason();
        if (reason != null && reason.shouldDestroy()) {
            musicCast.forEachLoadedBox(level, box -> FairyFlowerEffectCleanup.discardAfterTick(level, box));
        }
        if (trackedRegion != null && reason != null) {
            FairyValleyPhases.get(level).untrackFlower(level, trackedRegion, this,
                    reason.shouldDestroy() || reason == RemovalReason.CHANGED_DIMENSION, false);
            trackedRegion = null;
        }
    }

    @Override public void travel(Vec3 input) { setDeltaMovement(Vec3.ZERO); }
    @Override public boolean isPushable() { return false; }
    @Override public boolean isInWall() { return !isBossForm() && super.isInWall(); }
    @Override public void knockback(double strength, double x, double z) {}
    @Override public boolean removeWhenFarAway(double distance) { return false; }

    @Override public void playerTouch(Player player) {
        if (isBossForm() && isAlive() && !isNoAi() && player instanceof ServerPlayer && player.isAlive()
                && !player.isCreative() && !player.isSpectator() && getBoundingBox().intersects(player.getBoundingBox())) {
            FairyValleyTank.hurtPlayer(player, damageSources().mobAttack(this), CONTACT_DAMAGE, CONTACT_DAMAGE, CONTACT_DAMAGE);
        }
    }

    @Override public void tick() {
        super.tick();
        if (level() instanceof ServerLevel level) {
            if (isAlive() && !isBossForm() && !blockPosition().equals(checkedPosition)) updateValleyPresence(level);
            if (!isAlive()) {
                bossBar.setVisible(false);
                if (sweepStarted() >= 0) endSweep();
                if (petalSpinStarted() >= 0) endPetalSpin();
                if (leafSlashStarted() >= 0) endLeafSlash();
                spikeCast.cancel();
                if (ultimateStarted() >= 0) ultimate.cancel(this, level.getGameTime());
                musicCast.forEachLoadedBox(level, Entity::discard);
            } else if (isBossForm()) {
                if (!contributors.isEmpty() && getHealth() >= getMaxHealth()) contributors.clear();
                updateBossBarProgress();
                if (!ultimate.tick(this, level)) {
                    sweep.tick(this, level);
                    spikeCast.tick(this, level);
                    musicCast.tick(this, level);
                }
            }
            else if ((tickCount + getId()) % CHECK_INTERVAL == 0) checkPlayers(level);
        }
    }

    private void checkPlayers(ServerLevel level) {
        var players = level.getEntitiesOfClass(ServerPlayer.class, getBoundingBox().inflate(RANGE));
        if (players.isEmpty()) return;
        // A watcher freezes the idle animation only. Check everyone for awakening before the gaze veto.
        if (trackedRegion != null) {
            checkApproach(level, trackedRegion, players);
            if (isBossForm()) return;
        }
        var head = getEyePosition();
        ServerPlayer nearest = null;
        double nearestDistance = RANGE * RANGE;
        for (var player : players) {
            if (player.isSpectator() || !player.isAlive()) continue;
            Vec3 towardFlower = head.subtract(player.getEyePosition());
            double distance = towardFlower.lengthSqr();
            if (distance > RANGE * RANGE) continue;
            double gaze = player.getViewVector(1).dot(towardFlower);
            if (gaze > 0 && gaze * gaze >= distance * .90 && player.hasLineOfSight(this)) return;

            if (distance >= nearestDistance) continue;
            Vec3 facing = Vec3.directionFromRotation(0, player.getYRot());
            double horizontalDot = facing.x * towardFlower.x + facing.z * towardFlower.z;
            if (horizontalDot < 0 && horizontalDot * horizontalDot >= towardFlower.horizontalDistanceSqr() * .25) {
                nearest = player;
                nearestDistance = distance;
            }
        }
        if (nearest == null) return;
        double x = nearest.getX() - getX(), z = nearest.getZ() - getZ();
        float yaw = (float) (Math.atan2(-x, z) * Mth.RAD_TO_DEG);
        float next = Mth.wrapDegrees(Mth.approachDegrees(getYRot(), yaw, 28));
        setYRot(next);
        setYBodyRot(next);
        setYHeadRot(next);
    }

    private void checkApproach(ServerLevel level, long region, List<ServerPlayer> players) {
        var phases = FairyValleyPhases.get(level);
        if (!phases.unveiled(region) || !phases.canAwaken(region)) return;
        ServerPlayer nearest = null;
        double best = WAKE_RANGE * WAKE_RANGE;
        for (var player : players) {
            if (!player.isAlive() || player.isSpectator() || player.isCreative()) continue;
            double distance = player.distanceToSqr(this);
            if (distance > best || FairyValleyLayout.region(player.getBlockX(), player.getBlockZ()) != region
                    || !FairyValleyPhases.isInValley(player)) continue;
            nearest = player;
            best = distance;
        }
        if (nearest != null) awakenForValley(level, region, nearest);
    }

    public enum Awakening { AWAKENED, UNAVAILABLE, BLOCKED, ALREADY_AWAKE, VALLEY_LIMIT }
}
