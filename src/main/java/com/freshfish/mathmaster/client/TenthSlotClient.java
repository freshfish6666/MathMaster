package com.freshfish.mathmaster.client;

import com.freshfish.mathmaster.MathMaster;
import com.freshfish.mathmaster.client.entity.TenthSlotModel;
import com.freshfish.mathmaster.event.TenthSlot;
import com.freshfish.mathmaster.network.TenthSlotHintPayload;
import com.freshfish.mathmaster.network.TenthSlotPayload;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.AttackIndicatorStatus;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderGuiLayerEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;

/** A short, server-timed echo. No extra entity, inventory slot or client-side attack. */
@EventBusSubscriber(modid = MathMaster.MODID, value = Dist.CLIENT)
public final class TenthSlotClient {
    private static final int END = 16;
    private static final Map<Integer, Echo> ECHOES = new HashMap<>();
    private static Hint hint;
    private static final RenderType WHITE = RenderType.entityTranslucent(
            ResourceLocation.withDefaultNamespace("textures/misc/white.png"), false);

    private TenthSlotClient() {}

    private record Hint(AbstractClientPlayer owner, TenthSlotHintPayload cue) {
        float age(float partial) {
            return (owner.level().getGameTime() - cue.startTick()) + partial;
        }

        boolean valid(Minecraft mc) {
            return owner == mc.player && owner.level() == mc.level && owner.isAlive()
                    && !owner.isRemoved() && !owner.isSpectator() && age(0) <= TenthSlot.WINDOW;
        }
    }

    public static void preview(TenthSlotHintPayload cue) {
        var player = Minecraft.getInstance().player;
        hint = player == null || cue.weapon().isEmpty() ? null : new Hint(player, cue);
    }

    private record Echo(AbstractClientPlayer actor, TenthSlotPayload cue, Vec3 start, Vec3 step, float yaw) {
        float age(float partial) {
            return (actor.level().getGameTime() - cue.startTick()) + partial;
        }

        boolean valid(Minecraft mc) {
            return mc.level == actor.level() && actor.isAlive() && !actor.isRemoved() && !actor.isSpectator()
                    && mc.level.getEntity(cue.playerId()) == actor && actor.distanceToSqr(cue.origin()) < 16 * 16;
        }
    }

    public static void accept(TenthSlotPayload cue) {
        var mc = Minecraft.getInstance();
        var level = mc.level;
        if (level == null || !(level.getEntity(cue.playerId()) instanceof AbstractClientPlayer actor)
                || cue.weapon().isEmpty() || cue.swing() < 0 || cue.swing() > 3) return;
        var previous = ECHOES.get(cue.playerId());
        if (previous != null && previous.actor == actor && previous.cue.startTick() >= cue.startTick()) return;
        if (actor == mc.player) hint = null;
        // Plant the lunge beside the original attacker, facing inward. Later mouse turns or target
        // knockback must not drag the body through the viewer or redirect the recorded stroke.
        var target = level.getEntity(cue.targetId());
        double distance = target == null ? 2.3 : target.position().subtract(cue.origin()).horizontalDistance();
        var forward = Vec3.directionFromRotation(0, cue.yaw());
        int side = actor.getMainArm() == HumanoidArm.RIGHT ? 1 : -1;
        var right = new Vec3(-forward.z, 0, forward.x);
        double reach = Mth.clamp(distance - 1.4, .68, 1.04);
        Vec3 end = cue.origin().add(forward.scale(reach)).add(right.scale(.69 * side));
        float yaw = cue.yaw() - side * (float) Math.toDegrees(Math.atan2(.69, Math.max(1, distance - reach)));
        Vec3 step = Vec3.directionFromRotation(0, yaw).scale(.98);
        ECHOES.put(cue.playerId(), new Echo(actor, cue, end.subtract(step), step, yaw));
    }

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        if (hint == null && ECHOES.isEmpty()) return;
        var mc = Minecraft.getInstance();
        if (hint != null && !hint.valid(mc)) hint = null;
        if (ECHOES.isEmpty()) return;
        ECHOES.values().removeIf(e -> !e.valid(mc) || e.age(0) >= END || e.age(0) < -END);
    }

    @SubscribeEvent
    public static void logout(ClientPlayerNetworkEvent.LoggingOut event) {
        hint = null;
        ECHOES.clear();
    }

    @SubscribeEvent
    public static void world(RenderLevelStageEvent event) {
        if (ECHOES.isEmpty() || event.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES) return;
        var mc = Minecraft.getInstance();
        var eye = event.getCamera().getPosition();
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        var pose = event.getPoseStack();
        var buffers = mc.renderBuffers().bufferSource();
        for (var echo : ECHOES.values()) {
            float age = echo.age(partial);
            if (age <= 0 || age >= END || !echo.valid(mc)) continue;
            var frame = TenthSlotModel.frame(echo.cue.swing(), age);
            Vec3 feet = echo.start.add(echo.step.scale(frame.advance())).add(0, frame.lift(), 0);
            double range = feet.distanceToSqr(eye);
            if (range > 64 * 64 || feet.add(0, 1.58, 0).distanceToSqr(eye) < .22) continue;
            pose.pushPose();
            pose.translate(feet.x - eye.x, feet.y - eye.y, feet.z - eye.z);
            float alpha = .51F * ease(age, 0, 3) * (1 - ease(age, 10.75F, 15));
            if (alpha > .02F) {
                pose.pushPose();
                pose.mulPose(Axis.YP.rotationDegrees(180 - echo.yaw));
                pose.scale(-.9375F, -.9375F, .9375F);
                pose.translate(0, -1.501F, 0);
                TenthSlotModel.draw(echo.actor, echo.cue, frame, pose, buffers, alpha);
                pose.popPose();
            }
            if (age > 10.75F) {
                int count = range > 24 * 24 ? 8 : switch (mc.options.particles().get()) {
                    case ALL -> 32;
                    case DECREASED -> 18;
                    case MINIMAL -> 8;
                };
                fragments(pose, event.getCamera(), buffers.getBuffer(WHITE), count, age);
            }
            pose.popPose();
        }
    }

    private static void fragments(PoseStack pose, Camera camera, VertexConsumer out, int count, float age) {
        for (int i = 0; i < count; i++) {
            int seed = Mth.murmurHash3Mixer(i + 47);
            float birth = 10.75F + (seed & 15) * .13F;
            if (age < birth) continue;
            float t = (age - birth) / (END - birth);
            float x = ((seed >> 4 & 255) / 255F - .5F) * (.46F + t * 1.08F);
            float y = .1F + (seed >> 12 & 255) * .0066F + t * (.45F + (seed >> 20 & 15) * .026F);
            float z = (seed >> 24 & 31) * .018F - .28F;
            float size = (.022F + (seed >> 29 & 7) * .0055F) * (1 - t);
            float angle = t * 3.6F + i;
            float dx = Mth.cos(angle) * size, dy = Mth.sin(angle) * size;
            int color = Math.round(230 * (1 - t)) << 24 | 0xF1FAFF;
            pose.pushPose();
            pose.translate(x, y, z);
            pose.mulPose(camera.rotation());
            vertex(pose.last(), out, dx, dy, color);
            vertex(pose.last(), out, -dy, dx, color);
            vertex(pose.last(), out, -dx, -dy, color);
            vertex(pose.last(), out, dy, -dx, color);
            pose.popPose();
        }
    }

    private static void vertex(PoseStack.Pose pose, VertexConsumer out, float x, float y, int color) {
        out.addVertex(pose, x, y, 0).setColor(color).setUv(.5F, .5F).setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(LightTexture.FULL_BRIGHT).setNormal(pose, 0, 1, 0);
    }

    @SubscribeEvent
    public static void hud(RenderGuiLayerEvent.Post event) {
        if ((hint == null && ECHOES.isEmpty()) || !event.getName().equals(VanillaGuiLayers.HOTBAR)) return;
        var mc = Minecraft.getInstance();
        var player = mc.player;
        if (player == null || player != mc.getCameraEntity() || mc.options.hideGui) return;
        var echo = ECHOES.get(player.getId());
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        var gui = event.getGuiGraphics();
        // Vanilla puts a left-handed player's offhand slot on the right. A right-handed
        // player can have the 18px attack indicator there even with an empty offhand.
        boolean left = player.getMainArm() == HumanoidArm.LEFT;
        int reserve = left ? player.getOffhandItem().isEmpty() ? 0 : 29
                : mc.options.attackIndicator().get() == AttackIndicatorStatus.HOTBAR ? 24 : 0;
        int x = gui.guiWidth() / 2 + 94 + reserve;
        int y = gui.guiHeight() - 22;
        if (x + 22 > gui.guiWidth()) {
            x = Math.min(gui.guiWidth() / 2 + 94, gui.guiWidth() - 22);
            y -= 25;
        }
        if (hint != null && hint.valid(mc)) {
            countdown(gui, hint, x, y, Math.max(0, hint.age(partial)));
        } else if (echo != null && echo.actor == player && echo.valid(mc)) {
            float age = echo.age(partial);
            if (age >= 0 && age < END) slot(gui, echo, x, y, age);
        }
    }

    private static void countdown(GuiGraphics gui, Hint hit, int x, int y, float age) {
        float fade = 1 - ease(age, TenthSlot.WINDOW - 7, TenthSlot.WINDOW);
        if (fade <= 0) return;
        var weapon = hit.cue.weapon();
        boolean switched = TenthSlot.isFollowUpWeapon(weapon, hit.owner.getMainHandItem());
        gui.fill(x, y, x + 22, y + 22, Math.round(146 * fade) << 24 | 0x102338);
        gui.renderOutline(x, y, 22, 22, Math.round(85 * fade) << 24 | 0x7193A8);
        if (switched) {
            gui.renderOutline(x + 1, y + 1, 20, 20, Math.round(72 * fade) << 24 | 0x74F7FF);
        }
        int color = switched ? Math.round(248 * fade) << 24 | 0xB4FFFF : Math.round(174 * fade) << 24 | 0xBDDBE9;
        // Walk the 84 distinct border pixels clockwise from the top center.
        int n = Mth.ceil(84 * (1 - age / TenthSlot.WINDOW));
        gui.fill(x + 11, y, x + 11 + Math.min(n, 10), y + 1, color);
        if (n > 10) gui.fill(x + 21, y, x + 22, y + Math.min(n - 10, 21), color);
        if (n > 31) gui.fill(x + 22 - Math.min(n - 31, 21), y + 21, x + 22, y + 22, color);
        if (n > 52) gui.fill(x, y + 22 - Math.min(n - 52, 21), x + 1, y + 22, color);
        if (n > 73) gui.fill(x, y, x + n - 73, y + 1, color);
        gui.pose().pushPose();
        gui.pose().translate(x + 11, y + 11, 0);
        gui.pose().scale(fade, fade, 1);
        gui.renderItem(weapon, -8, -8);
        gui.pose().popPose();
    }

    private static void slot(GuiGraphics gui, Echo echo, int x, int y, float age) {
        float breakUp = ease(age, 11, END);
        float flash = 1 - Mth.clamp(Math.abs(age - 10) / 1.6F, 0, 1);
        int edge = Math.round(176 + flash * 79) << 24 | 0xDDFAFF;
        if (age < 13) {
            int base = Math.round((156 + flash * 40) * (1 - ease(age, 11, 13))) << 24 | 0x182B42;
            gui.fill(x + 1, y + 1, x + 21, y + 21, base);
            gui.pose().pushPose();
            gui.pose().translate(x + 11, y + 11, 0);
            float scale = Math.max(.01F, (1 + .15F * flash) * (1 - ease(age, 11, 13)));
            gui.pose().scale(scale, scale, 1);
            gui.renderItem(echo.cue.weapon(), -8, -8);
            gui.pose().popPose();
        }
        // Break the actual frame into chips after the contact pulse, using the same clock as the skin.
        for (int i = 0; i < 4; i++) {
            int sign = i % 2 == 0 ? -1 : 1;
            for (int j = 0; j < 5; j++) {
                int seed = Mth.murmurHash3Mixer(i * 5 + j);
                int across = 4 * j - 8;
                int out = sign * 10;
                int cx = i < 2 ? out : across, cy = i < 2 ? across : out;
                int dx = Math.round(cx * (1 + breakUp * .75F));
                int dy = Math.round(cy - breakUp * (10 + (seed & 15)));
                int length = age <= 11 ? 2 : 1;
                int w = i < 2 ? 1 : length, h = i < 2 ? length : 1;
                int color = Math.round((edge >>> 24) * (1 - breakUp)) << 24 | (edge & 0xffffff);
                gui.fill(x + 11 + dx - w, y + 11 + dy - h, x + 11 + dx + w, y + 11 + dy + h, color);
            }
        }
    }

    private static float ease(float age, float start, float end) {
        float t = Mth.clamp((age - start) / (end - start), 0, 1);
        return t * t * (3 - 2 * t);
    }
}
