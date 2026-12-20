package com.freshfish.mathmaster.client;

import com.freshfish.mathmaster.MathMaster;
import com.freshfish.mathmaster.entity.FourEntity;
import com.freshfish.mathmaster.entity.FourTransformation;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.CustomizeGuiOverlayEvent;

@EventBusSubscriber(modid = MathMaster.MODID, value = Dist.CLIENT)
public final class FourBossOverlay {
    private FourBossOverlay() {}

    @SubscribeEvent public static void render(CustomizeGuiOverlayEvent.BossEventProgress event) {
        var mc = Minecraft.getInstance();
        if (mc.level == null) return;
        FourEntity four = null;
        for (var entity : mc.level.entitiesForRendering()) {
            if (entity instanceof FourEntity boss && boss.getUUID().equals(event.getBossEvent().getId())) {
                four = boss;
                break;
            }
        }
        if (four == null) return;
        var gui = event.getGuiGraphics();
        int width = Math.min(260, gui.guiWidth() - 48);
        if (width < 40) return;
        event.setCanceled(true);
        event.setIncrement(40);

        float frame = four.transformationAge() + event.getPartialTick().getGameTimeDeltaPartialTick(false);
        int stage = four.transformationStage();
        float reveal = stage == FourTransformation.REVEAL ? Mth.clamp(frame / FourTransformation.REVEAL_TICKS, 0, 1) : 0;
        float phase = switch (stage) {
            case FourTransformation.COLUMN -> .58F * (float) Mth.smoothstep(
                    Mth.clamp(frame / FourTransformation.COLUMN_TICKS, 0, 1));
            case FourTransformation.REVEAL -> Mth.lerp(reveal, .58F, 1F);
            default -> four.isArmedForm() ? 1F : 0F;
        };
        int y = event.getY();
        FourBarStyle.draw(gui::fill, (gui.guiWidth() - width) / 2, y, width, event.getBossEvent().getProgress(),
                phase, stage == FourTransformation.REVEAL ? 1 - reveal : 0);
        var title = event.getBossEvent().getName();
        int textWidth = mc.font.width(title);
        float scale = Math.min(1F, (float) width / Math.max(1, textWidth));
        gui.pose().pushPose();
        gui.pose().translate(gui.guiWidth() / 2F, y - 9, 0);
        gui.pose().scale(scale, scale, 1F);
        gui.drawString(mc.font, title, -textWidth / 2, 0, phase < .5F ? 0xFFFFE5DE : 0xFFF8EEFF, false);
        gui.pose().popPose();
    }
}
