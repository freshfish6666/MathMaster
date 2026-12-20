package com.freshfish.mathmaster.entity;

import com.freshfish.mathmaster.block.SteveTemporaryBlock;
import com.freshfish.mathmaster.init.ModBlocks;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.Shapes;
import net.neoforged.neoforge.common.util.BlockSnapshot;
import net.neoforged.neoforge.event.EventHooks;

/** Lock the placement before Steve raises the item. Sidestepping can waste the web. */
final class SteveFieldcraft {
    private static final String READY_TAG = "SteveCobwebReadyAt";
    private static final int COOLDOWN = 15 * 20;
    private final SteveEntity steve;
    private long readyAt;

    record Plan(BlockPos first, @Nullable BlockPos second, BlockState state, ItemStack item) {
        boolean cover() {
            return state.is(ModBlocks.STEVE_COVER.get());
        }
    }

    SteveFieldcraft(SteveEntity steve) {
        this.steve = steve;
    }

    static boolean trapped(LivingEntity target) {
        AABB body = target.getBoundingBox().deflate(1.0E-7);
        BlockPos min = BlockPos.containing(body.minX, body.minY, body.minZ);
        BlockPos max = BlockPos.containing(body.maxX, body.maxY, body.maxZ);
        if (!target.level().hasChunksAt(min, max)) return false;
        for (BlockPos pos : BlockPos.betweenClosed(min, max)) {
            BlockState state = target.level().getBlockState(pos);
            if (state.is(ModBlocks.STEVE_COBWEB.get()) || state.is(Blocks.COBWEB)) return true;
        }
        return false;
    }

    @Nullable
    Plan planWeb(ServerLevel level, LivingEntity target, Vec3 motion, boolean retreat) {
        if (level.getGameTime() < readyAt || !steve.readyOnFoot()) return null;
        Vec3 delta = target.position().subtract(steve.position());
        double gap = delta.horizontalDistance();
        if (gap < 1.5 || gap > 6.5 || delta.y < -2 || delta.y > 4.5) return null;
        Vec3 forward = delta.multiply(1, 0, 1).normalize();
        boolean charging = target.isSprinting() && motion.dot(forward) < -.14;
        boolean landing = !target.onGround() && motion.y < -.10 && !target.isFallFlying();
        if ((!charging && !landing && !(retreat && gap <= 4.5)) || trapped(target)
                || !visible(level, target) || !EventHooks.canEntityGrief(level, steve)) return null;

        // Five ticks of wind-up, then intercept the next step. A retreat web
        // cuts across the chase instead of materialising under a stationary player.
        Vec3 lead = charging || landing ? SteveIntercept.projectedFeet(level, target, motion, SteveEntity.PLACE_TICKS + 1)
                : steve.position().add(forward.scale(Math.min(2, gap * .58)));
        BlockPos first = BlockPos.containing(lead);
        if (landing) {
            for (int i = 0; i < 4 && level.hasChunkAt(first) && level.isEmptyBlock(first.below()); i++) {
                first = first.below();
            }
        }
        Block block = ModBlocks.STEVE_COBWEB.get();
        if (!supported(level, first) || !open(level, first, block)) return null;
        BlockPos second = null;
        if (charging) {
            BlockPos next = BlockPos.containing(SteveIntercept.projectedFeet(level, target, motion, SteveEntity.PLACE_TICKS + 4))
                    .atY(first.getY());
            if (next.distManhattan(first) == 1 && supported(level, next) && open(level, next, block)) {
                second = next;
            }
        }
        return new Plan(first, second, block.defaultBlockState(), new ItemStack(Items.COBWEB));
    }

    @Nullable
    Plan planCover(ServerLevel level, LivingEntity target) {
        Vec3 delta = target.position().subtract(steve.position()).multiply(1, 0, 1);
        if (!steve.readyOnFoot() || delta.lengthSqr() < 9 || !visible(level, target)
                || !EventHooks.canEntityGrief(level, steve)) return null;
        Vec3 forward = delta.normalize();
        Block block = ModBlocks.STEVE_COVER.get();
        for (double distance = 1.2; distance <= 2.2; distance += .5) {
            BlockPos foot = BlockPos.containing(steve.position().add(forward.scale(distance)));
            if (!supported(level, foot) || !open(level, foot, block) || !open(level, foot.above(), block)
                    || new AABB(foot).expandTowards(0, 1, 0)
                        .clip(target.getEyePosition(), steve.getBoundingBox().getCenter()).isEmpty()) continue;
            int shade = steve.getRandom().nextInt(3);
            Block plank = switch (shade) {
                case 0 -> ModBlocks.COLLATZ_PLANKS.get();
                case 1 -> ModBlocks.PURPLE_COLLATZ_PLANKS.get();
                default -> ModBlocks.BLUE_COLLATZ_PLANKS.get();
            };
            return new Plan(foot, foot.above(), block.defaultBlockState().setValue(SteveTemporaryBlock.Cover.SHADE, shade),
                    new ItemStack(plank));
        }
        return null;
    }

    private boolean visible(ServerLevel level, LivingEntity target) {
        return StevePearlTrajectory.loadedBetween(level, steve.getEyePosition(), target.getEyePosition())
                && steve.hasLineOfSight(target);
    }

    private static boolean supported(ServerLevel level, BlockPos feet) {
        BlockPos floor = feet.below();
        return level.isInWorldBounds(floor) && level.hasChunkAt(floor)
                && level.getBlockState(floor).isFaceSturdy(level, floor, Direction.UP);
    }

    private boolean open(ServerLevel level, BlockPos pos, Block block) {
        AABB box = new AABB(pos);
        Vec3 eyes = steve.getEyePosition();
        Vec3 center = box.getCenter();
        // A previously broken block may still have its expiry tick queued.
        if (eyes.distanceToSqr(center) > 4.5 * 4.5 || !level.isInWorldBounds(pos)
                || !level.getWorldBorder().isWithinBounds(pos) || !StevePearlTrajectory.loadedBetween(level, eyes, center)
                || !level.isEmptyBlock(pos) || level.getBlockTicks().hasScheduledTick(pos, block)
                || !SteveEntity.isInForest(level, pos) || box.intersects(steve.getBoundingBox())) return false;
        if (block == ModBlocks.STEVE_COVER.get() && !level.isUnobstructed(steve, Shapes.create(box))) return false;
        return level.clip(new ClipContext(eyes, center, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, steve))
                .getType() == HitResult.Type.MISS;
    }

    private boolean permitted(ServerLevel level, BlockPos pos, Block block) {
        return open(level, pos, block) && !EventHooks.onBlockPlace(steve,
                BlockSnapshot.create(level.dimension(), level, pos), Direction.UP);
    }

    boolean place(ServerLevel level, Plan plan) {
        BlockPos first = plan.first(), second = plan.second();
        Block block = plan.state().getBlock();
        if ((!plan.cover() && level.getGameTime() < readyAt) || !EventHooks.canEntityGrief(level, steve)
                || !supported(level, first) || !permitted(level, first, block)
                || (second != null && ((!plan.cover() && !supported(level, second)) || !permitted(level, second, block)))
                || !level.isEmptyBlock(first) || !level.setBlockAndUpdate(first, plan.state())) return false;
        // Placement hooks and neighbour updates can change the other cell.
        if (second != null && (!level.isEmptyBlock(second) || !level.setBlockAndUpdate(second, plan.state()))) {
            if (level.getBlockState(first) == plan.state()) level.removeBlock(first, false);
            return false;
        }
        if (!plan.cover()) readyAt = level.getGameTime() + COOLDOWN;
        var sound = plan.state().getSoundType(level, first, steve);
        level.playSound(null, first, sound.getPlaceSound(), SoundSource.BLOCKS,
                (sound.getVolume() + 1) * .5F, sound.getPitch() * .8F);
        level.gameEvent(steve, GameEvent.BLOCK_PLACE, first);
        if (second != null) level.gameEvent(steve, GameEvent.BLOCK_PLACE, second);
        return true;
    }

    void save(CompoundTag tag) {
        if (readyAt > steve.level().getGameTime()) tag.putLong(READY_TAG, readyAt);
    }

    void load(CompoundTag tag) {
        long now = steve.level().getGameTime();
        long saved = tag.getLong(READY_TAG);
        readyAt = saved > now ? Math.min(saved, now + COOLDOWN) : 0;
    }
}
