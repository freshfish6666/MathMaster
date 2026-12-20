package com.freshfish.mathmaster.entity;

import com.freshfish.mathmaster.MathMaster;
import com.freshfish.mathmaster.init.ModSounds;
import com.freshfish.mathmaster.network.SteveWhirlwindLiftPayload;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.damagesource.DamageContainer;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingShieldBlockEvent;
import net.neoforged.neoforge.network.PacketDistributor;

@EventBusSubscriber(modid = MathMaster.MODID)
final class SteveSwordCounter {
    private static final int HITS_TO_GUARD = 3;
    private static final int HIT_GAP_TICKS = 32;
    private static final int GUARD_COOLDOWN_TICKS = 90;
    private static final float GUARD_ANGLE = 65.0F;
    private static final float SPIN_DAMAGE_PER_TICK = .45F;
    private static final double SPIN_REACH_MULTIPLIER = 1.5;
    private static final double SPIN_DISTANCE = 4.0;
    private static final double SPIN_HEIGHT = 2.0;
    private static final double LOWER_WIND_HEIGHT = .45;
    private static final double UPPER_WIND_HEIGHT = 1.04;

    private final SteveEntity steve;
    private final Set<UUID> windHitCues = new HashSet<>();
    private final Set<UUID> windBlockCues = new HashSet<>();
    private UUID lastAttacker;
    private long lastHitTick;
    private int hits;
    private long nextGuardTick;
    private ServerPlayer guardTarget;
    private LivingEntity windOpponent;
    private double takeoffY;
    private Vec3 leapDirection = Vec3.ZERO;

    SteveSwordCounter(SteveEntity steve) {
        this.steve = steve;
    }

    @SubscribeEvent
    public static void onMeleeDamage(LivingDamageEvent.Post event) {
        if (event.getEntity() instanceof SteveEntity steve && meleePlayer(event.getSource()) instanceof ServerPlayer player
                && (event.getNewDamage() > 0 || event.getReduction(DamageContainer.Reduction.ABSORPTION) > 0)) {
            steve.swordCounter().recordHit(player);
            steve.pearlUse().recordPressure(player);
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onSwordBlock(LivingShieldBlockEvent event) {
        if (event.getEntity() instanceof SteveEntity steve
                && meleePlayer(event.getDamageSource()) instanceof ServerPlayer player
                && !event.getDamageSource().is(DamageTypeTags.BYPASSES_SHIELD)
                && steve.swordCounter().canParry(player)) {
            event.setBlocked(true);
            event.setBlockedDamage(event.getOriginalBlockedDamage());
            event.setShieldDamage(0);
            steve.swordCounter().beginSpin(player);
        }
    }

    static ServerPlayer meleePlayer(DamageSource source) {
        return source.getEntity() instanceof ServerPlayer player && source.getDirectEntity() == player
                && source.is(DamageTypes.PLAYER_ATTACK) ? player : null;
    }

    private void recordHit(ServerPlayer player) {
        long now = steve.level().getGameTime();
        if (!steve.isAlive() || steve.isNoAi() || now < nextGuardTick || !steve.canAttack(player)) {
            return;
        }
        UUID attacker = player.getUUID();
        if (!attacker.equals(lastAttacker) || now - lastHitTick > HIT_GAP_TICKS) {
            hits = 0;
        }
        lastAttacker = attacker;
        lastHitTick = now;
        hits = Math.min(hits + 1, HITS_TO_GUARD);
    }

    boolean guardCoolingDown() {
        return steve.level().getGameTime() < nextGuardTick;
    }

    boolean isReady() {
        long now = steve.level().getGameTime();
        return hits == HITS_TO_GUARD && now - lastHitTick <= HIT_GAP_TICKS
                && now >= nextGuardTick && armed();
    }

    boolean bracingForGuard() {
        // LivingDamageEvent.Post arms the guard before the third blow's knockback.
        // Protect that hit only, never the entire 32-tick guard opportunity.
        var target = steve.getTarget();
        return isReady() && steve.level().getGameTime() == lastHitTick && target != null
                && target.getUUID().equals(lastAttacker) && steve.isWithinMeleeAttackRange(target);
    }

    boolean tryGuard() {
        if (!isReady() || !steve.readyOnFoot()
                || !(steve.level().getPlayerByUUID(lastAttacker) instanceof ServerPlayer player)
                || !steve.isWithinMeleeAttackRange(player) || !canFight(player) || !steve.hasLineOfSight(player)) {
            return false;
        }
        hits = 0;
        nextGuardTick = steve.level().getGameTime() + GUARD_COOLDOWN_TICKS;
        guardTarget = player;
        steve.turnToward(player);
        steve.startCounterAnimation(SteveSwordAttack.GUARD);
        return true;
    }

    boolean armed() {
        return steve.getMainHandItem().is(ItemTags.SWORDS);
    }

    void finishCompletedAttack() {
        if (windOpponent != null) {
            UUID player = windOpponent.getUUID();
            // The native block and damage feedback already distinguish a full block from a landed hit.
            steve.shieldAxe().recordContact(windOpponent, windBlockCues.contains(player) && !windHitCues.contains(player));
        }
        finish();
    }

    void forgetWindOpponent() {
        windOpponent = null;
    }

    void finish() {
        guardTarget = null;
        forgetWindOpponent();
        windHitCues.clear();
        windBlockCues.clear();
    }

    void clear() {
        finish();
        hits = 0;
        lastAttacker = null;
    }

    private boolean canParry(ServerPlayer player) {
        if (!steve.isAlive() || steve.isNoAi() || steve.swordAttack() != SteveSwordAttack.GUARD || !armed()) {
            return false;
        }
        float age = steve.swordAge(0);
        return age >= 0 && age <= SteveSwordAttack.GUARD.followThroughTick()
                && steve.canAttack(player) && steve.hasLineOfSight(player)
                && Math.abs(Mth.wrapDegrees(steve.yawTo(player) - steve.getYRot())) <= GUARD_ANGLE;
    }

    private void beginSpin(ServerPlayer player) {
        finish();
        windOpponent = steve.getTarget();
        takeoffY = steve.getY();
        Vec3 towardPlayer = player.position().subtract(steve.position()).multiply(1, 0, 1);
        leapDirection = towardPlayer.horizontalDistanceSqr() < 1.0E-6
                ? Vec3.directionFromRotation(0, steve.getYRot()) : towardPlayer.normalize();
        steve.startCounterAnimation(SteveSwordAttack.SPIN);
        steve.playSound(ModSounds.STEVE_PARRY.get(), 1.0F, .92F);
        if (steve.level() instanceof ServerLevel level) {
            Vec3 contact = steve.getEyePosition().lerp(player.getEyePosition(), .32);
            level.sendParticles(ParticleTypes.CRIT, contact.x, contact.y - .3, contact.z, 7, .17, .11, .17, .13);
        }
    }

    void prepareMovement(SteveSwordAttack attack, int age) {
        Vec3 motion = steve.getDeltaMovement();
        if (attack == SteveSwordAttack.GUARD) {
            if (age <= SteveSwordAttack.GUARD_RAISED_TICK && guardTarget != null && steve.canAttack(guardTarget)) {
                steve.turnToward(guardTarget);
            }
            steve.setDeltaMovement(motion.x * .38, motion.y, motion.z * .38);
            return;
        }
        if (age > SteveSwordAttack.SPIN_END_TICK) {
            steve.setDeltaMovement(0, motion.y, 0);
            return;
        }
        double progress = SteveSwordAttack.spinProgress(age);
        double previousProgress = SteveSwordAttack.spinProgress(age - 1);
        double height = takeoffY + 4 * SPIN_HEIGHT * progress * (1 - progress);
        double vertical = Mth.clamp(height - steve.getY(), -.25, .25);
        Vec3 step = leapDirection.scale(SPIN_DISTANCE * (progress - previousProgress));
        if (!isInForest(steve, step.add(0, vertical, 0))) {
            step = Vec3.ZERO;
        }
        // Native travel clips the arc against terrain. The next step advances only its own share of the distance.
        steve.setDeltaMovement(step.x, vertical, step.z);
    }

    void afterTravel(int age) {
        float yaw = Mth.wrapDegrees(steve.spinYaw(age));
        steve.setYRot(yaw);
        steve.setYBodyRot(yaw);
        steve.setYHeadRot(yaw);
        steve.setXRot(0);

        int firstWindTick = SteveSwordAttack.SPIN.contactTick();
        if (age < firstWindTick || age >= SteveSwordAttack.SPIN_WIND_END_TICK
                || !(steve.level() instanceof ServerLevel level)) {
            return;
        }
        if (age == firstWindTick) {
            steve.playSound(SoundEvents.PLAYER_ATTACK_SWEEP, .9F, .94F);
        }
        double reach = steve.meleeReach() * SPIN_REACH_MULTIPLIER;
        double diameter = 2 * reach;
        Vec3 lowerWind = steve.position().add(0, LOWER_WIND_HEIGHT, 0);
        Vec3 upperWind = steve.position().add(0, UPPER_WIND_HEIGHT, 0);
        Vec3 center = lowerWind.lerp(upperWind, .5);
        var bounds = AABB.ofSize(center, diameter, diameter, diameter);
        var players = level.getEntitiesOfClass(ServerPlayer.class, bounds,
                player -> player.getBoundingBox().distanceToSqr(center) < reach * reach && canFight(player)
                        && windCanReach(level, player, lowerWind, upperWind));
        if (!players.isEmpty()) {
            var damage = new SteveWhirlwindDamage(steve);
            Vec3 drift = new Vec3(steve.getX() - steve.xo, 0, steve.getZ() - steve.zo);
            double limit = SteveWhirlwindLiftPayload.MAX_DRIFT_PER_TICK;
            if (drift.horizontalDistanceSqr() > limit * limit) {
                drift = drift.normalize().scale(limit);
            }
            for (ServerPlayer player : players) {
                float health = player.getHealth();
                float absorption = player.getAbsorptionAmount();
                if (!damage.hurtPlayer(player, SPIN_DAMAGE_PER_TICK)
                        || player.isRemoved() || player.level() != level) {
                    continue;
                }
                boolean lostHealth = player.getHealth() < health;
                if (!lostHealth && player.getAbsorptionAmount() >= absorption) {
                    continue;
                }
                if (windHitCues.add(player.getUUID())) {
                    level.broadcastDamageEvent(player, damage);
                } else if (lostHealth) {
                    SteveWhirlwindDamage.syncHealthWithoutAnotherImpact(player);
                }
                carryPlayer(player, level, drift);
            }
        }
        if ((age - firstWindTick) % 2 == 0) {
            float angle = yaw * Mth.DEG_TO_RAD;
            double radius = reach * .60;
            double height = age % 4 == 1 ? LOWER_WIND_HEIGHT : UPPER_WIND_HEIGHT;
            level.sendParticles(ParticleTypes.SMALL_GUST, steve.getX() - Mth.sin(angle) * radius,
                    steve.getY() + height, steve.getZ() + Mth.cos(angle) * radius, 1, 0, 0, 0, 0);
        }
    }

    private void carryPlayer(ServerPlayer player, ServerLevel level, Vec3 drift) {
        if (!player.isAlive() || player.isRemoved() || player.level() != level || player.isChangingDimension()
                || player.isPassenger() || player.getAbilities().flying || player.isFallFlying()
                || !player.connection.hasChannel(SteveWhirlwindLiftPayload.TYPE)) {
            return;
        }
        AABB box = player.getBoundingBox();
        if (!drift.equals(Vec3.ZERO)
                && (!isInForest(player, drift) || !level.noCollision(player, box.expandTowards(drift)))) {
            drift = Vec3.ZERO;
        }
        double heightGap = steve.getY() + .12 - player.getY();
        float lift = (float) Mth.clamp(heightGap * .46, 0, SteveWhirlwindLiftPayload.MAX_UPWARD_SPEED);
        if (lift <= .025F || !level.noCollision(player, box.move(drift).expandTowards(0, lift, 0))) {
            lift = 0;
        }
        if (lift > 0 || !drift.equals(Vec3.ZERO)) {
            PacketDistributor.sendToPlayer(player, new SteveWhirlwindLiftPayload((float) drift.x, lift, (float) drift.z));
        }
    }

    private static boolean isInForest(Entity entity, Vec3 step) {
        var destination = BlockPos.containing(entity.position().add(step));
        return entity.level().hasChunkAt(destination) && SteveEntity.isInForest(entity.level(), destination);
    }

    boolean showWindBlockCue(UUID player) {
        return windBlockCues.add(player);
    }

    private boolean canFight(ServerPlayer player) {
        return player.isAlive() && !player.isRemoved() && !player.isChangingDimension() && steve.canAttack(player);
    }

    private boolean windCanReach(ServerLevel level, ServerPlayer player, Vec3 lowerWind, Vec3 upperWind) {
        Vec3 feet = player.position();
        Vec3 lowerBody = new Vec3(feet.x, player.getY(.20), feet.z);
        Vec3 upperBody = new Vec3(feet.x, player.getY(.60), feet.z);
        return clearWindRay(level, upperWind, upperBody) || clearWindRay(level, lowerWind, lowerBody);
    }

    private boolean clearWindRay(ServerLevel level, Vec3 origin, Vec3 target) {
        return level.clip(new ClipContext(origin, target, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, steve))
                .getType() == HitResult.Type.MISS;
    }
}
