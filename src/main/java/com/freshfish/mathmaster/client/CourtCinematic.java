package com.freshfish.mathmaster.client;

import com.freshfish.mathmaster.MathMaster;
import com.freshfish.mathmaster.client.CourtMotion.V;
import com.freshfish.mathmaster.dimension.CourtShow;
import com.freshfish.mathmaster.network.CourtLeavePayload;
import com.freshfish.mathmaster.network.CourtWatchPayload;
import com.freshfish.mathmaster.worldgen.CourtLayout;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.MovementInputUpdateEvent;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

/** A local lens on a shared show. Never move the player or replace their camera entity or preferences. */
@EventBusSubscriber(modid = MathMaster.MODID, value = Dist.CLIENT)
public final class CourtCinematic {
    public record View(Vec3 position, float yaw, float pitch, double fov) {}

    private static CourtCinematic current;
    private final CourtWatchPayload session;
    private final ClientLevel level;
    private final CourtLayout court;
    private final Vec3 zero;
    private final int xx, xz;
    private boolean followMoon, vault;
    private View view;

    private CourtCinematic(ClientLevel level, CourtLayout court, CourtWatchPayload session) {
        this.level = level;
        this.court = court;
        this.session = session;
        var origin = court.at(0, 0, 0);
        zero = Vec3.atCenterOf(origin);
        var axis = court.at(1, 0, 0).subtract(origin);
        xx = axis.getX();
        xz = axis.getZ();
        followMoon = CourtShow.followMoon(level.getTimeOfDay(0));
        vault = !canSeeDeck();
    }

    private static boolean available(Minecraft mc) {
        return mc.player != null && mc.player.isAlive() && !mc.player.isSpectator()
                && mc.getCameraEntity() == mc.player && mc.screen == null && !FourSoulView.controlled();
    }

    static boolean begin(ClientLevel level, CourtLayout court, CourtWatchPayload session) {
        var mc = Minecraft.getInstance();
        if (level == null || level.getGameTime() - session.startTick() >= CourtShow.DURATION
                || !available(mc) || !loaded(level, court.at(70, 45, 82))) return false;
        if (current != null) return current.session.equals(session);
        current = new CourtCinematic(level, court, session);
        if (mc.gameMode != null) mc.gameMode.stopDestroyBlock();
        mc.player.setSprinting(false);
        return true;
    }

    // ClientLevel.hasChunk always returns true in 1.21.1. Probe actual received chunks without loading.
    private static boolean loaded(ClientLevel level, BlockPos pos) {
        return level.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4) != null;
    }

    private boolean canSeeDeck() {
        var mc = Minecraft.getInstance();
        int radius = mc.options.getEffectiveRenderDistance();
        if (radius < 6) return false;
        var body = mc.player.chunkPosition();
        for (int x : new int[]{38, 70, 102}) {
            var p = court.at(x, 75, 2);
            if (Math.abs((p.getX() >> 4) - body.x) > radius || Math.abs((p.getZ() >> 4) - body.z) > radius
                    || !loaded(level, p)) return false;
        }
        return loaded(level, court.at(70, 75, 21));
    }

    static void tick() {
        if (current == null) return;
        var mc = Minecraft.getInstance();
        long age = current.level.getGameTime() - current.session.startTick();
        if (mc.level != current.level || !available(mc) || age >= CourtShow.DURATION) {
            leave();
            return;
        }
        // Lock each decision before its cut. Mid-shot chunk arrivals and sunrise cannot switch cameras.
        if (age <= CourtShow.LOCK_SUBJECT) current.followMoon = CourtShow.followMoon(current.level.getTimeOfDay(0));
        if (age >= CourtCameraPath.OBSERVATORY - 5 && age < CourtCameraPath.OBSERVATORY) {
            current.vault = !current.canSeeDeck();
        }
    }

    public static boolean active() { return current != null && Minecraft.getInstance().level == current.level; }

    static void end(CourtWatchPayload stop) {
        if (current != null && current.session.startTick() == stop.startTick()
                && current.session.origin().equals(stop.origin())) current = null;
    }

    static void decline(CourtWatchPayload update) {
        var connection = Minecraft.getInstance().getConnection();
        if (connection != null && connection.getConnection().isConnected() && connection.hasChannel(CourtLeavePayload.TYPE)) {
            PacketDistributor.sendToServer(new CourtLeavePayload(update.origin(), update.startTick()));
        }
    }

    static void leave() {
        if (current == null) return;
        var previous = current;
        current = null;
        decline(previous.session);
    }

    public static View camera(Camera camera, float partial) {
        var mc = Minecraft.getInstance();
        if (!active() || camera != mc.gameRenderer.getMainCamera() || camera.getEntity() != mc.player) return null;
        var window = mc.getWindow();
        current.view = current.sample(partial, window.getWidth() / (double)Math.max(1, window.getHeight()));
        return current.view;
    }

    private View sample(float partial, double aspect) {
        double t = Math.max(0, level.getGameTime() - session.startTick() + (double)partial);
        double angle = level.getTimeOfDay(partial) * (2 * Math.PI);
        V sun = new V(-xx*Math.sin(angle), Math.cos(angle), xz*Math.sin(angle));
        var shot = CourtCameraPath.shot(t, sun, followMoon, vault, aspect);
        // Inverse of CourtShowRenderer.local, including the half-block offset around the rotated origin.
        V p = shot.eye().minus(new V(.5, .5, .5)), f = shot.forward();
        Vec3 eye = zero.add(xx*p.x() - xz*p.z(), p.y(), xz*p.x() + xx*p.z());
        double x = xx*f.x() - xz*f.z(), z = xz*f.x() + xx*f.z();
        return new View(eye, (float)Math.toDegrees(Math.atan2(-x, z)),
                (float)-Math.toDegrees(Math.atan2(f.y(), Math.hypot(x, z))), shot.fov());
    }

    @SubscribeEvent
    public static void fov(ViewportEvent.ComputeFov event) {
        if (active() && current.view != null && event.usedConfiguredFov()
                && event.getCamera() == Minecraft.getInstance().gameRenderer.getMainCamera()) {
            event.setFOV(current.view.fov());
        }
    }

    @SubscribeEvent
    public static void movement(MovementInputUpdateEvent event) {
        if (!active() || event.getEntity() != Minecraft.getInstance().player) return;
        var input = event.getInput();
        input.forwardImpulse = input.leftImpulse = 0;
        input.up = input.down = input.left = input.right = input.jumping = input.shiftKeyDown = false;
    }

    @SubscribeEvent
    public static void interact(InputEvent.InteractionKeyMappingTriggered event) {
        if (!active()) return;
        event.setSwingHand(false);
        event.setCanceled(true);
    }

    @SubscribeEvent
    public static void scroll(InputEvent.MouseScrollingEvent event) {
        if (active()) event.setCanceled(true);
    }

    // A fresh press also works with toggle sneak or when already sneaking at the last observation.
    @SubscribeEvent
    public static void key(InputEvent.Key event) {
        if (!active() || event.getAction() != GLFW.GLFW_PRESS) return;
        var options = Minecraft.getInstance().options;
        if (options.keyShift.matches(event.getKey(), event.getScanCode()) || event.getKey() == GLFW.GLFW_KEY_ESCAPE) {
            leave();
            return;
        }
        // Key callbacks follow KeyMapping.click. Don't drop gear or switch perspective behind a hidden HUD.
        options.keyDrop.consumeClick();
        options.keySwapOffhand.consumeClick();
        options.keyTogglePerspective.consumeClick();
        for (var slot : options.keyHotbarSlots) slot.consumeClick();
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void mouse(InputEvent.MouseButton.Pre event) {
        if (!active() || event.getAction() != GLFW.GLFW_PRESS || Minecraft.getInstance().screen != null) return;
        if (Minecraft.getInstance().options.keyShift.matchesMouse(event.getButton())) leave();
        event.setCanceled(true);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void hud(RenderGuiEvent.Pre event) {
        if (!active()) return;
        event.setCanceled(true);
        var mc = Minecraft.getInstance();
        if (mc.options.hideGui) return;
        var gui = event.getGuiGraphics();
        var key = mc.options.keyShift;
        var message = Component.translatable("message.mathmaster.court.leave",
                key.isUnbound() ? Component.translatable("key.keyboard.escape") : key.getTranslatedKeyMessage());
        gui.drawCenteredString(mc.font, message, gui.guiWidth() / 2, gui.guiHeight() - 19, 0xC0FFFFFF);
    }
}
