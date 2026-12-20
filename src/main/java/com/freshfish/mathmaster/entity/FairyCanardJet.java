package com.freshfish.mathmaster.entity;

import com.freshfish.mathmaster.dimension.FairyValleyPhases;
import com.freshfish.mathmaster.worldgen.FairyValleyLayout;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public final class FairyCanardJet extends Entity {
    public static final float WIDTH = 4.1F, HEIGHT = .98F;
    public static final double SPEED = 1.55;
    private static final EntityDataAccessor<Boolean> FESTIVE = SynchedEntityData.defineId(FairyCanardJet.class, EntityDataSerializers.BOOLEAN);
    private Vec3 direction;
    private long region;
    private boolean usesValleyPhase;
    private int age, flightTicks;

    public FairyCanardJet(EntityType<? extends FairyCanardJet> type, Level level) {
        super(type, level);
        setNoGravity(true);
        noPhysics = true;
    }

    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) { builder.define(FESTIVE, true); }
    @Override protected void readAdditionalSaveData(CompoundTag data) {}
    @Override protected void addAdditionalSaveData(CompoundTag data) {}
    @Override public AABB getBoundingBoxForCulling() { return getBoundingBox().inflate(1.15, .5, 1.15); }
    public boolean festive() { return entityData.get(FESTIVE); }

    public void plan(Vec3 anchor, Vec3 direction, double height, int halfTicks, boolean usesValleyPhase, boolean festive) {
        this.direction = direction;
        this.usesValleyPhase = usesValleyPhase;
        flightTicks = 2 * halfTicks;
        region = FairyValleyLayout.region(Mth.floor(anchor.x), Mth.floor(anchor.z));
        Vec3 start = new Vec3(anchor.x, height, anchor.z).subtract(direction.scale(halfTicks * SPEED));
        float yaw = (float) (Math.atan2(-direction.x, direction.z) * Mth.RAD_TO_DEG);
        moveTo(start.x, start.y, start.z, yaw, 0);
        setDeltaMovement(direction.scale(SPEED));
        entityData.set(FESTIVE, festive);
    }

    // Level ticks own movement even while the aircraft is outside entity simulation distance.
    public void advance(ServerLevel server) {
        if (direction == null || age++ >= flightTicks || !server.hasChunkAt(blockPosition())) {
            discard();
            return;
        }
        Vec3 next = position().add(direction.scale(SPEED));
        if (!server.hasChunkAt(BlockPos.containing(next))) { discard(); return; }
        setPos(next);
        if (usesValleyPhase) entityData.set(FESTIVE, !FairyValleyPhases.get(server).unveiled(region));
    }
}
