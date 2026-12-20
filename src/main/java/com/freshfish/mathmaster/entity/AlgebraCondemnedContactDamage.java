package com.freshfish.mathmaster.entity;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.CommonHooks;

/** Passive body contact, independent of the entrance performance and attack pools. */
public final class AlgebraCondemnedContactDamage {
    static final int INTERVAL = 20;
    static final double HORIZONTAL_SPEED = .55, UPWARD_SPEED = .55;
    private final AlgebraCondemnedEntity boss;
    // Runtime only; expire departed players without adding save or network fields.
    private final Map<UUID, Long> nextHit = new HashMap<>();

    AlgebraCondemnedContactDamage(AlgebraCondemnedEntity boss) { this.boss = boss; }

    void tick() {
        if (!(boss.level() instanceof ServerLevel level) || !boss.isAlive() || boss.isNoAi()) return;
        long now = level.getGameTime();
        nextHit.values().removeIf(time -> time <= now);
        for (Player player : level.getEntitiesOfClass(Player.class, boss.getBoundingBox(),
                p -> p.isAlive() && !p.isCreative() && !p.isSpectator())) {
            if (nextHit.putIfAbsent(player.getUUID(), now + INTERVAL) != null) continue;
            ContactSource source = new ContactSource(boss);
            Vec3 oldMovement = player.getDeltaMovement();
            // A released dive replaces passive contact damage; the same hit/cooldown path runs once.
            float damage = source.charge
                    ? AlgebraCondemnedDamage.charge(level.getDifficulty()) : AlgebraCondemnedDamage.CONTACT;
            if (!player.hurt(source, damage)) continue;
            if (player.isAlive()) launch(player, oldMovement);
            EnchantmentHelper.doPostAttackEffects(level, player, source);
        }
    }

    private void launch(Player player, Vec3 oldMovement) {
        // Body yaw defines forward even when the mask is looking independently up/down.
        double yaw = Math.toRadians(boss.yBodyRot);
        var event = CommonHooks.onLivingKnockBack(player, (float)HORIZONTAL_SPEED,
                Math.sin(yaw), -Math.cos(yaw));
        if (event.isCanceled()) return;
        double resistance = Math.max(0, 1 - player.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE));
        double strength = Math.max(0, event.getStrength()) * resistance;
        if (strength == 0) return;
        Vec3 forward = new Vec3(-event.getRatioX(), 0, -event.getRatioZ()).normalize();
        Vec3 velocity = forward.scale(strength);
        // Replace the impulse, avoiding repeated contact accumulating into enormous launches.
        player.setDeltaMovement(velocity.x, UPWARD_SPEED * strength / HORIZONTAL_SPEED, velocity.z);
        player.hasImpulse = true;
        player.hurtMarked = true;
        if (player instanceof ServerPlayer serverPlayer) {
            // Match Player.attack: send before server travel can damp the impulse, then let
            // the player's client simulate movement without also advancing the server copy.
            serverPlayer.connection.send(new ClientboundSetEntityMotionPacket(player));
            player.hurtMarked = false;
            player.setDeltaMovement(oldMovement);
        }
    }

    public static boolean isCharge(DamageSource source) {
        return source instanceof ContactSource contact && contact.charge;
    }

    private static final class ContactSource extends DamageSource {
        final boolean charge;
        ContactSource(AlgebraCondemnedEntity boss) {
            super(boss.damageSources().mobAttack(boss).typeHolder(), boss);
            charge = boss.chargePhase() == 2;
        }
        @Override public boolean scalesWithDifficulty() { return false; }
        @Override public boolean is(TagKey<DamageType> tag) {
            // Apply one custom launch through the ordinary knockback hook, not two impulses.
            return tag.equals(DamageTypeTags.NO_KNOCKBACK) || super.is(tag);
        }
    }
}
