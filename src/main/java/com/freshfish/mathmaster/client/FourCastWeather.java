package com.freshfish.mathmaster.client;

import com.freshfish.mathmaster.MathMaster;
import com.freshfish.mathmaster.entity.FourAerial;
import com.freshfish.mathmaster.entity.FourEntity;
import com.freshfish.mathmaster.entity.FourPlasma;
import com.freshfish.mathmaster.entity.FourTempest;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.level.material.FogType;
import net.minecraft.world.phys.AABB;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;

/** Local lighting driven by the synchronized casts. */
@EventBusSubscriber(modid = MathMaster.MODID, value = Dist.CLIENT)
public final class FourCastWeather {
    private static final double FULL_RANGE = 20;
    private static final double FADE_RANGE = 44;
    private static ClientLevel level;
    private static float previous;
    private static float current;

    private FourCastWeather() {}

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        var mc = Minecraft.getInstance();
        if (mc.level != level) {
            level = mc.level;
            previous = current = 0;
        }
        if (mc.isPaused() || level == null) return;
        var view = mc.getCameraEntity();
        previous = current;
        float target = 0;
        if (view != null && view.level() == level) {
            var eye = view.getEyePosition();
            for (var boss : level.getEntitiesOfClass(FourEntity.class, new AABB(eye, eye).inflate(FADE_RANGE))) {
                if (!boss.isAlive() || boss.isChangingForm()) continue;
                float strength;
                if (boss.isArmedForm()) {
                    int stage = boss.tempestStage();
                    strength = stage == FourTempest.CHARGE
                            ? .24F + 1.08F * smooth(boss.tempestFrame() / (float) FourTempest.CHARGE_TICKS)
                            : stage == FourTempest.LIVE ? 1.32F : 0;
                } else {
                    strength = castStrength(boss.plasmaStage(), boss.plasmaFrame(), boss.aerialStage(), boss.aerialFrame());
                }
                if (strength <= 0) continue;
                double distance = boss.isArmedForm() ? boss.tempestCenter().distanceToSqr(eye) : boss.distanceToSqr(eye);
                target = Math.max(target, strength * distanceStrength(distance));
            }
        }
        current = Mth.approach(current, target, current < target ? .043F : .038F);
    }

    static float castStrength(int plasma, int chargeFrame, int aerial, int stormFrame) {
        if (plasma == FourPlasma.RISE) return .18F;
        if (plasma == FourPlasma.CHARGE) return .18F + .82F * smooth(chargeFrame / 106F);
        if (aerial == FourAerial.STORM) return .93F * smooth(stormFrame / (float) FourAerial.STORM_CHARGE);
        return 0;
    }

    static float distanceStrength(double distanceSq) {
        if (distanceSq <= FULL_RANGE * FULL_RANGE) return 1;
        if (distanceSq >= FADE_RANGE * FADE_RANGE) return 0;
        return 1 - smooth((float) ((Math.sqrt(distanceSq) - FULL_RANGE) / (FADE_RANGE - FULL_RANGE)));
    }

    private static float smooth(float value) {
        float t = Mth.clamp(value, 0, 1);
        return t * t * (3 - 2 * t);
    }

    public static float strength(ClientLevel world, float partialTick) {
        return level == world ? Mth.lerp(partialTick, previous, current) : 0;
    }

    @SubscribeEvent
    public static void fogColor(ViewportEvent.ComputeFogColor event) {
        if (event.getCamera().getFluidInCamera() != FogType.NONE) return;
        float amount = strength(Minecraft.getInstance().level, (float) event.getPartialTick());
        if (amount <= 0) return;
        event.setRed(event.getRed() * (1 - .38F * amount));
        event.setGreen(event.getGreen() * (1 - .33F * amount));
        event.setBlue(event.getBlue() * (1 - .24F * amount));
    }
}
