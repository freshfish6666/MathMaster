package com.freshfish.mathmaster.client;

import com.freshfish.mathmaster.MathMaster;
import com.freshfish.mathmaster.entity.FairyValleyFlower;
import com.freshfish.mathmaster.entity.FairyValleyFlowerUltimate;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;

@EventBusSubscriber(modid = MathMaster.MODID, value = Dist.CLIENT)
public final class FairyFlowerTideScreen {
    private static final int BLOOD_DURATION = 48;
    private static final double[][] SPLASHES = {
            {.10, .31, .095, .105}, {.91, .20, .11, .105}, {.88, .59, .055, .070},
            {.08, .77, .14, .093}, {.72, .95, .136, .067}, {.30, .94, .093, .039}
    };
    private static ClientLevel hitLevel;
    private static LocalPlayer hitPlayer;
    private static long lastHit;
    private static FairyValleyFlower nearby;
    private static double range;

    private FairyFlowerTideScreen() {}

    public static void hit() {
        var mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null || !mc.player.isAlive()) return;
        hitLevel = mc.level;
        hitPlayer = mc.player;
        lastHit = mc.level.getGameTime();
    }

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        var mc = Minecraft.getInstance();
        nearby = null;
        range = FairyValleyFlowerUltimate.SHAKE_RANGE;
        if (mc.level == null || mc.player == null || !mc.player.isAlive() || mc.player.isSpectator()) return;
        for (var entity : mc.level.entitiesForRendering()) {
            if (!(entity instanceof FairyValleyFlower flower) || flower.ultimateStarted() < 0) continue;
            long age = mc.level.getGameTime() - flower.ultimateStarted();
            if (age < FairyValleyFlowerUltimate.FIRE || age >= FairyValleyFlowerUltimate.END) continue;
            double distance = flower.position().distanceTo(mc.player.position());
            if (distance >= range) continue;
            nearby = flower;
            range = distance;
        }
    }

    @SubscribeEvent
    public static void camera(ViewportEvent.ComputeCameraAngles event) {
        var mc = Minecraft.getInstance();
        if (mc.level == null || nearby == null || nearby.level() != mc.level || nearby.isRemoved()) return;
        double now = mc.level.getGameTime() + event.getPartialTick();
        double age = now - nearby.ultimateStarted();
        if (nearby.ultimateStarted() < 0 || age < FairyValleyFlowerUltimate.FIRE || age >= FairyValleyFlowerUltimate.END) return;
        double edge = Math.min(1, Math.min((age - FairyValleyFlowerUltimate.FIRE) / 4, (FairyValleyFlowerUltimate.END - age) / 8));
        double strength = edge * (1 - .8 * range / FairyValleyFlowerUltimate.SHAKE_RANGE) * mc.options.screenEffectScale().get();
        event.setPitch(event.getPitch() + (float) (strength * (1.45 * Math.sin(now * 1.87) + .6 * Math.sin(now * 2.73))));
        event.setYaw(event.getYaw() + (float) (strength * (1.8 * Math.sin(now * 2.21) + .6 * Math.sin(now * .65))));
        event.setRoll(event.getRoll() + (float) (strength * 2.45 * Math.sin(now * 1.39)));
    }

    @SubscribeEvent
    public static void blood(RenderGuiEvent.Post event) {
        var mc = Minecraft.getInstance();
        if (hitLevel == null || hitLevel != mc.level || hitPlayer != mc.player || !mc.player.isAlive()) {
            hitLevel = null;
            hitPlayer = null;
            return;
        }
        long age = mc.level.getGameTime() - lastHit;
        if (age < 0 || age >= BLOOD_DURATION) {
            hitLevel = null;
            hitPlayer = null;
            return;
        }
        float alpha = 1 - Mth.clamp((age - 20F) / (BLOOD_DURATION - 20F), 0, 1);
        var gui = event.getGuiGraphics();
        int w = gui.guiWidth(), h = gui.guiHeight();
        int base = (int) (184 * alpha) << 24 | 0x640C14;
        int thin = (int) (95 * alpha) << 24 | 0x941922;
        for (int i = 0; i < SPLASHES.length; i++) {
            var spot = SPLASHES[i];
            double x = spot[0] * w, y = spot[1] * h + age * .18;
            double width = spot[2] * w, height = spot[3] * h;
            smear(gui, x, y, width, height, thin, i);
            smear(gui, x - width * .12, y, width * .68, height * .80, base, i + 2);
            smear(gui, x + width * .28, y + height * .76, width * .095, height * .69, base, i + 6);
            for (int j = 0; j < 3; j++) {
                double d = (i % 2 == 0 ? 1 : -1) * width;
                smear(gui, x + d * (1.01 + j * .25), y + height * (.66 - j * .43), width * .13 / (j + 1), height * .14, thin, j);
            }
        }
    }

    private static void smear(GuiGraphics gui, double x, double y, double w, double h, int color, int seed) {
        int lo = Math.max(0, (int) (y - h)), hi = Math.min(gui.guiHeight(), (int) Math.ceil(y + h));
        for (int row = lo; row < hi; row += 2) {
            double t = (row - y) / Math.max(1, h);
            double width = w * Math.sqrt(Math.max(0, 1 - t * t)) * (.87 + .12 * Math.sin(seed + t * 12));
            double center = x + t * w * .1;
            gui.fill((int) (center - width), row, (int) Math.ceil(center + width), Math.min(row + 2, hi), color);
        }
    }
}
