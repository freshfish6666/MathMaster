package com.freshfish.mathmaster.entity;

import com.freshfish.mathmaster.init.ModSounds;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Left-hand cast with independently timed remote gates and laser pulses. */
public final class FourPortal {
    public static final int REMOTE_DELAY = 6;
    public static final int CLOSE_TICKS = 12;
    private static final int LOWER_TICKS = 8;
    private static final int WARNING_LEAD_TICKS = 10;
    public static final int TOSS_START = 12, TOSS_RELEASE = 16, TOSS_END = 22;
    public static final float TOSS_TURN = 132F, TOSS_PITCH = -15F;
    private static final Timing FIRST_FORM = new Timing(50, 30, 4, .54, false);
    private static final Timing ARMED_FORM = new Timing(40, 20, 6, .405, true);
    public static final double RANGE = 12;
    public static final double RADIUS = .5;
    public static final double SPEED = 1.75;
    public static final double PULSE_LENGTH = 2.5;
    private static final int COOLDOWN_TICKS = 200;
    private static final double EPSILON = .001;
    private static final double[] PLACEMENT_RADII = {3.65, 2.65};

    public record View(Vec3 origin, Vec3 direction, int openedAt, float limit) {}
    public record Timing(int openTicks, int waveTicks, int waves, double handScale, boolean thrown) {
        public int endTick() {
            return REMOTE_DELAY + (waves - 1) * waveTicks + openTicks + CLOSE_TICKS + LOWER_TICKS;
        }
    }

    public static Timing timing(boolean armed) { return armed ? ARMED_FORM : FIRST_FORM; }

    private record Recipient(Player player, float angle) {}

    private static final class Gate {
        final UUID recipient;
        final Vec3 origin;
        final Vec3 direction;
        final int openedAt;
        final Set<UUID> hit = new HashSet<>();
        double distance;
        boolean stopped;

        Gate(Player player, Vec3 origin, int openedAt) {
            recipient = player.getUUID();
            this.origin = origin;
            direction = player.getBoundingBox().getCenter().subtract(origin).normalize();
            this.openedAt = openedAt;
        }

        View view() { return new View(origin, direction, openedAt, stopped ? (float) distance : (float) RANGE); }
    }

    private final FourEntity owner;
    private final List<Gate> gates = new ArrayList<>();
    private final FourDamage.HitLimit damageHits = new FourDamage.HitLimit();
    private List<Recipient> recipients = List.of();
    private Player target;
    private int elapsed = -1;
    private int cooldown;

    FourPortal(FourEntity owner) { this.owner = owner; }

    boolean ready() { return elapsed < 0 && cooldown == 0; }
    boolean active() { return elapsed >= 0; }

    boolean start(Player player) {
        if (!ready() || !owner.canPursue() || !owner.hasCombatSupport() || !valid(player)
                || (owner.isArmedForm() && (owner.isRailgunBracing() || owner.tridentFrame() != 0
                || owner.thrustFrame() != 0))) return false;
        recipients = owner.level().players().stream().filter(this::valid)
                .map(p -> new Recipient(p, p.getYRot() + (owner.getRandom().nextBoolean() ? 90 : -90)
                        + (owner.getRandom().nextFloat() - .5F) * 28F)).toList();
        target = player;
        elapsed = 0;
        owner.setPortalFrame(1);
        owner.playSound(SoundEvents.AMETHYST_BLOCK_CHIME, .85F, .79F);
        return true;
    }

    void tick() {
        if (cooldown > 0) cooldown = Math.max(0, cooldown - owner.attackCooldownStep());
        if (!active()) return;
        Timing timing = timing(owner.isArmedForm());
        if (!owner.canPursue() || ++elapsed >= timing.endTick()) {
            cancel();
            return;
        }
        if (usesHand(elapsed, timing.thrown()) && (!timing.thrown() || elapsed <= TOSS_START)) {
            if (!valid(target)) target = recipients.stream().map(Recipient::player).filter(this::valid).findFirst().orElse(null);
            if (target != null) faceTarget();
        }
        if (timing.thrown() && elapsed == TOSS_RELEASE) {
            target = null;
            owner.playSound(SoundEvents.AMETHYST_BLOCK_RESONATE, .72F, 1.37F);
        }

        boolean changed = false;
        int sinceFirst = elapsed - REMOTE_DELAY;
        if (sinceFirst >= 0 && sinceFirst < timing.waves() * timing.waveTicks() && sinceFirst % timing.waveTicks() == 0) {
            int wave = sinceFirst / timing.waveTicks();
            for (Recipient recipient : recipients) {
                if (!valid(recipient.player())) continue;
                Vec3 site = findSite(recipient, wave);
                if (site == null) continue;
                gates.add(new Gate(recipient.player(), site, elapsed));
                changed = true;
            }
        }
        boolean release = false;
        for (Gate gate : gates) {
            int age = elapsed - gate.openedAt;
            if (age == timing.openTicks() - WARNING_LEAD_TICKS) {
                owner.playSkillSound(ModSounds.FOUR_PORTAL_WARNING.get(), .72F, gate.origin);
            }
            if (age < timing.openTicks() || gate.stopped) continue;
            release |= age == timing.openTicks();
            advanceLaser(gate);
            changed |= gate.stopped && gate.distance < RANGE - EPSILON;
        }
        if (release) {
            cooldown = COOLDOWN_TICKS;
            owner.playSound(SoundEvents.AMETHYST_BLOCK_CHIME, 1.1F, 1.56F);
        }
        if (changed) owner.setPortalGates(gates.stream().map(Gate::view).toList());
        owner.setPortalFrame(elapsed + 1);
    }

    void cancel() {
        if (!active()) return;
        elapsed = -1;
        target = null;
        recipients = List.of();
        gates.clear();
        damageHits.clear();
        owner.setPortalFrame(0);
        owner.setPortalGates(List.of());
    }

    private boolean valid(Player player) {
        return BossCombat.valid(owner, player, FourDuel.TARGET_RANGE);
    }

    private Vec3 findSite(Recipient recipient, int wave) {
        Player player = recipient.player();
        Vec3 focus = player.getBoundingBox().getCenter();
        Vec3 flank = Vec3.directionFromRotation(0, recipient.angle() + wave * 90F);
        Vec3 fallback = null;
        for (double radius : PLACEMENT_RADII) {
            for (int i = 0; i < 8; i++) {
                Vec3 site = player.position().add(flank.yRot(i * Mth.PI / 4).scale(radius)).add(0, 2.65, 0);
                if (!validSite(site) || gates.stream().anyMatch(g -> g.recipient.equals(player.getUUID())
                        && site.distanceToSqr(g.origin) < 1.1 * 1.1)) continue;
                if (FourRailgunPath.straightEnd(owner, site, focus).distanceToSqr(focus) <= EPSILON * EPSILON) return site;
                if (fallback == null) fallback = site;
            }
        }
        return fallback;
    }

    private boolean validSite(Vec3 site) {
        AABB box = new AABB(site, site).inflate(1.03);
        var level = owner.level();
        BlockPos min = BlockPos.containing(box.minX, box.minY, box.minZ);
        BlockPos max = BlockPos.containing(box.maxX, box.maxY, box.maxZ);
        return !level.isOutsideBuildHeight(min) && !level.isOutsideBuildHeight(max)
                && level.hasChunksAt(min, max) && level.getWorldBorder().isWithinBounds(box) && level.noCollision(owner, box);
    }

    private void advanceLaser(Gate gate) {
        Vec3 from = gate.origin.add(gate.direction.scale(gate.distance));
        double intended = Math.min(SPEED, RANGE - gate.distance);
        Vec3 to = FourRailgunPath.straightEnd(owner, from, from.add(gate.direction.scale(intended)));
        double travel = from.distanceTo(to);
        if (travel > EPSILON) {
            boolean armed = owner.isArmedForm();
            int maxHits = timing(armed).waves();
            for (Player player : owner.level().getEntitiesOfClass(Player.class, new AABB(from, to).inflate(RADIUS),
                    p -> !gate.hit.contains(p.getUUID()) && damageHits.available(p, maxHits)
                            && BossCombat.valid(owner, p, FourDuel.TARGET_RANGE + RANGE + 6))) {
                if (FourRailgunPath.intersects(owner, from, to, player.getBoundingBox(), RADIUS) && gate.hit.add(player.getUUID())
                        && FourArcMark.hurtEnergy(owner, player, owner.damageSources().mobAttack(owner),
                        armed ? FourDamage.ARMED_PORTAL : FourDamage.PORTAL)) {
                    damageHits.record(player);
                }
            }
        }
        gate.distance += travel;
        gate.stopped = travel + EPSILON < intended || gate.distance >= RANGE - EPSILON;
    }

    private void faceTarget() {
        Vec3 toward = target.getBoundingBox().getCenter().subtract(owner.position().add(0, 2.2, 0));
        float yaw = (float) Math.toDegrees(Math.atan2(-toward.x, toward.z));
        float pitch = (float) -Math.toDegrees(Math.atan2(toward.y, toward.horizontalDistance()));
        if (elapsed > 1) {
            yaw = Mth.approachDegrees(owner.portalAimYaw(), yaw, 14);
            pitch = Mth.approachDegrees(owner.portalAimPitch(), pitch, 8);
        }
        owner.setPortalAngles(yaw, pitch);
        if (owner.isRailgunBracing() || owner.soulPalmFrame() > 0 || owner.clawStage() > 0) return;
        owner.setYRot(Mth.approachDegrees(owner.getYRot(), yaw - torsoTurn(elapsed, owner.isArmedForm()), 13));
        owner.setYBodyRot(owner.getYRot());
        owner.setYHeadRot(yaw);
        owner.setXRot(pitch);
    }

    public static boolean usesHand(int elapsed, boolean armed) {
        return elapsed >= 0 && (!armed || elapsed < TOSS_END);
    }

    static float torsoTurn(float elapsed, boolean armed) {
        return 14F * poseStrength(elapsed, timing(armed));
    }

    public static float toss(float elapsed) {
        return smooth((elapsed - TOSS_START) / (TOSS_RELEASE - TOSS_START));
    }

    public static float poseStrength(float elapsed, Timing timing) {
        float lift = Mth.clamp(elapsed / (timing.thrown() ? 9F : 12F), 0, 1);
        float lower = timing.thrown() ? (TOSS_END - elapsed) / (float) (TOSS_END - TOSS_RELEASE)
                : (timing.endTick() - elapsed) / (float) LOWER_TICKS;
        return smooth(lift * Mth.clamp(lower, 0, 1));
    }

    private static float smooth(float value) {
        float t = Mth.clamp(value, 0, 1);
        return t * t * (3 - 2 * t);
    }
}
