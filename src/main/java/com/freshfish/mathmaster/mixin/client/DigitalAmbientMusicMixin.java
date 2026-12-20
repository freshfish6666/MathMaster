package com.freshfish.mathmaster.mixin.client;

import com.freshfish.mathmaster.client.DigitalMusicController;
import com.freshfish.mathmaster.dimension.DigitalDimension;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.sounds.MusicManager;
import net.minecraft.sounds.SoundEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(MusicManager.class)
public abstract class DigitalAmbientMusicMixin {
    @WrapOperation(method = "startPlaying", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/resources/sounds/SimpleSoundInstance;forMusic(Lnet/minecraft/sounds/SoundEvent;)Lnet/minecraft/client/resources/sounds/SimpleSoundInstance;"))
    private SimpleSoundInstance mathmaster$makeDigitalAmbientFadeable(SoundEvent sound,
                                                                     Operation<SimpleSoundInstance> original) {
        var level = Minecraft.getInstance().level;
        if (level != null && DigitalDimension.LEVEL.equals(level.dimension())) {
            return DigitalMusicController.createAmbientVoice(sound);
        }
        return original.call(sound);
    }
}
