package com.freshfish.mathmaster.mixin.client;

import com.freshfish.mathmaster.MathMaster;
import com.freshfish.mathmaster.client.CourtClient;
import com.freshfish.mathmaster.client.FourCastWeather;
import com.freshfish.mathmaster.client.SteveEclipseAtmosphere;
import com.freshfish.mathmaster.client.WastelandWeatherEffects;
import com.freshfish.mathmaster.client.ZenithSky;
import com.freshfish.mathmaster.dimension.DigitalDimension;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexBuffer;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LevelRenderer.class)
abstract class WeatherSkyMixin {
    @Shadow private ClientLevel level;
    @Unique private static final ResourceLocation mathmaster$zenithSun =
            ResourceLocation.fromNamespaceAndPath(MathMaster.MODID, "textures/environment/zenith_sun.png");
    @Unique private static final ResourceLocation mathmaster$zenithMoon =
            ResourceLocation.fromNamespaceAndPath(MathMaster.MODID, "textures/environment/zenith_moon_phases.png");

    // Render the portrait before vanilla starts its shared sky buffers and additive passes.
    @Inject(method = "renderSky", at = @At("HEAD"))
    private void mathmaster$mirror(Matrix4f frustum, Matrix4f projection, float partial, Camera camera,
                                   boolean foggy, Runnable skyFog, CallbackInfo ci) {
        ZenithSky.prepareMirror(level, partial);
    }

    // The court mirror still samples vanilla assets. Only the sky's two discs animate.
    @ModifyExpressionValue(method = "renderSky", at = @At(value = "FIELD", opcode = Opcodes.GETSTATIC, target =
            "Lnet/minecraft/client/renderer/LevelRenderer;SUN_LOCATION:Lnet/minecraft/resources/ResourceLocation;"))
    private ResourceLocation mathmaster$sunTexture(ResourceLocation original) {
        return mathmaster$awakenedSky() ? mathmaster$zenithSun : original;
    }

    @ModifyExpressionValue(method = "renderSky", at = @At(value = "FIELD", opcode = Opcodes.GETSTATIC, target =
            "Lnet/minecraft/client/renderer/LevelRenderer;MOON_LOCATION:Lnet/minecraft/resources/ResourceLocation;"))
    private ResourceLocation mathmaster$moonTexture(ResourceLocation original) {
        return mathmaster$awakenedSky() ? mathmaster$zenithMoon : original;
    }

    @Unique
    private boolean mathmaster$awakenedSky() {
        return level != null && level == Minecraft.getInstance().level
                && DigitalDimension.LEVEL.equals(level.dimension()) && CourtClient.skyAwakened();
    }

    // 1.21.1 has one 30F half-size in renderSky, on the solar quad. The moon sets its own 20F.
    @ModifyExpressionValue(method = "renderSky", at = @At(value = "CONSTANT", args = "floatValue=30.0"))
    private float mathmaster$solarWidth(float original) {
        return mathmaster$awakenedSky() ? ZenithSky.width(original) : original;
    }

    // 1.21.1 renderSky issues three MeshData draws in order: sunrise fan, sun, moon.
    @WrapOperation(method = "renderSky", at = @At(value = "INVOKE", ordinal = 1, target =
            "Lcom/mojang/blaze3d/vertex/BufferUploader;drawWithShader(Lcom/mojang/blaze3d/vertex/MeshData;)V"))
    private void mathmaster$solarDisc(MeshData mesh, Operation<Void> original, @Local(argsOnly = true) float partial) {
        if (mathmaster$awakenedSky()) ZenithSky.draw(mesh, original, null, partial);
        else original.call(mesh);
    }

    @WrapOperation(method = "renderSky", at = @At(value = "INVOKE", ordinal = 2, target =
            "Lcom/mojang/blaze3d/vertex/BufferUploader;drawWithShader(Lcom/mojang/blaze3d/vertex/MeshData;)V"))
    private void mathmaster$lunarDisc(MeshData mesh, Operation<Void> original, @Local(argsOnly = true) float partial,
                                      @Local(argsOnly = true, ordinal = 0) Matrix4f view) {
        if (mathmaster$awakenedSky()) ZenithSky.draw(mesh, original, view, partial);
        else original.call(mesh);
    }

    // Stars are drawn after the lunar disc by vanilla, with additive blending.
    @ModifyExpressionValue(method = "renderSky", at = @At(value = "INVOKE", target =
            "Lnet/minecraft/client/multiplayer/ClientLevel;getStarBrightness(F)F"))
    private float mathmaster$moonGlare(float brightness, @Local(argsOnly = true) float partial) {
        return brightness * (1 - .94F * ZenithSky.moonlight(level, partial) - .92F * ZenithSky.eclipse(level, partial));
    }

    @WrapOperation(method = "renderSky", at = @At(value = "INVOKE", target =
            "Lnet/minecraft/client/multiplayer/ClientLevel;getSkyColor(Lnet/minecraft/world/phys/Vec3;F)Lnet/minecraft/world/phys/Vec3;"))
    private Vec3 mathmaster$tintSky(ClientLevel level, Vec3 position, float partialTick, Operation<Vec3> original) {
        Vec3 color = original.call(level, position, partialTick);
        float amount = FourCastWeather.strength(level, partialTick);
        if (amount > 0) {
            double gray = color.x * .30 + color.y * .59 + color.z * .11;
            color = color.lerp(new Vec3(gray * .48, gray * .51, gray * .62), amount);
        }
        Vec3 weatherColor = WastelandWeatherEffects.skyColor(level, color, partialTick);
        weatherColor = ZenithSky.tint(weatherColor, partialTick);
        float dusk = CourtClient.veil(partialTick);
        weatherColor = weatherColor.multiply(1 - .63F*dusk, 1 - .55F*dusk, 1 - .34F*dusk);
        float eclipse = SteveEclipseAtmosphere.strength(level, partialTick);
        return weatherColor.multiply(1 - .67F * eclipse, 1 - .83F * eclipse, 1 - .75F * eclipse);
    }

    @ModifyExpressionValue(method = "renderSky", at = @At(value = "INVOKE", target =
            "Lnet/minecraft/client/multiplayer/ClientLevel;getRainLevel(F)F"))
    private float mathmaster$veilSun(float rain, @Local(argsOnly = true) float partialTick) {
        var level = Minecraft.getInstance().level;
        float cover = Math.max(.72F * FourCastWeather.strength(level, partialTick),
                WastelandWeatherEffects.cloudCover(level, partialTick));
        cover = Math.max(cover, .96F * SteveEclipseAtmosphere.strength(level, partialTick));
        cover = Math.max(cover, CourtClient.veil(partialTick));
        return rain + (1 - rain) * cover;
    }

    @WrapOperation(method = "renderSky", at = @At(value = "INVOKE", target =
            "Lnet/minecraft/client/renderer/LevelRenderer;renderEndSky(Lcom/mojang/blaze3d/vertex/PoseStack;)V"))
    private void mathmaster$tintEndSky(LevelRenderer renderer, PoseStack pose, Operation<Void> original,
                                      @Local(argsOnly = true) float partialTick) {
        var level = Minecraft.getInstance().level;
        float amount = FourCastWeather.strength(level, partialTick);
        float cloudShade = WastelandWeatherEffects.cloudShade(level, partialTick);
        float eclipse = SteveEclipseAtmosphere.strength(level, partialTick);
        if (amount <= 0 && eclipse <= 0 && cloudShade == 1.0F) {
            original.call(renderer, pose);
            return;
        }
        float[] color = RenderSystem.getShaderColor().clone();
        mathmaster$setTint(color, amount, eclipse, cloudShade);
        try {
            original.call(renderer, pose);
        } finally {
            RenderSystem.setShaderColor(color[0], color[1], color[2], color[3]);
        }
    }

    @WrapOperation(method = "renderClouds", at = @At(value = "INVOKE", target =
            "Lcom/mojang/blaze3d/vertex/VertexBuffer;drawWithShader(Lorg/joml/Matrix4f;Lorg/joml/Matrix4f;Lnet/minecraft/client/renderer/ShaderInstance;)V"))
    private void mathmaster$tintClouds(VertexBuffer buffer, Matrix4f modelView, Matrix4f projection,
                                      ShaderInstance shader, Operation<Void> original,
                                      @Local(argsOnly = true) float partialTick) {
        var level = Minecraft.getInstance().level;
        float amount = FourCastWeather.strength(level, partialTick);
        float eclipse = SteveEclipseAtmosphere.strength(level, partialTick);
        float moon = ZenithSky.moonlight(level, partialTick);
        float red = ZenithSky.crimsonLight(level, partialTick);
        if (amount <= 0 && eclipse <= 0 && moon <= 0 && red <= 0) {
            original.call(buffer, modelView, projection, shader);
            return;
        }
        // Apply at draw time so the changing tint does not rebuild the cloud mesh.
        float[] color = RenderSystem.getShaderColor().clone();
        mathmaster$setTint(color, amount, eclipse, 1);
        try {
            if (moon > 0) {
                // At night vanilla bakes (0.10, 0.10, 0.15) into the cloud vertices.
                float[] tint = RenderSystem.getShaderColor();
                RenderSystem.setShaderColor(tint[0] * (1 + 1.9F * moon), tint[1] * (1 + 2.5F * moon),
                        tint[2] * (1 + 2.1F * moon), tint[3]);
            }
            if (red > 0) {
                float[] tint = RenderSystem.getShaderColor();
                RenderSystem.setShaderColor(tint[0]*(1+2.35F*red), tint[1]*(1-.62F*red),
                        tint[2]*(1-.46F*red), tint[3]*(1-.36F*red));
            }
            original.call(buffer, modelView, projection, shader);
        } finally {
            RenderSystem.setShaderColor(color[0], color[1], color[2], color[3]);
        }
    }

    private static void mathmaster$setTint(float[] color, float amount, float eclipse, float cloudShade) {
        RenderSystem.setShaderColor(color[0] * cloudShade * (1 - .55F * amount) * (1 - .65F * eclipse),
                color[1] * cloudShade * (1 - .51F * amount) * (1 - .80F * eclipse),
                color[2] * cloudShade * (1 - .42F * amount) * (1 - .73F * eclipse), color[3]);
    }
}
