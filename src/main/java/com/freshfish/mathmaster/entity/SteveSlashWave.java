package com.freshfish.mathmaster.entity;

import com.freshfish.mathmaster.init.ModEntities;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.EventHooks;

public final class SteveSlashWave extends Projectile {
    private static final double RANGE = 12;
    private static final double SPEED = .94;
    public static final int FLIGHT_TICKS = Mth.ceil(RANGE / SPEED);
    private static final double HIT_RADIUS = .18;
    private static final int BLADE_SAMPLES = 20;
    private static final double EPSILON = 1.0E-5;
    private static final int PHASE_TWO = 1;
    private static final int LEFT_HANDED = 2;
    private static final EntityDataAccessor<Byte> STYLE =
            SynchedEntityData.defineId(SteveSlashWave.class, EntityDataSerializers.BYTE);

    private static final EntityDataAccessor<Float> FLIGHT_YAW =
            SynchedEntityData.defineId(SteveSlashWave.class, EntityDataSerializers.FLOAT);

    private final Set<UUID> hit = new HashSet<>();
    private double traveled;
    private boolean spent;
    @Nullable private Vec3 nextClientPosition;

    public SteveSlashWave(EntityType<? extends SteveSlashWave> type, Level level) {
        super(type, level);
        setNoGravity(true);
    }

    static boolean canOpenAfterRoll(SteveEntity steve, Vec3 feet, float yaw) {
        Vec3 forward = Vec3.directionFromRotation(0, yaw);
        Vec3 chest = feet.add(0, 1.09, 0);
        return openingClear(steve, chest, forward, steve.isPhaseTwo(),
                steve.getMainArm() == HumanoidArm.LEFT, true);
    }

    private static boolean openingClear(Entity caster, Vec3 chest, Vec3 forward, boolean phaseTwo,
                                        boolean left, boolean preview) {
        Vec3 opening = chest.add(forward.scale(.77));
        for (int i = 0; i <= BLADE_SAMPLES; i++) {
            Vec3 point = opening.add(edgeOffset(across(i), forward, phaseTwo, left));
            if (obstructed(caster, chest, point)
                    || preview && obstructed(caster, point, point.add(forward.scale(SPEED)))) {
                return false;
            }
        }
        return true;
    }

    private static boolean obstructed(Entity caster, Vec3 start, Vec3 end) {
        var hit = FourRailgunPath.clip(caster, start, end);
        return hit.inside() || hit.point().distanceToSqr(end) > EPSILON * EPSILON;
    }

    static void launch(ServerLevel level, SteveEntity steve, float yaw) {
        var wave = new SteveSlashWave(ModEntities.STEVE_SLASH_WAVE.get(), level);
        wave.setOwner(steve);
        wave.setYRot(yaw);
        wave.entityData.set(FLIGHT_YAW, yaw);
        wave.entityData.set(STYLE, (byte) ((steve.isPhaseTwo() ? PHASE_TWO : 0)
                | (steve.getMainArm() == HumanoidArm.LEFT ? LEFT_HANDED : 0)));
        Vec3 chest = steve.position().add(0, 1.09, 0);
        if (!openingClear(wave, chest, wave.forward(), wave.phaseTwo(),
                steve.getMainArm() == HumanoidArm.LEFT, false)) {
            return;
        }
        wave.setPos(chest.add(wave.forward().scale(.77)));
        wave.setDeltaMovement(wave.forward().scale(SPEED));
        level.addFreshEntity(wave);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(STYLE, (byte) 0);
        builder.define(FLIGHT_YAW, Float.NaN);
    }

    public boolean phaseTwo() {
        return (entityData.get(STYLE) & PHASE_TWO) != 0;
    }

    public Vec3 forward() {
        // The precise locked yaw also drives the client blade. The spawn rotation is byte-quantized.
        float yaw = entityData.get(FLIGHT_YAW);
        return Vec3.directionFromRotation(0, Float.isFinite(yaw) ? yaw : getYRot());
    }

    private Vec3 right() {
        Vec3 forward = forward();
        return new Vec3(-forward.z, 0, forward.x);
    }

    private static double slant(boolean phaseTwo, boolean left) {
        double slope = phaseTwo ? .36 : .55;
        return left ? slope : -slope;
    }

    private double halfWidth() {
        return halfWidth(phaseTwo());
    }

    private static double halfWidth(boolean phaseTwo) {
        return phaseTwo ? 2.40 : 1.75;
    }

    public Vec3 edgeOffset(double across) {
        return edgeOffset(across, forward(), phaseTwo(), (entityData.get(STYLE) & LEFT_HANDED) != 0);
    }

    private static Vec3 edgeOffset(double across, Vec3 forward, boolean phaseTwo, boolean left) {
        double width = halfWidth(phaseTwo);
        double lateral = across * width;
        double curve = across * across;
        return new Vec3(-forward.z * lateral, slant(phaseTwo, left) * lateral + .14 * (1 - curve),
                forward.x * lateral).add(forward.scale(-curve * width * .29));
    }

    public Vec3 bladeNormal() {
        return right().scale(-slant(phaseTwo(), (entityData.get(STYLE) & LEFT_HANDED) != 0)).add(0, 1, 0).normalize();
    }

    @Override
    public boolean canUsePortal(boolean allowPassengers) {
        return false;
    }

    @Override
    public AABB getBoundingBoxForCulling() {
        return super.getBoundingBoxForCulling().inflate(halfWidth() + .6);
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        return distance < 48 * 48;
    }

    @Override
    public void lerpTo(double x, double y, double z, float yaw, float pitch, int steps) {
        if (level().isClientSide) {
            nextClientPosition = new Vec3(x, y, z);
        } else {
            super.lerpTo(x, y, z, yaw, pitch, steps);
        }
    }

    @Override
    public void tick() {
        super.tick();
        if (!(level() instanceof ServerLevel level)) {
            if (nextClientPosition != null) {
                setPos(nextClientPosition);
                nextClientPosition = null;
            }
            return;
        }
        if (spent || !(getOwner() instanceof SteveEntity steve) || !steve.isAlive() || steve.isNoAi()
                || steve.isPhaseTransitioning() || steve.isPhaseTwo() != phaseTwo() || steve.level() != level) {
            discard();
            return;
        }

        double step = Math.min(SPEED, RANGE - traveled);
        Vec3 origin = position();
        Vec3 direction = forward();
        Vec3 destination = origin.add(direction.scale(step));
        if (!level.getWorldBorder().isWithinBounds(new AABB(origin, destination).inflate(halfWidth()))) {
            discard();
            return;
        }
        double reachable = clearDistance(origin, direction, step);
        if (reachable > EPSILON) {
            Vec3 end = origin.add(direction.scale(reachable));
            hitPlayers(level, steve, origin, end);
            setPos(end);
            traveled += reachable;
        }
        if (reachable < step - EPSILON || traveled >= RANGE - EPSILON) {
            // Retain the impact position for one tracker update.
            spent = true;
            setDeltaMovement(Vec3.ZERO);
        }
    }

    private double clearDistance(Vec3 origin, Vec3 direction, double step) {
        for (int i = 0; i <= BLADE_SAMPLES && step > EPSILON; i++) {
            Vec3 edge = origin.add(edgeOffset(across(i)));
            var contact = FourRailgunPath.clip(this, edge, edge.add(direction.scale(step)));
            step = contact.inside() ? 0 : Math.max(0, Math.min(step, contact.point().subtract(edge).dot(direction)));
        }
        return step;
    }

    private void hitPlayers(ServerLevel level, SteveEntity steve, Vec3 from, Vec3 to) {
        var potential = level.getEntitiesOfClass(ServerPlayer.class,
                new AABB(from, to).inflate(halfWidth() + .25, 1.15, halfWidth() + .25),
                player -> !hit.contains(player.getUUID()) && player.isAlive() && !player.isRemoved()
                        && steve.canAttack(player));
        for (var player : potential) {
            for (int i = 0; i <= BLADE_SAMPLES; i++) {
                Vec3 offset = edgeOffset(across(i));
                if (FourRailgunPath.intersects(this, from.add(offset), to.add(offset), player.getBoundingBox(), HIT_RADIUS)) {
                    hit.add(player.getUUID());
                    if (!EventHooks.onProjectileImpact(this, new EntityHitResult(player))) {
                        damage(player, steve);
                    }
                    break;
                }
            }
        }
    }

    private void damage(ServerPlayer player, SteveEntity steve) {
        float health = player.getHealth();
        float absorption = player.getAbsorptionAmount();
        Vec3 direction = forward();
        Vec3 incoming = player.position().subtract(direction.scale(2.0));
        if (player.hurt(new SlashDamage(this, steve, incoming), 5.0F)
                && (player.getHealth() < health || player.getAbsorptionAmount() < absorption)) {
            player.knockback(.28, -direction.x, -direction.z);
            player.hurtMarked = true;
        }
    }

    private static double across(int sample) {
        return 2.0 * sample / BLADE_SAMPLES - 1;
    }

    private static final class SlashDamage extends DamageSource {
        private final Vec3 incoming;

        SlashDamage(SteveSlashWave wave, SteveEntity steve, Vec3 incoming) {
            super(steve.damageSources().mobProjectile(wave, steve).typeHolder(), wave, steve);
            this.incoming = incoming;
        }

        @Override
        public Vec3 getSourcePosition() {
            return incoming;
        }

        @Override
        public boolean is(TagKey<DamageType> tag) {
            return tag.equals(DamageTypeTags.NO_KNOCKBACK) || super.is(tag);
        }
    }
}
