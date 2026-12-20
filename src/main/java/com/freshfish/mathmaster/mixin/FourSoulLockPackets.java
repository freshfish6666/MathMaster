package com.freshfish.mathmaster.mixin;

import com.freshfish.mathmaster.dimension.MirrorCurse;
import com.freshfish.mathmaster.entity.CityHuskFinale;
import com.freshfish.mathmaster.entity.FourSoulLock;
import net.minecraft.network.protocol.PacketUtils;
import net.minecraft.network.protocol.game.ServerboundInteractPacket;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket;
import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket;
import net.minecraft.network.protocol.game.ServerboundPlayerCommandPacket;
import net.minecraft.network.protocol.game.ServerboundUseItemOnPacket;
import net.minecraft.network.protocol.game.ServerboundUseItemPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ServerGamePacketListenerImpl.class)
abstract class FourSoulLockPackets {
    @Shadow public ServerPlayer player;
    @Shadow private double firstGoodX;
    @Shadow private double firstGoodY;
    @Shadow private double firstGoodZ;
    @Shadow private boolean clientIsFloating;
    @Shadow public abstract void resetPosition();
    @Shadow public abstract void ackBlockChangesUpTo(int sequence);

    @Inject(method = "tick", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/server/level/ServerPlayer;doTick()V", shift = At.Shift.AFTER))
    private void mathmaster$keepBodyPhysics(CallbackInfo ci) {
        if (FourSoulLock.gripped(player) || MirrorCurse.locked(player) || CityHuskFinale.watching(player)) {
            player.setDeltaMovement(Vec3.ZERO);
            player.resetFallDistance();
            clientIsFloating = false;
            return;
        }
        if (!FourSoulLock.controlled(player)) return;
        player.doCheckFallDamage(player.getX() - firstGoodX, player.getY() - firstGoodY,
                player.getZ() - firstGoodZ, player.onGround());
        resetPosition();
        clientIsFloating = false;
    }

    @Inject(method = "handleMovePlayer", at = @At("HEAD"), cancellable = true)
    private void mathmaster$blockBodyMovement(ServerboundMovePlayerPacket packet, CallbackInfo ci) {
        PacketUtils.ensureRunningOnSameThread(packet, mathmaster$listener(), player.serverLevel());
        // The reflection holds even the viewing direction. A separated soul may still look around.
        if (MirrorCurse.locked(player) || CityHuskFinale.watching(player)) {
            ci.cancel();
            return;
        }
        if (!FourSoulLock.controlled(player)) return;
        float yaw = packet.getYRot(player.getYRot()), pitch = packet.getXRot(player.getXRot());
        if (Float.isFinite(yaw) && Float.isFinite(pitch)) player.absRotateTo(yaw, Math.clamp(pitch, -90, 90));
        ci.cancel();
    }

    @Inject(method = "handleInteract", at = @At("HEAD"), cancellable = true)
    private void mathmaster$blockInteract(ServerboundInteractPacket packet, CallbackInfo ci) {
        PacketUtils.ensureRunningOnSameThread(packet, mathmaster$listener(), player.serverLevel());
        if (mathmaster$cannotAct()) ci.cancel();
    }

    @Inject(method = "handleUseItemOn", at = @At("HEAD"), cancellable = true)
    private void mathmaster$blockUseOn(ServerboundUseItemOnPacket packet, CallbackInfo ci) {
        PacketUtils.ensureRunningOnSameThread(packet, mathmaster$listener(), player.serverLevel());
        if (mathmaster$cannotAct()) {
            ackBlockChangesUpTo(packet.getSequence());
            ci.cancel();
        }
    }

    @Inject(method = "handleUseItem", at = @At("HEAD"), cancellable = true)
    private void mathmaster$blockUse(ServerboundUseItemPacket packet, CallbackInfo ci) {
        PacketUtils.ensureRunningOnSameThread(packet, mathmaster$listener(), player.serverLevel());
        if (mathmaster$cannotAct()) {
            ackBlockChangesUpTo(packet.getSequence());
            ci.cancel();
        }
    }

    @Inject(method = "handlePlayerAction", at = @At("HEAD"), cancellable = true)
    private void mathmaster$blockAction(ServerboundPlayerActionPacket packet, CallbackInfo ci) {
        PacketUtils.ensureRunningOnSameThread(packet, mathmaster$listener(), player.serverLevel());
        if (mathmaster$cannotAct() && packet.getAction() != ServerboundPlayerActionPacket.Action.ABORT_DESTROY_BLOCK) {
            if (packet.getSequence() >= 0) ackBlockChangesUpTo(packet.getSequence());
            ci.cancel();
        }
    }

    @Inject(method = "handlePlayerCommand", at = @At("HEAD"), cancellable = true)
    private void mathmaster$blockCommand(ServerboundPlayerCommandPacket packet, CallbackInfo ci) {
        PacketUtils.ensureRunningOnSameThread(packet, mathmaster$listener(), player.serverLevel());
        if (mathmaster$cannotAct()) ci.cancel();
    }

    @Unique
    private boolean mathmaster$cannotAct() {
        return FourSoulLock.controlled(player) || MirrorCurse.locked(player) || CityHuskFinale.watching(player);
    }

    @Unique
    private ServerGamePacketListenerImpl mathmaster$listener() {
        return (ServerGamePacketListenerImpl) (Object) this;
    }
}
