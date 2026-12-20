package com.freshfish.mathmaster.client;

import com.freshfish.mathmaster.MathMaster;
import com.freshfish.mathmaster.dimension.ZenosDream;
import com.freshfish.mathmaster.dimension.ZenosDreamBlackFog;
import com.freshfish.mathmaster.network.ZenosDreamBlackFogPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.client.ParticleStatus;
import net.minecraft.world.phys.Vec3;
import com.mojang.blaze3d.systems.RenderSystem;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

@EventBusSubscriber(modid = MathMaster.MODID, value = Dist.CLIENT)
public final class ZenosDreamBlackFogRenderer {
    private static int reported = -1;
    private static long ticks, anchor;
    private ZenosDreamBlackFogRenderer() {}
    public static void accept(ZenosDreamBlackFogPayload payload) {
        reported = Math.clamp(payload.elapsed(), -1, ZenosDreamBlackFog.MAX_TICKS); anchor = ticks;
        if (reported < 0) ZenosDreamRunWarning.clear();
    }
    public static double front(float partialTick) {
        // At most one second of prediction: stale network state cannot run away indefinitely.
        return Math.min(ZenosDreamBlackFog.MAX_TICKS, reported + Math.clamp(ticks - anchor + partialTick, 0, 20)) / 20.0;
    }
    private static boolean active() {
        var mc = Minecraft.getInstance();
        return reported >= 0 && mc.level != null && ZenosDream.isDream(mc.level);
    }
    public static float darkness(Vec3 camera, float partialTick) {
        if (!active() || camera.y < ZenosDreamBlackFog.BOTTOM || camera.y >= ZenosDreamBlackFog.TOP) return 0;
        return (float) Math.clamp((front(partialTick) - camera.x) / 3, 0, 1);
    }
    public static double skyFront() { return active() ? front(0) : 0; }
    public static float skyInfluence(Vec3 camera) {
        return active() ? (float) Math.clamp(1 - Math.max(0, camera.x - front(0)) / 96, 0, 1) : 0;
    }
    @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
        var mc = Minecraft.getInstance(); if (mc.isPaused()) return;
        ticks++;
        if (!active() || mc.player == null || !mc.player.isAlive() || ticks % 4 != 0
                || mc.options.particles().get() == ParticleStatus.MINIMAL) return;
        var camera = mc.gameRenderer.getMainCamera().getPosition(); double front = front(0);
        if (Math.abs(front - camera.x) > 24 || camera.y < ZenosDreamBlackFog.BOTTOM || camera.y >= ZenosDreamBlackFog.TOP) return;
        var random = mc.level.random;
        // One ordinary smoke every four ticks, only nearby. The wall survives Minimal particles unchanged.
        mc.level.addParticle(ParticleTypes.SMOKE, front - random.nextDouble() * 2,
                Math.clamp(camera.y + random.nextDouble() * 12 - 6, ZenosDreamBlackFog.BOTTOM, ZenosDreamBlackFog.TOP),
                camera.z + random.nextDouble() * 24 - 12, .01, .015, 0);
    }
    @SubscribeEvent public static void render(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_WEATHER || !active()) return;
        var mc = Minecraft.getInstance(); var camera = event.getCamera().getPosition();
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        double front = front(partial), radius = ZenosDreamBlackFogMesh.MAX_RADIUS;
        if (Math.abs(front - camera.x) > radius + 5) return;
        var buffers = mc.renderBuffers().bufferSource(); var pose = event.getPoseStack().last().pose();
        try {
            ZenosDreamBlackFogMesh.core(buffers.getBuffer(ZenosDreamBlackFogRenderType.CORE), pose, camera, front, radius);
            buffers.endBatch(ZenosDreamBlackFogRenderType.CORE);
            ZenosDreamBlackFogMesh.clouds(buffers.getBuffer(ZenosDreamBlackFogRenderType.CLOUDS), pose, camera, front, radius, (ticks + partial) / 20);
            buffers.endBatch(ZenosDreamBlackFogRenderType.CLOUDS);
        } finally {
            // AFTER_WEATHER is still inside the weather target in Fabulous; preserve that target and mask.
            RenderSystem.depthMask(Minecraft.useShaderTransparency());
        }
    }
    @SubscribeEvent public static void logout(ClientPlayerNetworkEvent.LoggingOut event) { reported = -1; ticks = anchor = 0; }
}
