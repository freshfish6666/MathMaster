package com.freshfish.mathmaster.client;

import com.freshfish.mathmaster.MathMaster;
import com.freshfish.mathmaster.entity.SteveEntity;
import com.freshfish.mathmaster.entity.StevePhaseTransition;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.level.material.FogType;
import net.minecraft.world.phys.AABB;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;

@EventBusSubscriber(modid = MathMaster.MODID, value = Dist.CLIENT)
public final class SteveEclipseAtmosphere {
    private static final double FULL_RANGE = 23;
    private static final double FADE_RANGE = 42;
    private static ClientLevel level;
    private static float previous;
    private static float current;

    private SteveEclipseAtmosphere() {}

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        var mc = Minecraft.getInstance();
        if (level != mc.level) {
            reset();
            level = mc.level;
        }
        var camera = mc.getCameraEntity();
        if (level == null || camera == null || mc.isPaused()) {
            return;
        }

        float target = 0;
        var eye = camera.getEyePosition();
        for (var steve : level.getEntitiesOfClass(SteveEntity.class, new AABB(eye, eye).inflate(FADE_RANGE),
                SteveEntity::isPhaseTransitioning)) {
            double distance = steve.distanceToSqr(eye);
            if (distance > FADE_RANGE * FADE_RANGE) {
                continue;
            }
            float near = 1 - StevePhaseTransition.ease((float) ((Math.sqrt(distance) - FULL_RANGE) / (FADE_RANGE - FULL_RANGE)));
            target = Math.max(target, near * darknessAt(steve.phaseTransitionAge(0)));
        }
        previous = current;
        // Approaching the encounter or leaving tracking range uses the same gradual transition.
        current = Mth.approach(current, target, .085F);
    }

    public static float darknessAt(float age) {
        return StevePhaseTransition.ease((age - StevePhaseTransition.PORTAL_OPEN) / 21F)
                * (1 - StevePhaseTransition.ease((age - StevePhaseTransition.IMPACT) / 25F));
    }

    public static float strength(ClientLevel world, float partialTick) {
        return world != null && world == level ? Mth.lerp(partialTick, previous, current) : 0;
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void fog(ViewportEvent.ComputeFogColor event) {
        Camera camera = event.getCamera();
        if (camera.getFluidInCamera() != FogType.NONE) {
            return;
        }
        float eclipse = strength(Minecraft.getInstance().level, (float) event.getPartialTick());
        if (eclipse <= 0) {
            return;
        }
        event.setRed(event.getRed() * (1 - .57F * eclipse));
        event.setGreen(event.getGreen() * (1 - .78F * eclipse));
        event.setBlue(event.getBlue() * (1 - .69F * eclipse));
    }

    @SubscribeEvent
    public static void logout(ClientPlayerNetworkEvent.LoggingOut event) {
        reset();
    }

    private static void reset() {
        level = null;
        previous = current = 0;
    }
}
