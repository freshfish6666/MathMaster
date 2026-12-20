package com.freshfish.mathmaster.entity;

import com.freshfish.mathmaster.init.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

final class SteveWaterClutch {
    private static final float SUCCESS_CHANCE = .99F;
    private static final int LOOKAHEAD_MOVES = 3;
    private static final int MAX_WAIT_AFTER_DRAW = 7;
    private static final int MAX_WAIT_FOR_WATER = 3;
    private static final double EDGE_EPSILON = .001;

    private final SteveEntity steve;
    private boolean attempted;
    private boolean willPour;
    private ItemStack sword = ItemStack.EMPTY;
    private ItemStack heldBucket = ItemStack.EMPTY;
    private int drewAt;
    private BlockPos water;
    private int pouredAt;
    private int touchedAt = -1;
    private int returnSwordAt = -1;

    SteveWaterClutch(SteveEntity steve) {
        this.steve = steve;
    }

    boolean isActive() {
        return !heldBucket.isEmpty();
    }

    void tick() {
        if (!steve.isAlive() || steve.isNoAi() || steve.isPassenger()) {
            cancel();
            return;
        }

        int now = steve.tickCount;
        boolean fallEnded = steve.onGround() || steve.isInWater() || steve.getDeltaMovement().y >= 0.0;
        if (fallEnded) {
            attempted = false;
        }
        if (!isActive()) {
            return;
        }
        if (steve.getMainHandItem() != heldBucket || !(steve.level() instanceof ServerLevel level)) {
            cancel();
        } else if (returnSwordAt >= 0) {
            if (now >= returnSwordAt) {
                cancel();
            }
        } else if (water != null) {
            if (touchedAt >= 0 && now > touchedAt) {
                refill(level);
            } else if (now - pouredAt >= MAX_WAIT_FOR_WATER || !hasClutchWater(level)) {
                cancel();
            }
        } else if (fallEnded || now - drewAt >= MAX_WAIT_AFTER_DRAW) {
            cancel();
        }
    }

    void beforeMove(Vec3 movement, boolean waitForMace) {
        if (!(steve.level() instanceof ServerLevel level) || !steve.isAlive() || steve.isNoAi()
                || steve.isPassenger() || steve.isInWater() || steve.onGround() || movement.y >= -.04
                || (isActive() ? water != null || returnSwordAt >= 0
                        : attempted || !steve.hasPursuitSword())) {
            return;
        }
        if (level.dimensionType().ultraWarm()) {
            return;
        }

        Landing landing = predictLanding(level, movement);
        if (landing == null || waitForMace && landing.moves() > 1
                || !steve.wouldTakeFallDamage(landing.fallDistance())) {
            return;
        }
        if (!isActive()) {
            attempted = true;
            willPour = steve.getRandom().nextFloat() < SUCCESS_CHANCE;
            drewAt = steve.tickCount;
            steve.sheatheForWaterClutch();
            sword = steve.getMainHandItem();
            holdBucket(Items.WATER_BUCKET);
        }

        Vec3 look = Vec3.atBottomCenterOf(landing.pos()).subtract(steve.getEyePosition());
        float pitch = (float) (Mth.atan2(-look.y, look.horizontalDistance()) * Mth.RAD_TO_DEG);
        steve.setXRot(Mth.clamp(pitch, 25.0F, 78.0F));
        if (willPour && landing.moves() <= 2 && (steve.tickCount > drewAt || landing.moves() == 1)
                && ModBlocks.STEVE_LANDING_WATER.get().placeWater(level, landing.pos())) {
            water = landing.pos();
            pouredAt = steve.tickCount;
            holdBucket(Items.BUCKET);
            level.playSound(null, water, SoundEvents.BUCKET_EMPTY, SoundSource.BLOCKS, 1.0F, 1.0F);
            level.gameEvent(steve, GameEvent.FLUID_PLACE, water);
        }
    }

    void afterMove() {
        if (water != null && touchedAt < 0 && steve.isInWater()
                && steve.level() instanceof ServerLevel level && hasClutchWater(level)
                && steve.getBoundingBox().intersects(new AABB(water).deflate(EDGE_EPSILON))) {
            touchedAt = steve.tickCount;
        }
    }

    private Landing predictLanding(ServerLevel level, Vec3 firstMove) {
        AABB box = steve.getBoundingBox();
        Vec3 movement = firstMove;
        for (int moves = 1; moves <= LOOKAHEAD_MOVES; moves++) {
            AABB swept = box.expandTowards(movement);
            if (!level.hasChunksAt(BlockPos.containing(swept.minX, swept.minY, swept.minZ),
                    BlockPos.containing(swept.maxX, swept.maxY, swept.maxZ))) {
                return null;
            }
            Vec3 step = Entity.collideBoundingBox(steve, movement, box, level, level.getEntityCollisions(steve, swept));
            if (step.y > movement.y + EDGE_EPSILON) {
                var place = findWaterCell(level, box.move(step));
                // Vanilla uses the distance accumulated before the move that touches ground.
                float fallDistance = steve.fallDistance + (float) (steve.getY() - box.minY);
                return place == null ? null : new Landing(place, moves, fallDistance);
            }
            box = box.move(step);
            movement = new Vec3(step.x * .91, (step.y - steve.getGravity()) * .98, step.z * .91);
        }
        return null;
    }

    private static BlockPos findWaterCell(ServerLevel level, AABB feet) {
        int y = Mth.floor(feet.minY + EDGE_EPSILON);
        double best = Double.POSITIVE_INFINITY;
        BlockPos result = null;
        Vec3 center = feet.getCenter();
        for (int x = Mth.floor(feet.minX + EDGE_EPSILON); x <= Mth.floor(feet.maxX - EDGE_EPSILON); x++) {
            for (int z = Mth.floor(feet.minZ + EDGE_EPSILON); z <= Mth.floor(feet.maxZ - EDGE_EPSILON); z++) {
                BlockPos pos = new BlockPos(x, y, z);
                BlockPos floor = pos.below();
                double distance = Mth.lengthSquared(x + .5 - center.x, z + .5 - center.z);
                if (distance < best && level.isInWorldBounds(pos) && level.getWorldBorder().isWithinBounds(pos)
                        && level.getBlockState(pos).isAir()
                        && level.getBlockState(floor).isFaceSturdy(level, floor, Direction.UP)) {
                    best = distance;
                    result = pos;
                }
            }
        }
        return result;
    }

    private boolean hasClutchWater(ServerLevel level) {
        return level.hasChunkAt(water) && level.getBlockState(water).is(ModBlocks.STEVE_LANDING_WATER.get());
    }

    private void refill(ServerLevel level) {
        BlockPos source = water;
        if (!removeOwnedWater(level)) {
            cancel();
            return;
        }
        holdBucket(Items.WATER_BUCKET);
        returnSwordAt = steve.tickCount + 1;
        level.playSound(null, source, SoundEvents.BUCKET_FILL, SoundSource.BLOCKS, 1.0F, 1.0F);
        level.gameEvent(steve, GameEvent.FLUID_PICKUP, source);
    }

    private boolean removeOwnedWater(ServerLevel level) {
        BlockPos pos = water;
        boolean present = pos != null && hasClutchWater(level);
        water = null;
        return present && ModBlocks.STEVE_LANDING_WATER.get().removeWater(level, pos);
    }

    private void holdBucket(Item item) {
        heldBucket = new ItemStack(item);
        steve.setItemSlot(EquipmentSlot.MAINHAND, heldBucket);
    }

    void cancel() {
        if (water != null && steve.level() instanceof ServerLevel level) {
            removeOwnedWater(level);
        }
        if (isActive() && steve.getMainHandItem() == heldBucket) {
            steve.setItemSlot(EquipmentSlot.MAINHAND, sword);
        }
        sword = ItemStack.EMPTY;
        heldBucket = ItemStack.EMPTY;
        touchedAt = -1;
        returnSwordAt = -1;
    }

    void saveOriginalHand(CompoundTag tag) {
        if (isActive() && steve.getMainHandItem() == heldBucket) {
            // Preserve the ordinary main-hand slot for saves made during these few animation ticks.
            var hands = tag.getList("HandItems", Tag.TAG_COMPOUND);
            hands.set(0, sword.saveOptional(steve.registryAccess()));
        }
    }

    private record Landing(BlockPos pos, int moves, float fallDistance) {}
}
