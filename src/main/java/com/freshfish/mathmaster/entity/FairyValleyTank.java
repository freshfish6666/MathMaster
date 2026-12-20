package com.freshfish.mathmaster.entity;

import com.freshfish.mathmaster.MathMaster;
import com.freshfish.mathmaster.dimension.DigitalDimension;
import com.freshfish.mathmaster.dimension.FairyValleyPhases;
import com.freshfish.mathmaster.dimension.FairyValleyTankSpawns;
import com.freshfish.mathmaster.event.MannequinJoint;
import com.freshfish.mathmaster.init.ModEntities;
import com.freshfish.mathmaster.init.ModSounds;
import com.freshfish.mathmaster.worldgen.FairyValleyLayout;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.registries.Registries;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.world.Difficulty;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.EventHooks;
import org.joml.Vector3f;

public final class FairyValleyTank extends PathfinderMob {
    public static final float WIDTH = 2.3F, LENGTH = 4.6F, HEIGHT = 2.6F;
    public static final double BORE_Y = 2.023, BARREL_PIVOT = 0.9775, BARREL_LENGTH = 2.6605;
    private static final double DETECT = 40, FIRE_RANGE = 36;
    private static final double STROLL_SPEED = 0.036, CHASE_SPEED = 0.057;
    private static final int AIM_TICKS = 24, LOCK_TICKS = 5, RELOAD_TICKS = 64;
    private static final DustParticleOptions CHARGE_SPARK =
            new DustParticleOptions(new Vector3f(1F, .55F, .19F), 1.25F);
    private static final TagKey<Block> BREAKABLE = TagKey.create(Registries.BLOCK,
            ResourceLocation.fromNamespaceAndPath(MathMaster.MODID, "fairy_valley_tank_breakable"));
    private static final EntityDataAccessor<Boolean> DARK = SynchedEntityData.defineId(FairyValleyTank.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> HATCHING = SynchedEntityData.defineId(FairyValleyTank.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Float> TURRET = SynchedEntityData.defineId(FairyValleyTank.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> PITCH = SynchedEntityData.defineId(FairyValleyTank.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Integer> SHOT = SynchedEntityData.defineId(FairyValleyTank.class, EntityDataSerializers.INT);
    private BlockPos home;
    private Vec3 strollTarget;
    private int nextStroll, aimTicks, lockTicks, reloadTicks, blockedTicks;
    private int renderedShot, recoilTicks;
    private int broodRemaining;
    private float oldVisualTurret, visualTurret, oldVisualPitch, visualPitch;

    public FairyValleyTank(EntityType<? extends FairyValleyTank> type, Level level) {
        super(type, level);
        xpReward = 8;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 100).add(Attributes.ARMOR, 16)
                .add(Attributes.ARMOR_TOUGHNESS, 4).add(Attributes.KNOCKBACK_RESISTANCE, 1)
                .add(Attributes.MOVEMENT_SPEED, 0.10).add(Attributes.FOLLOW_RANGE, DETECT);
    }

    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DARK, false).define(HATCHING, false).define(TURRET, 0F).define(PITCH, 0F).define(SHOT, 0);
    }

    public boolean darkLook() { return entityData.get(DARK); }

    @Override protected ResourceKey<LootTable> getDefaultLootTable() {
        var normal = super.getDefaultLootTable();
        return level() instanceof ServerLevel level && onBackSide(level)
                ? ResourceKey.create(Registries.LOOT_TABLE, normal.location().withSuffix("_reverse")) : normal;
    }

    public boolean hatching() { return entityData.get(HATCHING); }
    public float turretYaw() { return entityData.get(TURRET); }
    public float barrelPitch() { return entityData.get(PITCH); }
    public int shotSerial() { return entityData.get(SHOT); }
    public float visualTurret(float partialTick) { return Mth.rotLerp(partialTick, oldVisualTurret, visualTurret); }
    public float visualPitch(float partialTick) { return Mth.lerp(partialTick, oldVisualPitch, visualPitch); }
    public float visualRecoil(float partialTick) { return Math.max(0, recoilTicks - partialTick) * .024F; }

    @Override public void knockback(double strength, double x, double z) {}
    @Override public boolean isPushable() { return false; }

    @Override protected AABB makeBoundingBox() { return hull(position(), getYRot()); }
    @Override public void setYRot(float angle) {
        super.setYRot(angle);
        setBoundingBox(makeBoundingBox());
    }
    @Override public AABB getBoundingBoxForCulling() {
        double reach = BARREL_PIVOT + BARREL_LENGTH + .2;
        return new AABB(getX() - reach, getY() - .45, getZ() - reach,
                getX() + reach, getY() + HEIGHT + .8, getZ() + reach);
    }

    public static AABB hull(Vec3 pos, float yaw) {
        double angle = yaw * Mth.DEG_TO_RAD;
        double cosine = Math.abs(Math.cos(angle)), sine = Math.abs(Math.sin(angle));
        double x = (WIDTH * cosine + LENGTH * sine) * .5;
        double z = (WIDTH * sine + LENGTH * cosine) * .5;
        return new AABB(pos.x - x, pos.y, pos.z - z, pos.x + x, pos.y + HEIGHT, pos.z + z);
    }

    private static boolean valley(Level level, BlockPos pos) {
        return DigitalDimension.LEVEL.equals(level.dimension()) && pos.getY() >= 88
                && level.getBiome(pos).is(FairyValleyLayout.BIOME);
    }

    private static boolean sameRegion(BlockPos a, BlockPos b) {
        return FairyValleyLayout.region(a.getX(), a.getZ()) == FairyValleyLayout.region(b.getX(), b.getZ());
    }

    public boolean canAttackInValley() {
        return isAlive() && level() instanceof ServerLevel level && level.getDifficulty() != Difficulty.PEACEFUL
                && onBackSide(level);
    }

    private boolean onBackSide(ServerLevel level) {
        return valley(level, blockPosition()) && FairyValleyPhases.get(level).unveiled(
                FairyValleyLayout.region(getBlockX(), getBlockZ()));
    }

    boolean validVictim(Player player) {
        return player.isAlive() && !player.isSpectator() && !player.isCreative()
                && player.level() == level() && valley(level(), player.blockPosition())
                && sameRegion(blockPosition(), player.blockPosition());
    }

    @Override protected void customServerAiStep() {
        if (!(level() instanceof ServerLevel level)) return;
        if (home == null) home = blockPosition();
        boolean active = canAttackInValley();
        entityData.set(DARK, onBackSide(level));
        if (!active) {
            reloadTicks = 0;
            setTarget(null);
            stroll(level);
            tickTurret(level, null);
            return;
        }
        var target = getTarget() instanceof Player player && validVictim(player) && distanceToSqr(player) <= DETECT * DETECT
                ? player : null;
        if (target == null) {
            aimTicks = 0;
            lockTicks = 0;
            target = level.getNearestPlayer(getX(), getY(), getZ(), DETECT,
                    candidate -> candidate instanceof Player player && validVictim(player)
                            && MannequinJoint.withinSight(this, player, DETECT));
            setTarget(target);
        }
        if (target == null) stroll(level);
        else steer(level, target.position(), CHASE_SPEED, 10F);
        tickTurret(level, target);
    }

    private void tickTurret(ServerLevel level, Player target) {
        if (reloadTicks > 0) reloadTicks--;
        if (target == null) {
            aimTicks = 0;
            lockTicks = 0;
            entityData.set(TURRET, Mth.approachDegrees(turretYaw(), getYRot(), 4F));
            entityData.set(PITCH, Mth.approach(barrelPitch(), 0, 2));
            return;
        }
        if (lockTicks > 0) {
            if (--lockTicks == 0) {
                fire(level);
                aimTicks = 0;
                reloadTicks = RELOAD_TICKS;
            } else {
                showCharge(level);
            }
            return;
        }

        Vec3 point = target.getBoundingBox().getCenter();
        float wantedYaw = yawTo(point);
        float yaw = Mth.wrapDegrees(Mth.approachDegrees(turretYaw(), wantedYaw, 11F));
        Vec3 delta = point.subtract(breech(yaw));
        float wantedPitch = (float) (Math.atan2(-delta.y, delta.horizontalDistance()) * Mth.RAD_TO_DEG);
        float reachablePitch = Mth.clamp(wantedPitch, -24F, 20F);
        float pitch = Mth.approach(barrelPitch(), reachablePitch, 5F);
        entityData.set(TURRET, yaw);
        entityData.set(PITCH, pitch);
        if (reloadTicks > 0 || distanceToSqr(target) > FIRE_RANGE * FIRE_RANGE
                || Math.abs(reachablePitch - wantedPitch) > 3F || !hasLineOfSight(target)
                || delta.dot(Vec3.directionFromRotation(pitch, yaw)) <= BARREL_LENGTH + FairyTankShell.SIZE) {
            aimTicks = 0;
            return;
        }
        if (aimTicks < AIM_TICKS && aimTicks % 7 == 0) {
            Vec3 muzzle = muzzle();
            level.playSound(null, muzzle.x, muzzle.y, muzzle.z, ModSounds.FAIRY_TANK_CHARGE.get(),
                    getSoundSource(), .85F, .76F + aimTicks * .022F);
        }
        aimTicks = Math.min(aimTicks + 1, AIM_TICKS);
        showCharge(level);
        if (aimTicks == AIM_TICKS && Math.abs(Mth.wrapDegrees(yaw - wantedYaw)) <= 3F
                && Math.abs(pitch - wantedPitch) <= 3F) {
            lockTicks = LOCK_TICKS;
            Vec3 muzzle = muzzle();
            level.sendParticles(ParticleTypes.ELECTRIC_SPARK, muzzle.x, muzzle.y, muzzle.z, 7, .09, .09, .09, .065);
            level.playSound(null, muzzle.x, muzzle.y, muzzle.z, SoundEvents.IRON_TRAPDOOR_CLOSE,
                    getSoundSource(), .8F, 1.3F);
        }
    }

    private void showCharge(ServerLevel level) {
        Vec3 direction = Vec3.directionFromRotation(barrelPitch(), turretYaw());
        Vec3 right = direction.cross(new Vec3(0, 1, 0)).normalize();
        Vec3 up = right.cross(direction);
        double radius = Mth.lerp(aimTicks / (float) AIM_TICKS, .30, .035);
        double angle = tickCount * .85;
        Vec3 spark = muzzle().add(right.scale(Math.cos(angle) * radius)).add(up.scale(Math.sin(angle) * radius));
        level.sendParticles(CHARGE_SPARK, spark.x, spark.y, spark.z, aimTicks < AIM_TICKS / 2 ? 2 : 4,
                .025, .025, .025, 0);
    }

    private void stroll(ServerLevel level) {
        if (strollTarget != null && (tickCount >= nextStroll || position().distanceToSqr(strollTarget) < 2 || blockedTicks >= 8)) {
            strollTarget = null;
            nextStroll = tickCount + 25 + random.nextInt(32);
        }
        if (strollTarget == null) {
            stopDriving();
            if (tickCount < nextStroll) return;
            nextStroll = tickCount + 70 + random.nextInt(65);
            var pos = home.offset(random.nextInt(23) - 11, 0, random.nextInt(23) - 11);
            strollTarget = valley(level, pos) ? Vec3.atBottomCenterOf(pos) : null;
            blockedTicks = 0;
        }
        if (strollTarget != null && !steer(level, strollTarget, STROLL_SPEED, 6F)) strollTarget = null;
    }

    private boolean steer(ServerLevel level, Vec3 target, double speed, float turnRate) {
        float wanted = yawTo(target);
        turn(level, wanted, turnRate);
        if (Math.abs(Mth.wrapDegrees(wanted - getYRot())) > 45) {
            stopDriving();
            return true;
        }
        if (drive(level, speed)) return true;
        stopDriving();
        return false;
    }

    private boolean drive(ServerLevel level, double speed) {
        Vec3 forward = Vec3.directionFromRotation(0, getYRot());
        var nose = BlockPos.containing(position().add(forward.scale(LENGTH * .5 + speed)));
        if (!level.hasChunkAt(nose.getX(), nose.getZ()) || !valley(level, nose)
                || !sameRegion(blockPosition(), nose) || !level.getFluidState(nose).isEmpty()) return false;
        var planned = forward.scale(speed);
        if (canAttackInValley()) breakObstacles(level, planned);
        setDeltaMovement(planned.x, getDeltaMovement().y, planned.z);
        return true;
    }

    private void breakObstacles(ServerLevel level, Vec3 step) {
        var ahead = getBoundingBox().move(step);
        if (level.noBlockCollision(this, ahead) || !EventHooks.canEntityGrief(level, this)) return;
        int budget = 3;
        for (var pos : BlockPos.betweenClosed(Mth.floor(ahead.minX), Mth.floor(ahead.minY + .001), Mth.floor(ahead.minZ),
                Mth.floor(ahead.maxX), Mth.floor(ahead.maxY), Mth.floor(ahead.maxZ))) {
            if (!level.hasChunkAt(pos.getX(), pos.getZ())) continue;
            var state = level.getBlockState(pos);
            if (!state.is(BREAKABLE) || state.hasBlockEntity() || !state.canEntityDestroy(level, pos, this)) continue;
            boolean obstructs = state.getCollisionShape(level, pos).toAabbs().stream()
                    .anyMatch(box -> box.move(pos).intersects(ahead));
            if (obstructs && EventHooks.onEntityDestroyBlock(this, pos, state)
                    && level.destroyBlock(pos, !state.is(BlockTags.DIRT), this)
                    && --budget == 0) break;
        }
    }

    private void turn(ServerLevel level, float wanted, float limit) {
        float yaw = Mth.approachDegrees(getYRot(), wanted, limit);
        var turned = hull(position(), yaw);
        if (level.noBlockCollision(this, turned)) {
            setYRot(yaw);
        }
    }

    private float yawTo(Vec3 position) {
        double dx = position.x - getX(), dz = position.z - getZ();
        return (float) (Math.atan2(-dx, dz) * Mth.RAD_TO_DEG);
    }

    private Vec3 breech(float yaw) {
        return position().add(0, BORE_Y, 0).add(Vec3.directionFromRotation(0, yaw).scale(BARREL_PIVOT));
    }

    private Vec3 muzzle() {
        return breech(turretYaw()).add(Vec3.directionFromRotation(barrelPitch(), turretYaw()).scale(BARREL_LENGTH + .08));
    }

    private void fire(ServerLevel level) {
        if (!canAttackInValley()) return;
        Vec3 direction = Vec3.directionFromRotation(barrelPitch(), turretYaw());
        Vec3 origin = breech(turretYaw());
        Vec3 muzzle = muzzle();
        if (level.clip(new ClipContext(origin, muzzle, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this))
                .getType() != HitResult.Type.MISS) return;
        var shell = ModEntities.FAIRY_TANK_SHELL.get().create(level);
        if (shell == null) return;
        shell.setOwner(this);
        shell.setPos(muzzle.subtract(0, FairyTankShell.SIZE / 2.0, 0));
        shell.shoot(direction.x, direction.y, direction.z, 1.3F, 0);
        if (level.addFreshEntity(shell)) {
            entityData.set(SHOT, shotSerial() + 1);
            level.sendParticles(ParticleTypes.SMALL_FLAME, muzzle.x, muzzle.y, muzzle.z, 5, .08, .08, .08, .075);
            level.sendParticles(ParticleTypes.SMOKE, muzzle.x, muzzle.y, muzzle.z, 8, .14, .14, .14, .10);
            playSound(SoundEvents.GENERIC_EXPLODE.value(), 1.25F, .82F);
        }
    }

    @Override public void tick() {
        Vec3 before = position();
        super.tick();
        if (level().isClientSide) {
            oldVisualTurret = visualTurret;
            oldVisualPitch = visualPitch;
            visualTurret = Mth.approachDegrees(visualTurret, turretYaw(), 16F);
            visualPitch = Mth.approach(visualPitch, barrelPitch(), 7F);
            recoilTicks = renderedShot == shotSerial() ? Math.max(0, recoilTicks - 1) : 6;
            renderedShot = shotSerial();
            if (darkLook() && tickCount % 16 == 0) shedBloodDrop();
        }
        if (level().isClientSide || !isAlive()) return;
        Vec3 moved = position().subtract(before);
        blockedTicks = horizontalCollision && moved.horizontalDistanceSqr() < .0002 ? blockedTicks + 1 : 0;
    }

    private void shedBloodDrop() {
        boolean left = tickCount % 32 == 0;
        Vec3 drop = new Vec3(left ? -1.20 : 1.20, 1.22, left ? -.45 : .72)
                .yRot(-getYRot() * Mth.DEG_TO_RAD).add(position());
        // Terrain particles use gravity and sample the dark red block texture.
        var blood = new BlockParticleOption(ParticleTypes.BLOCK, Blocks.NETHER_WART_BLOCK.defaultBlockState());
        level().addParticle(blood, drop.x, drop.y, drop.z, 0, -.55, 0);
    }

    @Override public void playerTouch(Player player) {
        if (canAttackInValley() && validVictim(player) && getBoundingBox().intersects(player.getBoundingBox())
                && insideHull(player) && hasLineOfSight(player)) {
            hurtPlayer(player, damageSources().mobAttack(this), 10F, 7F, 4F);
        }
    }

    private boolean insideHull(Player player) {
        var forward = Vec3.directionFromRotation(0, getYRot());
        var side = new Vec3(forward.z, 0, -forward.x);
        var delta = player.position().subtract(position());
        double padding = player.getBbWidth() * .5 * (Math.abs(forward.x) + Math.abs(forward.z));
        return Math.abs(delta.dot(forward)) <= LENGTH * .5 + padding
                && Math.abs(delta.dot(side)) <= WIDTH * .5 + padding;
    }

    static boolean hurtPlayer(Player player, DamageSource source, float hard, float normal, float easy) {
        return switch (player.level().getDifficulty()) {
            case PEACEFUL -> false;
            case EASY -> player.hurt(source, source.scalesWithDifficulty() ? (easy - 1) * 2 : easy);
            case NORMAL -> player.hurt(source, normal);
            case HARD -> player.hurt(source, source.scalesWithDifficulty() ? hard / 1.5F : hard);
        };
    }

    private void stopDriving() { setDeltaMovement(0, getDeltaMovement().y, 0); }

    @Override public void die(DamageSource source) {
        boolean alreadyDead = dead;
        super.die(source);
        if (!alreadyDead && dead && level() instanceof ServerLevel level && valley(level, blockPosition())) {
            broodRemaining = 3 + random.nextInt(3);
            entityData.set(HATCHING, true);
            playSound(SoundEvents.IRON_TRAPDOOR_CLOSE, 1.0F, .67F);
        }
    }

    @Override protected void tickDeath() {
        if (broodRemaining > 0 && level() instanceof ServerLevel level) {
            if (deathTime == 7) playSound(SoundEvents.IRON_TRAPDOOR_OPEN, 1.0F, .81F);
            if (deathTime >= 15 && deathTime <= 19) {
                int batch = deathTime == 15 ? 2 : deathTime == 19 ? broodRemaining : 1;
                for (int i = 0; i < batch && broodRemaining > 0; i++) {
                    if (!FairyValleyTankSpawns.hatchSpider(level, blockPosition())) break;
                    broodRemaining--;
                    level.sendParticles(ParticleTypes.SMOKE, getX(), getY() + .55, getZ(), 5, .8, .15, .65, .05);
                }
            }
        }
        super.tickDeath();
    }

    @Override public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (home != null) tag.putLong("ValleyHome", home.asLong());
        if (broodRemaining > 0) tag.putInt("ValleyBrood", broodRemaining);
    }

    @Override public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        home = tag.contains("ValleyHome") ? BlockPos.of(tag.getLong("ValleyHome")) : null;
        broodRemaining = getHealth() <= 0F ? Mth.clamp(tag.getInt("ValleyBrood"), 0, 5) : 0;
        entityData.set(HATCHING, broodRemaining > 0);
        entityData.set(TURRET, getYRot());
    }
}
