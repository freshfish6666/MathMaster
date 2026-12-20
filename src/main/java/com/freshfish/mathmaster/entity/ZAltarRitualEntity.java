package com.freshfish.mathmaster.entity;

import com.freshfish.mathmaster.init.ModEntities;
import com.freshfish.mathmaster.ritual.ZAltarRays;
import com.freshfish.mathmaster.ritual.ZAltarSummoning;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;

/** Temporary server-owned ritual, with one synchronized start for rendering and late tracking. */
public final class ZAltarRitualEntity extends Entity {
    private static final EntityDataAccessor<Long> START = SynchedEntityData.defineId(ZAltarRitualEntity.class, EntityDataSerializers.LONG);
    private BlockPos root;
    private Direction facing;
    private UUID summoner;
    private boolean finishing;
    public ZAltarRitualEntity(EntityType<? extends ZAltarRitualEntity> type, Level level) {
        super(type, level); noPhysics = true; setNoGravity(true);
    }
    public static ZAltarRitualEntity begin(ServerLevel level, BlockPos root, Direction facing, UUID summoner) {
        var ritual = new ZAltarRitualEntity(ModEntities.Z_ALTAR_RITUAL.get(), level);
        ritual.root = root.immutable(); ritual.facing = facing; ritual.summoner = summoner;
        ritual.setPos(ZAltarSummoning.spawnPosition(root, facing).add(0, 1, 0));
        ritual.entityData.set(START, level.getGameTime());
        return ritual;
    }
    public boolean matches(BlockPos root, Direction facing) { return root.equals(this.root) && facing == this.facing; }
    public float progress(float partial) {
        long start = entityData.get(START);
        return start == Long.MIN_VALUE ? 0 : Mth.clamp((level().getGameTime() - start + partial) / ZAltarRays.DURATION, 0, 1);
    }
    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) { builder.define(START, Long.MIN_VALUE); }
    @Override public boolean shouldRenderAtSqrDistance(double distance) { return distance <= 96 * 96; }
    @Override public AABB getBoundingBoxForCulling() { return getBoundingBox().inflate(ZAltarRays.MAX_LENGTH + .2); }
    @Override public boolean isAttackable() { return false; }
    @Override public void tick() {
        if (isRemoved() || finishing) return;
        super.tick();
        if (!(level() instanceof ServerLevel server)) return;
        if (root == null || facing == null || summoner == null || !ZAltarSummoning.allowedDimension(server)
                || server.getDifficulty() == Difficulty.PEACEFUL || !ZAltarSummoning.complete(server, root, facing)) { discard(); return; }
        if (!(server.getPlayerByUUID(summoner) instanceof ServerPlayer player)
                || !player.isAlive() || player.isRemoved()) { discard(); return; }
        if (server.getGameTime() - entityData.get(START) < ZAltarRays.DURATION) return;
        finishing = true; // Set before spawn/protection hooks, which can re-enter interactions or entity ticks.
        try {
            if (!ZAltarSummoning.finish(server, root, facing, player)) ZAltarSummoning.message(player, "failed");
        } finally { discard(); }
    }
    // Type.noSave keeps active rituals out of chunks. Old Z altar block states/NBT are untouched.
    @Override protected void addAdditionalSaveData(CompoundTag tag) {}
    @Override protected void readAdditionalSaveData(CompoundTag tag) { root = null; facing = null; summoner = null; }
}
