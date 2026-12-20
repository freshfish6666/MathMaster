package com.freshfish.mathmaster.client;

import com.freshfish.mathmaster.entity.AlgebraCondemnedEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ViewportEvent;

/** Render-only quake: never changes player aim, movement, or a saved camera state. */
@EventBusSubscriber(modid = "mathmaster", value = Dist.CLIENT)
public final class AlgebraCondemnedRoarShake {
    private AlgebraCondemnedRoarShake() {}

    @SubscribeEvent public static void camera(ViewportEvent.ComputeCameraAngles event) {
        var mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null || !mc.player.isAlive()) return;
        float partial = (float)event.getPartialTick();
        float strength = 0;
        for (var entity : mc.level.entitiesForRendering()) {
            if (!(entity instanceof AlgebraCondemnedEntity boss) || !boss.isWithinRoarRange(mc.player)) continue;
            float elapsed = boss.roarElapsed(partial);
            if (elapsed < 0 || elapsed >= AlgebraCondemnedEntity.ROAR_DURATION) continue;
            float envelope = Math.min(Mth.clamp(elapsed / 6, 0, 1),
                    Mth.clamp((AlgebraCondemnedEntity.ROAR_DURATION - elapsed) / 10, 0, 1));
            float distance = (float)Math.sqrt(boss.distanceToSqr(mc.player));
            strength = Math.max(strength, envelope * (1 - .65F * distance / (float)AlgebraCondemnedEntity.ROAR_RADIUS));
        }
        if (strength <= 0) return;
        double time = mc.level.getGameTime() + partial;
        // Different continuous frequencies keep the shudder frantic; overlapping roars are capped.
        event.setYaw(event.getYaw() + strength * (float)(Math.sin(time * 2.31) * 1.15 + Math.sin(time * .83) * .35));
        event.setPitch(event.getPitch() + strength * (float)(Math.sin(time * 1.73) * .95));
        event.setRoll(event.getRoll() + strength * (float)(Math.sin(time * 2.67) * 1.4));
    }
}
