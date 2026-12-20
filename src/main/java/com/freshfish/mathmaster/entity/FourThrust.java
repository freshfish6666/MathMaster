package com.freshfish.mathmaster.entity;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Armed-form dash along the last aim sampled before the lock. */
public final class FourThrust {
    public static final int LOCK = 14, DASH = 19, RECOVERY = 27, END = 39;
    public static final double MAX_DISTANCE = 8, TIP_REACH = 1.55, TIP_HEIGHT = 1.87, HIT_RADIUS = .65;
    private static final double MIN_TARGET_RANGE = 5, MAX_TARGET_RANGE = 11;
    private static final double SPEED = 1.15, PATH_SAMPLE = .20;
    private static final int COOLDOWN = 150;
    private final FourEntity owner;
    private final Set<UUID> hits = new HashSet<>();
    private Player target;
    private int frame = -1, cooldown;
    private float yaw, route;
    private double traveled;
    private float damage;

    FourThrust(FourEntity owner) { this.owner = owner; }

    float weight(Player player) {
        if (frame >= 0 || cooldown != 0 || !owner.isArmedForm() || !owner.hasCombatSupport() || !owner.canPursue()
                || owner.tridentFrame() != 0 || owner.isPortalHandBusy() || owner.isRailgunBracing()
                || !BossCombat.valid(owner, player, MAX_TARGET_RANGE + 1)
                || Math.abs(owner.getY() - player.getY()) > 1.25) return 0;
        double distance = player.position().subtract(owner.position()).horizontalDistance();
        return distance >= MIN_TARGET_RANGE && distance <= MAX_TARGET_RANGE ? 6.5F : 0;
    }

    boolean start(Player player) {
        return start(player, 0);
    }

    boolean startAfterLift(Player player) {
        return start(player, 4);
    }

    private boolean start(Player player, int windupElapsed) {
        if (weight(player) == 0 || !owner.hasLineOfSight(player)) return false;
        target = player;
        frame = windupElapsed;
        damage = windupElapsed > 0 ? FourDamage.THRUST_AFTER_LIFT : FourDamage.THRUST;
        yaw = owner.getYRot();
        route = 0;
        traveled = 0;
        hits.clear();
        aim();
        publish();
        cooldown = COOLDOWN;
        owner.playSound(SoundEvents.TRIDENT_RIPTIDE_1.value(), .93F, .67F);
        return true;
    }

    boolean tick() {
        if (cooldown > 0) cooldown--;
        if (frame < 0) return false;
        if (!owner.canPursue() || !owner.isArmedForm() || !owner.hasCombatSupport()) {
            cancel();
            return false;
        }
        if (++frame >= END) {
            cancel();
            return false;
        }
        if (frame <= LOCK) {
            if (!BossCombat.valid(owner, target, FourDuel.TARGET_RANGE)) {
                cancel();
                return false;
            }
            aim();
            if (frame == LOCK) {
                double requested = Math.clamp(target.position().subtract(owner.position()).horizontalDistance() - 1, 4, MAX_DISTANCE);
                route = (float) safeDistance(owner.position(), forward(), requested);
                target = null;
                owner.playSound(SoundEvents.AMETHYST_BLOCK_RESONATE, 1.12F, 1.48F);
            }
        }
        owner.setDeltaMovement(0, owner.getDeltaMovement().y, 0);
        owner.setYRot(yaw);
        owner.setYBodyRot(yaw);
        owner.setYHeadRot(yaw);
        if (frame == DASH) owner.playSound(SoundEvents.TRIDENT_RIPTIDE_3.value(), 1.22F, 1.06F);
        if (frame >= DASH && frame < RECOVERY) advance();
        publish();
        return true;
    }

    private void advance() {
        Vec3 direction = forward();
        Vec3 before = owner.position();
        double step = safeDistance(before, direction, Math.min(SPEED, Math.max(0, route - traveled)));
        if (step > 1e-4) {
            owner.move(MoverType.SELF, direction.scale(step));
            Vec3 after = owner.position();
            if (!owner.isInLiquid()) owner.setOnGround(true);
            double moved = Math.max(0, after.subtract(before).dot(direction));
            traveled += moved;
            hit(before, after, direction);
            if (moved >= step - .001 && traveled < route - .001 && step >= SPEED - .001) return;
        }
        // Hold the ledge or wall position for the rest of the action.
        frame = RECOVERY;
        owner.playSound(SoundEvents.PLAYER_ATTACK_SWEEP, .76F, .71F);
    }

    private double safeDistance(Vec3 origin, Vec3 direction, double distance) {
        if (distance <= 0) return 0;
        var level = owner.level();
        AABB bounds = owner.getBoundingBox().move(origin.subtract(owner.position()));
        int samples = Mth.ceil(distance / PATH_SAMPLE);
        Vec3 previous = Vec3.ZERO;
        for (int i = 1; i <= samples; i++) {
            Vec3 step = direction.scale(distance * i / samples);
            AABB body = bounds.move(previous).expandTowards(step.subtract(previous));
            AABB support = new AABB(origin.x + step.x - .08, bounds.minY - .13, origin.z + step.z - .08,
                    origin.x + step.x + .08, bounds.minY - .001, origin.z + step.z + .08);
            if (!level.hasChunksAt(BlockPos.containing(body.minX, support.minY, body.minZ),
                    BlockPos.containing(body.maxX, body.maxY, body.maxZ))
                    || !level.getWorldBorder().isWithinBounds(body)
                    || level.getBlockCollisions(owner, body).iterator().hasNext()
                    || (level.getFluidState(BlockPos.containing(origin.add(step).add(0, .02, 0))).isEmpty()
                    && !level.getBlockCollisions(owner, support).iterator().hasNext())) {
                return distance * (i - 1) / samples;
            }
            previous = step;
        }
        return distance;
    }

    private void hit(Vec3 before, Vec3 after, Vec3 direction) {
        Vec3 base = before.add(0, TIP_HEIGHT, 0);
        Vec3 to = FourRailgunPath.straightEnd(owner, base, after.add(0, TIP_HEIGHT, 0).add(direction.scale(TIP_REACH)));
        Vec3 from = frame == DASH ? base : base.add(direction.scale(TIP_REACH));
        if (to.subtract(from).dot(direction) < .01) from = base;
        if (from.distanceToSqr(to) < .0001) return;
        for (Player player : owner.level().getEntitiesOfClass(Player.class, new AABB(from, to).inflate(HIT_RADIUS),
                p -> !hits.contains(p.getUUID()) && BossCombat.valid(owner, p, MAX_DISTANCE + 4))) {
            if (FourRailgunPath.intersects(owner, from, to, player.getBoundingBox(), HIT_RADIUS) && hits.add(player.getUUID())
                    && FourDamage.melee(owner, player, damage)) {
                player.knockback(.23, -direction.x, -direction.z);
            }
        }
    }

    private Vec3 forward() { return Vec3.directionFromRotation(0, yaw); }

    private void aim() {
        Vec3 delta = target.position().subtract(owner.position());
        if (delta.horizontalDistanceSqr() > .001) {
            yaw = Mth.approachDegrees(yaw, (float) Math.toDegrees(Math.atan2(-delta.x, delta.z)), 28);
        }
    }

    private void publish() { owner.setThrust(frame + 1, yaw, route, (float) traveled); }

    void cancel() {
        if (frame < 0) return;
        frame = -1;
        target = null;
        hits.clear();
        owner.setThrust(0, yaw, 0, 0);
    }
}
