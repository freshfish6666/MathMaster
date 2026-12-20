package com.freshfish.mathmaster.event;

import static com.freshfish.mathmaster.event.QChain.RANGE;

import com.freshfish.mathmaster.entity.AlgebraCondemnedEntity;
import com.freshfish.mathmaster.entity.CityHusk;
import com.freshfish.mathmaster.entity.FairyValleyFlower;
import com.freshfish.mathmaster.entity.FiveEntity;
import com.freshfish.mathmaster.entity.FourEntity;
import com.freshfish.mathmaster.entity.GeometryHolderEntity;
import com.freshfish.mathmaster.entity.SteveEntity;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.entity.PartEntity;

/** A cast keeps its original contact point. An entity carries that point with it while moving. */
record QChainAnchor(@Nullable Entity target, @Nullable BlockHitResult block, Vec3 offset, boolean pullSelf) {
    static QChainAnchor aim(ServerPlayer player) {
        var level = player.serverLevel();
        Vec3 eye = player.getEyePosition();
        Vec3 direction = player.calculateViewVector(player.getXRot(), player.getYRot()).normalize();
        Vec3 end = eye.add(direction.scale(RANGE));
        if (!loaded(level, new AABB(eye, end))) return new QChainAnchor(null, null, end, false);
        // Vanilla clips exclude their far endpoint. Extend only the test ray and enforce the actual limit below.
        Vec3 ray = end.add(direction.scale(.001));
        var wall = clip(player, eye, ray);
        boolean blocked = wall.getType() == HitResult.Type.BLOCK && eye.distanceToSqr(wall.getLocation()) <= RANGE * RANGE + 1e-6;
        Vec3 point = blocked ? wall.getLocation() : end;
        Entity best = null;
        double nearest = blocked ? eye.distanceToSqr(point) : RANGE * RANGE + 1e-6;
        for (var entity : level.getEntities(player, new AABB(eye, point).inflate(.25))) {
            if (!eligible(player, entity)) continue;
            var bounds = entity.getBoundingBox();
            if (entity instanceof ItemEntity) bounds = bounds.inflate(.13);
            Vec3 hit = bounds.clip(eye, ray).orElse(null);
            if (hit == null || eye.distanceToSqr(hit) >= nearest) continue;
            // The wider aim tolerance for small drops must not reach through thin geometry.
            if (entity instanceof ItemEntity) {
                hit = boundsOfDrop(entity, hit);
                if (eye.distanceToSqr(hit) >= nearest || clip(player, eye, hit).getType() != HitResult.Type.MISS) continue;
            }
            nearest = eye.distanceToSqr(hit);
            best = entity;
            point = hit;
        }
        if (best != null) return new QChainAnchor(best, null, point.subtract(best.position()), boss(best));
        return new QChainAnchor(null, blocked ? wall : null, point, blocked);
    }

    private static Vec3 boundsOfDrop(Entity entity, Vec3 hit) {
        var box = entity.getBoundingBox();
        return new Vec3(Mth.clamp(hit.x, box.minX, box.maxX), Mth.clamp(hit.y, box.minY, box.maxY),
                Mth.clamp(hit.z, box.minZ, box.maxZ));
    }

    private static boolean boss(Entity entity) {
        if (entity instanceof PartEntity<?> part) entity = part.getParent();
        return entity.getType().is(Tags.EntityTypes.BOSSES) || entity instanceof SteveEntity
                || entity instanceof FourEntity || entity instanceof FiveEntity || entity instanceof CityHusk
                || entity instanceof GeometryHolderEntity || entity instanceof AlgebraCondemnedEntity
                || entity instanceof FairyValleyFlower flower && flower.isBossForm();
    }

    private static boolean eligible(ServerPlayer player, Entity entity) {
        if (!entity.isAlive() || entity.isRemoved() || entity.isSpectator() || entity.level() != player.level()) return false;
        if (entity instanceof ItemEntity drop) {
            return !drop.getItem().isEmpty() && (drop.getTarget() == null || player.getUUID().equals(drop.getTarget()));
        }
        if (!entity.isPickable() || player.isAlliedTo(entity)) return false;
        if (boss(entity)) return true;
        return entity instanceof Mob mob && !mob.isPassenger() && !mob.isVehicle() && MannequinJoint.ordinaryEnemy(mob);
    }

    private static BlockHitResult clip(ServerPlayer player, Vec3 from, Vec3 to) {
        return player.level().clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
    }

    static boolean loaded(ServerLevel level, AABB box) {
        return level.hasChunksAt(BlockPos.containing(box.minX, box.minY, box.minZ),
                BlockPos.containing(box.maxX, box.maxY, box.maxZ));
    }

    Vec3 point() {
        return target == null ? offset : target.position().add(offset);
    }

    boolean connected(ServerPlayer player) {
        Vec3 eye = player.getEyePosition(), point = point();
        if (eye.distanceToSqr(point) > RANGE * RANGE + 1e-6 || !loaded(player.serverLevel(), new AABB(eye, point))
                || !player.level().getWorldBorder().isWithinBounds(BlockPos.containing(point))) return false;
        if (target != null) {
            return eligible(player, target) && boss(target) == pullSelf
                    && clip(player, eye, point).getType() == HitResult.Type.MISS;
        }
        if (block == null) return false;
        // Check both the line and the original contact face, including partial shapes such as slabs.
        var contact = clip(player, eye, point.add(point.subtract(eye).normalize().scale(.01)));
        return contact.getType() == HitResult.Type.BLOCK && contact.getBlockPos().equals(block.getBlockPos())
                && contact.getLocation().distanceToSqr(point) < .0025;
    }

    Entity moving(ServerPlayer player) {
        return pullSelf ? player : target;
    }

    Vec3 remaining(ServerPlayer player) {
        if (block != null) {
            Vec3 hit = block.getLocation();
            Direction face = block.getDirection();
            Vec3 point = switch (face) {
                case UP -> hit;
                case DOWN -> hit.add(0, -player.getBbHeight() - .05, 0);
                default -> new Vec3(hit.x, Mth.clamp(player.getY(), hit.y - player.getEyeHeight(), hit.y), hit.z)
                        .add(Vec3.atLowerCornerOf(face.getNormal()).scale(player.getBbWidth() * .5 + .05));
            };
            return point.subtract(player.position());
        }
        if (target instanceof ItemEntity) return player.position().add(0, .12, 0).subtract(target.position());
        var toward = pullSelf ? target.position().subtract(player.position()) : player.position().subtract(target.position());
        double space = .8 + (target.getBbWidth() + player.getBbWidth()) * .5;
        double factor = Math.max(0, 1 - space / Math.max(.01, toward.horizontalDistance()));
        return toward.multiply(factor, 1, factor);
    }
}
