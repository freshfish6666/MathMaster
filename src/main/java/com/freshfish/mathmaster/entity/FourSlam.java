package com.freshfish.mathmaster.entity;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Rising trident sweep into a thrust or a telegraphed aerial slam. */
public final class FourSlam {
    public static final int SWEEP = 1, RISE = 2, AIM = 3, DIVE = 4, IMPACT = 5, REST = 6, FALL = 7, STRIDE = 64;
    public static final int STRIKE = 8, BRANCH = 13, RISE_TICKS = 6, AIM_TICKS = 12, LOCK = 7, DIVE_TICKS = 5;
    public static final int QUICK_FLAG = 1 << 10;
    public static final int IMPACT_TICKS = 14, SHAKE_TICKS = 6;
    public static final double SWEEP_RADIUS = 4, SWEEP_HALF_ANGLE = 50, SHOCK_RADIUS = 3, SHAKE_RANGE = 16;
    private static final int COOLDOWN = 200, SHORT_REST = 8;
    private static final double HEIGHT = 3, TIP_ADVANCE = .84, GROUND_EPSILON = .001;
    private static final double AIR_EDGE_RADIUS = .84;
    private final FourEntity owner;
    private final FourThrust thrust;
    private final Set<UUID> diveHits = new HashSet<>();
    private Player target, liftedTarget;
    private boolean quick;
    private int stage, frame, cooldown;
    private float yaw;
    private Vec3 takeoff, apex, landing, strikeSite;

    FourSlam(FourEntity owner, FourThrust thrust) {
        this.owner = owner;
        this.thrust = thrust;
    }

    float weight(Player player) {
        return stage == 0 && cooldown == 0 && owner.isArmedForm() && owner.canPursue() && owner.hasCombatSupport()
                && !owner.isPortalHandBusy() && !owner.isRailgunBracing()
                && BossCombat.valid(owner, player, SWEEP_RADIUS + .25)
                && Math.abs(owner.getY() - player.getY()) <= 1.2 ? 8F : 0;
    }

    boolean start(Player player) {
        if (weight(player) == 0 || !owner.hasLineOfSight(player)) return false;
        target = player;
        aim();
        enter(SWEEP);
        cooldown = COOLDOWN;
        owner.playSound(SoundEvents.TRIDENT_RIPTIDE_1.value(), .8F, .85F);
        return true;
    }

    boolean tick() {
        if (cooldown > 0) cooldown--;
        if (stage == 0) return false;
        if (!owner.isArmedForm() || !owner.canPursue()) {
            cancel();
            return false;
        }
        frame++;
        switch (stage) {
            case SWEEP -> {
                holdGround();
                if (frame < STRIKE - 2 && BossCombat.valid(owner, target, FourDuel.TARGET_RANGE)) aim();
            if (frame == STRIKE && owner.hasCombatSupport()) uppercut();
                if (frame >= (liftedTarget == null ? BRANCH : STRIKE + 2)) {
                    if (finishSweep()) return true;
                    enter(REST);
                }
            }
            case RISE -> {
                int riseTicks = riseTicks(quick);
                if (!moveTo(takeoff.add(0, HEIGHT * frame / riseTicks, 0))) descend();
                else if (frame >= riseTicks) enter(AIM);
            }
            case AIM -> {
                if (!moveTo(apex)) descend();
                else if (frame <= lockTick(quick)) {
                    if (!BossCombat.valid(owner, target, FourDuel.TARGET_RANGE)) descend();
                    else {
                        aim();
                        if (frame == lockTick(quick) && !lockLanding()) descend();
                    }
                } else if (frame >= aimTicks(quick)) enter(DIVE);
            }
            case DIVE -> advanceDive();
            case FALL -> {
                holdGround();
            if (owner.finishDescent(takeoff.y)) enter(REST);
            }
            case IMPACT, REST -> {
                holdGround();
                if (frame >= (stage == IMPACT ? IMPACT_TICKS : SHORT_REST)) {
                    cancel();
                    return false;
                }
            }
            default -> { }
        }
        face();
        publish();
        return true;
    }

    private boolean finishSweep() {
        if (!owner.hasCombatSupport() || !BossCombat.valid(owner, target, FourDuel.TARGET_RANGE)) return false;
        float roll = owner.getRandom().nextFloat();
        if (roll < .25F && thrust.startAfterLift(target)) {
            cancel();
            return true;
        }
        if (roll >= .90F || !clear(owner.getBoundingBox().expandTowards(0, HEIGHT, 0))) return false;
        quick = BossCombat.valid(owner, liftedTarget, FourDuel.TARGET_RANGE);
        if (quick) target = liftedTarget;
        takeoff = owner.position();
        apex = takeoff.add(0, HEIGHT, 0);
        enter(RISE);
        owner.playSound(SoundEvents.TRIDENT_RIPTIDE_2.value(), .92F, 1.28F);
        return true;
    }

    private void uppercut() {
        owner.playSound(SoundEvents.PLAYER_ATTACK_SWEEP, 1.2F, .85F);
        Vec3 center = owner.position().add(0, .95, 0);
        Vec3 direction = forward();
        double minimumDot = Math.cos(Math.toRadians(SWEEP_HALF_ANGLE));
        for (Player player : owner.level().getEntitiesOfClass(Player.class,
                owner.getBoundingBox().inflate(SWEEP_RADIUS, 1.15, SWEEP_RADIUS),
                p -> BossCombat.valid(owner, p, SWEEP_RADIUS + 1))) {
            Vec3 offset = player.position().subtract(owner.position());
            Vec3 flat = new Vec3(offset.x, 0, offset.z);
            if (flat.lengthSqr() > SWEEP_RADIUS * SWEEP_RADIUS || Math.abs(offset.y) > 1.15
                    || (flat.lengthSqr() > .01 && flat.normalize().dot(direction) < minimumDot)
                    || !unobstructed(center, player.getBoundingBox().getCenter())) continue;
            if (!FourDamage.melee(owner, player, FourDamage.UPPERCUT)) continue;
            double scale = 1 - player.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE);
            if (scale > 0) {
                Vec3 away = flat.lengthSqr() > .01 ? flat.normalize() : direction;
                player.setDeltaMovement(away.scale(.145 * scale).add(0, .76 * scale, 0));
                player.hurtMarked = true;
            }
            if (scale >= .55 && (liftedTarget == null || player == target || (liftedTarget != target
                    && owner.distanceToSqr(player) < owner.distanceToSqr(liftedTarget)))) liftedTarget = player;
        }
        if (liftedTarget != null) owner.playSound(SoundEvents.WARDEN_ATTACK_IMPACT, 1.07F, .97F);
    }

    private boolean lockLanding() {
        Vec3 direction = forward();
        double distanceToTarget = target.position().subtract(takeoff).horizontalDistance();
        double reach = quick ? Math.clamp(distanceToTarget + .35, 2, 5.5) : Math.clamp(distanceToTarget, 2, 4);
        for (double distance = reach; distance >= 1.99; distance = Math.max(2, distance - .5)) {
            var site = groundAt(takeoff.add(direction.scale(distance)));
            var feet = groundAt(takeoff.add(direction.scale(distance - TIP_ADVANCE)));
            if (site != null && feet != null && Math.abs(site.y - feet.y) <= .5
                    && unobstructed(feet.add(0, .55, 0), site.add(0, .55, 0))) {
                landing = feet;
                Vec3 previous = apex;
                boolean clearPath = true;
                for (int tick = 1; tick <= DIVE_TICKS; tick++) {
                    Vec3 next = divePoint(tick);
                    if (!clear(boundsAt(previous).expandTowards(next.subtract(previous)))) {
                        clearPath = false;
                        break;
                    }
                    previous = next;
                }
                if (clearPath && supported(feet)) {
                    strikeSite = site;
                    owner.setSlamSite(site);
                    owner.playSound(SoundEvents.AMETHYST_BLOCK_RESONATE, 1.1F, 1.19F);
                    return true;
                }
            }
            if (distance <= 2) break;
        }
        return false;
    }

    private Vec3 groundAt(Vec3 point) {
        if (!owner.level().hasChunkAt(BlockPos.containing(point))) return null;
        Vec3 bottom = point.add(0, -1.5, 0);
        Vec3 hit = FourRailgunPath.straightEnd(owner, point.add(0, .95, 0), bottom);
        if (hit.y <= bottom.y + GROUND_EPSILON || hit.y >= point.y + .95 - GROUND_EPSILON) return null;
        return hit.add(0, GROUND_EPSILON, 0);
    }

    private Vec3 divePoint(int tick) {
        double progress = tick / (double) DIVE_TICKS;
        return new Vec3(Mth.lerp(progress, apex.x, landing.x), Mth.lerp(progress * progress, apex.y, landing.y),
                Mth.lerp(progress, apex.z, landing.z));
    }

    private void advanceDive() {
        Vec3 before = diveTip(owner.position(), yaw, frame - 1);
        if (!moveTo(divePoint(frame))) {
            descend();
            return;
        }
        hitAirborne(before, diveTip(owner.position(), yaw, frame));
        if (frame >= DIVE_TICKS) {
            if (clearImpact()) impact();
            else descend();
        }
    }

    // The contact point follows the raised blade, forward arc and planted tip of the dive pose.
    static Vec3 diveTip(Vec3 feet, float yaw, float frame) {
        float swing = FourTrident.ease(frame, 0, DIVE_TICKS);
        float pitch = Mth.lerp(swing, -.42F, 2.83F);
        double lean = -.07 + .18 * swing;
        double y = Mth.lerp(swing, -1.12, .085) - 1.17 * Math.cos(pitch);
        double z = Mth.lerp(swing, .02, -.54) - 1.17 * Math.sin(pitch);
        Vec3 tip = new Vec3(Mth.lerp(swing, -.23, -.22),
                1.5235 - .20 * swing - y * Math.cos(lean) + z * Math.sin(lean),
                -y * Math.sin(lean) - z * Math.cos(lean));
        return feet.add(tip.yRot(-yaw * Mth.DEG_TO_RAD));
    }

    private void hitAirborne(Vec3 from, Vec3 tip) {
        Vec3 to = FourRailgunPath.straightEnd(owner, from, tip);
        for (Player player : owner.level().getEntitiesOfClass(Player.class, new AABB(from, to).inflate(AIR_EDGE_RADIUS),
                p -> !diveHits.contains(p.getUUID()) && BossCombat.valid(owner, p, SWEEP_RADIUS + 2))) {
            if (player.onGround() || player.getY() <= strikeSite.y + .55
                    || !FourRailgunPath.intersects(owner, from, to, player.getBoundingBox(), AIR_EDGE_RADIUS)
                    || !FourDamage.melee(owner, player, FourDamage.SLAM)) continue;
            diveHits.add(player.getUUID());
            Vec3 motion = player.getDeltaMovement();
            player.setDeltaMovement(motion.x * .45, -.86, motion.z * .45);
            player.hurtMarked = true;
            owner.playSound(SoundEvents.TRIDENT_HIT, .95F, .76F);
        }
    }

    private boolean moveTo(Vec3 to) {
        Vec3 travel = to.subtract(owner.position());
        if (!clear(owner.getBoundingBox().expandTowards(travel))) return false;
        owner.setDeltaMovement(Vec3.ZERO);
        owner.resetFallDistance();
        owner.move(MoverType.SELF, travel);
        owner.resetFallDistance();
        return owner.position().distanceToSqr(to) < .0025;
    }

    private boolean clear(AABB box) {
        var level = owner.level();
        return box.minY >= level.getMinBuildHeight() && box.maxY <= level.getMaxBuildHeight()
                && level.hasChunksAt(BlockPos.containing(box.minX, box.minY, box.minZ),
                        BlockPos.containing(box.maxX, box.maxY, box.maxZ))
                && level.getWorldBorder().isWithinBounds(box)
                && !level.getBlockCollisions(owner, box).iterator().hasNext();
    }

    private AABB boundsAt(Vec3 feet) { return owner.getBoundingBox().move(feet.subtract(owner.position())); }

    private boolean supported(Vec3 feet) {
        var support = new AABB(feet.x - .14, feet.y - .11, feet.z - .14,
                feet.x + .14, feet.y - GROUND_EPSILON, feet.z + .14);
        return owner.level().getBlockCollisions(owner, support).iterator().hasNext();
    }

    private boolean clearImpact() {
        Vec3 next = groundAt(new Vec3(strikeSite.x, takeoff.y, strikeSite.z));
        return next != null && next.distanceToSqr(strikeSite) < .003 && supported(landing)
                && unobstructed(landing.add(0, .55, 0), strikeSite.add(0, .55, 0));
    }

    private boolean unobstructed(Vec3 from, Vec3 to) {
        return FourRailgunPath.straightEnd(owner, from, to).distanceToSqr(to) < .0025;
    }

    private void impact() {
        owner.setOnGround(true);
        enter(IMPACT);
        owner.playSound(SoundEvents.WARDEN_ATTACK_IMPACT, 1.45F, .76F);
        owner.playSound(SoundEvents.AMETHYST_BLOCK_BREAK, 1.15F, .68F);
        Vec3 center = strikeSite.add(0, .5, 0);
        for (Player player : owner.level().getEntitiesOfClass(Player.class,
                new AABB(strikeSite, strikeSite).inflate(SHOCK_RADIUS, 1.3, SHOCK_RADIUS),
                p -> !diveHits.contains(p.getUUID()) && BossCombat.valid(owner, p, SHOCK_RADIUS + 2))) {
            if (player.position().subtract(strikeSite).horizontalDistanceSqr() <= SHOCK_RADIUS * SHOCK_RADIUS
                    && Math.abs(player.getY() - strikeSite.y) <= 1.2
                    && unobstructed(center, player.position().add(0, .55, 0))) {
                FourDamage.melee(owner, player, FourDamage.SLAM);
            }
        }
    }

    private void descend() {
        owner.setSlamSite(null);
        enter(FALL);
    }

    private void holdGround() { owner.setDeltaMovement(0, owner.getDeltaMovement().y, 0); }

    private Vec3 forward() { return Vec3.directionFromRotation(0, yaw); }

    private void aim() {
        Vec3 delta = target.position().subtract(owner.position());
        if (delta.horizontalDistanceSqr() > .001) yaw = (float) Math.toDegrees(Math.atan2(-delta.x, delta.z));
        face();
    }

    private void face() {
        owner.setYRot(yaw);
        owner.setYBodyRot(yaw);
        owner.setYHeadRot(yaw);
    }

    private void enter(int next) {
        stage = next;
        frame = 0;
        publish();
    }

    public static int riseTicks(boolean quick) { return quick ? 5 : RISE_TICKS; }

    public static int lockTick(boolean quick) { return quick ? 3 : LOCK; }

    public static int aimTicks(boolean quick) { return quick ? 5 : AIM_TICKS; }

    private void publish() { owner.setSlamFrame(stage * STRIDE + frame + (quick ? QUICK_FLAG : 0)); }

    void cancel() {
        if (stage == 0) return;
        target = liftedTarget = null;
        diveHits.clear();
        quick = false;
        owner.setSlamSite(null);
        owner.resetFallDistance();
        enter(0);
    }
}
