package com.freshfish.mathmaster.client;

import com.freshfish.mathmaster.MathMaster;
import com.freshfish.mathmaster.dimension.ZenosDream;
import com.freshfish.mathmaster.network.ZenosDreamAtmospherePayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;

/** Local weather only: a secondary dimension must not change the overworld's shared weather. */
@EventBusSubscriber(modid = MathMaster.MODID, value = Dist.CLIENT)
public final class ZenosDreamAtmosphereController {
    private static boolean wanted;
    private static float strength;
    private static ClientLevel watchedLevel;
    private static LightningBolt bolt;
    private static int nextStrike = 60, boltAge, nextId = -2_000_000_000;
    private ZenosDreamAtmosphereController() {}
    public static void accept(ZenosDreamAtmospherePayload payload) {
        wanted = payload.storm();
        ZenosDreamMusicController.acceptParkour(payload.storm() && payload.music());
    }
    public static float strength() {
        var level = Minecraft.getInstance().level;
        return level != null && ZenosDream.isDream(level) ? strength : 0;
    }
    @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
        var mc = Minecraft.getInstance();
        if (mc.level != watchedLevel) { resetScene(); watchedLevel = mc.level; }
        if (mc.level == null || mc.player == null || !ZenosDream.isDream(mc.level)) { resetScene(); return; }
        if (mc.isPaused()) return;
        strength = wanted ? Math.min(1, strength + .01f) : Math.max(0, strength - .01f);
        // Also expire bolts in unloaded chunks, where native entity ticks may be suspended.
        if (bolt != null && (bolt.isRemoved() || ++boltAge >= 60 || !wanted)) removeBolt();
        if (!wanted || !mc.player.isAlive()) { nextStrike = 60; return; }
        if (--nextStrike > 0) return;
        var random = mc.level.random;
        nextStrike = 80 + random.nextInt(61);
        double angle = random.nextDouble() * Math.PI * 2, radius = 32 + random.nextDouble() * 16;
        removeBolt();
        bolt = new LightningBolt(EntityType.LIGHTNING_BOLT, mc.level) {
            // The course rises above the water; vanilla's 64-block 3D limit hides distant bolts there.
            @Override public boolean shouldRenderAtSqrDistance(double distance) { return distance < 128 * 128; }
        };
        // Client-only negative IDs avoid server entity IDs; no server lightning or block callbacks exist.
        while (mc.level.getEntity(nextId) != null) nextId++;
        bolt.setId(nextId++);
        bolt.setVisualOnly(true);
        bolt.moveTo(mc.player.getX() + Math.cos(angle) * radius, -3, mc.player.getZ() + Math.sin(angle) * radius);
        mc.level.addEntity(bolt);
        boltAge = 0;
    }
    private static void removeBolt() {
        if (bolt != null) {
            if (bolt.level() instanceof ClientLevel level && level.getEntity(bolt.getId()) == bolt)
                level.removeEntity(bolt.getId(), Entity.RemovalReason.DISCARDED);
            bolt = null;
        }
        boltAge = 0;
    }
    private static void resetScene() { removeBolt(); strength = 0; nextStrike = 60; }
    @SubscribeEvent public static void logout(ClientPlayerNetworkEvent.LoggingOut event) {
        resetScene(); wanted = false; watchedLevel = null;
    }
}
