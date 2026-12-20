package com.freshfish.mathmaster.entity;

import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/** A short frontal guard, followed by a counter on the attacker who broke it. */
public final class FourParry {
    public static final int GUARD = 1, COUNTER = 2, LINK = 3, STRIDE = 64;
    public static final int READY = 5, CLOSE = 19, EMPTY_END = 29;
    public static final int FIRST = 8, SECOND = 19, FINISHER = 30, LINK_TICKS = 8;
    private static final double FRONT = Math.cos(Math.toRadians(55));
    private static final DustParticleOptions BLOOD = new DustParticleOptions(new Vector3f(.72F, .022F, .055F), .83F);
    private final FourEntity owner;
    private int stage, frame, cooldown;
    private ServerPlayer victim, followUp;
    private Vec3 anchor;

    FourParry(FourEntity owner) { this.owner = owner; }

    float weight(Player player) {
        return stage == 0 && cooldown == 0 && owner.isArmedForm() && owner.canPursue() && owner.hasCombatSupport()
                && !owner.isPortalHandBusy() && !owner.isRailgunBracing()
                && BossCombat.valid(owner, player, 4.6) ? 4.3F : 0;
    }

    boolean start(Player player) {
        if (weight(player) == 0 || !owner.hasLineOfSight(player)) return false;
        face(player);
        enter(GUARD);
        cooldown = 240;
        owner.playSound(SoundEvents.ARMOR_EQUIP_IRON.value(), .82F, .86F);
        return true;
    }

    boolean block(DamageSource source) {
        if (stage != GUARD || frame < READY || frame >= CLOSE || !owner.canPursue() || !owner.hasCombatSupport()
                || !source.is(DamageTypes.PLAYER_ATTACK)
                || !(source.getDirectEntity() instanceof ServerPlayer player)
                || source.getEntity() != player || !BossCombat.valid(owner, player, 5)
                || !owner.hasLineOfSight(player)) return false;
        Vec3 delta = player.position().subtract(owner.position());
        Vec3 from = new Vec3(delta.x, 0, delta.z).normalize();
        if (Vec3.directionFromRotation(0, owner.getYRot()).dot(from) < FRONT || !FourSoulLock.stagger(player, owner)) {
            return false;
        }
        victim = player;
        anchor = player.position();
        victim.setDeltaMovement(Vec3.ZERO);
        FourSoulLock.syncGrip(victim, owner, false);
        face(victim);
        enter(COUNTER);
        owner.playSound(SoundEvents.SHIELD_BLOCK, 1.25F, .82F);
        owner.playSound(SoundEvents.ANVIL_LAND, .48F, 1.45F);
        return true;
    }

    boolean tick() {
        if (cooldown > 0) cooldown--;
        if (stage == 0) return false;
        if (!owner.canPursue() || !owner.isArmedForm()) {
            cancel();
            return false;
        }
        frame++;
        owner.setDeltaMovement(0, owner.getDeltaMovement().y, 0);
        if (stage == GUARD) {
            if (frame >= EMPTY_END) {
                cancel();
                return false;
            }
        } else if (stage == COUNTER) {
            if (!BossCombat.valid(owner, victim, 8) || !FourSoulLock.gripped(victim)
                    || victim.position().distanceToSqr(anchor) > 2.25) {
                cancel();
                return false;
            }
            victim.setPos(anchor);
            face(victim);
            if (frame == FINISHER) {
                finish();
            } else {
                if (frame == FIRST || frame == SECOND) strike(false);
                victim.setDeltaMovement(Vec3.ZERO);
                if (frame % 5 == 0) FourSoulLock.syncGrip(victim, owner, false);
            }
        } else if (frame >= LINK_TICKS) {
            enter(0);
            return false;
        }
        publish();
        return true;
    }

    ServerPlayer takeFollowUp() {
        if (stage != 0) return null;
        ServerPlayer player = followUp;
        followUp = null;
        return player;
    }

    private void finish() {
        boolean hit = strike(true);
        Vec3 away = Vec3.directionFromRotation(0, owner.getYRot());
        double strength = .96 * (1 - victim.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE));
        Vec3 kick = hit ? away.scale(strength).add(0, .29 * strength, 0) : Vec3.ZERO;
        FourSoulLock.releaseGrip(victim, owner, kick);
        followUp = hit ? victim : null;
        victim = null;
        enter(LINK);
    }

    private boolean strike(boolean heavy) {
        owner.playSound(heavy ? SoundEvents.TRIDENT_RIPTIDE_3.value() : SoundEvents.PLAYER_ATTACK_SWEEP,
                heavy ? 1.1F : .73F, heavy ? .77F : 1.18F);
        if (!BossCombat.valid(owner, victim, 5.3) || !owner.hasLineOfSight(victim)) return false;
        boolean hit = heavy ? FourArcMark.parryFinisher(owner, victim, FourDamage.PARRY_LAST)
                : FourDamage.melee(owner, victim, frame == FIRST ? FourDamage.PARRY_FIRST : FourDamage.PARRY_SECOND);
        if (hit) {
            owner.heal(owner.getMaxHealth() * .01F);
            Vec3 chest = victim.getBoundingBox().getCenter().add(0, .23, 0);
            Vec3 front = Vec3.directionFromRotation(0, owner.getYRot());
            Vec3 spray = chest.subtract(front.scale(.22));
            ((ServerLevel) owner.level()).sendParticles(BLOOD, spray.x, spray.y, spray.z, heavy ? 18 : 11,
                    .29, .21, .29, heavy ? .22 : .14);
        }
        return hit;
    }

    void cancel() {
        if (victim != null) FourSoulLock.releaseGrip(victim, owner, Vec3.ZERO);
        victim = followUp = null;
        if (stage != 0) enter(0);
    }

    private void face(Player player) {
        Vec3 toward = player.position().subtract(owner.position());
        float yaw = (float) Math.toDegrees(Math.atan2(-toward.x, toward.z));
        owner.setYRot(yaw);
        owner.setYBodyRot(yaw);
        owner.setYHeadRot(yaw);
    }

    private void enter(int next) {
        stage = next;
        frame = 0;
        publish();
    }

    private void publish() { owner.setParryFrame(stage * STRIDE + frame); }
}
