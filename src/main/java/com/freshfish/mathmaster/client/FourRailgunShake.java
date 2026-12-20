package com.freshfish.mathmaster.client;

import com.freshfish.mathmaster.MathMaster;
import com.freshfish.mathmaster.entity.FourEntity;
import com.freshfish.mathmaster.entity.FourRailgun;
import com.freshfish.mathmaster.entity.FourTransformation;
import com.freshfish.mathmaster.entity.FourTempest;
import com.freshfish.mathmaster.entity.FourSlam;
import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ViewportEvent;

/** Camera-only kick driven by the cannon's synced firing frame. */
@EventBusSubscriber(modid = MathMaster.MODID, value = Dist.CLIENT)
public final class FourRailgunShake {
    @SubscribeEvent
    public static void camera(ViewportEvent.ComputeCameraAngles event) {
        var mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null || !mc.player.isAlive()) return;
        float strength = 0, phase = 0;
        float transformation = 0, reveal = 0;
        float stomp = 0, takeoff = 0;
        float slam = 0, impact = 0;
        for (var entity : mc.level.entitiesForRendering()) {
            if (!(entity instanceof FourEntity four)) continue;
            if (four.slamStage() == FourSlam.IMPACT && four.slamFrame() < FourSlam.SHAKE_TICKS) {
                var site = four.slamSite();
                if (site != null) {
                    float elapsed = four.slamFrame() + (float) event.getPartialTick();
                    float amount = Math.max(0F, 1 - elapsed / FourSlam.SHAKE_TICKS)
                            * Math.max(0F, 1 - (float) (site.distanceTo(mc.player.position()) / FourSlam.SHAKE_RANGE));
                    if (amount > slam) {
                        slam = amount;
                        impact = elapsed;
                    }
                }
            }
            if (four.tempestStage() == FourTempest.RISE) {
                float elapsed = four.tempestFrame() + (float) event.getPartialTick();
                float amount = Math.max(0, 1 - elapsed / 7) * Math.max(0,
                        1 - (float) four.tempestCenter().distanceTo(mc.player.position()) / 23);
                if (amount > stomp) {
                    stomp = amount;
                    takeoff = elapsed;
                }
            }
            if (four.transformationStage() == FourTransformation.REVEAL) {
                float elapsed = four.transformationAge() + (float) event.getPartialTick();
                float amount = Math.max(0F, 1F - elapsed / FourTransformation.REVEAL_TICKS)
                        * Math.max(0F, 1F - four.distanceTo(mc.player) / (float) FourTransformation.SHAKE_RANGE);
                if (amount > transformation) {
                    transformation = amount;
                    reveal = elapsed;
                }
            }
            int frame = four.railgunFrame() - 1 - FourRailgun.timing(four.isArmedForm()).fire();
            if (frame < 0 || frame >= FourRailgun.SHAKE_TICKS) continue;
            double distance = four.distanceTo(mc.player);
            if (distance >= FourRailgun.SHAKE_RADIUS) continue;
            float elapsed = frame + (float) event.getPartialTick();
            float amount = (1 - elapsed / FourRailgun.SHAKE_TICKS)
                    * (float) (1 - distance / FourRailgun.SHAKE_RADIUS);
            if (amount <= strength) continue;
            strength = amount;
            phase = elapsed;
        }
        if (transformation > 0) {
            event.setYaw(event.getYaw() + transformation * 4.1F * (float) Math.sin(reveal * 1.85));
            event.setPitch(event.getPitch() + transformation * 4.8F * (float) Math.cos(reveal * 2.25));
            event.setRoll(event.getRoll() + transformation * 3.6F * (float) Math.sin(reveal * 2.6));
        }
        if (stomp > 0) {
            event.setPitch(event.getPitch() + stomp * 2.1F * (float) Math.cos(takeoff * 2.25));
            event.setRoll(event.getRoll() + stomp * 1.35F * (float) Math.sin(takeoff * 2.6));
        }
        if (slam > 0) {
            event.setPitch(event.getPitch() + slam * 2.8F * (float) Math.cos(impact * 2.4));
            event.setRoll(event.getRoll() + slam * 1.8F * (float) Math.sin(impact * 2.85));
        }
        if (strength <= 0) return;
        event.setYaw(event.getYaw() + strength * .32F * (float) Math.sin(phase * 2.1));
        event.setPitch(event.getPitch() + strength * .30F * (float) Math.cos(phase * 2.4));
        event.setRoll(event.getRoll() + strength * .23F * (float) Math.sin(phase * 2.8));
    }
}
