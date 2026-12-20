package com.freshfish.mathmaster.entity;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.Difficulty;

final class FairyValleyFlowerSpikeCast {
    private static final int CAST_INTERVAL = 240;
    private static final double RANGE_SQUARED = 16 * 16;

    private FairyFlowerSpikes field;
    private FairyFlowerSpikes.Variant nextVariant = FairyFlowerSpikes.Variant.LINES;
    private long nextCast;

    void tick(FairyValleyFlower flower, ServerLevel level) {
        if (flower.isNoAi() || level.getDifficulty() == Difficulty.PEACEFUL) {
            cancel();
            return;
        }
        long now = level.getGameTime();
        if (now < nextCast || field != null && !field.isRemoved()) return;

        var target = findTarget(flower, level);
        if (target != null) {
            float yaw = (float) (Mth.atan2(flower.getX() - target.getX(), target.getZ() - flower.getZ()) * Mth.RAD_TO_DEG);
            field = FairyFlowerSpikes.spawn(flower, level, nextVariant, yaw);
            if (field != null) {
                nextVariant = nextVariant == FairyFlowerSpikes.Variant.LINES
                        ? FairyFlowerSpikes.Variant.WAVES : FairyFlowerSpikes.Variant.LINES;
                nextCast = now + CAST_INTERVAL;
                return;
            }
        }
        nextCast = now + 5;
    }

    void cancel() {
        if (field == null) return;
        field.discard();
        field = null;
    }

    void untrack(ServerLevel level) {
        if (field == null) return;
        field.retire();
        FairyFlowerEffectCleanup.discardAfterTick(level, field);
        field = null;
    }

    private static ServerPlayer findTarget(FairyValleyFlower flower, ServerLevel level) {
        ServerPlayer nearest = null;
        double best = RANGE_SQUARED;
        for (var player : level.players()) {
            if (!player.isAlive() || player.isCreative() || player.isSpectator()
                    || Math.abs(player.getY() - flower.getY()) > 4.5) continue;
            double distance = player.distanceToSqr(flower);
            if (distance <= best && flower.hasLineOfSight(player)) {
                nearest = player;
                best = distance;
            }
        }
        return nearest;
    }
}
