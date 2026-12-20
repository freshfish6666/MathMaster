package com.freshfish.mathmaster.client;

import com.freshfish.mathmaster.MathMaster;
import com.freshfish.mathmaster.network.FourPowerPayload;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderGuiEvent;

@EventBusSubscriber(modid = MathMaster.MODID, value = Dist.CLIENT)
public final class FourPowerOverlay {
    private static final int WHITE_TICKS = 4;
    private static final int FLASH_END = 16;
    private static final int END = 65;
    private static final Component MESSAGE =
            Component.translatable("message.mathmaster.four.power_absorbed").withStyle(ChatFormatting.BOLD);

    private static LocalPlayer viewer;
    private static ClientLevel level;
    private static int age;

    private FourPowerOverlay() {}

    public static void accept(FourPowerPayload payload) {
        var game = Minecraft.getInstance();
        viewer = game.player;
        level = game.level;
        age = 0;
    }

    private static boolean active(Minecraft game) {
        return viewer != null && viewer == game.player && viewer.isAlive() && level == game.level && age < END;
    }

    private static void clear() {
        viewer = null;
        level = null;
    }

    @SubscribeEvent public static void logout(ClientPlayerNetworkEvent.LoggingOut event) { clear(); }

    @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
        if (viewer == null) return;
        var game = Minecraft.getInstance();
        if (!game.isPaused()) age++;
        if (!active(game)) clear();
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void render(RenderGuiEvent.Post event) {
        var game = Minecraft.getInstance();
        if (!active(game)) return;
        float elapsed = age + event.getPartialTick().getGameTimeDeltaPartialTick(false);
        var graphics = event.getGuiGraphics();
        if (elapsed < FLASH_END) {
            int alpha = Math.round(255F * Mth.clamp((FLASH_END - elapsed) / (FLASH_END - WHITE_TICKS), 0F, 1F));
            graphics.fill(0, 0, graphics.guiWidth(), graphics.guiHeight(), (alpha << 24) | 0xFFFFFF);
            return;
        }
        int alpha = Math.round(255F * Mth.clamp(Math.min((elapsed - FLASH_END) / 5F, (END - elapsed) / 12F), 0F, 1F));
        if (alpha < 4) return;
        var font = game.font;
        int textWidth = font.width(MESSAGE);
        float scale = Math.min(graphics.guiWidth() * .78F / textWidth, 3.5F);
        var pose = graphics.pose();
        pose.pushPose();
        try {
            pose.translate(graphics.guiWidth() / 2F, graphics.guiHeight() / 2F, 0);
            pose.scale(scale, scale, 1);
            graphics.drawString(font, MESSAGE, -textWidth / 2, -font.lineHeight / 2,
                    (alpha << 24) | 0xFFF8EE, true);
        } finally {
            pose.popPose();
        }
    }
}
