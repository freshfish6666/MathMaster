package com.freshfish.mathmaster.client;

import com.freshfish.mathmaster.MathMaster;
import com.freshfish.mathmaster.network.FourClawControlPayload;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import org.joml.Matrix4f;

@EventBusSubscriber(modid = MathMaster.MODID, value = Dist.CLIENT)
public final class FourClawView {
    private static LocalPlayer victim;
    private static int expires;
    private static int started;

    private FourClawView() {}

    public static void accept(FourClawControlPayload payload) {
        var mc = Minecraft.getInstance();
        if (!payload.gripping() || mc.player == null || !mc.player.isAlive()) {
            victim = null;
            return;
        }
        LocalPlayer player = mc.player;
        if (victim != player) {
            victim = player;
            started = player.tickCount;
            mc.gameMode.stopDestroyBlock();
            player.stopUsingItem();
            player.setSprinting(false);
        }
        expires = player.tickCount + 12;
        player.setPos(payload.position().x, payload.position().y, payload.position().z);
        player.setDeltaMovement(Vec3.ZERO);
        player.resetFallDistance();
        if (payload.recenter()) {
            player.absRotateTo(payload.yaw(), payload.pitch());
            player.yBob = player.yBobO = payload.yaw();
            player.xBob = player.xBobO = payload.pitch();
        }
    }

    static boolean active() {
        LocalPlayer player = Minecraft.getInstance().player;
        return victim != null && player == victim && player.isAlive() && !player.isSpectator()
                && !player.isCreative() && player.tickCount <= expires;
    }

    public static boolean holdLocalBody(Player player) {
        if (player != victim || !active()) return false;
        player.setDeltaMovement(Vec3.ZERO);
        player.resetFallDistance();
        return true;
    }

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        if (!active()) victim = null;
    }

    @SubscribeEvent
    public static void edges(RenderGuiEvent.Pre event) {
        if (!active()) return;
        var gui = event.getGuiGraphics();
        int w = gui.guiWidth(), h = gui.guiHeight();
        float t = victim.tickCount - started + event.getPartialTick().getGameTimeDeltaPartialTick(false);
        float strength = Mth.clamp(t / 5F, 0F, 1F);
        var type = RenderType.guiOverlay();
        var out = gui.bufferSource().getBuffer(type);
        var matrix = gui.pose().last().pose();
        for (int side = 0; side < 4; side++) {
            boolean horizontal = side < 2;
            int length = horizontal ? w : h;
            float edge = side == 0 || side == 2 ? 0 : horizontal ? h : w;
            float inward = edge == 0 ? 1 : -1;
            for (int arc = 0; arc < 2; arc++) {
                float phase = t * .27F + side * 2.4F + arc * 3.17F;
                int alpha = (int) (strength * (35 + 66 * Math.pow(.5 + .5 * Math.sin(phase), 3)));
                float start = length * (.13F + .48F * arc + .07F * Mth.sin(phase * .6F));
                float a = start;
                float b = edge + inward * 2;
                for (int segment = 1; segment <= 5; segment++) {
                    float next = start + length * .038F * segment;
                    float wave = (segment % 2 == 0 ? 3 : 8) + 3 * Mth.sin(phase + segment * 1.9F);
                    float depth = edge + inward * wave * Mth.clamp(h / 260F, .65F, 2F);
                    if (horizontal) line(out, matrix, a, b, next, depth, alpha);
                    else line(out, matrix, b, a, depth, next, alpha);
                    a = next;
                    b = depth;
                }
            }
        }
        gui.bufferSource().endBatch(type);
    }

    private static void line(VertexConsumer out, Matrix4f matrix, float ax, float ay, float bx, float by, int alpha) {
        float length = (float) Math.hypot(bx - ax, by - ay);
        float x = -(by - ay) * .8F / length, y = (bx - ax) * .8F / length;
        int tint = alpha << 24 | 0xDFB9FF;
        out.addVertex(matrix, ax + x, ay + y, 0).setColor(tint);
        out.addVertex(matrix, bx + x, by + y, 0).setColor(tint);
        out.addVertex(matrix, bx - x, by - y, 0).setColor(tint);
        out.addVertex(matrix, ax - x, ay - y, 0).setColor(tint);
    }
}
