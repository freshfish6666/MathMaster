package com.freshfish.mathmaster.client;

import com.freshfish.mathmaster.dimension.DigitalWastelandWeather;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.level.levelgen.Heightmap;

final class WastelandRainRenderer {
    private static final ResourceLocation RAIN_TEXTURE = ResourceLocation.withDefaultNamespace("textures/environment/rain.png");

    private WastelandRainRenderer() {}

    static void render(ClientLevel level, int ticks, float partialTick, LightTexture lightTexture,
                       double cameraX, double cameraY, double cameraZ) {
        float amount = WastelandWeatherEffects.bloodRain(level, partialTick);
        var center = BlockPos.containing(cameraX, cameraY, cameraZ);
        if (amount <= 0.01F || !DigitalWastelandWeather.isWasteland(level, center)) return;

        int radius = Minecraft.useFancyGraphics() ? 11 : 6;
        int upper = center.getY() + radius + 4;
        int lower = center.getY() - radius;
        int radiusSquared = radius * radius;
        var pos = new BlockPos.MutableBlockPos();
        BufferBuilder buffer = null;
        for (int z = center.getZ() - radius; z <= center.getZ() + radius; z++) {
            for (int x = center.getX() - radius; x <= center.getX() + radius; x++) {
                double relativeX = x + 0.5 - cameraX, relativeZ = z + 0.5 - cameraZ;
                double distanceSquared = relativeX * relativeX + relativeZ * relativeZ;
                if (distanceSquared >= radiusSquared || distanceSquared < 0.28) continue;
                if (!DigitalWastelandWeather.isWasteland(level, pos.set(x, center.getY(), z))) continue;
                // The heightmap clips the rain at rooftops, canopies and ground.
                int start = Math.max(lower, level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z));
                if (start >= upper) continue;

                int hash = Mth.murmurHash3Mixer(x * 73428767 ^ z * 912931);
                float alpha = amount * (1 - (float) distanceSquared / radiusSquared) * (0.56F + (hash & 15) * 0.025F);
                float shift = (hash >>> 8 & 255) / 255.0F - ((ticks & 8191) + partialTick) * 0.15F;
                float vBottom = -start * 0.23F + shift, vTop = -upper * 0.23F + shift;
                float yBottom = (float) (start - cameraY), yTop = (float) (upper - cameraY);
                double width = 0.49 / Math.sqrt(distanceSquared);
                float dx = (float) (-relativeZ * width), dz = (float) (relativeX * width);
                float left = (float) relativeX - dx, right = (float) relativeX + dx;
                float near = (float) relativeZ - dz, far = (float) relativeZ + dz;
                int light = LevelRenderer.getLightColor(level, pos.set(x, Math.max(start, center.getY()), z));
                if (buffer == null) buffer = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.PARTICLE);
                vertex(buffer, left, yTop, near, 0, vTop, alpha, light);
                vertex(buffer, right, yTop, far, 1, vTop, alpha, light);
                vertex(buffer, right, yBottom, far, 1, vBottom, alpha, light);
                vertex(buffer, left, yBottom, near, 0, vBottom, alpha, light);
            }
        }
        if (buffer == null) return;

        lightTexture.turnOnLightLayer();
        RenderSystem.disableCull();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.enableDepthTest();
        RenderSystem.depthMask(Minecraft.useShaderTransparency());
        try {
            RenderSystem.setShader(GameRenderer::getParticleShader);
            RenderSystem.setShaderTexture(0, RAIN_TEXTURE);
            BufferUploader.drawWithShader(buffer.buildOrThrow());
        } finally {
            RenderSystem.enableCull();
            RenderSystem.disableBlend();
            lightTexture.turnOffLightLayer();
        }
    }

    private static void vertex(BufferBuilder buffer, float x, float y, float z, float u, float v, float alpha, int light) {
        buffer.addVertex(x, y, z).setUv(u, v).setColor(0.72F, 0.12F, 0.17F, alpha).setLight(light);
    }
}
