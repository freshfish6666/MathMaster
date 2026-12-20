package com.freshfish.mathmaster.mixin.client;
import com.freshfish.mathmaster.client.ZenosDreamMusicController;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ReceivingLevelScreen;
import net.minecraft.client.multiplayer.ClientLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import net.minecraft.client.sounds.SoundManager;
@Mixin(Minecraft.class)
public abstract class DreamMusicTransferMixin {
    @WrapMethod(method="setLevel")
    private void mathmaster$finishMusic(ClientLevel level,ReceivingLevelScreen.Reason reason,Operation<Void> original) {
        ZenosDreamMusicController.switchingLevel(()->original.call(level,reason));
    }
    @WrapOperation(method="updateScreenAndTick",at=@At(value="INVOKE",target="Lnet/minecraft/client/sounds/SoundManager;stop()V"))
    private void mathmaster$levelStop(SoundManager manager,Operation<Void> original) {
        ZenosDreamMusicController.stoppingLevelSounds(()->original.call(manager));
    }
}
