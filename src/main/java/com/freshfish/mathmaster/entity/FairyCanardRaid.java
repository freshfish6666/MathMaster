package com.freshfish.mathmaster.entity;

import com.freshfish.mathmaster.MathMaster;
import com.freshfish.mathmaster.dimension.FairyValleyPhases;
import com.freshfish.mathmaster.init.ModSounds;
import com.freshfish.mathmaster.worldgen.FairyValleyLayout;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.Difficulty;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

public final class FairyCanardRaid extends Entity {
    public static final int RADIUS = 30, WARNING_TICKS = 100, BOMBARDMENT_TICKS = 80, STRIKES = 26;
    private static final int AFTERMATH_TICKS = 24;
    private static final int PULSE = 10;
    private static final float DAMAGE = 20F;
    private static final ResourceKey<DamageType> AIR_RAID = ResourceKey.create(Registries.DAMAGE_TYPE,
            ResourceLocation.fromNamespaceAndPath(MathMaster.MODID, "fairy_air_raid"));
    private static final EntityDataAccessor<Integer> AGE = SynchedEntityData.defineId(FairyCanardRaid.class, EntityDataSerializers.INT);

    public FairyCanardRaid(EntityType<? extends FairyCanardRaid> type, Level level) {
        super(type, level);
        setNoGravity(true);
        noPhysics = true;
    }

    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) { builder.define(AGE, 0); }
    @Override protected void readAdditionalSaveData(CompoundTag data) {}
    @Override protected void addAdditionalSaveData(CompoundTag data) {}
    @Override public AABB getBoundingBoxForCulling() { return getBoundingBox().inflate(RADIUS + 1, 64, RADIUS + 1); }
    @Override public boolean shouldRenderAtSqrDistance(double distance) { return distance < 96 * 96; }
    public int raidAge() { return entityData.get(AGE); }

    public void announce(ServerLevel level) {
        level.playSound(null, getX(), getY(), getZ(), ModSounds.FAIRY_JET_SIREN.get(), SoundSource.HOSTILE, 1.5F, 1F);
    }

    public void advance(ServerLevel level) {
        int age = raidAge() + 1;
        if (age >= WARNING_TICKS + BOMBARDMENT_TICKS + AFTERMATH_TICKS || level.getDifficulty() == Difficulty.PEACEFUL
                || !FairyValleyPhases.get(level).unveiled(FairyValleyLayout.region(getBlockX(), getBlockZ()))) {
            discard();
            return;
        }
        entityData.set(AGE, age);
        int elapsed = age - WARNING_TICKS;
        if (elapsed < 0 || elapsed >= BOMBARDMENT_TICKS) return;
        if (elapsed % PULSE == 0) damageExposed(level);
        if (elapsed % 6 == 0 && elapsed / 3 < STRIKES) {
            Vec3 point = strike(elapsed / 3);
            var column = BlockPos.containing(point);
            if (level.hasChunkAt(column)) {
                double y = level.getHeight(Heightmap.Types.MOTION_BLOCKING, column.getX(), column.getZ());
                level.playSound(null, point.x, y, point.z, ModSounds.FAIRY_JET_IMPACT.get(), SoundSource.HOSTILE,
                        1.65F, .88F + random.nextFloat() * .24F);
            }
        }
    }

    public Vec3 strike(int index) {
        double rotation = (getUUID().getLeastSignificantBits() & 0xFFFF) * Math.TAU / 65536;
        double radius = (RADIUS - 1.5) * Math.sqrt((double) index / (STRIKES - 1));
        double angle = index * 2.3999632297 + rotation;
        return position().add(radius * Math.cos(angle), 0, radius * Math.sin(angle));
    }

    private void damageExposed(ServerLevel level) {
        var column = new AABB(getX() - RADIUS, level.getMinBuildHeight(), getZ() - RADIUS,
                getX() + RADIUS, level.getMaxBuildHeight(), getZ() + RADIUS).inflate(.01, 0, .01);
        var source = new DamageSource(level.registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(AIR_RAID));
        for (var target : level.getEntitiesOfClass(LivingEntity.class, column, LivingEntity::isAlive)) {
            double x = target.getX() - getX(), z = target.getZ() - getZ();
            if (x * x + z * z > RADIUS * RADIUS || !exposedToSky(level, target)) continue;
            if (target instanceof Player player) {
                if (!player.isCreative() && !player.isSpectator()) player.hurt(source, DAMAGE);
            } else {
                target.hurt(source, DAMAGE * .20F);
            }
        }
    }

    public static boolean exposedToSky(ServerLevel level, LivingEntity target) {
        Vec3 head = new Vec3(target.getX(), target.getBoundingBox().maxY + .002, target.getZ());
        if (head.y >= level.getMaxBuildHeight()) return true;
        return level.clip(new ClipContext(head, new Vec3(head.x, level.getMaxBuildHeight() + .5, head.z),
                ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, target)).getType() == HitResult.Type.MISS;
    }
}
