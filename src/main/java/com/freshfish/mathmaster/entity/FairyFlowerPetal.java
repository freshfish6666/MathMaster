package com.freshfish.mathmaster.entity;

import net.minecraft.core.BlockPos;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;

public final class FairyFlowerPetal extends Projectile {
    public static final float SIZE = .36F;
    static final double SPEED = 1.05;
    private static final double HIT_MARGIN = SIZE / 2;
    private static final int LIFETIME = 14;

    public FairyFlowerPetal(EntityType<? extends FairyFlowerPetal> type, Level level) {
        super(type, level);
        setNoGravity(true);
    }

    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) {}

    @Override public void tick() {
        var from = position();
        var to = from.add(getDeltaMovement());
        super.tick();
        if (level() instanceof ServerLevel level) {
            if (!(getOwner() instanceof FairyValleyFlower flower) || !flower.isAlive() || flower.isNoAi()
                    || flower.petalSpinStarted() < 0 || level.getDifficulty() == Difficulty.PEACEFUL
                    || !level.hasChunkAt(BlockPos.containing(to))) {
                discard();
                return;
            }
            var block = blockImpact(level, from, to);
            boolean blocked = block.getType() == HitResult.Type.BLOCK;
            var end = blocked ? block.getLocation() : to;
            for (var player : level.getEntitiesOfClass(ServerPlayer.class, new AABB(from, end).inflate(HIT_MARGIN),
                    player -> player.isAlive() && !player.isCreative() && !player.isSpectator())) {
                var body = player.getBoundingBox().inflate(HIT_MARGIN);
                if (body.contains(from) || body.clip(from, end).isPresent()) {
                    flower.petalSpin().hit(flower, this, player, level.getGameTime());
                }
            }
            if (blocked || tickCount >= LIFETIME) {
                discard();
                return;
            }
        }
        setPos(to);
    }

    static BlockHitResult blockImpact(Level level, Vec3 from, Vec3 to) {
        return level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER,
                ClipContext.Fluid.NONE, CollisionContext.empty()));
    }
}
