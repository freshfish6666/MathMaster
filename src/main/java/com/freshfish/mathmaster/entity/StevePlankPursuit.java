package com.freshfish.mathmaster.entity;

import com.freshfish.mathmaster.init.ModBlocks;
import java.util.Comparator;
import java.util.HashMap;
import java.util.PriorityQueue;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.level.pathfinder.WalkNodeEvaluator;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.BlockSnapshot;
import net.neoforged.neoforge.event.EventHooks;

final class StevePlankPursuit {
    private static final int SWAP_TICKS = 6;
    private static final int MAX_SEARCH_DEPTH = 9;
    private static final int SEARCH_LIMIT = 140;
    private static final double STEP_TOLERANCE = .06;

    private final SteveEntity steve;
    private ItemStack sword = ItemStack.EMPTY;
    private ItemStack held = ItemStack.EMPTY;
    private LivingEntity target;
    private Step step;
    private int cannotReach;
    private int nextTry;
    private int nextGroundTry;
    private boolean walkingOnly;
    private int readyTicks;
    private int stepTick;
    private boolean placedStep;
    private boolean jumped;
    private boolean preferPillar;
    private double backYaw;

    StevePlankPursuit(SteveEntity steve) {
        this.steve = steve;
    }

    boolean active() {
        return target != null;
    }

    boolean building() {
        return active() && !walkingOnly;
    }

    boolean betweenSteps() {
        return step == null && steve.onGround();
    }

    boolean considerGround(LivingEntity opponent, boolean pathBlocked) {
        if (!pathBlocked || !steve.onGround()
                || steve.isInWater() || steve.isPassenger() || !steve.hasPursuitSword()
                || steve.tickCount < nextGroundTry || !(steve.level() instanceof ServerLevel level)) {
            return false;
        }
        nextGroundTry = steve.tickCount + 3;
        Step first = findGroundStep(level, opponent);
        if (first == null) {
            return false;
        }
        start(opponent, first, true);
        return true;
    }

    boolean consider(LivingEntity opponent, boolean pathBlocked) {
        cannotReach = pathBlocked ? cannotReach + 1 : 0;
        int delay = opponent.getY() - steve.getY() >= 1.4 ? 5 : 9;
        if (cannotReach < delay || steve.tickCount < nextTry || !steve.onGround() || steve.isInWater()
                || steve.isPassenger() || !steve.hasPursuitSword() || !(steve.level() instanceof ServerLevel level)) {
            return false;
        }
        nextTry = steve.tickCount + 12;
        if (!EventHooks.canEntityGrief(level, steve)) {
            return false;
        }
        preferPillar = steve.getRandom().nextBoolean();
        Step first = findStep(level, opponent);
        if (first == null) {
            return false;
        }
        start(opponent, first, false);
        return true;
    }

    private void start(LivingEntity opponent, Step first, boolean walking) {
        target = opponent;
        sword = steve.getMainHandItem();
        held = sword;
        walkingOnly = walking;
        readyTicks = 0;
        begin(first);
    }

    boolean tick(LivingEntity opponent) {
        if (opponent != target || !steve.canSensePlayer(opponent)
                || !(steve.level() instanceof ServerLevel level)
                || steve.getMainHandItem() != held || steve.isInWater() || steve.isPassenger()) {
            stop();
            return false;
        }

        // Finish jumps and cross a placed block before relinquishing movement.
        if (!steve.onGround() || step != null && (jumped || placedStep && held != sword)) {
            readyTicks = 0;
            return true;
        }

        if (steve.isWithinMeleeAttackRange(opponent) && steve.hasLineOfSight(opponent)) {
            if (step != null) {
                step = null;
                setCrouched(false);
            }
            if (held != sword && ++readyTicks < SWAP_TICKS) {
                return true;
            }
            stop();
            return false;
        }

        if (step != null) {
            return true;
        }
        if (walkingOnly || hasGroundRoute(level, opponent)) {
            stop();
            return false;
        }

        readyTicks = 0;
        Step next = findStep(level, opponent);
        if (next == null) {
            stop();
            return false;
        }
        begin(next);
        return true;
    }

    private boolean hasGroundRoute(ServerLevel level, LivingEntity opponent) {
        // Placing one block can reconnect a staircase or a longer native route.
        var path = steve.getNavigation().createPath(opponent, 0);
        if (path == null || path.isDone() || !path.canReach() || path.getNodeCount() < 2) {
            return false;
        }
        var end = path.getEndNode();
        Vec3 feet = groundPoint(level, new BlockPos(end.x, end.y, end.z));
        return feet != null && canStrikeFrom(level, opponent, feet);
    }

    private void begin(Step next) {
        step = next;
        stepTick = 0;
        jumped = false;
        placedStep = next.plank == null;
        if (next.plank != null) {
            Block plank = switch (steve.getRandom().nextInt(3)) {
                case 0 -> ModBlocks.COLLATZ_PLANKS.get();
                case 1 -> ModBlocks.PURPLE_COLLATZ_PLANKS.get();
                default -> ModBlocks.BLUE_COLLATZ_PLANKS.get();
            };
            held = new ItemStack(plank);
            steve.setItemSlot(EquipmentSlot.MAINHAND, held);
        }
        if (next.bridge()) {
            Direction heading = direction(next.from, next.to);
            backYaw = heading.getOpposite().toYRot();
            faceBridge();
        }
    }

    void drive() {
        if (!(steve.level() instanceof ServerLevel level) || step == null) {
            stopHorizontal();
            return;
        }

        Step action = step;
        int age = ++stepTick;
        if (age > 22 || (placedStep && !supported(level, action.to) && action.plank != null)) {
            stop();
            return;
        }

        if (action.bridge()) {
            faceBridge();
            setCrouched(age <= 3);
            if (age < 3) {
                Vec3 edge = Vec3.atBottomCenterOf(action.from)
                        .lerp(Vec3.atBottomCenterOf(action.to), .24);
                driveToward(edge, .13);
                return;
            }
            if (!placedStep && !place(level, action)) {
                stop();
                return;
            }
            driveToward(Vec3.atBottomCenterOf(action.to), .27);
        } else if (action.toPoint.y - action.fromPoint.y > steve.maxUpStep() + STEP_TOLERANCE) {
            ascend(level, action);
        } else {
            steerForward(action);
            driveToward(action.toPoint, .24);
        }
    }

    private void ascend(ServerLevel level, Step action) {
        if (!jumped) {
            steerForward(action);
            if (!closeTo(action.fromPoint)) {
                driveToward(action.fromPoint, .24);
                return;
            }
            if (!steve.onGround()) {
                stopHorizontal();
                return;
            }
            steve.jumpFromGround();
            jumped = true;
        }

        stopHorizontal();
        if (steve.getY() >= action.toPoint.y + .015) {
            if (!placedStep && !place(level, action)) {
                stop();
                return;
            }
            driveToward(action.toPoint, .28);
        } else if (placedStep && !action.from.equals(action.to.below()) && !steve.onGround()) {
            // Keep moving toward the upper ledge on the descending half of the jump.
            driveToward(action.toPoint, .24);
        }
    }

    void afterTravel() {
        if (step == null) {
            return;
        }
        if (step.bridge()) {
            faceBridge();
        }
        if (placedStep && closeTo(step.toPoint) && steve.onGround()
                && Math.abs(steve.getY() - step.toPoint.y) < STEP_TOLERANCE) {
            step = null;
            setCrouched(false);
        }
    }

    private boolean place(ServerLevel level, Step action) {
        BlockPos pos = action.plank;
        if (!validCell(level, action.to) || !validCell(level, pos) || !level.isEmptyBlock(pos)
                || !supported(level, action.from) || !clear(level, action.to)
                || (action.to.getY() > action.from.getY() && !action.to.equals(action.from.above())
                    && !supported(level, pos))
                || !EventHooks.canEntityGrief(level, steve)
                || steve.getBoundingBox().intersects(new AABB(pos).deflate(.002))
                || !level.getEntities(steve, new AABB(pos).deflate(.002), Entity::isAlive).isEmpty()
                || EventHooks.onBlockPlace(steve, BlockSnapshot.create(level.dimension(), level, pos),
                    action.from.getX() == action.to.getX() && action.from.getZ() == action.to.getZ()
                            ? Direction.UP : direction(action.from, action.to))
                || !level.isEmptyBlock(pos)
                || !(held.getItem() instanceof net.minecraft.world.item.BlockItem plank)) {
            return false;
        }
        var state = plank.getBlock().defaultBlockState();
        if (!level.setBlockAndUpdate(pos, state)) {
            return false;
        }
        placedStep = true;
        steve.swing(InteractionHand.MAIN_HAND);
        var sound = state.getSoundType(level, pos, steve);
        level.playSound(null, pos, sound.getPlaceSound(), net.minecraft.sounds.SoundSource.BLOCKS,
                (sound.getVolume() + 1.0F) * .5F, sound.getPitch() * .8F);
        level.gameEvent(steve, GameEvent.BLOCK_PLACE, pos);
        return true;
    }

    private Step findGroundStep(ServerLevel level, LivingEntity opponent) {
        BlockPos start = BlockPos.containing(steve.getX(), Mth.ceil(steve.getY() - .01), steve.getZ());
        Vec3 position = steve.position();
        double distance = groundDistance(opponent, position);
        var open = new PriorityQueue<GroundNode>(Comparator.comparingDouble(GroundNode::rank));
        var visited = new HashMap<BlockPos, Integer>();
        open.add(new GroundNode(start, position, null, 0, distance));
        visited.put(start, 0);
        Step best = null;
        double bestRank = Double.POSITIVE_INFINITY;
        for (int i = 0; i < SEARCH_LIMIT && !open.isEmpty(); i++) {
            GroundNode node = open.remove();
            if (node.depth > visited.get(node.cell)) {
                continue;
            }
            double gap = groundDistance(opponent, node.feet);
            if (node.first != null && gap < distance - .20) {
                if (canStrikeFrom(level, opponent, node.feet)) {
                    return node.first;
                }
                double rank = gap * 2 + node.depth * .45;
                if (rank < bestRank && groundDistance(opponent, node.first.toPoint) < distance - .20) {
                    best = node.first;
                    bestRank = rank;
                }
            }
            if (node.depth >= MAX_SEARCH_DEPTH) {
                continue;
            }
            for (Direction side : Direction.Plane.HORIZONTAL) {
                BlockPos adjacent = node.cell.relative(side);
                for (int rise = -1; rise <= 1; rise++) {
                    BlockPos cell = adjacent.offset(0, rise, 0);
                    int depth = node.depth + 1;
                    if (depth >= visited.getOrDefault(cell, Integer.MAX_VALUE)) {
                        continue;
                    }
                    Vec3 feet = groundPoint(level, cell);
                    if (feet == null || !canWalkBetween(level, node.feet, feet)) {
                        continue;
                    }
                    Step first = node.first == null ? new Step(start, cell, null, position, feet) : node.first;
                    visited.put(cell, depth);
                    open.add(new GroundNode(cell, feet, first, depth, depth + 1.65 * groundDistance(opponent, feet)));
                }
            }
        }
        return best;
    }

    private Vec3 groundPoint(ServerLevel level, BlockPos cell) {
        if (!validCell(level, cell) || !validCell(level, cell.below())) {
            return null;
        }
        double height = WalkNodeEvaluator.getFloorLevel(level, cell);
        Vec3 feet = Vec3.atBottomCenterOf(cell).add(0, height - cell.getY(), 0);
        AABB body = standingBox(feet);
        AABB support = new AABB(body.minX, height - .04, body.minZ, body.maxX, height, body.maxZ);
        return level.noBlockCollision(steve, body) && !level.noBlockCollision(steve, support)
                && !level.containsAnyLiquid(body) ? feet : null;
    }

    private boolean canWalkBetween(ServerLevel level, Vec3 from, Vec3 to) {
        double rise = to.y - from.y;
        if (rise > 1.05 || rise < -1.05) {
            return false;
        }
        Vec3 lower = rise < 0 ? to : from;
        double height = Math.abs(rise);
        return level.noBlockCollision(steve, standingBox(lower).expandTowards(0, height, 0))
                && level.noBlockCollision(steve, standingBox(from.add(0, Math.max(0, rise), 0))
                        .expandTowards(to.x - from.x, 0, to.z - from.z));
    }

    private AABB standingBox(Vec3 feet) {
        return steve.getDimensions(Pose.STANDING).makeBoundingBox(feet).deflate(.002);
    }

    private Step findStep(ServerLevel level, LivingEntity opponent) {
        BlockPos start = BlockPos.containing(steve.getX(), steve.getY() + .01, steve.getZ());
        if (!steve.onGround() || Math.abs(start.getY() - steve.getY()) > .08
                || !supported(level, start) || !clear(level, start)) {
            return null;
        }
        double startDistance = distance(opponent, start);
        var open = new PriorityQueue<Node>(Comparator.comparingDouble(Node::rank));
        var bestCosts = new HashMap<BlockPos, Double>();
        open.add(new Node(start, null, 0, false, 0, startDistance));
        bestCosts.put(start, 0.0);
        Step best = null;
        double bestRank = Double.POSITIVE_INFINITY;
        int rotation = steve.getRandom().nextInt(4);
        for (int i = 0; i < SEARCH_LIMIT && !open.isEmpty(); i++) {
            Node node = open.remove();
            double distance = distance(opponent, node.pos);
            if (node.depth > 0 && node.cost <= bestCosts.getOrDefault(node.pos, Double.POSITIVE_INFINITY)
                    && distance < startDistance - .25) {
                if (canStrikeFrom(level, opponent, Vec3.atBottomCenterOf(node.pos))) {
                    return active() || node.builds ? node.first : null;
                }
                double choice = distance * 2.2 + node.cost * .38;
                if (node.builds && choice < bestRank) {
                    bestRank = choice;
                    best = node.first;
                }
            }
            // Search only the nearby terrain, then plan again from the next foothold.
            if (node.depth >= MAX_SEARCH_DEPTH) {
                continue;
            }
            for (int side = 0; side < 4; side++) {
                Direction direction = Direction.from2DDataValue((side + rotation) & 3);
                BlockPos adjacent = node.pos.relative(direction);
                enqueue(level, opponent, node, adjacent, open, bestCosts);
                if (node.pos.getY() <= opponent.getBlockY()) {
                    enqueue(level, opponent, node, adjacent.above(), open, bestCosts);
                }
            }
            if (node.pos.getY() <= opponent.getBlockY()) {
                enqueue(level, opponent, node, node.pos.above(), open, bestCosts);
            }
        }
        return best;
    }

    private void enqueue(ServerLevel level, LivingEntity opponent, Node parent, BlockPos feet,
                         PriorityQueue<Node> open, HashMap<BlockPos, Double> costs) {
        boolean rise = feet.getY() > parent.pos.getY();
        BlockPos floor = feet.below();
        boolean pillar = feet.equals(parent.pos.above());
        if (!validCell(level, feet) || !clear(level, feet) || (rise && !clear(level, parent.pos.above()))) {
            return;
        }
        BlockPos plank = supported(level, feet) ? null : floor;
        if (plank != null && (!validCell(level, plank) || !level.isEmptyBlock(plank)
                || (rise && !pillar && !supported(level, plank)))) {
            return;
        }
        if (plank != null && !rise) {
            Vec3 lowerStep = groundPoint(level, feet.below());
            if (lowerStep != null && canWalkBetween(level, Vec3.atBottomCenterOf(parent.pos), lowerStep)) {
                return;
            }
        }
        // An adjacent step needs a block underneath. A pillar or bridge uses the current platform.
        double cost = parent.cost + (rise ? (pillar == preferPillar ? 1.22 : 1.56) : .90)
                + (plank != null ? .62 : 0);
        if (cost >= costs.getOrDefault(feet, Double.POSITIVE_INFINITY)) {
            return;
        }
        costs.put(feet, cost);
        Step first = parent.first == null ? new Step(parent.pos, feet, plank) : parent.first;
        open.add(new Node(feet, first, parent.depth + 1, parent.builds || plank != null,
                cost, cost + distance(opponent, feet) * 1.65));
    }

    private boolean canStrikeFrom(ServerLevel level, LivingEntity opponent, Vec3 feet) {
        Vec3 eye = feet.add(0, steve.getEyeHeight(Pose.STANDING), 0);
        double reach = steve.meleeReach() - .18;
        return opponent.getBoundingBox().distanceToSqr(eye) < reach * reach
                && level.clip(new ClipContext(eye, opponent.getEyePosition(), ClipContext.Block.COLLIDER,
                        ClipContext.Fluid.NONE, steve)).getType() == HitResult.Type.MISS;
    }

    private static double distance(LivingEntity opponent, BlockPos feet) {
        return groundDistance(opponent, Vec3.atBottomCenterOf(feet));
    }

    private static double groundDistance(LivingEntity opponent, Vec3 feet) {
        Vec3 delta = opponent.position().subtract(feet);
        return delta.horizontalDistance() + 1.72 * Math.abs(delta.y);
    }

    private static boolean validCell(ServerLevel level, BlockPos pos) {
        return level.isInWorldBounds(pos) && level.getWorldBorder().isWithinBounds(pos)
                && level.hasChunkAt(pos) && SteveEntity.isInForest(level, pos);
    }

    private static boolean supported(ServerLevel level, BlockPos feet) {
        BlockPos floor = feet.below();
        return level.getBlockState(floor).isFaceSturdy(level, floor, Direction.UP);
    }

    private boolean clear(ServerLevel level, BlockPos feet) {
        return level.noBlockCollision(steve, AABB.ofSize(Vec3.atBottomCenterOf(feet).add(0, .90, 0),
                .62, 1.798, .62));
    }

    private boolean closeTo(Vec3 point) {
        return point.subtract(steve.position()).horizontalDistanceSqr() < .065 * .065;
    }

    private void driveToward(Vec3 destination, double speed) {
        Vec3 offset = destination.subtract(steve.position()).multiply(1, 0, 1);
        Vec3 movement = offset.lengthSqr() > speed * speed ? offset.normalize().scale(speed) : offset;
        steve.setDeltaMovement(movement.x, steve.getDeltaMovement().y, movement.z);
    }

    private void stopHorizontal() {
        steve.setDeltaMovement(0, steve.getDeltaMovement().y, 0);
    }

    private void steerForward(Step action) {
        if (!action.from.equals(action.to.below())) {
            if (action.plank == null) {
                Vec3 heading = action.toPoint.subtract(steve.position());
                if (heading.horizontalDistanceSqr() > .01 * .01) {
                    float yaw = (float) (Mth.atan2(heading.z, heading.x) * Mth.RAD_TO_DEG) - 90;
                    face(yaw, 0);
                }
            } else {
                face(direction(action.from, action.to).toYRot(), 48);
            }
        }
    }

    private void faceBridge() {
        face((float) backYaw, 69);
    }

    private void face(float yaw, float pitch) {
        steve.setYRot(yaw);
        steve.setYBodyRot(yaw);
        steve.setYHeadRot(yaw);
        steve.setXRot(pitch);
    }

    private void setCrouched(boolean crouched) {
        steve.setShiftKeyDown(crouched);
        steve.setPose(crouched ? Pose.CROUCHING : Pose.STANDING);
    }

    private static Direction direction(BlockPos from, BlockPos to) {
        return Direction.fromDelta(Integer.signum(to.getX() - from.getX()), 0,
                Integer.signum(to.getZ() - from.getZ()));
    }

    void stop() {
        if (!active()) {
            return;
        }
        target = null;
        step = null;
        cannotReach = 0;
        if (!walkingOnly) {
            nextTry = steve.tickCount + 12;
        }
        walkingOnly = false;
        if (steve.getMainHandItem() == held && held != sword) {
            steve.setItemSlot(EquipmentSlot.MAINHAND, sword);
        }
        sword = ItemStack.EMPTY;
        held = ItemStack.EMPTY;
        setCrouched(false);
        stopHorizontal();
    }

    void saveOriginalHand(CompoundTag tag) {
        if (active() && steve.getMainHandItem() == held) {
            tag.getList("HandItems", Tag.TAG_COMPOUND).set(0, sword.saveOptional(steve.registryAccess()));
        }
    }

    private record Step(BlockPos from, BlockPos to, BlockPos plank, Vec3 fromPoint, Vec3 toPoint) {
        Step(BlockPos from, BlockPos to, BlockPos plank) {
            this(from, to, plank, Vec3.atBottomCenterOf(from), Vec3.atBottomCenterOf(to));
        }

        boolean bridge() {
            return plank != null && from.getY() == to.getY();
        }
    }

    private record GroundNode(BlockPos cell, Vec3 feet, Step first, int depth, double rank) {}

    private record Node(BlockPos pos, Step first, int depth, boolean builds, double cost, double rank) {}
}
