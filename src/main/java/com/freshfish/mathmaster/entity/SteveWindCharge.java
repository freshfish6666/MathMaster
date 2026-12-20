package com.freshfish.mathmaster.entity;

import static com.freshfish.mathmaster.entity.SteveEntity.WIND_CHARGE_TICKS;

import com.freshfish.mathmaster.init.ModBlocks;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** A downward throw buys one ballistic approach or one short retreat. */
final class SteveWindCharge {
    private static final String READY_TAG = "SteveWindChargeReadyAt";
    private static final int COOLDOWN = 20 * 20;
    private static final int MAX_FLIGHT = 40;
    private static final int BACKSTEP_TICKS = 3;
    private static final double BACKSTEP_DISTANCE = .45;
    private static final double CLOSE_RANGE = 3;
    private static final double MAX_REACH = 7;
    private static final double RETREAT = 4;

    private final SteveEntity steve;
    private long readyAt;
    private long startedAt;
    private ServerPlayer target;
    private boolean escape;
    private Vec3 lockedFeet = Vec3.ZERO;
    private Vec3 backstep = Vec3.ZERO;
    private ItemStack charge = ItemStack.EMPTY;
    private ItemStack sword = ItemStack.EMPTY;

    SteveWindCharge(SteveEntity steve) {
        this.steve = steve;
    }

    boolean active() {
        return target != null;
    }

    boolean windingUp() {
        return charge != ItemStack.EMPTY;
    }

    boolean tryStart(LivingEntity opponent, boolean retreat) {
        if (active() || !(steve.level() instanceof ServerLevel level) || !(opponent instanceof ServerPlayer player)
                || level.getGameTime() < readyAt
                || !steve.canStartRangedWindup() || steve.pearlUse().hasPearlInFlight()
                || !steve.getMainHandItem().is(ItemTags.SWORDS) || !valid(player, retreat)
                || !steve.hasLineOfSight(player)) {
            return false;
        }
        Vec3 feet = player.position();
        // Range selects the action only once. A sidestep after the tell can
        // waste the throw, but cannot redirect the jump or recall it.
        if (retreat != (feet.subtract(steve.position()).horizontalDistance() < CLOSE_RANGE)
                || plan(level, feet, retreat, steve.position()) == null) {
            return false;
        }

        steve.stopForRangedWindup();
        target = player;
        escape = retreat;
        lockedFeet = feet;
        startedAt = level.getGameTime();
        readyAt = startedAt + COOLDOWN;
        sword = steve.getMainHandItem();
        charge = new ItemStack(Items.WIND_CHARGE);
        steve.setItemSlot(EquipmentSlot.MAINHAND, charge);
        steve.startTacticalPose();
        if (!retreat) {
            Vec3 away = steve.position().subtract(lockedFeet).multiply(1, 0, 1).normalize();
            Vec3 stride = away.scale(BACKSTEP_DISTANCE / BACKSTEP_TICKS);
            if (safeBackstep(level, stride, BACKSTEP_TICKS)) backstep = stride;
        }
        aim();
        return true;
    }

    private boolean valid(ServerPlayer player, boolean retreat) {
        return steve.canTrackMaceDrop() && !steve.isUsingItem() && player == steve.getTarget()
                && player.isAlive() && !player.isRemoved() && !player.isChangingDimension()
                && steve.canSensePlayer(player) && (retreat || !SteveFieldcraft.trapped(player));
    }

    void tick(ServerLevel level) {
        if (!active()) return;
        long age = level.getGameTime() - startedAt;
        if (age < 0 || age > WIND_CHARGE_TICKS + MAX_FLIGHT || !valid(target, escape)) {
            clear();
            return;
        }
        if (!windingUp()) {
            if (steve.onGround()) {
                if (escape) steve.onCreatedSpace(target);
                clear();
            } else if (steve.maceUse().holdingMace() || !steve.getMainHandItem().is(ItemTags.SWORDS)) {
                clear();
            } else {
                lookAtOpponent();
            }
            return;
        }
        if (steve.getMainHandItem() != charge || charge.isEmpty() || !steve.hasThrowSupport()) {
            clear();
            return;
        }
        if (escape && target.position().subtract(steve.position()).horizontalDistance() >= CLOSE_RANGE) {
            // The pursuer has already given us enough space. Yield the hand
            // to the apple without launching or pushing from a distance.
            steve.onCreatedSpace(target);
            clear();
            return;
        }
        if (!steve.hasLineOfSight(target)) {
            clear();
            return;
        }
        if (backstep != Vec3.ZERO && age >= 1 && age <= BACKSTEP_TICKS) {
            if (safeBackstep(level, backstep, BACKSTEP_TICKS + 1 - (int) age)) {
                // Move through the normal collision path without replacing
                // knockback or correcting the position after an interruption.
                steve.move(MoverType.SELF, backstep);
                if (!active()) return;
            } else {
                backstep = Vec3.ZERO;
            }
        }
        if (age >= BACKSTEP_TICKS) backstep = Vec3.ZERO;
        aim();
        if (age == WIND_CHARGE_TICKS - 2) {
            steve.swing(InteractionHand.MAIN_HAND);
            steve.playSound(SoundEvents.WIND_CHARGE_THROW, .8F, 1);
            level.sendParticles(ParticleTypes.SMALL_GUST, steve.getX(), steve.getY() + .8, steve.getZ(),
                    3, .12, .36, .12, .01);
        }
        if (age < WIND_CHARGE_TICKS) return;
        Vec3 launch = plan(level, escape ? target.position() : lockedFeet, escape, steve.position());
        if (launch == null) {
            clear();
            return;
        }

        // A vanilla TRIGGER explosion can operate nearby blocks and affect
        // bystanders. Limit the impulses to Steve and his one pursuer.
        restoreHand();
        steve.playSound(SoundEvents.WIND_CHARGE_BURST.value(), 1, 1);
        level.sendParticles(ParticleTypes.GUST_EMITTER_SMALL, steve.getX(), steve.getY() + .1, steve.getZ(),
                1, 0, 0, 0, 0);
        steve.setOnGround(false);
        steve.setDeltaMovement(launch);
        steve.hasImpulse = true;
        steve.hurtMarked = true;
        if (escape) pushPursuer(level, launch);
        else steve.maceUse().beginWindDrop(target);
    }

    private void pushPursuer(ServerLevel level, Vec3 launch) {
        ServerPlayer player = target;
        if (player.isPassenger() || player.isSleeping() || level.clip(new ClipContext(
                steve.position().add(0, .15, 0), player.getBoundingBox().getCenter(),
                ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, steve)).getType() != HitResult.Type.MISS) return;
        if (player.isDamageSourceBlocked(steve.damageSources().mobAttack(steve))) {
            player.playSound(SoundEvents.SHIELD_BLOCK, 1, 1);
            return;
        }
        Vec3 before = player.getDeltaMovement();
        // Use the normal knockback event and resistance, without a damage hit.
        player.knockback(.30, launch.x, launch.z);
        if (!player.getDeltaMovement().equals(before)) {
            player.connection.send(new ClientboundSetEntityMotionPacket(player));
            player.hurtMarked = false;
            player.setDeltaMovement(before);
        }
    }

    private void lookAtOpponent() {
        Vec3 feet = escape ? target.position() : lockedFeet;
        steve.getLookControl().setLookAt(feet.x, feet.y + target.getEyeHeight(), feet.z, 35, 35);
    }

    private void aim() {
        steve.turnToward(escape ? target.position() : lockedFeet);
        if (backstep != Vec3.ZERO) {
            lookAtOpponent();
            return;
        }
        Vec3 point = steve.position().add(Vec3.directionFromRotation(0, steve.getYRot()).scale(.32));
        steve.getLookControl().setLookAt(point.x, point.y, point.z, 35, 35);
    }

    private boolean safeBackstep(ServerLevel level, Vec3 stride, int remaining) {
        Vec3 delta = stride.scale(remaining);
        AABB body = steve.getBoundingBox();
        AABB sweep = body.expandTowards(delta);
        if (!level.hasChunksAt(BlockPos.containing(sweep.minX, sweep.minY, sweep.minZ),
                BlockPos.containing(sweep.maxX, sweep.maxY, sweep.maxZ))
                || !level.getWorldBorder().isWithinBounds(sweep) || !level.noCollision(steve, sweep)
                || hazardous(level, sweep)) return false;
        for (int i = 1; i <= remaining; i++) {
            Vec3 step = stride.scale(i);
            BlockPos feet = BlockPos.containing(steve.position().add(step));
            if (!supported(level, body.move(step)) || !SteveEntity.isInForest(level, feet)
                    || level.getBlockState(feet.below()).is(Blocks.MAGMA_BLOCK)) return false;
        }
        return plan(level, lockedFeet, false, steve.position().add(delta)) != null;
    }

    @Nullable
    private Vec3 plan(ServerLevel level, Vec3 aim, boolean retreat, Vec3 origin) {
        Vec3 offset = aim.subtract(origin);
        double gap = offset.horizontalDistance();
        if (Math.abs(offset.y) > 1.5 || gap > MAX_REACH
                || steve.isNoGravity() || steve.hasEffect(MobEffects.LEVITATION)
                || steve.hasEffect(MobEffects.SLOW_FALLING)) {
            return null;
        }
        Vec3 step = offset.multiply(1, 0, 1);
        if (retreat) {
            Vec3 facing = gap < .01 ? Vec3.directionFromRotation(0, steve.getYRot()) : step.normalize();
            step = facing.scale(-RETREAT);
        }

        // In air horizontal speed decays by .91/tick. Cover the planned
        // distance over the nominal flight time without steering in midair.
        double lift = retreat ? .43 : 1.23 + Math.max(0, gap - CLOSE_RANGE) * .06;
        Vec3 launch = step.scale(.09 / (1 - Math.pow(.91, retreat ? 12 : 32))).add(0, lift, 0);
        AABB body = steve.getBoundingBox().move(origin.subtract(steve.position()));
        AABB path = body.expandTowards(step).inflate(1, 0, 1);
        if (!level.hasChunksAt(BlockPos.containing(path.minX, path.minY, path.minZ),
                BlockPos.containing(path.maxX, path.maxY, path.maxZ))
                || !supported(level, body)) return null;

        Vec3 motion = launch;
        double peak = 0;
        for (int tick = 0; tick < MAX_FLIGHT; tick++) {
            AABB sweep = body.expandTowards(motion);
            if (sweep.maxY >= level.getMaxBuildHeight() || !level.getWorldBorder().isWithinBounds(sweep)
                    || hazardous(level, sweep)) return null;
            Vec3 allowed = Entity.collideBoundingBox(steve, motion, body, level, level.getEntityCollisions(steve, sweep));
            if (allowed.x != motion.x || allowed.z != motion.z || allowed.y < motion.y) return null;
            body = body.move(allowed);
            double height = body.minY - origin.y;
            peak = Math.max(peak, height);
            Vec3 center = body.getCenter();
            BlockPos feet = BlockPos.containing(center.x, body.minY + .001, center.z);
            if (!SteveEntity.isInForest(level, feet)) return null;
            if (allowed.y > motion.y) {
                if (!retreat && (body.minY > aim.y + .01 || aim.x < body.minX || aim.x > body.maxX
                        || aim.z < body.minZ || aim.z > body.maxZ)) return null;
                return Math.abs(height) <= 1.5 && (retreat || peak >= 8 && peak <= 12)
                        && !level.getBlockState(feet.below()).is(Blocks.MAGMA_BLOCK)
                        && supported(level, body) ? launch : null;
            }
            if (height < -1.5) return null;
            motion = new Vec3(motion.x * .91F, (motion.y - steve.getGravity()) * .98F, motion.z * .91F);
        }
        return null;
    }

    private static boolean hazardous(ServerLevel level, AABB sweep) {
        BlockPos min = BlockPos.containing(sweep.minX, sweep.minY, sweep.minZ);
        BlockPos max = BlockPos.containing(sweep.maxX, sweep.maxY, sweep.maxZ);
        for (BlockPos pos : BlockPos.betweenClosed(min, max)) {
            var state = level.getBlockState(pos);
            if (!state.getFluidState().isEmpty() || state.is(BlockTags.FIRE) || state.is(Blocks.POWDER_SNOW)
                    || state.is(Blocks.COBWEB) || state.is(ModBlocks.STEVE_COBWEB.get())) return true;
        }
        return false;
    }

    private boolean supported(ServerLevel level, AABB body) {
        return !level.noBlockCollision(steve, body.deflate(.16, .002, .16).move(0, -.06, 0));
    }

    private void restoreHand() {
        if (!windingUp()) return;
        if (steve.getMainHandItem() == charge) steve.setItemSlot(EquipmentSlot.MAINHAND, sword);
        charge = sword = ItemStack.EMPTY;
        steve.endTacticalPose();
    }

    void clear() {
        if (active() && !windingUp() && !escape && !steve.maceUse().holdingMace()) {
            steve.maceUse().cancelWindDrop();
        }
        restoreHand();
        lockedFeet = Vec3.ZERO;
        backstep = Vec3.ZERO;
        target = null;
    }

    void save(CompoundTag tag) {
        if (readyAt > steve.level().getGameTime()) tag.putLong(READY_TAG, readyAt);
        if (windingUp() && steve.getMainHandItem() == charge) {
            tag.getList("HandItems", Tag.TAG_COMPOUND).set(0, sword.saveOptional(steve.registryAccess()));
        }
    }

    void load(CompoundTag tag) {
        clear();
        long now = steve.level().getGameTime();
        readyAt = Math.clamp(tag.getLong(READY_TAG), 0L, now + COOLDOWN);
    }
}
