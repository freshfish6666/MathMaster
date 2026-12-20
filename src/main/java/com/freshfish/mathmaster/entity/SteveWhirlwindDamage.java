package com.freshfish.mathmaster.entity;

import com.freshfish.mathmaster.mixin.HarmonicHurtAccess;
import java.util.List;
import net.minecraft.network.protocol.game.ClientboundSetEntityDataPacket;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.Entity;

public final class SteveWhirlwindDamage extends DamageSource {
    SteveWhirlwindDamage(SteveEntity steve) {
        super(steve.damageSources().mobAttack(steve).typeHolder(), null, steve, steve.position());
    }

    @Override
    public boolean is(TagKey<DamageType> tag) {
        return tag.equals(DamageTypeTags.BYPASSES_COOLDOWN) || tag.equals(DamageTypeTags.NO_KNOCKBACK)
                || tag.equals(DamageTypeTags.NO_IMPACT) || super.is(tag);
    }

    @Override
    public float getFoodExhaustion() {
        return .012F;
    }

    public boolean showBlockCue(Entity target) {
        return getEntity() instanceof SteveEntity steve && steve.swordCounter().showWindBlockCue(target.getUUID());
    }

    static void syncHealthWithoutAnotherImpact(ServerPlayer player) {
        // LocalPlayer.hurtTo shakes the camera if the vanilla health packet carries a new loss.
        // Sync only health before that packet so the regular food/health sync can still run.
        var health = SynchedEntityData.DataValue.create(HarmonicHurtAccess.mathmaster$getHealthData(), player.getHealth());
        player.connection.send(new ClientboundSetEntityDataPacket(player.getId(), List.of(health)));
    }

    boolean hurtPlayer(ServerPlayer player, float amount) {
        var cooldown = (HarmonicHurtAccess) (Object) player;
        float lastHurt = cooldown.mathmaster$getLastHurt();
        int invulnerableTime = player.invulnerableTime;
        int hurtTime = player.hurtTime;
        int hurtDuration = player.hurtDuration;
        try {
            return player.hurt(this, amount);
        } finally {
            // The wind ticks independently of the player's ordinary hit cooldown and hurt animation.
            cooldown.mathmaster$setLastHurt(lastHurt);
            player.invulnerableTime = invulnerableTime;
            player.hurtTime = hurtTime;
            player.hurtDuration = hurtDuration;
        }
    }
}
