package com.freshfish.mathmaster.entity;

import com.freshfish.mathmaster.init.ModSounds;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.MoveControl;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public final class FittingMannequin extends Monster {
    public static final float WIDTH = .68F;
    public static final float HEIGHT = 2.32F;
    public static final int STRIDE_FRAMES = 16;
    private static final int BASE_HEALTH = 40;
    private static final int LEGACY_BASE_HEALTH = 24;
    private static final String HEALTH_BASELINE_TAG = "HealthBaseline";
    private static final EntityDimensions HEADLESS_DIMENSIONS = EntityDimensions.fixed(WIDTH, 1.89F).withEyeHeight(1.72F);
    private static final EntityDimensions CRAWLER_DIMENSIONS = EntityDimensions.fixed(.78F, .97F).withEyeHeight(.67F);
    private static final EntityDimensions HANDSTAND_DIMENSIONS = EntityDimensions.fixed(WIDTH, 2.73F).withEyeHeight(.70F);
    private static final EntityDataAccessor<Integer> STRIDE =
            SynchedEntityData.defineId(FittingMannequin.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> VARIANT =
            SynchedEntityData.defineId(FittingMannequin.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> BLINK =
            SynchedEntityData.defineId(FittingMannequin.class, EntityDataSerializers.INT);
    private static final Variant[] VARIANTS = Variant.values();
    private final Set<UUID> activeContacts = new HashSet<>();
    private final FittingMannequinPursuit pursuit = new FittingMannequinPursuit(this);
    private final FittingMannequinBlink blink = new FittingMannequinBlink(this);
    private boolean advancing;
    private int mirrorDelay;

    public enum Variant {
        WORN("worn"), WORK_APRON("work_apron"), STRIPED_KNIT("striped_knit"),
        BROKEN_ARM("broken_arm"), BROKEN_LEG("broken_leg"), HEADLESS("headless"),
        CRAWLER("crawler", 1.27F), HANDSTAND("handstand", 1.4F), FLAILING("flailing");

        private final String id;
        private final float dashSpeed;

        Variant(String id) { this(id, 1.5F); }

        Variant(String id, float dashSpeed) {
            this.id = id;
            this.dashSpeed = dashSpeed;
        }

        public String id() { return id; }

        float dashSpeed() { return dashSpeed; }

        private static Variant byName(String id) {
            for (Variant variant : VARIANTS) {
                if (variant.id.equals(id)) return variant;
            }
            return WORN;
        }
    }

    public FittingMannequin(EntityType<? extends FittingMannequin> type, Level level) {
        super(type, level);
        moveControl = new MoveControl(this) {
            @Override
            protected float rotlerp(float current, float intended, float maxChange) {
                return super.rotlerp(current, intended, Math.min(45, maxChange));
            }
        };
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, BASE_HEALTH)
                .add(Attributes.MOVEMENT_SPEED, .32)
                .add(Attributes.ATTACK_DAMAGE, 14)
                .add(Attributes.FOLLOW_RANGE, FittingMannequinPursuit.RANGE + 6)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder data) {
        super.defineSynchedData(data);
        data.define(STRIDE, 0);
        data.define(VARIANT, Variant.WORN.ordinal());
        data.define(BLINK, 0);
    }

    public int strideFrame() { return entityData.get(STRIDE); }

    public Variant variant() { return VARIANTS[entityData.get(VARIANT)]; }

    public int mirrorDelay() { return mirrorDelay; }

    /** A newly freed player gets three seconds to move away before the normal sight rules apply. */
    public boolean prepareReflection() {
        mirrorDelay = 60;
        if (level().noCollision(this)) return true;
        // A standing player can fit under a lower ceiling than most mannequin variants.
        entityData.set(VARIANT, Variant.CRAWLER.ordinal());
        return level().noCollision(this);
    }

    @Override
    public boolean checkSpawnRules(LevelAccessor level, MobSpawnType reason) {
        // Monster's path preference adds a second brightness check after spawn placement.
        return reason == MobSpawnType.NATURAL || super.checkSpawnRules(level, reason);
    }

    public int blinkFrame() { return entityData.get(BLINK); }

    void setBlinkFrame(int frame) { entityData.set(BLINK, frame); }

    public float blinkCompression(float partialTick) {
        int frame = blinkFrame();
        if (frame == 0) return 0;
        float progress = frame > 0 ? 1 - (frame - partialTick) / FittingMannequinBlink.WINDUP_TICKS
                : (-frame - partialTick) / FittingMannequinBlink.ARRIVAL_TICKS;
        return Mth.clamp(progress, 0, 1);
    }

    @Override
    public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty,
                                        MobSpawnType type, SpawnGroupData group) {
        entityData.set(VARIANT, random.nextInt(VARIANTS.length));
        return super.finalizeSpawn(level, difficulty, type, group);
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (VARIANT.equals(key)) refreshDimensions();
        if (BLINK.equals(key) && level().isClientSide && blinkFrame() == -FittingMannequinBlink.ARRIVAL_TICKS) {
            // The tracker sends the destination before its arrival frame. Snap instead of lerping through the gap.
            moveTo(lerpTargetX(), lerpTargetY(), lerpTargetZ(), lerpTargetYRot(), lerpTargetXRot());
            lerpSteps = 0;
        }
    }

    @Override
    protected EntityDimensions getDefaultDimensions(Pose pose) {
        return switch (variant()) {
            case HEADLESS -> HEADLESS_DIMENSIONS;
            case CRAWLER -> CRAWLER_DIMENSIONS;
            case HANDSTAND -> HANDSTAND_DIMENSIONS;
            default -> super.getDefaultDimensions(pose);
        };
    }

    @Override
    public boolean isPushable() { return false; }

    @Override
    public boolean canCollideWith(Entity other) {
        return (other instanceof FittingMannequin && other.isAlive()) || super.canCollideWith(other);
    }

    @Override
    public void tick() {
        AABB before = getBoundingBox();
        advancing = false;
        super.tick();
        if (!(level() instanceof ServerLevel level)) return;
        AABB after = getBoundingBox();
        if (advancing) {
            boolean moved = after.getCenter().subtract(before.getCenter()).horizontalDistanceSqr() > 1e-6;
            pursuit.noteMovement(moved);
            if (moved) {
                entityData.set(STRIDE, strideFrame() % STRIDE_FRAMES + 1);
                strikeContacts(level, before, after);
            }
        }
        activeContacts.removeIf(id -> {
            var player = level.getPlayerByUUID(id);
            return player == null || !after.intersects(player.getBoundingBox());
        });
    }

    @Override
    protected void customServerAiStep() {
        if (mirrorDelay > 0) {
            mirrorDelay--;
            stopAtCurrentPose();
            return;
        }
        var level = (ServerLevel) level();
        if (!blink.tickWindup(level, pursuit)) {
            advancing = pursuit.drive(level);
            if (blink.consider(level, pursuit)) advancing = false;
        }
        if (!advancing) stopAtCurrentPose();
    }

    private void strikeContacts(ServerLevel level, AABB before, AABB after) {
        Vec3 from = before.getCenter();
        Vec3 to = after.getCenter();
        for (ServerPlayer player : level.getEntitiesOfClass(ServerPlayer.class, before.minmax(after),
                FittingMannequin::canPursue)) {
            if (activeContacts.contains(player.getUUID())) continue;
            // Sweep the body so even a fast step needs physical contact.
            AABB swept = player.getBoundingBox().inflate(getBbWidth() * .5, getBbHeight() * .5, getBbWidth() * .5);
            if ((swept.contains(from) || swept.contains(to) || swept.clip(from, to).isPresent()) && hasLineOfSight(player)) {
                activeContacts.add(player.getUUID());
                if (doHurtTarget(player)) {
                    player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 20, 0), this);
                }
            }
        }
    }

    void interruptForFlash() {
        blink.reset();
        pursuit.resetAfterBlink();
        stopAtCurrentPose();
    }

    private void stopAtCurrentPose() {
        getMoveControl().setWantedPosition(getX(), getY(), getZ(), 0);
        setSpeed(0);
        setZza(0);
        setXxa(0);
        setDeltaMovement(0, getDeltaMovement().y, 0);
    }

    @Override
    protected float tickHeadTurn(float yaw, float animationStep) {
        // The vanilla idle body controller would catch up to the head after the player looks away.
        yBodyRot = getYRot();
        setYHeadRot(getYRot());
        return animationStep;
    }

    static boolean canPursue(ServerPlayer player) {
        return player.isAlive() && !player.isRemoved() && !player.isSpectator() && !player.isCreative();
    }

    @Override
    protected void playStepSound(BlockPos pos, BlockState state) {
        if (advancing) playSound(ModSounds.FITTING_MANNEQUIN_STEP.get(), 1.05F, .93F + random.nextFloat() * .10F);
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt(HEALTH_BASELINE_TAG, BASE_HEALTH);
        tag.putInt("StrideFrame", strideFrame());
        tag.putString("Variant", variant().id());
        if (mirrorDelay > 0) tag.putInt("MirrorDelay", mirrorDelay);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        updateLegacyHealth(tag);
        entityData.set(STRIDE, Mth.clamp(tag.getInt("StrideFrame"), 0, STRIDE_FRAMES));
        entityData.set(VARIANT, Variant.byName(tag.getString("Variant")).ordinal());
        mirrorDelay = Mth.clamp(tag.getInt("MirrorDelay"), 0, 60);
        blink.reset();
    }

    private void updateLegacyHealth(CompoundTag tag) {
        if (level().isClientSide || tag.contains(HEALTH_BASELINE_TAG) || !tag.hasUUID("UUID")
                || !tag.contains("Health", Tag.TAG_ANY_NUMERIC)) return;

        var attribute = getAttribute(Attributes.MAX_HEALTH);
        float previousMaximum = LEGACY_BASE_HEALTH;
        if (attribute.getBaseValue() == LEGACY_BASE_HEALTH) {
            previousMaximum = getMaxHealth();
            attribute.setBaseValue(BASE_HEALTH);
        } else {
            String healthId = Attributes.MAX_HEALTH.unwrapKey().orElseThrow().location().toString();
            boolean savedMaximum = tag.getList("attributes", Tag.TAG_COMPOUND).stream()
                    .anyMatch(entry -> healthId.equals(((CompoundTag) entry).getString("id")));
            if (savedMaximum || attribute.getBaseValue() != BASE_HEALTH) return;
        }
        setHealth(getHealth() / previousMaximum * getMaxHealth());
    }
}
