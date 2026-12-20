package com.freshfish.mathmaster.entity;

import com.freshfish.mathmaster.MathMaster;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** First-form, right-hand close attack and optional whole-body follow-up. */
public final class FourSoulPalm {
    public static final int STRIKE = 30, BLINK = 37, KICK = 44, END = 53;
    public static final double RANGE = 2.5;
    private static final float FOLLOW_UP_CHANCE = .80F;
    private static final int COOLDOWN = 100;
    private static final double KICK_RANGE = 3.5;
    private static final double KICK_HEIGHT = 2;
    private static final double BLINK_HEIGHT = 1.75;
    private static final double[] BLINK_DISTANCES = {1.65, 1.30, 2.10, 2.60};
    private static final float[] BLINK_ANGLES = {0, .35F, -.35F, .72F, -.72F, 1.25F, -1.25F};
    private static final ResourceKey<DamageType> PALM_DAMAGE = ResourceKey.create(Registries.DAMAGE_TYPE,
            ResourceLocation.fromNamespaceAndPath(MathMaster.MODID, "four_soul_palm"));
    private static final ResourceKey<DamageType> KICK_DAMAGE = ResourceKey.create(Registries.DAMAGE_TYPE,
            ResourceLocation.fromNamespaceAndPath(MathMaster.MODID, "four_soul_kick"));

    private final FourEntity owner;
    private ServerPlayer target;
    private int elapsed = -1;
    private int cooldown;
    private float yaw;
    private boolean repeat;
    private boolean followUp;

    FourSoulPalm(FourEntity owner) { this.owner = owner; }

    float weight(Player player) {
        if (!(player instanceof ServerPlayer serverPlayer) || !inReach(player, RANGE)) return 0;
        if (FourSoulLock.controlled(serverPlayer)) return FourSoulLock.canExtend(serverPlayer, owner, STRIKE) ? .14F : 0;
        return cooldown == 0 ? 7F : 0;
    }

    boolean start(Player player) {
        if (elapsed >= 0 || !owner.canStartDuelAction() || weight(player) <= 0) return false;
        target = (ServerPlayer) player;
        repeat = FourSoulLock.controlled(target);
        followUp = false;
        elapsed = 0;
        yaw = headingTo(target);
        face();
        owner.stopForDuelMotion();
        owner.setSoulPalmFrame(1);
        owner.playSound(SoundEvents.AMETHYST_BLOCK_RESONATE, 1.15F, .74F);
        return true;
    }

    boolean tick() {
        if (cooldown > 0) cooldown = Math.max(0, cooldown - owner.attackCooldownStep());
        if (elapsed < 0) return false;
        if (!owner.canDuel() || (elapsed < STRIKE && !owner.hasCombatSupport())) {
            cancel();
            return false;
        }
        ++elapsed;
        owner.setDeltaMovement(0, owner.getDeltaMovement().y, 0);
        if (elapsed < STRIKE - 5 && validTarget(8)) yaw = Mth.approachDegrees(yaw, headingTo(target), 16);
        if (followUp && elapsed > BLINK && elapsed <= KICK && validTarget(5)) {
            yaw = Mth.approachDegrees(yaw, headingTo(target), 16);
        }
        face();
        if (elapsed == STRIKE) strike();
        if (elapsed == BLINK && followUp && !blink()) {
            followUp = false;
            FourSoulLock.allowExtension(target, owner);
        }
        if (elapsed == KICK && followUp) kick();
        if (elapsed >= (followUp ? END : BLINK)) {
            cancel();
            return false;
        }
        owner.setSoulPalmFrame(elapsed + 1);
        return true;
    }

    private void strike() {
        if (!repeat) cooldown = COOLDOWN;
        owner.playSound(SoundEvents.PLAYER_ATTACK_SWEEP, 1.05F, .83F);
        if (!validTarget(5) || !hits(RANGE, .78) || (repeat
                ? !FourSoulLock.canExtend(target, owner, 0) : FourSoulLock.controlled(target))) return;
        var source = owner.damageSources().source(PALM_DAMAGE, owner);
        if (!FourArcMark.palm(owner, target, source, FourDamage.PALM)) return;
        owner.heal(owner.getMaxHealth() * .03F);
        if (!target.isAlive()) return;
        Vec3 outward = direction();
        if (!FourSoulLock.separate(target, owner, outward, repeat)) return;
        push(outward, .11, .045);
        followUp = !repeat && owner.getRandom().nextFloat() < FOLLOW_UP_CHANCE;
        if (!repeat && !followUp) FourSoulLock.allowExtension(target, owner);
    }

    private boolean blink() {
        if (!validTarget(10) || !FourSoulLock.belongsTo(target, owner)) return false;
        Vec3 site = findBlinkSite(Vec3.directionFromRotation(0, target.getYRot()));
        // If the player's front is obstructed, try the side from which the palm landed.
        if (site == null) site = findBlinkSite(direction().scale(-1));
        if (site == null) return false;
        owner.playSound(SoundEvents.ENDERMAN_TELEPORT, .78F, 1.35F);
        owner.teleportTo(site.x, site.y, site.z);
        owner.setDeltaMovement(Vec3.ZERO);
        owner.setOnGround(true);
        owner.resetFallDistance();
        yaw = headingTo(target);
        face();
        owner.playSound(SoundEvents.ENDERMAN_TELEPORT, 1.0F, 1.56F);
        return true;
    }

    private Vec3 findBlinkSite(Vec3 forward) {
        for (double distance : BLINK_DISTANCES) {
            for (float angle : BLINK_ANGLES) {
                Vec3 front = target.position().add(forward.yRot(angle).scale(distance));
                Vec3 site = findLanding(front);
                if (site != null) return site;
            }
        }
        return null;
    }

    private Vec3 findLanding(Vec3 front) {
        var level = owner.level();
        Vec3 top = front.add(0, BLINK_HEIGHT, 0);
        AABB box = owner.getBoundingBox().move(top.subtract(owner.position()));
        double searchDepth = 2 * BLINK_HEIGHT + .10;
        BlockPos min = BlockPos.containing(box.minX, top.y - searchDepth, box.minZ);
        BlockPos max = BlockPos.containing(box.maxX, box.maxY, box.maxZ);
        if (level.isOutsideBuildHeight(min) || level.isOutsideBuildHeight(max)
                || !level.hasChunksAt(min, max) || !level.getWorldBorder().isWithinBounds(box)) return null;
        // Snap to the collision surface. The target's feet may be between block heights after the palm.
        Vec3 drop = Entity.collideBoundingBox(owner, new Vec3(0, -searchDepth, 0), box, level, List.of());
        if (drop.y <= -searchDepth) return null;
        Vec3 site = top.add(drop);
        if (Math.abs(site.y - front.y) > BLINK_HEIGHT || !level.getFluidState(BlockPos.containing(site)).isEmpty()
                || !level.noCollision(owner, box.move(drop))) return null;
        return hasKickPath(site) ? site : null;
    }

    private void kick() {
        owner.playSound(SoundEvents.PLAYER_ATTACK_KNOCKBACK, 1.2F, .71F);
        if (!validTarget(5)) return;
        Vec3 offset = target.position().subtract(owner.position());
        if (offset.horizontalDistanceSqr() <= KICK_RANGE * KICK_RANGE && Math.abs(offset.y) <= KICK_HEIGHT
                && hasKickPath(owner.position())
                && FourDamage.hurt(target, owner.damageSources().source(KICK_DAMAGE, owner), FourDamage.SOUL_KICK)) {
            yaw = headingTo(target);
            face();
            push(direction(), 1.23, .36);
            FourSoulLock.releaseOnKick(target, owner);
        }
    }

    private boolean hasKickPath(Vec3 feet) {
        Vec3 from = feet.add(0, 1.47, 0);
        AABB body = target.getBoundingBox();
        Vec3 center = body.getCenter();
        Vec3 shoulder = center.add(0, body.getYsize() * .25, 0);
        return clearPath(from, center) || clearPath(from, shoulder);
    }

    private boolean clearPath(Vec3 from, Vec3 to) {
        return FourRailgunPath.straightEnd(owner, from, to).distanceToSqr(to) < 1e-5;
    }

    private void push(Vec3 direction, double horizontal, double lift) {
        double scale = 1 - Mth.clamp(target.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE), 0, 1);
        if (scale <= 0) return;
        Vec3 before = target.getDeltaMovement();
        target.setDeltaMovement(before.add(direction.scale(horizontal * scale))
                .with(Direction.Axis.Y, Math.max(before.y, lift * scale)));
        target.hurtMarked = true;
    }

    private boolean hits(double range, double cosine) {
        if (!inReach(target, range) || !owner.hasLineOfSight(target)) return false;
        Vec3 offset = target.position().subtract(owner.position()).multiply(1, 0, 1);
        Vec3 start = owner.position().add(0, 1.47, 0);
        Vec3 end = target.getBoundingBox().getCenter();
        return (offset.lengthSqr() < .01 || offset.normalize().dot(direction()) >= cosine)
                && clearPath(start, end);
    }

    private boolean inReach(Player player, double range) {
        return Math.abs(player.getY() - owner.getY()) <= 1.25
                && player.position().subtract(owner.position()).horizontalDistanceSqr() <= range * range;
    }

    private boolean validTarget(double distance) { return BossCombat.valid(owner, target, distance); }

    private float headingTo(Player player) {
        Vec3 toward = player.position().subtract(owner.position());
        return toward.horizontalDistanceSqr() < .001 ? yaw
                : (float) Math.toDegrees(Math.atan2(-toward.x, toward.z));
    }

    private Vec3 direction() { return Vec3.directionFromRotation(0, yaw); }

    private void face() {
        owner.setYRot(yaw);
        owner.setYBodyRot(yaw);
        owner.setYHeadRot(yaw);
        owner.setXRot(0);
    }

    void cancel() {
        if (elapsed < 0) return;
        elapsed = -1;
        target = null;
        owner.setSoulPalmFrame(0);
    }
}
