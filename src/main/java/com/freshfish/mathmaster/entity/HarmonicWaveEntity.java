package com.freshfish.mathmaster.entity;

import com.freshfish.mathmaster.MathMaster;
import com.freshfish.mathmaster.init.ModEntities;
import com.freshfish.mathmaster.mixin.HarmonicHurtAccess;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.protocol.game.ClientboundAddEntityPacket;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.EventHooks;

public final class HarmonicWaveEntity extends Projectile {
    public static final double NORMAL_RANGE = 6, EMPOWERED_RANGE = 9;
    private static final double SPEED = 1.35;
    private static final float SPLIT_YAW = 7F;
    private static final double EDGE_RADIUS = .18;
    private static final int SAMPLE_INTERVALS = 12;
    public static final ResourceKey<DamageType> DAMAGE = ResourceKey.create(Registries.DAMAGE_TYPE,
            ResourceLocation.fromNamespaceAndPath(MathMaster.MODID, "harmonic_wave"));
    private static final EntityDataAccessor<Boolean> EMPOWERED =
            SynchedEntityData.defineId(HarmonicWaveEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Integer> SPECTRUM =
            SynchedEntityData.defineId(HarmonicWaveEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> SPLIT_LEVEL =
            SynchedEntityData.defineId(HarmonicWaveEntity.class, EntityDataSerializers.INT);
    private final Set<UUID> hit = new HashSet<>();
    private ItemStack weapon = ItemStack.EMPTY;
    private float baseDamage;
    private double distance;
    private Vec3 clientFlightDirection;

    public HarmonicWaveEntity(EntityType<? extends HarmonicWaveEntity> type, Level level) {
        super(type, level);
        setNoGravity(true);
    }

    @Nullable
    public static HarmonicWaveEntity create(ServerPlayer owner, Vec3 origin, float yaw, float pitch,
                                            ItemStack weapon, float baseDamage, boolean empowered, int spectrum,
                                            int split, double lateralOffset) {
        if (lateralOffset != 0) {
            Vec3 sideOrigin = origin.add(Vec3.directionFromRotation(0, yaw + 90).scale(lateralOffset));
            // Each side wave must be able to reach its own launch point from the original swing.
            var contact = FourRailgunPath.clip(owner, origin, sideOrigin);
            if (contact.inside() || contact.face() != null || contact.point().distanceToSqr(sideOrigin) > 1.0E-8) return null;
            origin = sideOrigin;
            yaw += (float) Math.copySign(SPLIT_YAW, lateralOffset);
        }
        var wave = new HarmonicWaveEntity(ModEntities.HARMONIC_WAVE.get(), owner.level());
        wave.setOwner(owner);
        wave.setPos(origin);
        wave.setXRot(pitch);
        wave.setYRot(yaw);
        wave.setDeltaMovement(wave.forward().scale(SPEED));
        wave.weapon = weapon;
        wave.baseDamage = baseDamage;
        wave.entityData.set(EMPOWERED, empowered);
        wave.entityData.set(SPECTRUM, spectrum);
        wave.entityData.set(SPLIT_LEVEL, split);
        return wave;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(EMPOWERED, false).define(SPECTRUM, 0).define(SPLIT_LEVEL, 0);
    }

    public boolean empowered() { return entityData.get(EMPOWERED); }
    private double range() { return empowered() ? EMPOWERED_RANGE : NORMAL_RANGE; }
    public int flightTicks() { return (int) Math.ceil(range() / SPEED); }
    public int spectrum() { return entityData.get(SPECTRUM); }
    public double halfWidth() {
        if (empowered()) return HarmonicWaveShape.EMPOWERED_HALF_WIDTH;
        return entityData.get(SPLIT_LEVEL) > 0 ? HarmonicWaveShape.SPLIT_HALF_WIDTH : HarmonicWaveShape.NORMAL_HALF_WIDTH;
    }
    public Vec3 forward() {
        return clientFlightDirection != null ? clientFlightDirection
                : Vec3.directionFromRotation(getXRot(), getYRot()).normalize();
    }

    public Vec3 bladeRight() {
        if (clientFlightDirection != null && clientFlightDirection.horizontalDistanceSqr() > 1.0E-6)
            return new Vec3(-clientFlightDirection.z, 0, clientFlightDirection.x).normalize();
        return Vec3.directionFromRotation(0, getYRot() + 90).normalize();
    }

    @Override
    public void recreateFromPacket(ClientboundAddEntityPacket packet) {
        super.recreateFromPacket(packet);
        Vec3 motion = new Vec3(packet.getXa(), packet.getYa(), packet.getZa());
        if (motion.lengthSqr() > 1.0E-6) clientFlightDirection = motion.normalize();
    }

    @Override
    public void lerpTo(double x, double y, double z, float yaw, float pitch, int steps) {
        // The short flight is straight and fixed at spawn. Snapping to late movement packets
        // while also ticking the projectile locally makes it alternately jump forward and back.
        if (!level().isClientSide) super.lerpTo(x, y, z, yaw, pitch, steps);
    }

    @Override
    public AABB getBoundingBoxForCulling() {
        return super.getBoundingBoxForCulling().inflate(empowered() ? 2.5 : 1.5);
    }

    @Override
    public void tick() {
        super.tick();
        double range = range();
        Vec3 direction = forward();
        Vec3 from = position();
        double step = Math.min(SPEED, range - distance);
        if (level().isClientSide) {
            // One local step per tick, interpolated by the world renderer between frames.
            // Hold at the wall or range limit until the server removes the wave.
            if (step > 1.0E-6) {
                var contact = FourRailgunPath.clip(this, from, from.add(direction.scale(step)));
                if (!contact.inside()) {
                    setPos(contact.point());
                    distance += from.distanceTo(contact.point());
                }
            }
            return;
        }
        if (step <= 1.0E-6 || !Double.isFinite(direction.lengthSqr()) || direction.lengthSqr() < .9) {
            discard();
            return;
        }
        Vec3 to = from.add(direction.scale(step));
        if (level() instanceof ServerLevel level) {
            if (!(getOwner() instanceof ServerPlayer owner) || !owner.isAlive() || owner.level() != level
                    || !level.getWorldBorder().isWithinBounds(BlockPos.containing(to))
                    || level.isOutsideBuildHeight(BlockPos.containing(to))) {
                discard();
                return;
            }
            var contact = FourRailgunPath.clip(this, from, to);
            if (!contact.inside()) sweep(level, owner, from, contact.point(), direction);
            if (contact.inside() || contact.face() != null || contact.point().distanceToSqr(to) > 1.0E-8) {
                discard();
                return;
            }
        }
        setPos(to);
        distance += step;
        if (distance >= range - 1.0E-6) discard();
    }

    private void sweep(ServerLevel level, ServerPlayer owner, Vec3 from, Vec3 to, Vec3 direction) {
        double width = halfWidth();
        var targets = level.getEntitiesOfClass(LivingEntity.class, new AABB(from, to).inflate(width + .35),
                target -> target != owner && target.isAlive() && canHitEntity(target) && !hit.contains(target.getUUID())
                        && (!(target instanceof ServerPlayer other) || owner.canHarmPlayer(other)));
        if (targets.isEmpty()) return;
        var right = bladeRight();
        var up = right.cross(direction);
        List<BladeSegment> segments = new ArrayList<>(SAMPLE_INTERVALS + 1);
        for (int i = 0; i <= SAMPLE_INTERVALS; i++) {
            double t = 2.0 * i / SAMPLE_INTERVALS - 1;
            Vec3 offset = HarmonicWaveShape.offset(direction, right, up, spectrum(), empowered(), width, t);
            Vec3 a = from.add(offset);
            var contact = FourRailgunPath.clip(this, a, to.add(offset));
            if (!contact.inside()) segments.add(new BladeSegment(a, contact.point()));
        }
        for (var target : targets) {
            if (!target.isAlive()) continue;
            AABB body = target.getBoundingBox().inflate(EDGE_RADIUS);
            for (var segment : segments) {
                Vec3 point = body.contains(segment.from) ? segment.from : body.clip(segment.from, segment.to).orElse(null);
                if (point == null) continue;
                Vec3 surface = new Vec3(Math.clamp(point.x, target.getBoundingBox().minX, target.getBoundingBox().maxX),
                        Math.clamp(point.y, target.getBoundingBox().minY, target.getBoundingBox().maxY),
                        Math.clamp(point.z, target.getBoundingBox().minZ, target.getBoundingBox().maxZ));
                // The generous edge tolerance must not reach through a wall.
                if (FourRailgunPath.clip(this, from, surface).point().distanceToSqr(surface) > 1.0E-8) continue;
                hit.add(target.getUUID());
                if (!EventHooks.onProjectileImpact(this, new EntityHitResult(target, surface))) damage(level, owner, target);
                break;
            }
        }
    }

    private void damage(ServerLevel level, ServerPlayer owner, LivingEntity target) {
        float swordDamage = EnchantmentHelper.modifyDamage(level, weapon, target,
                level.damageSources().playerAttack(owner), baseDamage);
        if (!Float.isFinite(swordDamage) || swordDamage <= 0) return;
        var source = new DamageSource(level.registryAccess().registryOrThrow(Registries.DAMAGE_TYPE)
                .getHolderOrThrow(DAMAGE), this, owner);
        int invulnerableTicks = target.invulnerableTime;
        var access = (HarmonicHurtAccess) (Object) target;
        float lastHurt = access.mathmaster$getLastHurt();
        try {
            target.hurt(source, swordDamage * (empowered() ? 3F : 1F / (2 + entityData.get(SPLIT_LEVEL))));
        } finally {
            // The wave ignores existing hurt cooldowns without giving the target a fresh one.
            target.invulnerableTime = invulnerableTicks;
            access.mathmaster$setLastHurt(lastHurt);
        }
    }

    private record BladeSegment(Vec3 from, Vec3 to) {}
}
