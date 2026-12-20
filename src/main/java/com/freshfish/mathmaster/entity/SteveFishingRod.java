package com.freshfish.mathmaster.entity;

import com.freshfish.mathmaster.init.ModEntities;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

final class SteveFishingRod {
    private static final String READY_TAG = "SteveFishingRodReadyAt";
    private static final int COOLDOWN_TICKS = 12 * 20;
    private static final int REEL_TICKS = 22;
    private static final double MIN_CAST_DISTANCE = 6;
    private static final double MAX_CAST_DISTANCE = 11;
    private static final double PLAYER_STOP_DISTANCE = 1.75;
    private static final double MAX_PULL_STEP = 1.18;
    private static final double ARRIVAL_TOLERANCE = .13;
    private static final int[] LANES = {0, 1, -1};

    private final SteveEntity steve;
    private long readyAt;
    private long reelUntil;
    private ItemStack rod = ItemStack.EMPTY;
    private ItemStack sword = ItemStack.EMPTY;
    @Nullable private LivingEntity castTarget;
    @Nullable private BlockPos intendedAnchor;
    private Vec3 aim = Vec3.ZERO;
    @Nullable private SteveFishingHook hook;
    @Nullable private ServerPlayer hookedPlayer;
    @Nullable private BlockHitResult blockAnchor;
    @Nullable private Vec3 climbAboveEdge;
    private Vec3 grappleEnd = Vec3.ZERO;

    SteveFishingRod(SteveEntity steve) {
        this.steve = steve;
    }

    boolean active() {
        return !rod.isEmpty();
    }

    boolean windingUp() {
        return active() && hook == null;
    }

    boolean pullingSteve() {
        return blockAnchor != null;
    }

    boolean owns(SteveFishingHook candidate) {
        return candidate == hook;
    }

    boolean canCast(LivingEntity target, boolean visible) {
        double distance = steve.distanceToSqr(target);
        return visible && !active() && steve.level().getGameTime() >= readyAt
                && distance >= MIN_CAST_DISTANCE * MIN_CAST_DISTANCE && distance <= MAX_CAST_DISTANCE * MAX_CAST_DISTANCE
                && canHook(target) && steve.canPrepareRodCast();
    }

    boolean cast(LivingEntity target, boolean blocked) {
        if (!(steve.level() instanceof ServerLevel level)) {
            return false;
        }
        // Do not spend the cast on a speculative grapple. An ordinary visible
        // player remains a valid hook if no better approach is available.
        BlockPos anchor = (blocked || target.getY() - steve.getY() >= 2) ? findAnchor(level, target) : null;
        steve.stopForRangedWindup();
        ItemStack held = steve.getMainHandItem();
        if (!held.is(ItemTags.SWORDS)) {
            return false;
        }
        sword = held;
        rod = new ItemStack(Items.FISHING_ROD);
        castTarget = target;
        intendedAnchor = anchor;
        aim = anchor != null ? anchorAim(anchor) : target.getBoundingBox().getCenter().add(0, .14, 0);
        steve.setItemSlot(EquipmentSlot.MAINHAND, rod);
        steve.playRodAnimation(SteveSwordAttack.ROD_CAST);
        lookAt(aim);
        return true;
    }

    boolean canHook(Entity entity) {
        return entity instanceof ServerPlayer player && player.isAlive() && !player.isRemoved()
                && !player.isPassenger() && !player.isSleeping() && steve.canSensePlayer(player);
    }

    void tick(ServerLevel level) {
        if (!active()) {
            return;
        }
        if (!steve.isPhaseTwo() || steve.isPassenger() || steve.getMainHandItem() != rod
                || !steve.canSensePlayer(hookedPlayer != null ? hookedPlayer : castTarget)) {
            clear();
            return;
        }
        if (hook == null) {
            if (!steve.hasThrowSupport() || steve.swordAttack() != SteveSwordAttack.ROD_CAST || steve.swordAge(0) < 0) {
                clear();
                return;
            }
            lookAt(aim);
            if (steve.swordAge(0) >= SteveSwordAttack.ROD_CAST.contactTick()) {
                release(level);
            }
        } else if (hook.isRemoved()) {
            finish();
        } else if (hookedPlayer != null) {
            reelPlayer(level, hookedPlayer);
        } else if (blockAnchor != null) {
            if (level.getGameTime() >= reelUntil || !stillAnchored(level, blockAnchor)) {
                finish();
            } else {
                lookAt(hook.position());
            }
        }
    }

    private record Cast(Vec3 origin, Vec3 velocity, int ticks) {}

    // Probe a small fan in front of the opponent, closest landing first.
    // The cast is only useful if Steve gains a foothold across a gap or ledge.
    @Nullable
    private BlockPos findAnchor(ServerLevel level, LivingEntity target) {
        Vec3 forward = target.position().subtract(steve.position()).multiply(1, 0, 1).normalize();
        if (forward.lengthSqr() < .5 || target.getY() < steve.getY() - .5) {
            return null;
        }
        Vec3 side = new Vec3(-forward.z, 0, forward.x);
        for (int back = 1; back <= 3; back++) {
            Vec3 near = target.position().subtract(forward.scale(back));
            for (int lane : LANES) {
                BlockPos candidate = BlockPos.containing(near.add(side.scale(lane)).add(0, -.05, 0));
                if (!level.hasChunkAt(candidate) || level.isEmptyBlock(candidate)) {
                    continue;
                }
                Vec3 aim = anchorAim(candidate);
                if (aim.subtract(steve.position()).horizontalDistanceSqr() < 3 * 3
                        || aim.subtract(target.position()).horizontalDistanceSqr() < .85 * .85
                        || (aim.y <= steve.getY() + 1 && !crossesGap(level, aim))) {
                    continue;
                }
                if (canReachAnchor(level, candidate, trajectory(level, aim))) {
                    return candidate;
                }
            }
        }
        return null;
    }

    private boolean crossesGap(ServerLevel level, Vec3 aim) {
        Vec3 start = steve.position();
        int steps = Mth.ceil(start.distanceTo(aim));
        for (int i = 1; i < steps; i++) {
            Vec3 point = start.lerp(aim, (double) i / steps);
            if (clearLine(level, point.add(0, .25, 0), point.add(0, -1.5, 0))) {
                return true;
            }
        }
        return false;
    }

    private static Vec3 anchorAim(BlockPos block) {
        return Vec3.atCenterOf(block).add(0, .38, 0);
    }

    private boolean canReachAnchor(ServerLevel level, BlockPos anchor, Cast cast) {
        // Use exactly the same tip, gravity and initial velocity as the real hook.
        Vec3 pos = cast.origin;
        Vec3 velocity = cast.velocity;
        for (int i = 0; i < cast.ticks; i++) {
            Vec3 end = pos.add(velocity);
            if (!StevePearlTrajectory.loadedBetween(level, pos, end)) {
                return false;
            }
            BlockHitResult hit = clip(level, pos, end);
            if (hit.getType() == HitResult.Type.BLOCK) {
                if (hit.isInside() || !hit.getBlockPos().equals(anchor)
                        || !SteveFishingHook.withinLineLength(steve.getEyePosition(), hit.getLocation())) {
                    return false;
                }
                Landing landing = landing(level, hit);
                return landing != null && clearPull(level, landing);
            }
            pos = end;
            velocity = velocity.add(0, -SteveFishingHook.GRAVITY, 0);
        }
        return false;
    }

    private boolean clearPull(ServerLevel level, Landing landing) {
        Vec3 from = steve.position();
        if (landing.aboveEdge != null) {
            if (!clearSegment(level, from, landing.aboveEdge)) {
                return false;
            }
            from = landing.aboveEdge;
        }
        return clearSegment(level, from, landing.feet);
    }

    private boolean clearSegment(ServerLevel level, Vec3 from, Vec3 to) {
        // A thin hook can pass a window that the body cannot. Sweep in short
        // segments so diagonal climbs are not rejected by one oversized box.
        int steps = Math.max(1, Mth.ceil(from.distanceTo(to) / .5));
        Vec3 step = to.subtract(from).scale(1.0 / steps);
        AABB body = steve.getBoundingBox().deflate(.002).move(from.subtract(steve.position()));
        for (int i = 0; i < steps; i++) {
            AABB swept = body.expandTowards(step);
            if (!level.hasChunksAt(BlockPos.containing(swept.minX, swept.minY, swept.minZ),
                    BlockPos.containing(swept.maxX, swept.maxY, swept.maxZ))
                    || !level.getWorldBorder().isWithinBounds(swept)
                    || !SteveEntity.isInForest(level, BlockPos.containing(swept.getCenter()))
                    || !level.noBlockCollision(steve, swept) || level.containsAnyLiquid(swept)) {
                return false;
            }
            body = body.move(step);
        }
        return true;
    }

    private Cast trajectory(ServerLevel level, Vec3 destination) {
        Vec3 forward = destination.subtract(steve.position()).multiply(1, 0, 1).normalize();
        Vec3 right = new Vec3(-forward.z, 0, forward.x);
        Vec3 origin = steve.getEyePosition();
        Vec3 tip = origin.add(0, .13, 0).add(forward.scale(.98)).add(right.scale(.15));
        if (clearLine(level, origin, tip)) {
            origin = tip;
        }
        Vec3 gap = destination.subtract(origin);
        int flightTicks = Math.max(1, Mth.ceil(gap.length() / 1.45));
        Vec3 velocity = gap.scale(1.0 / flightTicks).add(0, SteveFishingHook.GRAVITY * (flightTicks - 1) * .5, 0);
        return new Cast(origin, velocity, flightTicks);
    }

    private void release(ServerLevel level) {
        Cast line = trajectory(level, aim);
        if (intendedAnchor != null && !canReachAnchor(level, intendedAnchor, line)) {
            clear();
            return;
        }
        var cast = new SteveFishingHook(ModEntities.STEVE_FISHING_HOOK.get(), level);
        cast.setOwner(steve);
        cast.setPos(line.origin);
        cast.setDeltaMovement(line.velocity);
        if (!level.addFreshEntity(cast)) {
            clear();
            return;
        }

        hook = cast;
        readyAt = level.getGameTime() + COOLDOWN_TICKS;
        steve.setFishingHook(cast);
        steve.swing(InteractionHand.MAIN_HAND);
        steve.playSound(SoundEvents.FISHING_BOBBER_THROW, .95F, 1);
    }

    void latch(ServerLevel level, SteveFishingHook cast, HitResult hit) {
        if (!owns(cast) || !active() || steve.getMainHandItem() != rod || steve.isPassenger()) {
            return;
        }
        if (hit instanceof EntityHitResult contact && contact.getEntity() instanceof ServerPlayer player
                && canHook(player) && clearLine(level, steve.getEyePosition(),
                        SteveFishingHook.playerAnchor(player, player.position()))) {
            hookedPlayer = player;
            cast.hookPlayer(player);
        } else if (hit instanceof BlockHitResult contact && !contact.isInside()
                && SteveEntity.isInForest(level, contact.getBlockPos())) {
            Landing landing = landing(level, contact);
            if (intendedAnchor != null && (!intendedAnchor.equals(contact.getBlockPos())
                    || landing == null || !clearPull(level, landing))) {
                return;
            }
            blockAnchor = contact;
            Vec3 point = contact.getLocation();
            Vec3 normal = Vec3.atLowerCornerOf(contact.getDirection().getNormal());
            cast.stick(point.add(normal.scale(.04)));
            if (landing != null) {
                grappleEnd = landing.feet;
                climbAboveEdge = landing.aboveEdge;
            } else {
                grappleEnd = wallStop(contact, normal);
            }
        } else {
            return;
        }
        reelUntil = level.getGameTime() + REEL_TICKS;
        steve.playRodAnimation(SteveSwordAttack.ROD_REEL);
        playRetrieveSound();
    }

    private void reelPlayer(ServerLevel level, ServerPlayer player) {
        Vec3 point = SteveFishingHook.playerAnchor(player, player.position());
        Vec3 eye = steve.getEyePosition();
        if (!canHook(player) || level.getGameTime() >= reelUntil || !SteveFishingHook.withinLineLength(eye, point)
                || !clearLine(level, eye, point)) {
            finish();
            return;
        }
        hook.follow(player);
        lookAt(point);
        Vec3 separation = player.position().subtract(steve.position());
        double horizontal = separation.horizontalDistance();
        if (horizontal <= PLAYER_STOP_DISTANCE + .18 && Math.abs(separation.y) <= .9
                && steve.isWithinMeleeAttackRange(player)) {
            finish();
            steve.tryStartLiftSweep(player);
            return;
        }
        double sidewaysPull = Math.max(0, horizontal - PLAYER_STOP_DISTANCE) / Math.max(horizontal, .01);
        Vec3 pull = new Vec3(-separation.x * sidewaysPull, -separation.y, -separation.z * sidewaysPull).scale(.68);
        if (pull.lengthSqr() > MAX_PULL_STEP * MAX_PULL_STEP) {
            pull = pull.normalize().scale(MAX_PULL_STEP);
        }
        player.setDeltaMovement(pull.x, Mth.clamp(pull.y, -.75, .75), pull.z);
        player.hasImpulse = true;
        player.hurtMarked = true;
    }

    private Vec3 wallStop(BlockHitResult hit, Vec3 normal) {
        Vec3 point = hit.getLocation();
        double clearance = steve.getBbWidth() * .5 + .08;
        Direction face = hit.getDirection();
        return switch (face) {
            case DOWN -> point.add(0, -steve.getBbHeight() - .09, 0);
            case UP -> point.add(steve.position().subtract(point).multiply(1, 0, 1).normalize().scale(clearance))
                    .add(0, -.92, 0);
            default -> point.add(normal.scale(clearance)).add(0, -.92, 0);
        };
    }

    private record Landing(Vec3 feet, @Nullable Vec3 aboveEdge) {}

    @Nullable
    private Landing landing(ServerLevel level, BlockHitResult hit) {
        Direction face = hit.getDirection();
        if (face == Direction.DOWN) {
            return null;
        }
        Vec3 point = hit.getLocation();

        BlockPos block = hit.getBlockPos();
        double x = Mth.clamp(point.x, block.getX() + .33, block.getX() + .67);
        double z = Mth.clamp(point.z, block.getZ() + .33, block.getZ() + .67);
        BlockHitResult floor = clip(level, new Vec3(x, block.getY() + 1.55, z), new Vec3(x, block.getY(), z));
        Vec3 feet = floor.getLocation();
        if (floor.getType() != HitResult.Type.BLOCK || floor.getDirection() != Direction.UP
                || !floor.getBlockPos().equals(block) || feet.y - point.y > 1.15
                || !steve.projectileCounter().canStand(level, feet)) {
            return null;
        }
        Vec3 aboveEdge = null;
        if (face.getAxis().isHorizontal()) {
            Vec3 outside = point.add(Vec3.atLowerCornerOf(face.getNormal()).scale(steve.getBbWidth() * .5 + .08));
            aboveEdge = new Vec3(face.getAxis() == Direction.Axis.X ? outside.x : feet.x, feet.y + .05,
                    face.getAxis() == Direction.Axis.Z ? outside.z : feet.z);
            if (!level.noCollision(steve, steve.getBoundingBox().move(aboveEdge.subtract(steve.position())))) {
                return null;
            }
        }
        // Stay a fraction above the support until ordinary gravity completes the step.
        return new Landing(feet.add(0, .04, 0), aboveEdge);
    }

    void pullSteve() {
        if (!(steve.level() instanceof ServerLevel level)) {
            return;
        }
        if (climbAboveEdge != null && steve.position().distanceToSqr(climbAboveEdge) <= ARRIVAL_TOLERANCE * ARRIVAL_TOLERANCE) {
            climbAboveEdge = null;
        }
        Vec3 goal = climbAboveEdge != null ? climbAboveEdge : grappleEnd;
        Vec3 from = steve.position();
        Vec3 remaining = goal.subtract(from);
        double length = remaining.length();
        if (length <= ARRIVAL_TOLERANCE) {
            finish();
            return;
        }
        Vec3 step = remaining.scale(Math.min(1, .96 / length));
        AABB swept = steve.getBoundingBox().expandTowards(step);
        BlockPos next = BlockPos.containing(from.add(step));
        if (!level.isInWorldBounds(next) || !level.getWorldBorder().isWithinBounds(swept)
                || !level.hasChunksAt(BlockPos.containing(swept.minX, swept.minY, swept.minZ),
                        BlockPos.containing(swept.maxX, swept.maxY, swept.maxZ))
                || !SteveEntity.isInForest(level, next)
                || intendedAnchor != null && !clearSegment(level, from, from.add(step))) {
            finish();
            return;
        }
        steve.setDeltaMovement(Vec3.ZERO);
        steve.resetFallDistance();
        steve.move(MoverType.SELF, step);
        if (steve.position().distanceToSqr(from) < .035 * .035) {
            finish();
        }
    }

    private boolean stillAnchored(ServerLevel level, BlockHitResult anchor) {
        Vec3 point = anchor.getLocation();
        Vec3 normal = Vec3.atLowerCornerOf(anchor.getDirection().getNormal());
        if (!level.hasChunkAt(anchor.getBlockPos())) {
            return false;
        }
        BlockHitResult contact = clip(level, point.add(normal.scale(.06)), point.subtract(normal.scale(.06)));
        return contact.getType() == HitResult.Type.BLOCK && contact.getBlockPos().equals(anchor.getBlockPos());
    }

    private boolean clearLine(ServerLevel level, Vec3 from, Vec3 to) {
        return StevePearlTrajectory.loadedBetween(level, from, to) && clip(level, from, to).getType() == HitResult.Type.MISS;
    }

    private BlockHitResult clip(ServerLevel level, Vec3 from, Vec3 to) {
        return level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, steve));
    }

    private void lookAt(Vec3 point) {
        steve.turnToward(point);
        steve.getLookControl().setLookAt(point.x, point.y, point.z, 35, 30);
    }

    private void playRetrieveSound() {
        steve.playSound(SoundEvents.FISHING_BOBBER_RETRIEVE, .9F, 1.04F);
    }

    private void finish() {
        if (hook != null && hookedPlayer == null && blockAnchor == null) {
            playRetrieveSound();
        }
        clear();
    }

    void clear() {
        if (!active()) {
            return;
        }
        if (hook != null) {
            hook.discard();
            steve.setFishingHook(null);
        }
        if (steve.getMainHandItem() == rod) {
            steve.setItemSlot(EquipmentSlot.MAINHAND, sword);
        }
        steve.clearRodAnimation();
        rod = ItemStack.EMPTY;
        sword = ItemStack.EMPTY;
        castTarget = null;
        intendedAnchor = null;
        hook = null;
        hookedPlayer = null;
        blockAnchor = null;
        climbAboveEdge = null;
    }

    void save(CompoundTag tag) {
        if (readyAt > steve.level().getGameTime()) {
            tag.putLong(READY_TAG, readyAt);
        }
        if (active() && steve.getMainHandItem() == rod) {
            tag.getList("HandItems", Tag.TAG_COMPOUND).set(0, sword.saveOptional(steve.registryAccess()));
        }
    }

    void load(CompoundTag tag) {
        long now = steve.level().getGameTime();
        long saved = tag.getLong(READY_TAG);
        readyAt = saved > now ? Math.min(saved, now + COOLDOWN_TICKS) : 0;
    }
}
