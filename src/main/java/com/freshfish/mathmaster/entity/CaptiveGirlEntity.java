package com.freshfish.mathmaster.entity;

import com.freshfish.mathmaster.advancement.ScaffoldWitness;
import com.freshfish.mathmaster.init.ModAttachments;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

/** A persistent, passive scene NPC. Only her gaze has an AI goal. */
public final class CaptiveGirlEntity extends PathfinderMob {
    public CaptiveGirlEntity(EntityType<? extends CaptiveGirlEntity> type, Level level) {
        super(type, level);
        setPersistenceRequired();
        xpReward = 0;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return PathfinderMob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 20D)
                .add(Attributes.ARMOR, 0D)
                .add(Attributes.MOVEMENT_SPEED, 0D);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new LookAtPlayerGoal(this, Player.class, 8F, 1F));
    }

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND || player.isSpectator()) {
            return InteractionResult.PASS;
        }
        if (!level().isClientSide) {
            // The mixed-language plea is intentional; false sends it to chat, not the action bar.
            player.displayClientMessage(Component.literal("Please 救救 me"), false);
            if (player instanceof ServerPlayer serverPlayer) ScaffoldWitness.onConversation(this, serverPlayer);
        }
        return InteractionResult.sidedSuccess(level().isClientSide);
    }

    @Override
    public void die(DamageSource source) {
        boolean wasDead = dead;
        super.die(source);
        // Record only a confirmed native death, after cancellable LivingDeathEvent handling.
        if (!wasDead && dead && !level().isClientSide) {
            ScaffoldWitness.onCaptiveLost(this);
            if (getKillCredit() instanceof ServerPlayer player) player.setData(ModAttachments.KILLED_CAPTIVE_GIRL, true);
        }
    }

    @Override
    public void onRemovedFromLevel() {
        if (getRemovalReason() != null && getRemovalReason().shouldDestroy()) ScaffoldWitness.onCaptiveLost(this);
        super.onRemovedFromLevel();
    }

    @Override
    public boolean removeWhenFarAway(double distanceToClosestPlayer) {
        return false;
    }

    @Override
    public boolean doHurtTarget(Entity target) {
        return false;
    }
}
