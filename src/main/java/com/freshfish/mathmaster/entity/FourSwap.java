package com.freshfish.mathmaster.entity;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/** Phase-two exchange with a clone owned by this Four. */
public final class FourSwap {
    public static final int WINDUP = 6, BURST_TICKS = 16;
    private static final int RECOVERY = 5, COOLDOWN = 200;
    private static final int DEATH_WINDOW = 60;
    private static final double RANGE = 18, MELEE_RANGE = 4.6;
    private final FourEntity owner;
    private FourCloneEntity clone;
    private Player focus;
    private Vec3 origin, destination, deathSite;
    private Player deathFocus;
    private long deathExpires;
    private int remaining, cooldown;

    record Candidate(FourCloneEntity cloneEntity, Player player, boolean provoked) {}

    FourSwap(FourEntity owner) { this.owner = owner; }

    Candidate select(Player target) {
        if (cooldown != 0 || !ready()) return null;
        Candidate best = null;
        double bestScore = Double.NEGATIVE_INFINITY;
        for (FourCloneEntity candidate : owner.level().getEntitiesOfClass(FourCloneEntity.class,
                owner.getBoundingBox().inflate(RANGE), this::eligible)) {
            Player attacker = candidate.recentAttacker();
            boolean provoked = advantageous(candidate, attacker);
            Player player = provoked ? attacker : target;
            if (!provoked && !advantageous(candidate, player)) continue;
            double score = (provoked ? 10 : 0) - candidate.distanceTo(player);
            if (score <= bestScore || !safePair(candidate)) continue;
            best = new Candidate(candidate, player, provoked);
            bestScore = score;
        }
        return best;
    }

    boolean start(Candidate candidate) {
        if (candidate == null || cooldown != 0 || !ready()) return false;
        clone = candidate.cloneEntity();
        focus = candidate.player();
        origin = owner.position();
        destination = clone.position();
        remaining = WINDUP;
        owner.showSwapSites(origin, destination, false);
        owner.playSound(SoundEvents.AMETHYST_BLOCK_CHIME, .9F, 1.25F);
        return true;
    }

    boolean tick() {
        if (cooldown > 0) cooldown--;
        if (remaining == 0) return false;
        owner.setDeltaMovement(Vec3.ZERO);
        if (clone == null) return --remaining > 0;
        if (!clone.isAlive() || clone.isRemoved() || clone.level() != owner.level()) {
            cancel();
            if (deathSite == null || owner.level().getGameTime() >= deathExpires) cooldown = 40;
            return false;
        }
        if (--remaining > 0) return true;
        // Hit reactions can displace both bodies. Commit at the positions marked by the two warning rings.
        if (!owner.isAlive() || !owner.isArmedForm() || owner.isChangingForm()
                || !(owner.level() instanceof ServerLevel)
                || !safeLanding(owner, clone, destination, false) || !safeLanding(clone, owner, origin, false)) {
            cancel();
            cooldown = 40;
            return false;
        }
        move(owner, destination);
        move(clone, origin);
        clone.setTarget(focus);
        finish(origin, destination);
        return true;
    }

    void onCloneDeath(FourCloneEntity dead, Player attacker) {
        if (cooldown != 0 || !owner.isArmedForm() || !owner.isAlive() || !dead.belongsTo(owner)
                || owner.distanceToSqr(dead) > RANGE * RANGE || owner.getRandom().nextFloat() >= .35F) return;
        deathSite = dead.position();
        deathFocus = attacker;
        deathExpires = owner.level().getGameTime() + DEATH_WINDOW;
    }

    boolean tryDeathJump(Player fallback) {
        if (deathSite == null) return false;
        if (owner.level().getGameTime() >= deathExpires) {
            clearDeathSite();
            return false;
        }
        if (cooldown != 0 || remaining != 0 || !ready()) return false;
        Player player = BossCombat.valid(owner, deathFocus, FourDuel.TARGET_RANGE) ? deathFocus : fallback;
        Vec3 site = deathSite;
        clearDeathSite();
        if (!BossCombat.valid(owner, player, FourDuel.TARGET_RANGE) || owner.distanceToSqr(site) > RANGE * RANGE
                || !safeLanding(owner, null, site, false)) return false;
        Vec3 from = owner.position();
        focus = player;
        move(owner, site);
        finish(from, site);
        return true;
    }

    private void clearDeathSite() {
        deathSite = null;
        deathFocus = null;
    }

    private void finish(Vec3 from, Vec3 to) {
        if (BossCombat.valid(owner, focus, FourDuel.TARGET_RANGE)) {
            Vec3 forward = focus.position().subtract(to);
            float yaw = (float) Math.toDegrees(Math.atan2(-forward.x, forward.z));
            owner.setYRot(yaw);
            owner.setYBodyRot(yaw);
            owner.setYHeadRot(yaw);
        }
        owner.showSwapSites(from, to, true);
        var level = (ServerLevel) owner.level();
        level.playSound(null, from.x, from.y, from.z, SoundEvents.ENDERMAN_TELEPORT, owner.getSoundSource(), .9F, 1.25F);
        level.playSound(null, to.x, to.y, to.z, SoundEvents.ENDERMAN_TELEPORT, owner.getSoundSource(), .9F, 1.42F);
        clone = null;
        origin = destination = null;
        remaining = RECOVERY;
        cooldown = COOLDOWN;
    }

    Player takeFollowUp() {
        if (remaining != 0) return null;
        Player player = focus;
        focus = null;
        return player;
    }

    void cancel() {
        if (clone != null) owner.clearSwapSites();
        clone = null;
        origin = destination = null;
        focus = null;
        remaining = 0;
    }

    private boolean ready() {
        return owner.isArmedForm() && owner.canPursue() && owner.hasCombatSupport() && !owner.isVehicle()
                && owner.level() instanceof ServerLevel
                && !owner.isPortalHandBusy() && !owner.isRailgunBracing();
    }

    private boolean eligible(FourCloneEntity candidate) {
        double distance = owner.distanceToSqr(candidate);
        return candidate.belongsTo(owner) && candidate.isAlive() && !candidate.isRemoved() && candidate.onGround()
                && !candidate.isPassenger() && !candidate.isVehicle() && !candidate.isLeashed()
                && distance >= 4 && distance <= RANGE * RANGE;
    }

    private boolean advantageous(FourCloneEntity candidate, Player player) {
        return BossCombat.valid(owner, player, FourDuel.TARGET_RANGE)
                && candidate.distanceToSqr(player) <= MELEE_RANGE * MELEE_RANGE
                && owner.distanceTo(player) > candidate.distanceTo(player) + 1.25
                && candidate.hasLineOfSight(player);
    }

    private boolean safePair(FourCloneEntity candidate) {
        return safeLanding(owner, candidate, candidate.position(), true) && safeLanding(candidate, owner, owner.position(), true);
    }

    private boolean safeLanding(Mob mob, Mob partner, Vec3 at, boolean avoidOccupants) {
        var level = owner.level();
        var box = mob.getBoundingBox().move(at.subtract(mob.position()));
        var feet = box.move(0, -.10, 0);
        if (feet.minY < level.getMinBuildHeight() || box.maxY > level.getMaxBuildHeight()
                || !level.hasChunksAt(BlockPos.containing(feet.minX, feet.minY, feet.minZ),
                        BlockPos.containing(box.maxX, box.maxY, box.maxZ))
                || !level.getWorldBorder().isWithinBounds(box) || level.containsAnyLiquid(box)
                || level.getBlockCollisions(mob, box).iterator().hasNext()
                || !level.getBlockCollisions(mob, feet).iterator().hasNext()) return false;
        return !avoidOccupants || level.getEntities(mob, box.deflate(.001),
                entity -> entity != partner && entity.isAlive() && !entity.isSpectator() && entity.isPickable()).isEmpty();
    }

    private static void move(Mob mob, Vec3 to) {
        mob.getNavigation().stop();
        mob.teleportTo(to.x, to.y, to.z);
        mob.setDeltaMovement(Vec3.ZERO);
        mob.resetFallDistance();
        mob.setOnGround(true);
    }
}
