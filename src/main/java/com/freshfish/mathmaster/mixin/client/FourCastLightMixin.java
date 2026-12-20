package com.freshfish.mathmaster.mixin.client;

import com.freshfish.mathmaster.client.FourCastWeather;
import com.freshfish.mathmaster.client.SteveEclipseAtmosphere;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.DimensionSpecialEffects;
import net.minecraft.client.renderer.LightTexture;
import org.joml.Vector3f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(LightTexture.class)
abstract class FourCastLightMixin {
    @WrapOperation(method = "updateLightTexture", at = @At(value = "INVOKE", target =
            "Lnet/minecraft/client/renderer/DimensionSpecialEffects;adjustLightmapColors(Lnet/minecraft/client/multiplayer/ClientLevel;FFFFIILorg/joml/Vector3f;)V"))
    private void mathmaster$dimAmbientLight(DimensionSpecialEffects effects, ClientLevel level, float partialTick,
                                          float skyDarken, float flicker, float skyLight, int block, int sky,
                                          Vector3f color, Operation<Void> original) {
        original.call(effects, level, partialTick, skyDarken, flicker, skyLight, block, sky, color);
        float amount = FourCastWeather.strength(level, partialTick);
        float eclipse = SteveEclipseAtmosphere.strength(level, partialTick);
        if ((amount <= 0 && eclipse <= 0) || block == 15) return;
        // Keep torches and full-bright attack effects readable, including in the End.
        float blockLight = block / 15F;
        float ambient = 1 - blockLight * blockLight;
        amount *= ambient;
        eclipse *= ambient;
        color.mul((1 - .43F * amount) * (1 - .53F * eclipse),
                (1 - .39F * amount) * (1 - .65F * eclipse),
                (1 - .31F * amount) * (1 - .59F * eclipse));
    }
}
