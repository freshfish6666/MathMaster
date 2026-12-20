package com.freshfish.mathmaster.entity;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Extrapolate a visible movement sample only as far as the terrain permits. */
final class SteveIntercept {
    private static final double MAX_LEAD = 2.75;
    private static final double SAMPLE_SPACING = .25;

    private SteveIntercept() {}

    static Vec3 projectedFeet(ServerLevel level, LivingEntity opponent, Vec3 velocity, double ticks) {
        Vec3 lead = velocity.multiply(1, 0, 1).scale(ticks);
        if (lead.lengthSqr() > MAX_LEAD * MAX_LEAD) {
            lead = lead.normalize().scale(MAX_LEAD);
        }
        int samples = Mth.ceil(lead.length() / SAMPLE_SPACING);
        Vec3 feet = opponent.position();
        if (samples == 0) {
            return feet;
        }
        Vec3 step = lead.scale(1.0 / samples);
        AABB body = opponent.getBoundingBox().deflate(.002);
        for (int i = 0; i < samples; i++) {
            AABB sweep = body.expandTowards(step);
            if (!level.hasChunksAt(BlockPos.containing(sweep.minX, sweep.minY, sweep.minZ),
                    BlockPos.containing(sweep.maxX, sweep.maxY, sweep.maxZ))
                    || !level.getWorldBorder().isWithinBounds(sweep)
                    || !SteveEntity.isInForest(level, BlockPos.containing(feet.add(step)))
                    || !level.noBlockCollision(opponent, sweep)) {
                break;
            }
            body = body.move(step);
            // Don't bet on a jump that the player hasn't made yet.
            if (opponent.onGround() && level.noBlockCollision(opponent, body.move(0, -.6, 0))) {
                break;
            }
            feet = feet.add(step);
        }
        return feet;
    }
}
