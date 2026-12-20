package com.freshfish.mathmaster.entity;

import com.freshfish.mathmaster.MathMaster;
import java.util.ArrayDeque;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.ProjectileImpactEvent;

@EventBusSubscriber(modid = MathMaster.MODID)
final class SteveProjectileCounter {
    private static final int WINDOW_TICKS = 100;
    private static final int DODGES_TO_SLAM = 3;
    private static final int MELEE_HITS_TO_SLAM = 3;
    private static final int MELEE_FOLLOW_UP_TICKS = 24;
    private static final float MELEE_SLAM_CHANCE = .25F;
    private static final double DODGE_DISTANCE = 2.0;
    private static final float DODGE_ANGLE = Mth.PI / 4;
    private static final double BACK_DISTANCE = 4.0;
    private static final float BACK_CHANCE = .10F;
    private static final double SLAM_RADIUS = 3.0;
    private static final float SLAM_DAMAGE = 12.0F;
    private static final double CLEARANCE = .002;
    private static final float[] TAKEOFF_ANGLES = {0, Mth.HALF_PI, -Mth.HALF_PI, Mth.PI};

    private final SteveEntity steve;
    private final Set<Projectile> seen = Collections.newSetFromMap(new WeakHashMap<>());
    private final Map<UUID, ArrayDeque<Long>> dodges = new HashMap<>();
    private final ArrayDeque<Long> meleeHits = new ArrayDeque<>(MELEE_HITS_TO_SLAM);
    private long meleeSlamUntil = -1;
    private Slam slam;

    SteveProjectileCounter(SteveEntity steve) {
        this.steve = steve;
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onProjectileImpact(ProjectileImpactEvent event) {
        if (event.getRayTraceResult() instanceof EntityHitResult hit && hit.getEntity() instanceof SteveEntity steve
                && steve.level() instanceof ServerLevel level && steve.isAlive()) {
            event.setCanceled(true);
            Projectile projectile = event.getProjectile();
            steve.projectileCounter().avoid(level, projectile, projectile.getOwner(), projectile.position());
        }
    }

    boolean onProjectileDamage(DamageSource source) {
        Projectile projectile = source.getDirectEntity() instanceof Projectile direct ? direct : null;
        if (projectile == null && !source.is(DamageTypeTags.IS_PROJECTILE)) {
            return false;
        }
        if (steve.level() instanceof ServerLevel level) {
            Entity owner = source.getEntity();
            if (owner == null || owner == projectile) {
                owner = projectile == null ? null : projectile.getOwner();
            }
            avoid(level, projectile, owner, source.getSourcePosition());
        }
        return true;
    }

    private void avoid(ServerLevel level, Projectile projectile, Entity owner, Vec3 origin) {
        // Impact events also run before hurt(), including during the phase cinematic.
        // Immunity is unconditional. Only an actual dodge (including a stationary
        // one when boxed in) contributes to the shooter's three-dodge chain.
        if ((projectile != null && !seen.add(projectile)) || !steve.canDodgeProjectile()) {
            return;
        }
        ServerPlayer shooter = owner instanceof ServerPlayer player && steve.canAttack(player) ? player : null;
        if (shooter != null && recordDodge(level, shooter) && startSlam(level, shooter)) {
            return;
        }

        Vec3 destination = null;
        if (shooter != null && steve.getRandom().nextFloat() < BACK_CHANCE) {
            Vec3 behind = shooter.position().subtract(Vec3.directionFromRotation(0, shooter.getYRot()).scale(BACK_DISTANCE));
            if (canStand(level, behind)) {
                destination = behind;
            }
        }
        if (destination == null) {
            Vec3 forward = toward(owner == null ? origin : owner.position());
            if (forward.horizontalDistanceSqr() < 1e-6 && projectile != null) {
                forward = projectile.getDeltaMovement().multiply(-1, 0, -1).normalize();
            }
            if (forward.horizontalDistanceSqr() < 1e-6) {
                forward = Vec3.directionFromRotation(0, steve.getYRot());
            }
            float angle = steve.getRandom().nextBoolean() ? DODGE_ANGLE : -DODGE_ANGLE;
            for (int side = 0; side < 2; side++) {
                Vec3 candidate = steve.position().add(forward.yRot(angle).scale(DODGE_DISTANCE));
                if (canStand(level, candidate)) {
                    destination = candidate;
                    break;
                }
                angle = -angle;
            }
        }
        blink(level, destination);
    }

    private boolean recordDodge(ServerLevel level, ServerPlayer shooter) {
        long now = level.getGameTime();
        dodges.values().removeIf(chain -> chain.getLast() < now - WINDOW_TICKS);
        var chain = dodges.computeIfAbsent(shooter.getUUID(), ignored -> new ArrayDeque<>());
        while (!chain.isEmpty() && chain.getFirst() < now - WINDOW_TICKS) {
            chain.removeFirst();
        }
        chain.addLast(now);
        if (chain.size() < DODGES_TO_SLAM) {
            return false;
        }
        dodges.remove(shooter.getUUID());
        return true;
    }

    void recordMeleeContact(LivingEntity target, boolean damaged) {
        if (target != steve.getTarget() || !(target instanceof ServerPlayer)) {
            clearMeleeSlam();
            return;
        }
        if (!damaged) {
            meleeHits.clear();
            return;
        }
        long now = steve.level().getGameTime();
        if (now <= meleeSlamUntil) {
            return;
        }
        while (!meleeHits.isEmpty() && meleeHits.getFirst() < now - WINDOW_TICKS) {
            meleeHits.removeFirst();
        }
        meleeHits.addLast(now);
        if (meleeHits.size() == MELEE_HITS_TO_SLAM) {
            meleeHits.removeFirst();
            if (steve.getRandom().nextFloat() < MELEE_SLAM_CHANCE) {
                meleeSlamUntil = now + MELEE_FOLLOW_UP_TICKS;
            }
        }
    }

    boolean tryStartMeleeSlam(LivingEntity target) {
        if (meleeSlamUntil < 0 || !(target instanceof ServerPlayer player)
                || !(steve.level() instanceof ServerLevel level)) {
            return false;
        }
        if (level.getGameTime() > meleeSlamUntil) {
            meleeSlamUntil = -1;
            return false;
        }
        if (steve.isPassenger() || steve.pearlUse().hasPearlInFlight()) {
            return false;
        }
        meleeSlamUntil = -1;
        return startSlam(level, player);
    }

    void clearMeleeSlam() {
        meleeHits.clear();
        meleeSlamUntil = -1;
    }

    private boolean startSlam(ServerLevel level, ServerPlayer target) {
        Vec3 feet = target.position();
        var floor = level.clip(new ClipContext(feet.add(0, .05, 0), feet.add(0, -4, 0),
                ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, target));
        if (floor.getType() == HitResult.Type.MISS) {
            return false;
        }
        Vec3 impact = floor.getLocation();
        if (!open(level, impact, false)) {
            return false;
        }

        Vec3 offset = toward(impact).scale(-1.6);
        if (offset.horizontalDistanceSqr() < 1e-6) {
            offset = Vec3.directionFromRotation(0, target.getYRot()).scale(1.6);
        }
        for (float angle : TAKEOFF_ANGLES) {
            Vec3 launch = impact.add(offset.yRot(angle)).add(0, 3.8, 0);
            if (!open(level, launch, true) || !clearDive(level, launch, impact)) {
                continue;
            }
            blink(level, launch);
            Vec3 aim = impact.subtract(steve.position());
            float yaw = (float) (Mth.atan2(aim.z, aim.x) * Mth.RAD_TO_DEG) - 90;
            steve.setYRot(yaw);
            steve.setYBodyRot(yaw);
            steve.setYHeadRot(yaw);
            steve.setXRot(35);
            steve.swordCounter().finish();
            steve.startCounterAnimation(SteveSwordAttack.SLAM);
            clearMeleeSlam();
            slam = new Slam(launch, impact);
            level.playSound(null, impact.x, impact.y, impact.z, SoundEvents.MACE_SMASH_AIR, SoundSource.HOSTILE, 1F, .75F);
            warn(level, impact, 0);
            return true;
        }
        return false;
    }

    private boolean clearDive(ServerLevel level, Vec3 launch, Vec3 impact) {
        Vec3 previous = launch;
        int flight = SteveSwordAttack.SLAM.contactTick() - SteveSwordAttack.SLAM_HOLD_TICKS;
        for (int i = 1; i <= flight; i++) {
            Vec3 next = divePoint(launch, impact, i / (double) flight);
            AABB sweep = bodyAt(previous).expandTowards(next.subtract(previous));
            if (!loaded(level, sweep) || !level.noBlockCollision(steve, sweep)) {
                return false;
            }
            previous = next;
        }
        return true;
    }

    boolean slamming() {
        return slam != null;
    }

    void driveSlam() {
        int age = (int) steve.swordAge(0);
        if (age < 0) {
            stopSlam();
            return;
        }
        steve.setDeltaMovement(Vec3.ZERO);
        steve.resetFallDistance();
        int contact = SteveSwordAttack.SLAM.contactTick();
        if (age > SteveSwordAttack.SLAM_HOLD_TICKS && age <= contact) {
            double time = (age - SteveSwordAttack.SLAM_HOLD_TICKS) / (double) (contact - SteveSwordAttack.SLAM_HOLD_TICKS);
            Vec3 point = divePoint(slam.launch, slam.impact, time);
            steve.move(MoverType.SELF, point.subtract(steve.position()));
        }
    }

    void afterTravel() {
        int age = (int) steve.swordAge(0);
        if (age < 0 || !(steve.level() instanceof ServerLevel level)) {
            stopSlam();
            return;
        }
        if (age <= SteveSwordAttack.SLAM_HOLD_TICKS) {
            if (age > 0 && age % 3 == 0) {
                warn(level, slam.impact, age);
            }
        } else if (age == SteveSwordAttack.SLAM.contactTick()) {
            if (steve.position().distanceToSqr(slam.impact) < .28 * .28 && supported(level, slam.impact)) {
                impact(level, slam.impact);
            } else {
                steve.shieldAxe().recordContact(steve.getTarget(), false);
            }
        }
    }

    void stopSlam() {
        slam = null;
    }

    private void impact(ServerLevel level, Vec3 point) {
        steve.swing(InteractionHand.MAIN_HAND);
        level.playSound(null, point.x, point.y, point.z, SoundEvents.MACE_SMASH_GROUND,
                SoundSource.HOSTILE, 1.15F, .9F);
        level.sendParticles(ParticleTypes.CLOUD, point.x, point.y + .18, point.z, 24, .9, .16, .9, .12);
        level.sendParticles(ParticleTypes.CRIT, point.x, point.y + .21, point.z, 18, .85, .19, .85, .20);
        Vec3 rayStart = point.add(0, .22, 0);
        var bounds = new AABB(point, point).inflate(SLAM_RADIUS, 2, SLAM_RADIUS);
        LivingEntity opponent = steve.getTarget();
        boolean reachedOpponent = false;
        for (ServerPlayer victim : level.getEntitiesOfClass(ServerPlayer.class, bounds, steve::canAttack)) {
            Vec3 fromCenter = victim.position().subtract(point);
            if (fromCenter.horizontalDistanceSqr() > SLAM_RADIUS * SLAM_RADIUS
                    || Math.abs(fromCenter.y) > 1.8
                    || level.clip(new ClipContext(rayStart, victim.position().add(0, .55, 0),
                            ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, steve)).getType() != HitResult.Type.MISS) {
                continue;
            }
            reachedOpponent |= victim == opponent;
            if (steve.shieldAxe().trackHit(victim,
                    () -> victim.hurt(steve.damageSources().mobAttack(steve), SLAM_DAMAGE)) && victim.isAlive()) {
                Vec3 away = fromCenter.horizontalDistanceSqr() > 1e-6
                        ? fromCenter : Vec3.directionFromRotation(0, steve.getYRot());
                victim.knockback(.95, -away.x, -away.z);
                victim.hurtMarked = true;
            }
        }
        if (!reachedOpponent) {
            steve.shieldAxe().recordContact(opponent, false);
        }
    }

    private void warn(ServerLevel level, Vec3 point, int age) {
        for (int i = 0; i < 16; i++) {
            float angle = Mth.TWO_PI * i / 16.0F + age * .08F;
            level.sendParticles(ParticleTypes.CRIT, point.x + SLAM_RADIUS * Mth.cos(angle), point.y + .12,
                    point.z + SLAM_RADIUS * Mth.sin(angle), 1, 0, 0, 0, 0);
        }
    }

    private void blink(ServerLevel level, Vec3 to) {
        Vec3 from = steve.position();
        portal(level, from);
        if (to != null) {
            steve.teleportForProjectile(to);
            portal(level, to);
        }
        level.playSound(null, from.x, from.y, from.z, SoundEvents.ENDERMAN_TELEPORT, SoundSource.HOSTILE, .85F, 1.05F);
    }

    private void portal(ServerLevel level, Vec3 point) {
        level.sendParticles(ParticleTypes.PORTAL, point.x, point.y + .9, point.z, 16, .24, .60, .24, .22);
    }

    boolean canStand(ServerLevel level, Vec3 point) {
        return open(level, point, true) && supported(level, point);
    }

    private boolean supported(ServerLevel level, Vec3 point) {
        AABB body = bodyAt(point);
        var floor = new AABB(body.minX, point.y - .055, body.minZ, body.maxX, point.y, body.maxZ);
        return !level.noBlockCollision(steve, floor);
    }

    private boolean open(ServerLevel level, Vec3 point, boolean avoidEntities) {
        BlockPos cell = BlockPos.containing(point);
        AABB box = bodyAt(point);
        return level.isInWorldBounds(cell) && level.getWorldBorder().isWithinBounds(box)
                && loaded(level, box)
                && (!SteveEntity.isInForest(level, steve.blockPosition()) || SteveEntity.isInForest(level, cell))
                && (avoidEntities ? level.noCollision(steve, box) && level.getEntities(steve, box,
                        entity -> entity.isAlive() && !entity.isSpectator() && entity instanceof LivingEntity)
                        .isEmpty() : level.noBlockCollision(steve, box))
                && !level.containsAnyLiquid(box);
    }

    private AABB bodyAt(Vec3 point) {
        return steve.getBoundingBox().move(point.subtract(steve.position())).deflate(CLEARANCE);
    }

    private static boolean loaded(ServerLevel level, AABB box) {
        return level.hasChunksAt(BlockPos.containing(box.minX, box.minY, box.minZ),
                BlockPos.containing(box.maxX, box.maxY, box.maxZ));
    }

    private Vec3 toward(Vec3 target) {
        return target == null ? Vec3.ZERO : target.subtract(steve.position()).multiply(1, 0, 1).normalize();
    }

    private static Vec3 divePoint(Vec3 launch, Vec3 impact, double time) {
        Vec3 horizontal = launch.lerp(impact, time);
        return new Vec3(horizontal.x, Mth.lerp(time * time, launch.y, impact.y), horizontal.z);
    }

    private record Slam(Vec3 launch, Vec3 impact) {}
}
