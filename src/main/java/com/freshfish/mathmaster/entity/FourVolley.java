package com.freshfish.mathmaster.entity;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** A fixed-duration sequence of individually aimed spectral tridents. */
public final class FourVolley {
    public static final int FIRST = 18, LAST = 68, END = 80, LOCK = 4;
    public static final double SPEED = 1.6, RANGE = 16;
    private static final double TARGET_RANGE = 18;
    private static final int COOLDOWN = 280;
    private static final float[] SPREAD = {0, -3.5F, 5, -6.5F, 0, 3.5F, -5, 6.5F};
    public record View(int fire, Vec3 origin, Vec3 direction, float limit) {}

    private static final class Shot {
        final int fire;
        final Vec3 origin, direction;
        double distance;
        boolean stopped;

        Shot(int fire, Vec3 origin, Vec3 direction) {
            this.fire = fire;
            this.origin = origin;
            this.direction = direction;
        }

        View view() { return new View(fire, origin, direction, (float) (stopped ? distance : RANGE)); }
    }

    private final FourEntity owner;
    private final List<Shot> shots = new ArrayList<>();
    private final FourDamage.HitLimit damageHits = new FourDamage.HitLimit();
    private List<Player> recipients = List.of();
    private Player focus;
    private Vec3[] locked = new Vec3[0];
    private int elapsed = -1, cooldown, count, next, nextLock;

    FourVolley(FourEntity owner) { this.owner = owner; }

    float weight(Player target) {
        if (elapsed >= 0 || cooldown != 0 || !owner.isArmedForm() || !owner.hasCombatSupport()
                || !owner.canPursue() || owner.isRailgunBracing() || owner.isPortalHandBusy()
                || owner.tridentFrame() != 0 || owner.thrustFrame() != 0 || owner.tempestStage() != 0
                || !BossCombat.valid(owner, target, 15) || owner.distanceToSqr(target) < 36) return 0;
        return 2F;
    }

    boolean start(Player target) {
        if (weight(target) == 0 || !owner.hasLineOfSight(target)) return false;
        var roster = new ArrayList<Player>();
        roster.add(target);
        owner.level().players().stream().filter(p -> p != target && valid(p)).forEach(roster::add);
        recipients = List.copyOf(roster);
        count = Math.min(16, 8 + 2 * (recipients.size() - 1));
        locked = new Vec3[count];
        next = nextLock = 0;
        elapsed = 0;
        cooldown = COOLDOWN;
        focus = target;
        aim();
        owner.setVolleyFrame(elapsed + 1, count);
        owner.playSound(SoundEvents.AMETHYST_BLOCK_RESONATE, 1.15F, .72F);
        return true;
    }

    boolean tick() {
        if (cooldown > 0) cooldown--;
        if (elapsed < 0) return false;
        if (!owner.canPursue() || !owner.isArmedForm() || ++elapsed >= END) {
            cancel();
            return false;
        }
        if (!valid(focus)) focus = recipients.stream().filter(this::valid).findFirst().orElse(null);
        aim();
        boolean dirty = false;
        for (Shot shot : shots) dirty |= advance(shot);
        // A lock can overlap the prior trident's warning at maximum density.
        if (nextLock < count && elapsed == fireTick(nextLock, count) - LOCK) {
            locked[nextLock] = lock(nextLock);
            nextLock++;
        }
        if (next < count && elapsed == fireTick(next, count)) {
            dirty |= release();
            next++;
        }
        owner.setVolleyFrame(elapsed + 1, count);
        if (dirty) owner.setVolleyShots(shots.stream().map(Shot::view).toList());
        return true;
    }

    private Vec3 lock(int index) {
        for (int offset = 0; offset < recipients.size(); offset++) {
            Player player = recipients.get((index + offset) % recipients.size());
            if (!valid(player)) continue;
            Vec3 from = owner.position().add(slot(index, count, owner.yBodyRot));
            Vec3 delta = player.getBoundingBox().getCenter().subtract(from);
            float yaw = (float) Math.toDegrees(Math.atan2(-delta.x, delta.z)) + SPREAD[index % SPREAD.length];
            float pitch = (float) -Math.toDegrees(Math.atan2(delta.y, delta.horizontalDistance()));
            return Vec3.directionFromRotation(pitch, yaw);
        }
        return Vec3.ZERO;
    }

    private boolean release() {
        Vec3 origin = owner.position().add(slot(next, count, owner.yBodyRot));
        Vec3 chest = owner.position().add(0, 2.18, 0);
        Vec3 direction = locked[next];
        if (direction.lengthSqr() < .5
                || FourRailgunPath.straightEnd(owner, chest, origin).distanceToSqr(origin) > .001) return false;
        shots.add(new Shot(elapsed, origin, direction));
        owner.playSound(SoundEvents.TRIDENT_THROW.value(), .66F, 1.15F + (next % 4) * .07F);
        return true;
    }

    private boolean advance(Shot shot) {
        if (shot.stopped) return false;
        Vec3 from = shot.origin.add(shot.direction.scale(shot.distance));
        double step = Math.min(SPEED, RANGE - shot.distance);
        Vec3 to = FourRailgunPath.straightEnd(owner, from, from.add(shot.direction.scale(step)));
        Player victim = null;
        double nearest = from.distanceTo(to);
        for (Player player : owner.level().getEntitiesOfClass(Player.class, new AABB(from, to).inflate(.22),
                p -> BossCombat.valid(owner, p, RANGE + TARGET_RANGE))) {
            AABB box = player.getBoundingBox().inflate(.22);
            Vec3 hit = box.contains(from) ? from : box.clip(from, to).orElse(null);
            if (hit == null || !FourRailgunPath.intersects(owner, from, to, player.getBoundingBox(), .22)) continue;
            double distance = from.distanceTo(hit);
            if (distance <= nearest) {
                nearest = distance;
                victim = player;
            }
        }
        shot.distance += nearest;
        shot.stopped = victim != null || nearest < step - .001 || shot.distance >= RANGE - .001;
        if (victim != null && damageHits.available(victim, FourDamage.VOLLEY_HITS)
                && FourDamage.melee(owner, victim, FourDamage.VOLLEY)) damageHits.record(victim);
        return shot.stopped && shot.distance < RANGE - .001;
    }

    private boolean valid(Player target) { return BossCombat.valid(owner, target, TARGET_RANGE); }

    private void aim() {
        if (focus == null) return;
        Vec3 to = focus.getBoundingBox().getCenter().subtract(owner.position().add(0, 2, 0));
        float yaw = Mth.approachDegrees(owner.getYRot(), (float) Math.toDegrees(Math.atan2(-to.x, to.z)), 18);
        owner.setYRot(yaw);
        owner.setYBodyRot(yaw);
        owner.setYHeadRot(yaw);
        owner.setXRot(Mth.approachDegrees(owner.getXRot(), (float) -Math.toDegrees(Math.atan2(to.y, to.horizontalDistance())), 7));
    }

    void cancel() {
        if (elapsed < 0) return;
        elapsed = -1;
        recipients = List.of();
        focus = null;
        shots.clear();
        damageHits.clear();
        owner.setVolleyFrame(0, 0);
        owner.setVolleyShots(List.of());
    }

    public static int fireTick(int index, int count) { return FIRST + index * (LAST - FIRST) / (count - 1); }

    public static Vec3 slot(int index, int count, float yaw) {
        int row = index % 2;
        int column = index / 2;
        double side = (column - (count / 2 - 1) * .5) * 1.22 + (row == 0 ? -.19 : .19);
        return new Vec3(side, 2.23 + 1.35 * row + .08 * Math.abs(side),
                -1.72 - .13 * Math.abs(side)).yRot(-yaw * Mth.DEG_TO_RAD);
    }
}
