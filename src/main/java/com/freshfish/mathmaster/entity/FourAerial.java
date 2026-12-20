package com.freshfish.mathmaster.entity;

import com.freshfish.mathmaster.init.ModEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/** Heavy stomp, powered ascent, one aerial cast, descent and recovery. */
public final class FourAerial {
    public static final int IDLE = 0, STOMP = 1, RISE = 2, CANNON = 3, STORM = 4, FALL = 5, REST = 6;
    public static final int FRAME_STRIDE = 128;
    public static final int STOMP_TICKS = 8;
    public static final int STORM_RAISE = 16;
    public static final int STORM_POINT = 12;
    public static final int STORM_CHARGE = 36;
    public static final int STORM_RAIN = 90;
    static final int STORM_VOLLEYS = 27;
    public static final int REST_TICKS = 30;
    public static final double HEIGHT = 5;
    public static final double CLOUD_HEIGHT = 3.72;
    public static final double CONE_HALF_ANGLE = Math.toRadians(22.5);
    private static final int BOLTS_PER_VOLLEY = 5;
    private static final double ASCENT_SPEED = .66;

    private final FourEntity owner;
    private final FourRailgun railgun;
    private int stage;
    private int frame;
    private double topY;
    private Player target;
    private FourDamage.HitLimit stormHits;

    FourAerial(FourEntity owner, FourRailgun railgun) {
        this.owner = owner;
        this.railgun = railgun;
    }

    static boolean canLaunchAt(double distanceSquared, int closeTicks) {
        return distanceSquared <= FourDuel.TARGET_RANGE * FourDuel.TARGET_RANGE
                && (distanceSquared > 3.25 * 3.25 || closeTicks >= 40);
    }

    boolean start(Player player, int closeTicks) {
        if (stage != IDLE || !owner.canStartDuelAction() || !railgun.ready()
                || !canLaunchAt(owner.distanceToSqr(player), closeTicks) || !clearAbove(HEIGHT + .95)) return false;
        topY = owner.getY() + HEIGHT;
        target = player;
        enter(STOMP);
        return true;
    }

    boolean tick() {
        if (stage == IDLE) return false;
        if (!owner.isAlive()) {
            reset();
            return true;
        }
        if (stage <= STORM && !owner.canDuel()) {
            if (stage == STOMP) reset();
            else descend();
            return true;
        }
        if (stage <= STORM && !BossCombat.valid(owner, target, FourDuel.TARGET_RANGE + HEIGHT)) {
            target = nearestPlayer();
            if (target == null) {
                if (stage == STOMP) reset();
                else descend();
                return true;
            }
        }

        frame++;
        switch (stage) {
            case STOMP -> {
                face(target, false);
                holdHorizontal();
                if (frame >= STOMP_TICKS) {
                    if (!owner.hasCombatSupport() || !BossCombat.valid(owner, target, FourDuel.TARGET_RANGE)
                            || !clearAbove(topY - owner.getY() + .95)) reset();
                    else {
                        owner.playSound(SoundEvents.WARDEN_ATTACK_IMPACT, .88F, .78F);
                        enter(RISE);
                        lift();
                    }
                }
            }
            case RISE -> {
                face(target, false);
                lift();
            }
            case CANNON -> {
                hover();
                if (frame >= FourRailgun.FIRE_TICK + FourRailgun.RECOVERY_TICKS || owner.railgunFrame() == 0) descend();
            }
            case STORM -> {
                hover();
                if (frame >= STORM_CHARGE + STORM_RAIN) {
                    descend();
                } else {
                    if (isVolleyTick(frame - STORM_CHARGE)) {
                        target = nearestPlayer();
                        if (target != null) volley(target);
                    }
                    if (target != null) face(target, frame >= STORM_CHARGE - STORM_POINT);
                }
            }
            case FALL -> {
                holdHorizontal();
                if (owner.finishDescent(topY - HEIGHT)) {
                    owner.playSound(SoundEvents.GENERIC_SMALL_FALL, .7F, .86F);
                    enter(REST);
                }
            }
            case REST -> {
                if (frame >= REST_TICKS) {
                    reset();
                    return false;
                }
            }
            default -> { }
        }
        publish();
        return true;
    }

    private void lift() {
        double left = topY - owner.getY();
        if (left <= .04) {
            hover();
            if (owner.getRandom().nextBoolean()) {
                enter(CANNON);
                railgun.start(target);
            } else {
                stormHits = new FourDamage.HitLimit();
                enter(STORM);
                owner.playSound(SoundEvents.TRIDENT_THUNDER.value(), .52F, .65F);
            }
            return;
        }
        double step = Math.min(left, ASCENT_SPEED);
        if (!clearAbove(step)) {
            descend();
            return;
        }
        owner.setDeltaMovement(0, step, 0);
        owner.hasImpulse = true;
    }

    private void descend() {
        owner.setDeltaMovement(0, Math.min(0, owner.getDeltaMovement().y), 0);
        enter(FALL);
    }

    private void hover() {
        owner.setDeltaMovement(Vec3.ZERO);
        owner.fallDistance = 0;
    }

    private void holdHorizontal() {
        owner.setDeltaMovement(0, owner.getDeltaMovement().y, 0);
    }

    private boolean clearAbove(double height) {
        var box = owner.getBoundingBox().expandTowards(0, Math.max(0, height), 0);
        return box.maxY < owner.level().getMaxBuildHeight()
                && owner.level().hasChunksAt(BlockPos.containing(box.minX, box.minY, box.minZ),
                        BlockPos.containing(box.maxX, box.maxY, box.maxZ))
                && owner.level().noCollision(owner, box);
    }

    private Player nearestPlayer() {
        Player nearest = null;
        double distance = Double.POSITIVE_INFINITY;
        for (Player player : owner.level().players()) {
            double next = owner.distanceToSqr(player);
            if (next < distance && BossCombat.valid(owner, player, FourDuel.TARGET_RANGE + HEIGHT)) {
                nearest = player;
                distance = next;
            }
        }
        return nearest;
    }

    private void face(Player player, boolean aim) {
        Vec3 delta = player.getBoundingBox().getCenter().subtract(owner.getEyePosition());
        float heading = (float) Math.toDegrees(Math.atan2(-delta.x, delta.z));
        float yaw = Mth.approachDegrees(owner.getYRot(), heading, 24F);
        owner.setYRot(yaw);
        owner.setYBodyRot(yaw);
        owner.setYHeadRot(yaw);
        float pitch = aim ? (float) -Math.toDegrees(Math.atan2(delta.y, delta.horizontalDistance())) : 0;
        owner.setXRot(Mth.approachDegrees(owner.getXRot(), pitch, stage == STORM ? 6F : 16F));
    }

    private void volley(Player player) {
        if (!(owner.level() instanceof ServerLevel level)) return;
        Vec3 origin = owner.position().add(0, CLOUD_HEIGHT, 0);
        Vec3 axis = player.getBoundingBox().getCenter().subtract(origin).normalize();
        if (axis.lengthSqr() < .5) return;
        var random = owner.getRandom();
        double turn = random.nextDouble() * Math.PI * 2;
        for (int i = 0; i < BOLTS_PER_VOLLEY; i++) {
            Vec3 direction = i == 0 ? axis : cone(axis, turn + i * (Math.PI * .5), random.nextDouble());
            var bolt = ModEntities.FOUR_STORM_BOLT.get().create(level);
            if (bolt == null) break;
            bolt.launch(owner, origin, direction, stormHits);
            level.addFreshEntity(bolt);
        }
        int wave = (frame - STORM_CHARGE) * STORM_VOLLEYS / STORM_RAIN;
        if (wave % 5 == 0) owner.playSound(SoundEvents.TRIDENT_THUNDER.value(), .42F, 1.08F);
    }

    static boolean isVolleyTick(int rainTick) {
        if (rainTick < 0 || rainTick >= STORM_RAIN) return false;
        return rainTick == 0 || rainTick * STORM_VOLLEYS / STORM_RAIN
                != (rainTick - 1) * STORM_VOLLEYS / STORM_RAIN;
    }

    static Vec3 cone(Vec3 axis, double azimuth, double unit) {
        Vec3 reference = Math.abs(axis.y) > .95 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0);
        Vec3 side = axis.cross(reference).normalize();
        Vec3 up = side.cross(axis);
        double cos = 1 - unit * (1 - Math.cos(CONE_HALF_ANGLE));
        double sin = Math.sqrt(1 - cos * cos);
        return axis.scale(cos).add(side.scale(sin * Math.cos(azimuth))).add(up.scale(sin * Math.sin(azimuth)));
    }

    void reset() {
        target = null;
        stormHits = null;
        enter(IDLE);
    }

    void restoreDescent() {
        target = null;
        topY = owner.getY() + HEIGHT;
        descend();
    }

    private void enter(int next) {
        stage = next;
        frame = 0;
        publish();
    }

    private void publish() {
        owner.setAerialFrame(stage * FRAME_STRIDE + Math.min(frame, FRAME_STRIDE - 1));
    }
}
