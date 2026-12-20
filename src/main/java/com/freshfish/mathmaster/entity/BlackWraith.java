package com.freshfish.mathmaster.entity;

import com.freshfish.mathmaster.event.MannequinJoint;
import com.freshfish.mathmaster.init.ModParticles;
import com.freshfish.mathmaster.init.ModSounds;
import com.freshfish.mathmaster.worldgen.BlackWraithSpawns;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public final class BlackWraith extends Monster {
    public static final float WIDTH = .76F;
    public static final float HEIGHT = 1.70F;
    public static final int WINDUP_TICKS = 10;
    public static final int ARRIVAL_TICKS = 8;
    private static final int CONTACT_COOLDOWN = 24;
    private static final int ROAM_PLAYER_RANGE = 30;
    private static final int[] NEARBY_FLOOR_OFFSETS = {0, 1, -1, 2, -2, 3, -3};
    private static final EntityDataAccessor<Integer> PHASE =
            SynchedEntityData.defineId(BlackWraith.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Byte> RAGE_STAGE =
            SynchedEntityData.defineId(BlackWraith.class, EntityDataSerializers.BYTE);
    private static final RageStage[] RAGE_STAGES = RageStage.values();

    private final BlackWraithRage rage = new BlackWraithRage(this);
    private final Map<UUID, Long> contactReadyAt = new HashMap<>();
    private final Set<UUID> touchingPlayers = new HashSet<>();
    private Vec3 destination;
    private Vec3 blinkPoint;
    private int roamTicks;
    private int blinkDelay;
    private Vec3 trailOrigin;
    private Vec3 trailDelta = Vec3.ZERO;
    private boolean comboTick;

    public enum RageStage { NONE, SCREAM, AIM, DASH }

    public BlackWraith(EntityType<? extends BlackWraith> type, Level level) {
        super(type, level);
        noPhysics = true;
        setNoGravity(true);
        xpReward = 4;
        resetBlinkDelay();
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 20)
                .add(Attributes.ATTACK_DAMAGE, 6)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(PHASE, 0);
        builder.define(RAGE_STAGE, (byte) 0);
    }

    public int phaseTicks() { return entityData.get(PHASE); }
    public RageStage rageStage() { return RAGE_STAGES[entityData.get(RAGE_STAGE)]; }
    void setRageStage(RageStage stage) { entityData.set(RAGE_STAGE, (byte) stage.ordinal()); }
    public Vec3 trailDelta() { return trailDelta; }
    @Override public AABB getBoundingBoxForCulling() { return getBoundingBox().inflate(2.5); }
    @Override public boolean isPushable() { return false; }

    @Override
    public void lerpTo(double x, double y, double z, float yaw, float pitch, int steps) {
        if (rageStage() == RageStage.AIM || distanceToSqr(x, y, z) > 16) {
            // A relative position packet can also contain a diagonal blink.
            moveTo(x, y, z, yaw, pitch);
            super.lerpTo(x, y, z, yaw, pitch, 0);
        } else {
            super.lerpTo(x, y, z, yaw, pitch, steps);
        }
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (level().isClientSide && RAGE_STAGE.equals(key) && rageStage() == RageStage.AIM && lerpSteps > 0) {
            lerpTo(lerpTargetX(), lerpTargetY(), lerpTargetZ(), lerpTargetYRot(), lerpTargetXRot(), 0);
        }
    }

    @Override
    public void tick() {
        comboTick = false;
        super.tick();
        if (level() instanceof ServerLevel server) {
            if (!isAlive() || isNoAi()) {
                if (rageStage() != RageStage.NONE) rage.finish(server);
                return;
            }
            if (tickCount % 24 == 0) {
                contactReadyAt.values().removeIf(ready -> ready <= server.getGameTime());
            }
            if (!comboTick && rageStage() == RageStage.NONE) touchPlayers(server);
        } else if (isAlive()) {
            emitTrail();
        }
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        boolean hit = super.hurt(source, amount);
        if (hit && level() instanceof ServerLevel server && source.getEntity() instanceof ServerPlayer player
                && !CameraFlash.stunned(this)) {
            rage.provoke(server, player);
        }
        return hit;
    }

    @Override
    protected void customServerAiStep() {
        var server = (ServerLevel) level();
        comboTick = rage.tick(server);
        if (comboTick) return;
        int phase = phaseTicks();
        if (phase > 0) {
            setDeltaMovement(Vec3.ZERO);
            if (phase == 1) finishBlink(server);
            else entityData.set(PHASE, phase - 1);
            return;
        }
        if (phase < 0) entityData.set(PHASE, phase + 1);
        if (--blinkDelay <= 0) {
            resetBlinkDelay();
            blinkPoint = chooseSpace(server, 8, 18, true);
            if (blinkPoint != null) {
                entityData.set(PHASE, WINDUP_TICKS);
                setDeltaMovement(Vec3.ZERO);
                signalBlink(server);
                return;
            }
        }
        steer(server);
    }

    @Override
    public void travel(Vec3 input) {
        if (!level().isClientSide && !isNoAi() && isAlive() && !comboTick) {
            move(MoverType.SELF, getDeltaMovement());
        }
    }

    private void steer(ServerLevel server) {
        if (--roamTicks <= 0 || destination != null && position().distanceToSqr(destination) < .7) {
            destination = chooseRoamSpace(server);
            roamTicks = destination == null ? 12 : 60 + random.nextInt(41);
        }
        Vec3 heading = destination == null ? Vec3.ZERO : destination.subtract(position()).normalize();
        Vec3 velocity = getDeltaMovement().lerp(heading.scale(.16), .095);
        Vec3 next = position().add(velocity);
        if (!BlackWraithSpawns.inFlightArea(server, next)) {
            destination = null;
            roamTicks = Math.min(roamTicks, 12);
            velocity = Vec3.ZERO;
        }
        setDeltaMovement(velocity);
        if (velocity.horizontalDistanceSqr() > .0004) {
            float yaw = (float) Math.toDegrees(Math.atan2(-velocity.x, velocity.z));
            setYRot(Mth.approachDegrees(getYRot(), yaw, 10));
            setYBodyRot(getYRot());
            setYHeadRot(getYRot());
        }
    }

    private Vec3 chooseRoamSpace(ServerLevel server) {
        if (random.nextInt(4) != 0
                && server.getNearestPlayer(getX(), getY(), getZ(), ROAM_PLAYER_RANGE,
                        entity -> entity instanceof ServerPlayer player && player.isAlive()
                                && !player.isCreative() && !player.isSpectator()
                                && Math.abs(player.getY() - getY()) <= 10
                                && MannequinJoint.withinSight(this, player, ROAM_PLAYER_RANGE)) instanceof ServerPlayer player) {
            Vec3 nearby = chooseSpaceNearPlayer(server, player);
            if (nearby != null) return nearby;
        }
        return chooseSpace(server, 4, 14, false);
    }

    private Vec3 chooseSpaceNearPlayer(ServerLevel server, ServerPlayer player) {
        Vec3 movement = player.getKnownMovement().multiply(1, 0, 1);
        boolean moving = movement.lengthSqr() >= .0025;
        Vec3 forward = movement.normalize();
        for (int attempt = 0; attempt < 12; attempt++) {
            // At rest, pick a direction around the player. While moving, sample a strip across their path.
            double angle = random.nextDouble() * Mth.TWO_PI;
            Vec3 direction = moving ? forward : new Vec3(Math.cos(angle), 0, Math.sin(angle));
            double distance = 4 + random.nextDouble() * 5;
            double lateral = (random.nextDouble() - .5) * 5;
            Vec3 offset = direction.scale(distance).add(-direction.z * lateral, 0, direction.x * lateral);
            var base = BlockPos.containing(player.position().add(offset));
            for (int dy : NEARBY_FLOOR_OFFSETS) {
                Vec3 point = Vec3.atBottomCenterOf(base.offset(0, dy, 0)).add(0, .30, 0);
                if (BlackWraithSpawns.canHover(server, getType(), point)) return point;
            }
        }
        return null;
    }

    private Vec3 chooseSpace(ServerLevel server, int min, int max, boolean blink) {
        for (int attempt = 0; attempt < 24; attempt++) {
            double angle = random.nextDouble() * Math.PI * 2;
            double radius = min + random.nextDouble() * (max - min);
            double dy = random.nextInt(13) - 6;
            var candidate = BlockPos.containing(getX() + Math.cos(angle) * radius, getY() + dy,
                    getZ() + Math.sin(angle) * radius);
            Vec3 point = Vec3.atBottomCenterOf(candidate).add(0, .30, 0);
            if (BlackWraithSpawns.canHover(server, getType(), point)
                    && (!blink || awayFromPlayers(server, point))) {
                return point;
            }
        }
        return null;
    }

    private static boolean awayFromPlayers(ServerLevel server, Vec3 point) {
        return server.getNearestPlayer(point.x, point.y, point.z, 4, false) == null;
    }

    private void resetBlinkDelay() { blinkDelay = 120 + random.nextInt(81); }

    void interruptForFlash(ServerLevel level) {
        if (rageStage() != RageStage.NONE) rage.finish(level);
        else stopRoaming();
    }

    void stopRoaming() {
        blinkPoint = null;
        entityData.set(PHASE, 0);
        resetBlinkDelay();
        destination = null;
        roamTicks = 0;
        setDeltaMovement(Vec3.ZERO);
    }

    private void signalBlink(ServerLevel server) {
        server.sendParticles(ModParticles.WRAITH_SEAM.get(), blinkPoint.x, blinkPoint.y + .78, blinkPoint.z,
                1, 0, 0, 0, 0);
        server.playSound(null, blinkPoint.x, blinkPoint.y, blinkPoint.z,
                ModSounds.BLACK_WRAITH_DRAW.get(), SoundSource.HOSTILE, .85F, 1);
    }

    private void finishBlink(ServerLevel server) {
        Vec3 point = blinkPoint;
        blinkPoint = null;
        entityData.set(PHASE, -ARRIVAL_TICKS);
        if (point == null || !BlackWraithSpawns.canHover(server, getType(), point) || !awayFromPlayers(server, point)) return;
        blinkTo(server, point, .8F);
    }

    void blinkTo(ServerLevel server, Vec3 point, float volume) {
        server.sendParticles(ModParticles.WRAITH_SMOKE.get(), getX(), getY() + .7, getZ(),
                14, .23, .46, .23, .018);
        teleportTo(point.x, point.y, point.z);
        destination = null;
        roamTicks = 0;
        server.sendParticles(ModParticles.WRAITH_SMOKE.get(), point.x, point.y + .7, point.z,
                12, .25, .42, .25, .025);
        if (!isSilent()) {
            server.playSound(null, point.x, point.y, point.z,
                    ModSounds.BLACK_WRAITH_ARRIVE.get(), SoundSource.HOSTILE, volume, 1);
        }
    }

    private void touchPlayers(ServerLevel server) {
        AABB body = getBoundingBox();
        if (server.getBlockCollisions(this, body).iterator().hasNext()) {
            touchingPlayers.clear();
            return;
        }
        long now = server.getGameTime();
        var contacts = server.getEntitiesOfClass(ServerPlayer.class, body, BlackWraithRage::canEngage);
        touchingPlayers.removeIf(id -> contacts.stream().noneMatch(player -> player.getUUID().equals(id)));
        for (var player : contacts) {
            boolean firstContact = touchingPlayers.add(player.getUUID());
            if (phaseTicks() == 0 && contactReadyAt.getOrDefault(player.getUUID(), 0L) <= now && hitPlayer(player)) {
                contactReadyAt.put(player.getUUID(), now + CONTACT_COOLDOWN);
            }
            if (firstContact && rage.provoke(server, player)) break;
        }
    }

    boolean hitPlayer(ServerPlayer player) {
        return player.hurt(damageSources().mobAttack(this), (float) getAttributeValue(Attributes.ATTACK_DAMAGE));
    }

    private void emitTrail() {
        Vec3 now = position();
        Vec3 delta = trailOrigin == null ? Vec3.ZERO : now.subtract(trailOrigin);
        trailOrigin = now;
        boolean dashing = rageStage() == RageStage.DASH;
        boolean discontinuity = delta.lengthSqr() > (dashing ? 4 : 1.5) || rageStage() == RageStage.AIM;
        trailDelta = discontinuity ? Vec3.ZERO : trailDelta.lerp(delta, .4);
        if (discontinuity || isInvisible() || phaseTicks() > 0) return;
        double speed = delta.length();
        int count = dashing ? 6 : speed > .04 ? 3 : tickCount % 3 == 0 ? 1 : 0;
        for (int i = 0; i < count; i++) {
            Vec3 point = now.subtract(delta.scale(.5 + random.nextDouble() * 2.8));
            level().addParticle(ModParticles.WRAITH_SMOKE.get(), point.x + random.nextGaussian() * .15,
                    point.y + .32 + random.nextDouble() * .6, point.z + random.nextGaussian() * .15,
                    -trailDelta.x * .23, -.014, -trailDelta.z * .23);
        }
    }
}
