package com.freshfish.mathmaster.mixin;

import com.freshfish.mathmaster.axiom.GeodesicSkill;
import com.freshfish.mathmaster.event.PhotoAbility;
import com.freshfish.mathmaster.network.PhotoActionPayload;
import net.minecraft.network.protocol.PacketUtils;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ServerGamePacketListenerImpl.class)
abstract class GeodesicMovementPacketMixin {
    @Shadow public ServerPlayer player;
    @Shadow private boolean clientIsFloating;
    @Shadow private Vec3 awaitingPositionFromClient;

    @Inject(method = "tick", at = @At("HEAD"))
    private void mathmaster$beforePlayerSimulation(CallbackInfo callback) {
        // PlayerTickEvent.Post still sees the temporary doTick() movement. Check ground here,
        // before vanilla simulates a second rise or an early landing and restores the packet position.
        PhotoAbility.tick(this.player);
        if (GeodesicSkill.isFlying(this.player)) {
            // Exempt only the authorized skill from vanilla's floating kick, without granting mayfly.
            this.clientIsFloating = false;
            this.player.resetFallDistance();
        }
    }

    @Inject(method = "handleMovePlayer", at = @At("HEAD"), cancellable = true)
    private void mathmaster$validateGeodesic(ServerboundMovePlayerPacket packet, CallbackInfo callback) {
        PacketUtils.ensureRunningOnSameThread(packet, (ServerGamePacketListenerImpl) (Object) this,
                this.player.serverLevel());
        if (this.awaitingPositionFromClient == null && packet.hasPosition() && PhotoAbility.dashing(this.player)
                && !PhotoAbility.validateDash(this.player, new Vec3(
                        packet.getX(this.player.getX()), packet.getY(this.player.getY()), packet.getZ(this.player.getZ())))) {
            PhotoActionPayload.correct(this.player, true);
            callback.cancel();
            return;
        }
        if (!GeodesicSkill.isFlying(this.player)) return;
        this.player.resetFallDistance();
        if (this.awaitingPositionFromClient == null && packet.hasPosition()
                && !GeodesicSkill.validateMovement(this.player, new Vec3(
                        packet.getX(this.player.getX()), packet.getY(this.player.getY()), packet.getZ(this.player.getZ())))) {
            callback.cancel();
        }
    }

    @Inject(method = "handleMovePlayer", at = @At("RETURN"))
    private void mathmaster$observePhotoJump(ServerboundMovePlayerPacket packet, CallbackInfo callback) {
        if (packet.hasPosition() && this.awaitingPositionFromClient == null) PhotoAbility.moved(this.player);
    }
}
