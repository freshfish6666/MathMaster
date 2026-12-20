package com.freshfish.mathmaster.client;

import com.freshfish.mathmaster.MathMaster;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.Util;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;

@EventBusSubscriber(modid = MathMaster.MODID, value = Dist.CLIENT)
public final class FairyValleyTransition {
    private static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath(MathMaster.MODID, "fairy_valley_static");
    private static final int WIDTH = 192;
    private static final int HEIGHT = 108;
    private static final int DURATION_MS = 480;
    private static final int FRAME_MS = 34;
    private static long startedAt = Long.MIN_VALUE;
    private static int lastFrame = -1;
    private static DynamicTexture texture;

    private FairyValleyTransition() {}

    @SubscribeEvent
    public static void register(RegisterGuiLayersEvent event) {
        event.registerBelowAll(ID, FairyValleyTransition::render);
    }

    static void start() {
        startedAt = Util.getMillis();
        lastFrame = -1;
    }

    static void reset() {
        startedAt = Long.MIN_VALUE;
    }

    private static void render(GuiGraphics graphics, DeltaTracker deltaTracker) {
        if (startedAt == Long.MIN_VALUE) return;
        long age = Util.getMillis() - startedAt;
        if (age >= DURATION_MS) {
            reset();
            return;
        }

        int frame = (int) (age / FRAME_MS);
        if (texture == null || texture.getPixels() == null) {
            texture = new DynamicTexture(WIDTH, HEIGHT, false);
            Minecraft.getInstance().getTextureManager().register(ID, texture);
            lastFrame = -1;
        }
        if (frame != lastFrame) {
            drawStatic(texture.getPixels(), frame, startedAt);
            texture.upload();
            lastFrame = frame;
        }

        float fade = 1F - age / (float) DURATION_MS;
        float opacity = 0.82F * fade * fade;
        RenderSystem.disableDepthTest();
        RenderSystem.depthMask(false);
        RenderSystem.defaultBlendFunc();
        RenderSystem.enableBlend();
        try {
            graphics.setColor(1F, 1F, 1F, opacity);
            graphics.blit(ID, 0, 0, graphics.guiWidth(), graphics.guiHeight(), 0F, 0F,
                    WIDTH, HEIGHT, WIDTH, HEIGHT);
        } finally {
            graphics.setColor(1F, 1F, 1F, 1F);
            RenderSystem.disableBlend();
            RenderSystem.depthMask(true);
            RenderSystem.enableDepthTest();
        }
    }

    private static void drawStatic(NativeImage pixels, int frame, long seed) {
        var random = RandomSource.create(seed + 0x9E3779B97F4A7C15L * frame);
        int brightLine = random.nextInt(HEIGHT);
        int colorLine = random.nextInt(HEIGHT);
        int offset = 16 + random.nextInt(33);
        for (int y = 0; y < HEIGHT; y++) {
            boolean tear = Math.abs(y - brightLine) <= 2;
            boolean fringe = Math.abs(y - colorLine) <= 1;
            int scanline = (y & 1) == 0 ? 17 : -12;
            int row = random.nextInt(26) - 13;
            for (int x = 0; x < WIDTH; x++) {
                int shifted = tear ? x + offset : x;
                int streak = (((shifted >> 3) * 73 + y * 29 + frame * 11) ^ (shifted * 13)) & 47;
                int light = Mth.clamp(35 + random.nextInt(170) + streak + row + scanline + (tear ? 39 : 0), 12, 240);
                int red = fringe ? Mth.clamp(light + 44 - (shifted & 31), 0, 255) : light;
                int green = fringe ? Math.max(8, light - 36) : light;
                int blue = fringe ? Mth.clamp(light + (shifted & 31), 0, 255) : light;
                pixels.setPixelRGBA(x, y, 0xFF000000 | blue << 16 | green << 8 | red);
            }
        }
    }
}
