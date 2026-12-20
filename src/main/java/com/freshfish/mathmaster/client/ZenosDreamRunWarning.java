package com.freshfish.mathmaster.client;

import com.freshfish.mathmaster.MathMaster;
import com.freshfish.mathmaster.dimension.ZenosDream;
import com.freshfish.mathmaster.network.ZenosDreamRunWarningPayload;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;

@EventBusSubscriber(modid = MathMaster.MODID, value = Dist.CLIENT)
public final class ZenosDreamRunWarning {
    private static final Component WARNING = Component.literal("！！RUN！！").withStyle(ChatFormatting.BOLD);
    private static final int TITLE_TICKS = 45;
    private static final int FADE_TICKS = 10;
    private static final int SHAKE_TICKS = 12;
    private static int age = -1;

    private ZenosDreamRunWarning() {}

    public static void accept(ZenosDreamRunWarningPayload payload) { age = 0; }

    static void clear() { age = -1; }

    private static boolean visible(Minecraft game) {
        return age >= 0 && game.level != null && ZenosDream.isDream(game.level)
                && game.player != null && game.player.isAlive();
    }

    @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
        if (age < 0) return;
        var game = Minecraft.getInstance();
        if (!visible(game) || (!game.isPaused() && ++age >= TITLE_TICKS)) clear();
    }

    @SubscribeEvent public static void logout(ClientPlayerNetworkEvent.LoggingOut event) { clear(); }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void render(RenderGuiEvent.Post event) {
        var game = Minecraft.getInstance();
        if (!visible(game) || game.options.hideGui) return;
        float elapsed = age + event.getPartialTick().getGameTimeDeltaPartialTick(false);
        int alpha = Math.round(255 * Mth.clamp((TITLE_TICKS - elapsed) / FADE_TICKS, 0F, 1F));
        if (alpha < 4) return;
        var graphics = event.getGuiGraphics();
        var font = game.font;
        int textWidth = font.width(WARNING);
        float scale = Math.min(graphics.guiWidth() * .68F / textWidth, graphics.guiHeight() * .22F / font.lineHeight);
        scale *= 1F + .08F * Mth.clamp(1F - elapsed / 6F, 0F, 1F);
        var pose = graphics.pose();
        pose.pushPose();
        try {
            pose.translate(graphics.guiWidth() / 2F, graphics.guiHeight() / 2F, 0);
            pose.scale(scale, scale, 1);
            int x = -textWidth / 2, y = -font.lineHeight / 2;
            int outline = (alpha << 24) | 0x260309;
            graphics.drawString(font, WARNING, x - 1, y, outline, false);
            graphics.drawString(font, WARNING, x + 1, y, outline, false);
            graphics.drawString(font, WARNING, x, y - 1, outline, false);
            graphics.drawString(font, WARNING, x, y + 1, outline, false);
            graphics.drawString(font, WARNING, x, y, (alpha << 24) | 0xFF2929, false);
        } finally {
            pose.popPose();
        }
    }

    @SubscribeEvent public static void camera(ViewportEvent.ComputeCameraAngles event) {
        if (!visible(Minecraft.getInstance())) return;
        float elapsed = age + (float) event.getPartialTick();
        float falloff = Mth.clamp(1F - elapsed / SHAKE_TICKS, 0F, 1F);
        if (falloff == 0) return;
        float strength = falloff * falloff;
        // Offset the rendered camera only. The player's actual aim and movement stay independent.
        event.setYaw(event.getYaw() + strength * 1.3F * Mth.sin(elapsed * 1.7F));
        event.setPitch(event.getPitch() + strength * 2.3F * Mth.cos(elapsed * 2.1F));
        event.setRoll(event.getRoll() + strength * 1.6F * Mth.sin(elapsed * 2.5F));
    }
}
