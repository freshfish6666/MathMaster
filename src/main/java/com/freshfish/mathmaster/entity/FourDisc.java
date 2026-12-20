package com.freshfish.mathmaster.entity;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Throw animation owns the right arm. Once released, each disc keeps its own world-space orbit. */
public final class FourDisc {
    public static final int FIRST = 9, SECOND = 25, SECOND_WINDUP = 7;
    public static final int FLIGHT_TICKS = 60, FADE_TICKS = 6;
    public static final double RADIUS = 1.75;
    private static final int RECOVERY = 6, COOLDOWN = 240;
    private static final double FORWARD_RADIUS = 8, CROSS_RADIUS = 7;
    private static final double THICKNESS = .44;

    public record View(Vec3 origin, float yaw, int side, long released) {
        public Vec3 point(double age) {
            if (age <= 0 || age >= FLIGHT_TICKS) return origin;
            double angle = Math.TAU * age / FLIGHT_TICKS;
            double length = 1 - Math.cos(angle);
            Vec3 forward = Vec3.directionFromRotation(0, yaw);
            Vec3 right = new Vec3(-forward.z, 0, forward.x);
            return origin.add(forward.scale(FORWARD_RADIUS * length))
                    .add(right.scale(side * (CROSS_RADIUS * Math.sin(angle) + .55 * length)));
        }
    }

    private record Flight(View view, Set<UUID> struck) {}

    private final FourEntity owner;
    private final List<Flight> flights = new ArrayList<>(2);
    private Player focus;
    private int elapsed = -1, cooldown, side;
    private float yaw;
    private boolean doubleThrow;

    FourDisc(FourEntity owner) { this.owner = owner; }

    float weight(Player target) {
        return elapsed < 0 && cooldown == 0 && owner.isArmedForm() && owner.canPursue() && owner.hasCombatSupport()
                && !owner.isRailgunBracing() && !owner.isPortalHandBusy()
                && BossCombat.valid(owner, target, 15) && owner.distanceToSqr(target) >= 25 ? 4.5F : 0;
    }

    boolean start(Player target) {
        if (weight(target) == 0 || !owner.hasLineOfSight(target)) return false;
        focus = target;
        elapsed = 0;
        cooldown = COOLDOWN;
        side = owner.getRandom().nextBoolean() ? 1 : -1;
        doubleThrow = owner.getRandom().nextFloat() < .40F;
        yaw = owner.getYRot();
        aim();
        publish();
        owner.playSound(SoundEvents.TRIDENT_RIPTIDE_1.value(), .82F, .86F);
        return true;
    }

    boolean tick() {
        if (cooldown > 0) cooldown--;
        if (!owner.isArmedForm() || !owner.isAlive() || owner.isChangingForm()) {
            cancel();
            return false;
        }
        tickFlights();
        if (elapsed < 0) return false;
        if (!owner.canPursue() || !owner.hasCombatSupport() || ++elapsed >= (doubleThrow ? SECOND : FIRST) + RECOVERY
                || (elapsed <= FIRST && !BossCombat.valid(owner, focus, FourDuel.TARGET_RANGE))) {
            cancelCast();
            return false;
        }
        if (elapsed <= FIRST) aim();
        face();
        if (elapsed == FIRST) release(side);
        if (doubleThrow && elapsed == SECOND - SECOND_WINDUP) {
            owner.playSound(SoundEvents.TRIDENT_RIPTIDE_1.value(), .79F, 1.04F);
        }
        if (doubleThrow && elapsed == SECOND) release(-side);
        publish();
        return true;
    }

    private void release(int direction) {
        Vec3 forward = Vec3.directionFromRotation(0, yaw);
        Vec3 right = new Vec3(-forward.z, 0, forward.x);
        Vec3 origin = owner.position().add(forward.scale(.42)).add(right.scale(.82 * direction)).add(0, 1.37, 0);
        flights.add(new Flight(new View(origin, yaw, direction, owner.level().getGameTime()), new HashSet<>()));
        publishFlights();
        owner.playSound(SoundEvents.TRIDENT_THROW.value(), 1.02F, direction > 0 ? .92F : 1.08F);
    }

    private void tickFlights() {
        if (flights.isEmpty()) return;
        long now = owner.level().getGameTime();
        if (flights.removeIf(flight -> now - flight.view().released() >= FLIGHT_TICKS + FADE_TICKS)) publishFlights();
        for (Flight flight : flights) {
            long age = now - flight.view().released();
            if (age > 0 && age <= FLIGHT_TICKS) hit(flight, flight.view().point(age - 1), flight.view().point(age));
        }
    }

    private void hit(Flight flight, Vec3 from, Vec3 to) {
        var level = owner.level();
        if (!level.hasChunkAt(BlockPos.containing(from)) || !level.hasChunkAt(BlockPos.containing(to))
                || !level.getWorldBorder().isWithinBounds(BlockPos.containing(to))
                || level.getBlockCollisions(owner, new AABB(from, from).inflate(.015)).iterator().hasNext()) return;
        Vec3 clipped = FourRailgunPath.straightEnd(owner, from, to);
        if (clipped.distanceToSqr(from) < .0001) return;
        var sweep = new AABB(from, clipped).inflate(RADIUS, THICKNESS, RADIUS);
        Vec3 tangent = to.subtract(from).normalize();
        for (Player victim : level.getEntitiesOfClass(Player.class, sweep,
                p -> !flight.struck().contains(p.getUUID()) && BossCombat.valid(owner, p, 48))) {
            if (!FourRailgunPath.intersects(owner, from, clipped, victim.getBoundingBox(), RADIUS)) continue;
            flight.struck().add(victim.getUUID());
            Vec3 motion = victim.getDeltaMovement();
            if (FourDamage.melee(owner, victim, FourDamage.DISC)) {
                owner.heal(owner.getMaxHealth() * .02F);
                double impulse = .12 * (1 - victim.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE));
                victim.setDeltaMovement(motion.add(tangent.scale(impulse)));
                victim.hurtMarked = true;
            }
        }
    }

    private void aim() {
        Vec3 delta = focus.position().subtract(owner.position());
        yaw = Mth.approachDegrees(yaw, (float) Math.toDegrees(Math.atan2(-delta.x, delta.z)), 24);
        face();
    }

    private void face() {
        owner.setYRot(yaw);
        owner.setYBodyRot(yaw);
        owner.setYHeadRot(yaw);
    }

    private void publish() { owner.setDiscCast(((elapsed + 1) << 2) | (side > 0 ? 1 : 0) | (doubleThrow ? 2 : 0)); }

    private void publishFlights() { owner.setDiscs(flights.stream().map(Flight::view).toList()); }

    void cancelCast() {
        if (elapsed < 0) return;
        elapsed = -1;
        focus = null;
        owner.setDiscCast(0);
    }

    void cancel() {
        cancelCast();
        if (flights.isEmpty()) return;
        flights.clear();
        publishFlights();
    }
}
