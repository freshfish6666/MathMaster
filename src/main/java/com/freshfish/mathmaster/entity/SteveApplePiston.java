package com.freshfish.mathmaster.entity;

import java.util.Comparator;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.CommonHooks;

public final class SteveApplePiston {
    public static final int WINDUP_TICKS = 7;
    public static final float GRIP_OFFSET = .32F;
    private static final int FULL_EXTENSION_TICK = 10;
    private static final int RETRACT_TICK = 16;
    private static final int DURATION_TICKS = 21;

    private static final double START_RANGE = 6.0;
    static final float REST_REACH = .48F;
    static final float FULL_REACH = 5.5F;
    private static final float DAMAGE = 2.0F;
    private static final float PUSH_SPEED = 1.55F;
    private static final double LIFT_SPEED = .40;

    private final SteveEntity steve;
    private final Set<UUID> hitPlayers = new HashSet<>();
    private ItemStack piston = ItemStack.EMPTY;
    private ItemStack oldOffhand = ItemStack.EMPTY;
    private float yaw;
    private Vec3 forward = Vec3.ZERO;

    SteveApplePiston(SteveEntity steve) {
        this.steve = steve;
    }

    public static float extension(float age) {
        float extending = (age - WINDUP_TICKS) / (FULL_EXTENSION_TICK - WINDUP_TICKS);
        float retracting = (DURATION_TICKS - age) / (DURATION_TICKS - RETRACT_TICK);
        return Mth.clamp(Math.min(extending, retracting), 0, 1);
    }

    public static float reach(float extension) {
        return Mth.lerp(extension, REST_REACH, FULL_REACH);
    }

    public static float visibleReach(SteveEntity steve, float extension) {
        Vec3 forward = Vec3.directionFromRotation(0, steve.getYRot());
        Vec3 grip = gripAt(steve, forward, extension);
        return (float) clippedTip(steve, grip, forward, extension).subtract(grip).dot(forward);
    }

    boolean active() {
        return !piston.isEmpty();
    }

    boolean pushPending() {
        return active() && steve.applePistonAge(0) < RETRACT_TICK;
    }

    boolean start() {
        if (active() || !steve.readyOnFoot() || steve.isPassenger() || steve.isInWater()
                || !(steve.level() instanceof ServerLevel level)) {
            return false;
        }
        AABB area = steve.getBoundingBox().inflate(START_RANGE);
        ServerPlayer player = level.getEntitiesOfClass(ServerPlayer.class, area, candidate ->
                steve.distanceToSqr(candidate) <= START_RANGE * START_RANGE && steve.canAttack(candidate)
                        && steve.hasLineOfSight(candidate)).stream()
                .min(Comparator.comparingDouble(steve::distanceToSqr)).orElse(null);
        if (player == null) {
            return false;
        }
        yaw = steve.yawTo(player);
        forward = Vec3.directionFromRotation(0, yaw);
        hitPlayers.clear();
        oldOffhand = steve.getOffhandItem();
        piston = new ItemStack(Items.PISTON);
        steve.setItemSlot(EquipmentSlot.OFFHAND, piston);
        steve.markApplePistonStart();
        aim();
        return true;
    }

    boolean tick() {
        if (!(steve.level() instanceof ServerLevel level) || steve.getOffhandItem() != piston
                || steve.isPassenger() || steve.isInWater() || (!steve.onGround() && steve.fallDistance > .15F)) {
            stop();
            return false;
        }
        int age = (int) steve.applePistonAge(0);
        if (age >= DURATION_TICKS) {
            stop();
            return false;
        }
        aim();
        if (age == WINDUP_TICKS + 1) {
            play(level, SoundEvents.PISTON_EXTEND);
        }
        if (age > WINDUP_TICKS && age < RETRACT_TICK) {
            push(level, age);
        }
        if (age == RETRACT_TICK) {
            var opponent = steve.getTarget();
            if (opponent != null && !hitPlayers.contains(opponent.getUUID())) {
                steve.shieldAxe().recordContact(opponent, false);
            }
            play(level, SoundEvents.PISTON_CONTRACT);
        }
        return true;
    }

    private void aim() {
        steve.setYRot(yaw);
        steve.setYBodyRot(yaw);
        steve.setYHeadRot(yaw);
        Vec3 facing = steve.getEyePosition().add(forward.scale(3));
        steve.getLookControl().setLookAt(facing.x, facing.y, facing.z, 90.0F, 90.0F);
    }

    private void push(ServerLevel level, int age) {
        float extending = extension(age);
        Vec3 grip = gripAt(steve, forward, extending);
        Vec3 nose = clippedTip(steve, grip, forward, extending);
        // The extended piston continues to threaten the path it just swept.
        Vec3 start = grip.add(forward.scale(REST_REACH - .35));
        if (nose.subtract(start).dot(forward) < 0) {
            return;
        }
        double width = Mth.lerp(extending, .23, .56);
        AABB area = new AABB(start, nose).inflate(width);
        for (ServerPlayer player : level.getEntitiesOfClass(ServerPlayer.class, area, steve::canAttack)) {
            if (hitPlayers.contains(player.getUUID()) || !touches(steve, player, forward, grip, start, nose, width)) {
                continue;
            }
            hitPlayers.add(player.getUUID());
            hitAndPush(level, steve, player, forward, DAMAGE, PUSH_SPEED);
        }
    }

    static boolean touches(SteveEntity steve, ServerPlayer player, Vec3 forward, Vec3 grip, Vec3 start,
                           Vec3 nose, double width) {
        Vec3 center = player.getBoundingBox().getCenter();
        AABB expanded = player.getBoundingBox().inflate(width);
        return center.subtract(steve.position()).dot(forward) > 0 && nose.subtract(start).dot(forward) >= 0
                && (expanded.contains(start) || expanded.clip(start, nose).isPresent())
                && steve.level().clip(new ClipContext(grip, center, ClipContext.Block.COLLIDER,
                        ClipContext.Fluid.NONE, steve)).getType() == HitResult.Type.MISS;
    }

    public static float gripHeight(float extension) {
        return Mth.lerp(extension, 1.60F, 1.36F);
    }

    static Vec3 gripAt(SteveEntity steve, Vec3 forward, float extension) {
        Vec3 left = new Vec3(forward.z, 0, -forward.x);
        // Match the height and offset of the held model as the left arm straightens.
        return steve.position().add(left.scale(GRIP_OFFSET)).add(0, gripHeight(extension), 0);
    }

    static Vec3 clippedTip(SteveEntity steve, Vec3 grip, Vec3 forward, float extension) {
        Vec3 nose = grip.add(forward.scale(reach(extension)));
        AABB path = new AABB(grip, nose);
        var level = steve.level();
        if (!level.hasChunksAt(BlockPos.containing(path.minX, path.minY, path.minZ),
                BlockPos.containing(path.maxX, path.maxY, path.maxZ))) {
            return grip;
        }
        return level.clip(new ClipContext(grip, nose, ClipContext.Block.COLLIDER,
                ClipContext.Fluid.NONE, steve)).getLocation();
    }

    static boolean hitAndPush(ServerLevel level, SteveEntity steve, ServerPlayer player, Vec3 forward,
                              float damage, float speed) {
        Vec3 center = player.getBoundingBox().getCenter();
        if (!steve.shieldAxe().trackHit(player, () -> player.hurt(new PistonHit(steve), damage))
                || !player.isAlive() || player.level() != level) {
            return false;
        }
        level.sendParticles(ParticleTypes.POOF, center.x, center.y, center.z, 5, .16, .14, .16, .06);
        var knockback = CommonHooks.onLivingKnockBack(player, speed, -forward.x, -forward.z);
        if (knockback.isCanceled()) {
            return false;
        }
        double strength = knockback.getStrength() * (1 - player.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE));
        if (strength <= 0) {
            return false;
        }
        Vec3 away = new Vec3(-knockback.getRatioX(), 0, -knockback.getRatioZ()).normalize().scale(strength);
        Vec3 oldMotion = player.getDeltaMovement();
        double upward = Math.min(LIFT_SPEED, LIFT_SPEED * strength / PUSH_SPEED);
        player.setDeltaMovement(away.x, Math.max(oldMotion.y, upward), away.z);
        // The player's client simulates the same terrain collisions as for a vanilla hit.
        player.connection.send(new ClientboundSetEntityMotionPacket(player));
        player.hurtMarked = false;
        player.setDeltaMovement(oldMotion);
        return true;
    }

    private void play(ServerLevel level, SoundEvent sound) {
        level.playSound(null, steve.getX(), steve.getY() + 1, steve.getZ(), sound, SoundSource.HOSTILE, .9F, 1.0F);
    }

    void saveOriginalHand(CompoundTag tag) {
        if (active() && steve.getOffhandItem() == piston) {
            tag.getList("HandItems", Tag.TAG_COMPOUND).set(1, oldOffhand.saveOptional(steve.registryAccess()));
        }
    }

    void stop() {
        if (!active()) {
            return;
        }
        if (steve.getOffhandItem() == piston) {
            steve.setItemSlot(EquipmentSlot.OFFHAND, oldOffhand);
        }
        oldOffhand = ItemStack.EMPTY;
        piston = ItemStack.EMPTY;
        hitPlayers.clear();
        steve.clearApplePistonStart();
    }

    private static final class PistonHit extends DamageSource {
        PistonHit(SteveEntity steve) {
            super(steve.damageSources().mobAttack(steve).typeHolder(), steve);
        }

        @Override
        public boolean is(TagKey<DamageType> tag) {
            return tag.equals(DamageTypeTags.NO_KNOCKBACK) || tag.equals(DamageTypeTags.NO_IMPACT) || super.is(tag);
        }
    }
}
