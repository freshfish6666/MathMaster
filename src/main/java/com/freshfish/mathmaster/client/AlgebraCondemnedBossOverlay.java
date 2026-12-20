package com.freshfish.mathmaster.client;

import com.freshfish.mathmaster.MathMaster;
import com.freshfish.mathmaster.entity.AlgebraCondemnedEntity;
import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.CustomizeGuiOverlayEvent;

/** Uses the native boss event and the same HUD footprint as Geometry Holder. */
@EventBusSubscriber(modid = MathMaster.MODID, value = Dist.CLIENT)
public final class AlgebraCondemnedBossOverlay {
    private AlgebraCondemnedBossOverlay() {}

    @SubscribeEvent public static void render(CustomizeGuiOverlayEvent.BossEventProgress event) {
        var mc = Minecraft.getInstance();
        if (mc.level == null) return;
        AlgebraCondemnedEntity holder = null;
        for (var entity : mc.level.entitiesForRendering()) {
            if (entity instanceof AlgebraCondemnedEntity boss && boss.getUUID().equals(event.getBossEvent().getId())) {
                holder = boss;
                break;
            }
        }
        if (holder == null) return; // Native red fallback until the entity is tracked.
        var gui = event.getGuiGraphics();
        int width = Math.min(260, gui.guiWidth() - 48);
        if (width < 40) return;
        event.setCanceled(true);
        event.setIncrement(40);
        int x = (gui.guiWidth() - width) / 2, y = event.getY();
        int phase = holder.isThirdPhase() ? 3 : holder.isSecondPhase() ? 2 : 1;
        AlgebraCondemnedBarStyle.draw(gui::fill, x, y, width, event.getBossEvent().getProgress(), phase);
        var title = event.getBossEvent().getName();
        float scale = Math.min(1F, (float)(width + 16) / Math.max(1, mc.font.width(title)));
        gui.pose().pushPose();
        gui.pose().translate(gui.guiWidth() / 2F, y - 9, 0);
        gui.pose().scale(scale, scale, 1);
        gui.drawString(mc.font, title, -mc.font.width(title) / 2, 0, 0xFFFFDDD2, false);
        gui.pose().popPose();
    }
}
