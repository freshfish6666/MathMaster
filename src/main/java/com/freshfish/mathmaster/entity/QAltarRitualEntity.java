package com.freshfish.mathmaster.entity;

import com.freshfish.mathmaster.init.ModEntities;
import com.freshfish.mathmaster.ritual.QAltarSummoning;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;

/** A common clock for all observers, including players who start tracking halfway through the ritual. */
public final class QAltarRitualEntity extends Entity {
    public static final int SNAP = 70, FREEZE = 92, SHATTER = 100, ARRIVAL = 110, END = 120;
    private static final EntityDataAccessor<Long> START = SynchedEntityData.defineId(QAltarRitualEntity.class, EntityDataSerializers.LONG);
    private static final EntityDataAccessor<Direction> FACING = SynchedEntityData.defineId(QAltarRitualEntity.class, EntityDataSerializers.DIRECTION);
    private static final EntityDataAccessor<Integer> OWNER = SynchedEntityData.defineId(QAltarRitualEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> LOCKED_LOOK = SynchedEntityData.defineId(QAltarRitualEntity.class, EntityDataSerializers.FLOAT);
    private BlockPos root;
    private UUID summoner;
    private boolean finishing;

    public QAltarRitualEntity(EntityType<? extends QAltarRitualEntity> type, Level level) {
        super(type, level);
        noPhysics = true;
        setNoGravity(true);
    }

    public static QAltarRitualEntity begin(ServerLevel level, BlockPos root, Direction facing, ServerPlayer player) {
        var ritual = new QAltarRitualEntity(ModEntities.Q_ALTAR_RITUAL.get(), level);
        ritual.root = root.immutable();
        ritual.summoner = player.getUUID();
        ritual.setPos(QAltarSummoning.center(root, facing));
        ritual.entityData.set(START, level.getGameTime());
        ritual.entityData.set(FACING, facing);
        ritual.entityData.set(OWNER, player.getId());
        return ritual;
    }

    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(START, Long.MIN_VALUE);
        builder.define(FACING, Direction.SOUTH);
        builder.define(OWNER, -1);
        builder.define(LOCKED_LOOK, 0F);
    }

    public Direction facing() { return entityData.get(FACING); }
    public boolean matches(BlockPos pos, Direction direction) {
        return pos.equals(root) && direction == facing() && !isRemoved();
    }
    public float age(float partial) {
        long start = entityData.get(START);
        return start == Long.MIN_VALUE ? 0 : Mth.clamp(level().getGameTime() - start + partial, 0, END);
    }
    public float lookYaw() {
        return age(0) >= FREEZE ? entityData.get(LOCKED_LOOK) : currentLook();
    }
    private float currentLook() {
        var player = level().getEntity(entityData.get(OWNER));
        if (player == null) return 0;
        float yaw = (float)Math.toDegrees(Math.atan2(player.getZ() - getZ(), player.getX() - getX())) - 90;
        return Mth.clamp(Mth.wrapDegrees(facing().toYRot() - yaw), -48, 48);
    }

    @Override public boolean shouldRenderAtSqrDistance(double distance) { return distance <= 96 * 96; }
    @Override public AABB getBoundingBoxForCulling() { return getBoundingBox().inflate(4); }
    @Override public boolean isAttackable() { return false; }
    @Override public boolean isInvulnerable() { return true; }

    @Override public void tick() {
        if (isRemoved()) return;
        super.tick();
        if (!(level() instanceof ServerLevel server)) return;
        int t = (int)age(0);
        if (finishing) {
            if (t >= END) discard();
            return;
        }
        if (root == null || summoner == null) { discard(); return; }
        if (!(server.getPlayerByUUID(summoner) instanceof ServerPlayer player)
                || !player.isAlive() || player.isRemoved() || player.isSpectator()
                || server.getDifficulty() == Difficulty.PEACEFUL
                || !QAltarSummoning.complete(server, root, facing(), true)) {
            QAltarSummoning.restore(server, root, facing());
            discard();
            return;
        }
        if (t >= ARRIVAL) {
            finishing = true;
            if (!QAltarSummoning.finish(server, root, facing(), player)) {
                QAltarSummoning.restore(server, root, facing());
                QAltarSummoning.message(player, "failed");
                discard();
            } else {
                sound(SoundEvents.ARMOR_EQUIP_DIAMOND.value(), 1.2F, .86F);
            }
            return;
        }
        switch (t) {
            case FREEZE -> entityData.set(LOCKED_LOOK, currentLook());
            case 1 -> sound(SoundEvents.BEACON_ACTIVATE, .75F, .58F);
            case 15, 31, 45, 56 -> sound(SoundEvents.GRINDSTONE_USE, .58F, .55F + t * .006F);
            case 22, 42, 54, 64 -> sound(SoundEvents.CHAIN_HIT, .9F, .68F + t * .008F);
            case SNAP -> {
                sound(SoundEvents.CHAIN_BREAK, 1.7F, .82F);
                fragments(server, Blocks.GOLD_BLOCK, 18);
            }
            case 78, 85 -> sound(SoundEvents.DEEPSLATE_BREAK, .85F, .75F);
            case SHATTER -> {
                sound(SoundEvents.DEEPSLATE_BREAK, 2F, .55F);
                sound(SoundEvents.STONE_BREAK, 1.9F, .9F);
                sound(SoundEvents.GLASS_BREAK, .68F, .68F);
                fragments(server, Blocks.POLISHED_BASALT, 65);
                fragments(server, Blocks.GOLD_BLOCK, 24);
                server.sendParticles(ParticleTypes.POOF, getX(), getY() + 1.1, getZ(), 15, .46, .66, .32, .06);
            }
        }
    }

    private void fragments(ServerLevel level, Block block, int count) {
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, block.defaultBlockState()),
                getX(), getY() + 1.35, getZ(), count, .48, .75, .3, .13);
    }

    private void sound(SoundEvent sound, float volume, float pitch) {
        level().playSound(null, getX(), getY() + 1, getZ(), sound, SoundSource.BLOCKS, volume, pitch);
    }

    @Override protected void addAdditionalSaveData(CompoundTag tag) {}
    @Override protected void readAdditionalSaveData(CompoundTag tag) {}
}
