package com.freshfish.mathmaster.entity;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.GameMasterBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.neoforged.neoforge.event.EventHooks;

final class SteveMining {
    private static final double REACH = Player.DEFAULT_BLOCK_INTERACTION_RANGE * .8;
    private static final double EDGE = .002;
    private static final int OPENING_DELAY = 6;
    // A tactical shortcut can give way to pursuit. A trapped Steve still needs a way out.
    private static final int SHORTCUT_TICKS = 40;
    private static final List<Item> TOOLS = List.of(
            Items.DIAMOND_PICKAXE, Items.DIAMOND_AXE, Items.DIAMOND_SHOVEL, Items.SHEARS, Items.DIAMOND_HOE);

    private final SteveEntity steve;
    private LivingEntity target;
    private Cut cut;
    private Direction openingDirection;
    private Vec3 exit;
    private int exitUntil;
    private ItemStack sword = ItemStack.EMPTY;
    private ItemStack held = ItemStack.EMPTY;
    private float progress;
    private int age;
    private int crack = -1;
    private int blockedTicks;
    private int nextSupportCheck;
    private int nextOpeningCheck;
    private BlockPos denied;
    private int deniedUntil;

    SteveMining(SteveEntity steve) {
        this.steve = steve;
    }

    static boolean isTool(ItemStack hand) {
        return TOOLS.contains(hand.getItem());
    }

    boolean active() {
        return cut != null;
    }

    boolean trySupport(LivingEntity opponent) {
        if (steve.tickCount < nextSupportCheck || !canStart(opponent) || !opponent.onGround()
                || opponent.getY() <= steve.getY() || steve.distanceToSqr(opponent) > 7 * 7
                || !(steve.level() instanceof ServerLevel level)) {
            return false;
        }
        nextSupportCheck = steve.tickCount + 3;
        BlockPos support = soleSupport(level, opponent);
        if (support == null || !EventHooks.canEntityGrief(level, steve)) {
            return false;
        }
        Cut next = reachableCut(level, support);
        return next != null && ticksToMine(next.tool) <= SHORTCUT_TICKS && begin(level, opponent, next, null);
    }

    boolean tryOpening(LivingEntity opponent, boolean pathBlocked) {
        blockedTicks = pathBlocked ? blockedTicks + 1 : 0;
        if (blockedTicks < OPENING_DELAY || steve.tickCount < nextOpeningCheck || !canStart(opponent)
                || !(steve.level() instanceof ServerLevel level)) {
            return false;
        }
        nextOpeningCheck = steve.tickCount + 6;
        if (!EventHooks.canEntityGrief(level, steve)) {
            return false;
        }
        Opening opening = findOpening(level, opponent);
        return opening != null && begin(level, opponent, opening.first, opening.direction);
    }

    private boolean boxedIn() {
        if (!(steve.level() instanceof ServerLevel level) || !steve.onGround()) {
            return false;
        }
        for (Direction direction : Direction.Plane.HORIZONTAL) {
            if (!blocked(level, walkway(direction))) {
                return false;
            }
        }
        return true;
    }

    private boolean canStrike(LivingEntity opponent) {
        return steve.isWithinMeleeAttackRange(opponent) && steve.getSensing().hasLineOfSight(opponent);
    }

    private boolean canStart(LivingEntity opponent) {
        return steve.onGround() && !steve.isPassenger() && steve.hasPursuitSword() && !canStrike(opponent);
    }

    private boolean begin(ServerLevel level, LivingEntity opponent, Cut next, Direction direction) {
        steve.sheathePlanksForMining();
        sword = steve.getMainHandItem();
        held = next.tool.stack;
        steve.setItemSlot(EquipmentSlot.MAINHAND, held);
        target = opponent;
        cut = next;
        openingDirection = direction;
        exit = null;
        blockedTicks = 0;
        work(level, next.point);
        return true;
    }

    boolean tick(LivingEntity opponent) {
        if (!active()) {
            return false;
        }
        if (!(steve.level() instanceof ServerLevel level) || progress >= 1 || opponent != target
                || !steve.canSensePlayer(target) || !steve.onGround() || steve.isPassenger() || steve.getMainHandItem() != held
                || !level.hasChunkAt(cut.pos) || level.getBlockState(cut.pos) != cut.state
                || canStrike(target) || !EventHooks.canEntityGrief(level, steve) || !stillUseful(level)) {
            endMining();
            return false;
        }
        Vec3 point = hitPoint(level, cut.pos, cut.state, cut.point);
        if (point == null) {
            endMining();
            return false;
        }
        work(level, point);
        return true;
    }

    private boolean stillUseful(ServerLevel level) {
        if (openingDirection == null) {
            return cut.pos.equals(soleSupport(level, target)) && age < SHORTCUT_TICKS;
        }
        if (!intersects(level, cut.pos, walkway(openingDirection), CollisionContext.of(steve))) {
            return false;
        }
        // If the target moves away, keep digging only when there is no other exit.
        return (age < SHORTCUT_TICKS && Math.abs(steve.getY() - target.getY()) <= 2.0
                && toward(target).dot(Vec3.atLowerCornerOf(openingDirection.getNormal())) >= .45) || boxedIn();
    }

    private float progressPerTick(Tool tool) {
        return tool.progress * (steve.isEyeInFluid(FluidTags.WATER) ? .2F : 1.0F);
    }

    private double ticksToMine(Tool tool) {
        return Math.max(1, Math.ceil(1.0 / progressPerTick(tool) - 1e-5));
    }

    private void work(ServerLevel level, Vec3 point) {
        Vec3 aim = point.subtract(steve.getEyePosition());
        float yaw = (float) (Mth.atan2(aim.z, aim.x) * Mth.RAD_TO_DEG) - 90.0F;
        steve.setYRot(yaw);
        steve.setYBodyRot(yaw);
        steve.getLookControl().setLookAt(point.x, point.y, point.z, 90.0F, 90.0F);
        if (age % 6 == 0) {
            steve.swing(InteractionHand.MAIN_HAND);
        }
        if (age % 4 == 0) {
            var sound = cut.state.getSoundType(level, cut.pos, steve);
            level.playSound(null, cut.pos, sound.getHitSound(), SoundSource.BLOCKS,
                    (sound.getVolume() + 1.0F) / 8.0F, sound.getPitch() * .5F);
        }
        age++;
        // Same per-tick survival progress as a player with an unenchanted tool and no effects.
        progress += progressPerTick(cut.tool);
        if (progress >= 1.0F - 1e-6F) {
            progress = 1.0F;
            finish(level);
        } else {
            int stage = (int) (progress * 10);
            if (stage != crack) {
                crack = stage;
                level.destroyBlockProgress(steve.getId(), cut.pos, stage);
            }
        }
    }

    private void finish(ServerLevel level) {
        BlockPos pos = cut.pos;
        BlockState state = cut.state;
        if (!canBreak(level, pos, state) || !EventHooks.onEntityDestroyBlock(steve, pos, state)
                || level.getBlockState(pos) != state) {
            denied = pos;
            deniedUntil = steve.tickCount + 40;
            return;
        }
        var blockEntity = level.getBlockEntity(pos);
        if (!level.destroyBlock(pos, false, steve)) {
            return;
        }
        if (cut.tool.harvests) {
            Block.dropResources(state, level, pos, blockEntity, steve, held);
        }
        if (openingDirection != null && !blocked(level, walkway(openingDirection))) {
            exit = Vec3.atBottomCenterOf(steve.blockPosition().relative(openingDirection));
            exitUntil = steve.tickCount + 15;
        }
    }

    boolean walkThroughExit() {
        if (exit == null) {
            return false;
        }
        Vec3 step = exit.subtract(steve.position()).multiply(1, 0, 1);
        AABB path = steve.getBoundingBox().deflate(EDGE).expandTowards(step.x, 0, step.z);
        if (!(steve.level() instanceof ServerLevel level) || steve.tickCount >= exitUntil
                || step.horizontalDistanceSqr() < .1 * .1 || blocked(level, path)) {
            exit = null;
            return false;
        }
        // Cross the cleared cell so navigation can resume beyond the former obstruction.
        steve.getMoveControl().setWantedPosition(exit.x, steve.getY(), exit.z, .8);
        return true;
    }

    void saveOriginalHand(CompoundTag tag) {
        if (active() && steve.getMainHandItem() == held) {
            tag.getList("HandItems", Tag.TAG_COMPOUND).set(0, sword.saveOptional(steve.registryAccess()));
        }
    }

    void stop() {
        exit = null;
        endMining();
    }

    private void endMining() {
        if (!active()) {
            return;
        }
        if (crack >= 0 && steve.level() instanceof ServerLevel level) {
            level.destroyBlockProgress(steve.getId(), cut.pos, -1);
        }
        if (steve.getMainHandItem() == held) {
            steve.setItemSlot(EquipmentSlot.MAINHAND, sword);
        }
        target = null;
        cut = null;
        openingDirection = null;
        sword = ItemStack.EMPTY;
        held = ItemStack.EMPTY;
        progress = 0;
        age = 0;
        crack = -1;
    }

    private BlockPos soleSupport(ServerLevel level, LivingEntity opponent) {
        if (!opponent.onGround() || opponent.getY() <= steve.getY()) {
            return null;
        }
        AABB box = opponent.getBoundingBox().deflate(EDGE, 0, EDGE);
        AABB feet = new AABB(box.minX, box.minY - EDGE, box.minZ, box.maxX, box.minY + EDGE, box.maxZ);
        BlockPos support = null;
        CollisionContext context = CollisionContext.of(opponent);
        for (BlockPos pos : BlockPos.betweenClosed(
                BlockPos.containing(feet.minX, feet.minY - 1, feet.minZ),
                BlockPos.containing(feet.maxX, feet.maxY, feet.maxZ))) {
            if (!level.hasChunkAt(pos)) {
                return null;
            }
            if (intersects(level, pos, feet, context)) {
                if (support != null || steve.getY() >= pos.getY()) {
                    return null;
                }
                support = pos.immutable();
            }
        }
        if (support == null) {
            return null;
        }
        AABB below = new AABB(feet.minX, support.getY() - 1, feet.minZ, feet.maxX, support.getY(), feet.maxZ);
        for (BlockPos pos : BlockPos.betweenClosed(
                BlockPos.containing(below.minX, below.minY, below.minZ),
                BlockPos.containing(below.maxX, below.minY, below.maxZ))) {
            if (!level.hasChunkAt(pos) || intersects(level, pos, below, context)) {
                return null;
            }
        }
        return support;
    }

    private Vec3 toward(LivingEntity opponent) {
        return opponent.position().subtract(steve.position()).multiply(1, 0, 1).normalize();
    }

    private Opening findOpening(ServerLevel level, LivingEntity opponent) {
        boolean boxed = boxedIn();
        if (!boxed && Math.abs(steve.getY() - opponent.getY()) > 2.0) {
            return null;
        }
        Vec3 toward = toward(opponent);
        Opening best = null;
        double bestTime = Double.POSITIVE_INFINITY;
        double bestAlignment = -1;
        for (Direction direction : Direction.Plane.HORIZONTAL) {
            double alignment = toward.dot(Vec3.atLowerCornerOf(direction.getNormal()));
            if (!boxed && alignment < .45) {
                continue;
            }
            AABB walkway = walkway(direction);
            if (!walkwayLoaded(level, walkway) || !blocked(level, walkway)) {
                continue;
            }
            Opening opening = opening(level, walkway, direction);
            if (opening != null && (boxed || opening.ticks <= SHORTCUT_TICKS)
                    && (opening.ticks < bestTime || opening.ticks == bestTime && alignment > bestAlignment)) {
                bestTime = opening.ticks;
                bestAlignment = alignment;
                best = opening;
            }
        }
        return best;
    }

    private Opening opening(ServerLevel level, AABB walkway, Direction direction) {
        Cut first = null;
        double ticks = 0;
        CollisionContext context = CollisionContext.of(steve);
        // Collision shapes such as fences can protrude from a neighboring cell.
        for (BlockPos cursor : BlockPos.betweenClosed(
                BlockPos.containing(walkway.minX - 1, walkway.minY - 1, walkway.minZ - 1),
                BlockPos.containing(walkway.maxX + 1, walkway.maxY, walkway.maxZ + 1))) {
            if (!intersects(level, cursor, walkway, context)) {
                continue;
            }
            BlockState state = level.getBlockState(cursor);
            if (!canBreak(level, cursor, state)) {
                return null;
            }
            Tool tool = toolFor(level, cursor, state);
            ticks += ticksToMine(tool);
            Vec3 point = hitPoint(level, cursor, state, null);
            if (point != null && (first == null || tool.progress > first.tool.progress)) {
                first = new Cut(cursor.immutable(), state, tool, point);
            }
        }
        return first == null ? null : new Opening(first, ticks, direction);
    }

    private AABB walkway(Direction direction) {
        Vec3 next = Vec3.atBottomCenterOf(steve.blockPosition().relative(direction));
        return steve.getBoundingBox().deflate(EDGE).expandTowards(next.x - steve.getX(), 0, next.z - steve.getZ());
    }

    private boolean blocked(ServerLevel level, AABB walkway) {
        return !walkwayLoaded(level, walkway) || !level.noBlockCollision(steve, walkway);
    }

    private static boolean walkwayLoaded(ServerLevel level, AABB walkway) {
        return level.hasChunksAt(BlockPos.containing(walkway.minX - 1, walkway.minY - 1, walkway.minZ - 1),
                BlockPos.containing(walkway.maxX + 1, walkway.maxY, walkway.maxZ + 1));
    }

    private static boolean intersects(ServerLevel level, BlockPos pos, AABB box, CollisionContext context) {
        for (AABB part : level.getBlockState(pos).getCollisionShape(level, pos, context).toAabbs()) {
            if (part.move(pos).intersects(box)) {
                return true;
            }
        }
        return false;
    }

    private Cut reachableCut(ServerLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (!canBreak(level, pos, state)) {
            return null;
        }
        Vec3 point = hitPoint(level, pos, state, null);
        return point == null ? null : new Cut(pos, state, toolFor(level, pos, state), point);
    }

    private boolean canBreak(ServerLevel level, BlockPos pos, BlockState state) {
        return !state.isAir() && !(state.getBlock() instanceof GameMasterBlock)
                && state.getDestroySpeed(level, pos) >= 0 && level.getWorldBorder().isWithinBounds(pos)
                && SteveEntity.isInForest(level, pos) && state.canEntityDestroy(level, pos, steve)
                && (!pos.equals(denied) || steve.tickCount >= deniedUntil);
    }

    private static Tool toolFor(ServerLevel level, BlockPos pos, BlockState state) {
        float hardness = state.getDestroySpeed(level, pos);
        Tool best = null;
        for (Item item : TOOLS) {
            ItemStack stack = new ItemStack(item);
            boolean harvests = !state.requiresCorrectToolForDrops() || stack.isCorrectToolForDrops(state);
            float speed = stack.getDestroySpeed(state);
            float progress = hardness == 0 ? Float.POSITIVE_INFINITY : speed / hardness / (harvests ? 30.0F : 100.0F);
            if (best == null || progress > best.progress || progress == best.progress && speed > best.speed) {
                best = new Tool(stack, harvests, progress, speed);
            }
        }
        return best;
    }

    private Vec3 hitPoint(ServerLevel level, BlockPos pos, BlockState state, Vec3 previous) {
        Vec3 eye = steve.getEyePosition();
        if (previous != null) {
            Vec3 hit = rayHit(level, pos, eye, previous);
            if (hit != null) {
                return hit;
            }
        }
        Vec3 best = null;
        for (AABB part : state.getShape(level, pos, CollisionContext.of(steve)).toAabbs()) {
            AABB bounds = part.move(pos);
            AABB inside = bounds.deflate(EDGE);
            Vec3 closest = new Vec3(Mth.clamp(eye.x, inside.minX, inside.maxX),
                    Mth.clamp(eye.y, inside.minY, inside.maxY), Mth.clamp(eye.z, inside.minZ, inside.maxZ));
            Vec3 hit = rayHit(level, pos, eye, closest);
            if (hit == null) {
                hit = rayHit(level, pos, eye, bounds.getCenter());
            }
            if (hit != null && (best == null || eye.distanceToSqr(hit) < eye.distanceToSqr(best))) {
                best = hit;
            }
        }
        return best;
    }

    private Vec3 rayHit(ServerLevel level, BlockPos pos, Vec3 eye, Vec3 point) {
        Vec3 end = point.add(point.subtract(eye).normalize().scale(EDGE));
        if (eye.distanceToSqr(point) > (REACH + 2 * EDGE) * (REACH + 2 * EDGE)
                && new AABB(pos).distanceToSqr(eye) > REACH * REACH) {
            return null;
        }
        if (!level.hasChunksAt(BlockPos.containing(Math.min(eye.x, end.x), Math.min(eye.y, end.y), Math.min(eye.z, end.z)),
                BlockPos.containing(Math.max(eye.x, end.x), Math.max(eye.y, end.y), Math.max(eye.z, end.z)))) {
            return null;
        }
        var hit = level.clip(new ClipContext(eye, end, ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, steve));
        return hit.getBlockPos().equals(pos) && hit.getType() == HitResult.Type.BLOCK
                && eye.distanceToSqr(hit.getLocation()) <= REACH * REACH ? hit.getLocation() : null;
    }

    private record Tool(ItemStack stack, boolean harvests, float progress, float speed) {}
    private record Cut(BlockPos pos, BlockState state, Tool tool, Vec3 point) {}
    private record Opening(Cut first, double ticks, Direction direction) {}
}
