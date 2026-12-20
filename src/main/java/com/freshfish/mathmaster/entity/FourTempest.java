package com.freshfish.mathmaster.entity;

import com.freshfish.mathmaster.advancement.MathAdvancements;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** The armed aerial ultimate. Ground strikes and the four lasers share one timeline. */
public final class FourTempest {
    public static final int STOMP = 1, RISE = 2, CHARGE = 3, LIVE = 4, FALL = 5, REST = 6;
    public static final int PLANT = 9, CHARGE_TICKS = 30, LIVE_TICKS = 100, WARNING = 14;
    public static final int FLASH = 5, STRIDE = 128;
    public static final double HEIGHT = 6.5, RANGE = 16, CLOUD_HEIGHT = 11.6;
    public static final double STRIKE_RADIUS = .84, LASER_RADIUS = .48;
    public static final int LASERS = 4;
    // Offset of the trident tip in FourRig's full raised pose, including the model's ground offset.
    private static final Vec3 RAISED_TIP = new Vec3(-.634275, 3.740239, .116237);
    private static final int CONTRACT_END = 47, EXPAND_START = 53;
    private static final int WAVE_INTERVAL = 10, REST_TICKS = 30, COOLDOWN = 1100;
    private static final int FIRST_WARNING = CHARGE_TICKS - WARNING;
    private static final int LAST_WARNING = FIRST_WARNING + LIVE_TICKS - WAVE_INTERVAL;
    private static final double GROUND_DEPTH = 4;

    public record Batch(int strikeAt, List<Vec3> sites) {}

    private final FourEntity owner;
    private final List<Batch> batches = new ArrayList<>(3);
    private final Set<UUID> beamsIn = new HashSet<>(), beamsOut = new HashSet<>();
    private final FourDamage.HitLimit lightningHits = new FourDamage.HitLimit();
    private final Set<UUID> marked = new HashSet<>();
    private final Set<ServerPlayer> walkers = new HashSet<>();
    private int stage, frame, cooldown = 240;
    private Vec3 center = Vec3.ZERO;
    private float heading;

    FourTempest(FourEntity owner) { this.owner = owner; }

    float weight(Player target) {
        return cooldown == 0 && stage == 0 && owner.isArmedForm() && owner.canPursue() && owner.hasCombatSupport()
                && !owner.isRailgunBracing() && !owner.isPortalHandBusy() && owner.thrustFrame() == 0
                && owner.tridentFrame() == 0 && BossCombat.valid(owner, target, 16) ? 1.1F : 0;
    }

    boolean start(Player target) {
        if (weight(target) == 0 || !owner.hasLineOfSight(target) || !clearAbove(CLOUD_HEIGHT + 1.5)) return false;
        center = owner.position();
        Vec3 aim = target.position().subtract(center);
        heading = (float) Math.toDegrees(Math.atan2(-aim.x, aim.z));
        lightningHits.clear();
        cooldown = COOLDOWN;
        owner.setTempestCenter(center, heading);
        enter(STOMP);
        owner.playSound(SoundEvents.WARDEN_HEARTBEAT, 1.05F, .68F);
        return true;
    }

    boolean tick() {
        if (owner.isArmedForm() && cooldown > 0) cooldown--;
        if (stage == 0) return false;
        if (!owner.isAlive() || !owner.isArmedForm() || owner.isChangingForm() || owner.isNoAi()) {
            cancel();
            return false;
        }
        if (stage <= LIVE && !owner.canPursue()) {
            descend();
            return true;
        }
        frame++;
        if (stage <= LIVE) {
            owner.setYRot(heading);
            owner.setYBodyRot(heading);
            owner.setYHeadRot(heading);
        }
        switch (stage) {
            case STOMP -> {
                hold();
                if (frame >= PLANT) {
                    if (!owner.hasCombatSupport() || !clearAbove(CLOUD_HEIGHT + 1.5)) {
                        cancel();
                        return false;
                    }
                    // An accepted hit during the windup can move the takeoff point.
                    center = owner.position();
                    owner.setTempestCenter(center, heading);
                    enter(RISE);
                    owner.playSound(SoundEvents.WARDEN_ATTACK_IMPACT, 1.45F, .64F);
                    lift();
                }
            }
            case RISE -> lift();
            case CHARGE -> {
                hover();
                if (frame >= CHARGE_TICKS) {
                    enter(LIVE);
                    owner.playSound(SoundEvents.TRIDENT_THUNDER.value(), 1.35F, .71F);
                    attack(CHARGE_TICKS);
                } else attack(frame);
            }
            case LIVE -> {
                hover();
                if (frame >= LIVE_TICKS) descend();
                else attack(CHARGE_TICKS + frame);
            }
            case FALL -> {
                hold();
                if (owner.finishDescent(center.y)) {
                    owner.playSound(SoundEvents.GENERIC_SMALL_FALL, 1.05F, .64F);
                    enter(REST);
                }
            }
            case REST -> {
                hold();
                if (frame >= REST_TICKS) {
                    cancel();
                    return false;
                }
            }
            default -> { }
        }
        publish();
        return true;
    }

    private void lift() {
        double left = center.y + HEIGHT - owner.getY();
        if (left <= .06) {
            enter(CHARGE);
            hover();
        } else if (clearAbove(Math.min(1.03, left))) {
            owner.setDeltaMovement(0, Math.min(1.03, left), 0);
            owner.hasImpulse = true;
        } else descend();
    }

    private void hold() { owner.setDeltaMovement(0, owner.getDeltaMovement().y, 0); }

    private void hover() {
        owner.setDeltaMovement(Vec3.ZERO);
        owner.fallDistance = 0;
    }

    private boolean clearAbove(double height) {
        var box = owner.getBoundingBox().expandTowards(0, height, 0);
        return box.maxY < owner.level().getMaxBuildHeight()
                && owner.level().hasChunksAt(BlockPos.containing(box.minX, box.minY, box.minZ),
                        BlockPos.containing(box.maxX, box.maxY, box.maxZ))
                && owner.level().noCollision(owner, box);
    }

    private void attack(int age) {
        // Two warnings precede the first damaging frame. Enroll once, before that frame's strike.
        if (age == CHARGE_TICKS && owner.hallChallenge().challenged()) {
            for (Player player : players()) {
                if (player instanceof ServerPlayer entrant && underCloud(entrant)) walkers.add(entrant);
            }
        }
        boolean changed = batches.removeIf(batch -> age >= batch.strikeAt() + FLASH);
        if (age >= FIRST_WARNING && age <= LAST_WARNING && (age - FIRST_WARNING) % WAVE_INTERVAL == 0) {
            batches.add(new Batch(age + WARNING, chooseSites()));
            changed = true;
        }
        for (int i = 0; i < batches.size(); i++) {
            Batch batch = batches.get(i);
            if (batch.strikeAt() != age) continue;
            List<Vec3> strikes = batch.sites().stream().filter(site -> {
                Vec3 ground = groundAt(site.x, site.z);
                return ground != null && ground.distanceToSqr(site) < .01;
            }).toList();
            batches.set(i, new Batch(age, strikes));
            changed = true;
            strike(strikes);
        }
        if (changed) owner.setTempestBatches(batches);
        if (age < CHARGE_TICKS) return;
        hitLasers(age - CHARGE_TICKS);
        walkers.removeIf(player -> !underCloud(player) || !BossCombat.valid(owner, player, 21));
        if (age == CHARGE_TICKS + LIVE_TICKS - 1 && owner.canPursue()) {
            for (ServerPlayer player : walkers) {
                if (marked.contains(player.getUUID())) MathAdvancements.award(player, "end/storm");
            }
        }
    }

    private boolean underCloud(Player player) {
        Vec3 delta = player.position().subtract(center);
        return delta.horizontalDistanceSqr() <= RANGE * RANGE && delta.y > -GROUND_DEPTH && delta.y < CLOUD_HEIGHT;
    }

    private boolean tempestHit(Player player, float damage) {
        float health = player.getHealth(), absorption = player.getAbsorptionAmount();
        boolean hit = FourDamage.melee(owner, player, damage);
        if (player.getHealth() < health || player.getAbsorptionAmount() < absorption) walkers.remove(player);
        return hit;
    }

    private List<Vec3> chooseSites() {
        var random = owner.getRandom();
        int count = 8 + random.nextInt(5);
        List<Vec3> sites = new ArrayList<>(count);
        for (Player player : players()) {
            if (player.position().subtract(center).horizontalDistanceSqr() > RANGE * RANGE) continue;
            Vec3 site = groundAt(player.getX(), player.getZ());
            if (site != null && site.y <= player.getY() + .15) {
                sites.add(site);
                if (underCloud(player)) marked.add(player.getUUID());
            }
        }
        int total = count + sites.size();
        for (int attempt = 0; attempt < count * 24 && sites.size() < total; attempt++) {
            double angle = random.nextDouble() * Math.TAU;
            double radius = Math.sqrt(random.nextDouble()) * (RANGE - .35);
            double x = center.x + radius * Math.cos(angle), z = center.z + radius * Math.sin(angle);
            Vec3 site = groundAt(x, z);
            if (site != null && sites.stream().noneMatch(other -> other.distanceToSqr(site) < 2.15 * 2.15)) {
                sites.add(site);
            }
        }
        return sites;
    }

    private Vec3 groundAt(double x, double z) {
        Vec3 start = new Vec3(x, center.y + CLOUD_HEIGHT, z);
        Vec3 end = new Vec3(x, center.y - GROUND_DEPTH, z);
        if (!owner.level().hasChunkAt(BlockPos.containing(end)) || !owner.level().getWorldBorder().isWithinBounds(BlockPos.containing(start))) return null;
        Vec3 hit = FourRailgunPath.straightEnd(owner, start, end);
        if (hit.y <= end.y + .001 || hit.y > center.y + 5) return null;
        return hit.add(0, .025, 0);
    }

    private void strike(List<Vec3> sites) {
        if (sites.isEmpty()) return;
        owner.level().playSound(null, center.x, center.y + HEIGHT, center.z, SoundEvents.LIGHTNING_BOLT_IMPACT,
                owner.getSoundSource(), .95F, .83F + owner.getRandom().nextFloat() * .35F);
        for (Player player : players()) {
            if (!lightningHits.available(player, FourDamage.TEMPEST_STRIKES)) continue;
            var box = player.getBoundingBox();
            for (Vec3 site : sites) {
                if (FourRailgunPath.intersects(owner, site, site.add(0, CLOUD_HEIGHT + center.y - site.y, 0), box, STRIKE_RADIUS)) {
                    if (tempestHit(player, FourDamage.TEMPEST_LIGHTNING)) lightningHits.record(player);
                    break;
                }
            }
        }
    }

    private void hitLasers(int time) {
        var hit = time < EXPAND_START ? beamsIn : beamsOut;
        var candidates = players();
        if (candidates.isEmpty()) return;
        Vec3 tip = laserOrigin(owner.position(), heading);
        for (int i = 0; i < LASERS; i++) {
            Vec3 end = laserEnd(owner, tip, center.y, heading, time, i);
            AABB corridor = new AABB(tip, end).inflate(LASER_RADIUS);
            for (Player player : candidates) {
                if (hit.contains(player.getUUID()) || !corridor.intersects(player.getBoundingBox())) continue;
                if (FourRailgunPath.intersects(owner, tip, end, player.getBoundingBox(), LASER_RADIUS)) {
                    hit.add(player.getUUID());
                    tempestHit(player, FourDamage.TEMPEST_BEAM);
                }
            }
        }
    }

    private List<Player> players() {
        return owner.level().getEntitiesOfClass(Player.class, new AABB(center, center).inflate(RANGE + 1, CLOUD_HEIGHT, RANGE + 1),
                player -> BossCombat.valid(owner, player, 21));
    }

    public static double laserRadius(float time) {
        return 11 - 8 * FourTrident.ease(time, 0, CONTRACT_END)
                + 8 * FourTrident.ease(time, EXPAND_START, LIVE_TICKS - 1);
    }

    static Vec3 laserOrigin(Vec3 feet, float yaw) {
        return feet.add(RAISED_TIP.yRot(-yaw * Mth.DEG_TO_RAD));
    }

    public static Vec3 laserFoot(Vec3 tip, double ground, float yaw, float time, int ray) {
        float angle = yaw + 90 * ray + 1.65F * time;
        return new Vec3(tip.x, ground, tip.z).add(Vec3.directionFromRotation(0, angle).scale(laserRadius(time)));
    }

    public static Vec3 laserEnd(FourEntity caster, Vec3 tip, double ground, float yaw, float time, int ray) {
        Vec3 foot = laserFoot(tip, ground, yaw, time, ray);
        // Continue along the same line when the terrain sits below the takeoff plane.
        double extension = Math.max(.01, tip.y - ground);
        return FourRailgunPath.straightEnd(caster, tip, foot.add(foot.subtract(tip).scale(4 / extension)));
    }

    private void descend() {
        clearAttacks();
        owner.setDeltaMovement(0, Math.min(0, owner.getDeltaMovement().y), 0);
        enter(FALL);
    }

    void cancel() {
        if (stage == 0) return;
        clearAttacks();
        enter(0);
    }

    private void clearAttacks() {
        batches.clear();
        beamsIn.clear();
        beamsOut.clear();
        walkers.clear();
        marked.clear();
        owner.setTempestBatches(batches);
    }

    private void enter(int next) { stage = next; frame = 0; publish(); }

    private void publish() { owner.setTempestFrame(stage * STRIDE + frame); }
}
