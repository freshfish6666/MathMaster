package com.freshfish.mathmaster.client;

import com.freshfish.mathmaster.MathMaster;
import com.freshfish.mathmaster.network.FourSoulStatePayload;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FastColor;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.MovementInputUpdateEvent;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import net.neoforged.neoforge.client.event.RenderHandEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;

/** Renders the displaced soul independently of the real player and the perspective setting. */
@EventBusSubscriber(modid = MathMaster.MODID, value = Dist.CLIENT)
public final class FourSoulView {
    private record Soul(Vec3 origin, Vec3 offset, float yaw, float initialPitch, long start, long end) {}
    public record View(Vec3 position, float yaw, float pitch, float roll, boolean showBody) {}

    private static final Map<Integer, Soul> SOULS = new HashMap<>();
    private static Level level;
    private static PlayerModel<AbstractClientPlayer> wideSoul;
    private static PlayerModel<AbstractClientPlayer> slimSoul;

    private FourSoulView() {}

    public static void accept(FourSoulStatePayload payload) {
        var mc = Minecraft.getInstance();
        if (mc.level == null) return;
        updateLevel(mc.level);
        int id = payload.playerId();
        long now = mc.level.getGameTime();
        Soul previous = SOULS.get(id);
        if (payload.action() == FourSoulStatePayload.RETURN) {
            SOULS.remove(id);
        } else {
            long start = previous == null ? now - Math.max(0, 60 - payload.remaining()) : previous.start();
            float pitch = previous != null ? previous.initialPitch()
                    : mc.player != null && mc.player.getId() == id ? mc.player.getXRot() : 0;
            SOULS.put(id, new Soul(payload.origin(), payload.offset(), payload.yaw(), pitch, start,
                    now + payload.remaining()));
        }
        if (mc.player != null && id == mc.player.getId()) {
            if (payload.action() == FourSoulStatePayload.SEPARATE) {
                mc.gameMode.stopDestroyBlock();
                mc.player.stopUsingItem();
                mc.player.setSprinting(false);
                mc.player.playSound(SoundEvents.AMETHYST_BLOCK_RESONATE, .8F, 1.24F);
            } else if (payload.action() == FourSoulStatePayload.RETURN) {
                mc.player.playSound(SoundEvents.AMETHYST_BLOCK_CHIME, .8F, 1.42F);
            }
        }
    }

    public static boolean active() { return localSoul(Minecraft.getInstance()) != null; }

    public static boolean controlled() { return active() || FourClawView.active(); }

    public static void reloadModels() { wideSoul = slimSoul = null; }

    private static Soul localSoul(Minecraft mc) {
        if (mc.level == null || mc.level != level || mc.player == null || !mc.player.isAlive()
                || mc.player.isSpectator() || mc.player.isCreative()) return null;
        Soul soul = SOULS.get(mc.player.getId());
        return soul != null && mc.level.getGameTime() < soul.end() ? soul : null;
    }

    private static void updateLevel(Level current) {
        if (level == current) return;
        level = current;
        SOULS.clear();
    }

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        var mc = Minecraft.getInstance();
        updateLevel(mc.level);
        if (level != null && !SOULS.isEmpty()) {
            SOULS.entrySet().removeIf(entry -> entry.getValue().end() <= level.getGameTime()
                    || level.getEntity(entry.getKey()) instanceof AbstractClientPlayer player && !player.isAlive());
        }
    }

    @SubscribeEvent
    public static void respawn(ClientPlayerNetworkEvent.Clone event) {
        SOULS.remove(event.getOldPlayer().getId());
    }

    @SubscribeEvent
    public static void movement(MovementInputUpdateEvent event) {
        if (event.getEntity() != Minecraft.getInstance().player || !controlled()) return;
        var input = event.getInput();
        input.forwardImpulse = 0;
        input.leftImpulse = 0;
        input.up = input.down = input.left = input.right = input.jumping = input.shiftKeyDown = false;
    }

    @SubscribeEvent
    public static void interact(InputEvent.InteractionKeyMappingTriggered event) {
        if (!controlled()) return;
        event.setSwingHand(false);
        event.setCanceled(true);
    }

    @SubscribeEvent
    public static void hand(RenderHandEvent event) {
        if (active()) event.setCanceled(true);
    }

    public static View camera(Camera camera, float partial) {
        var mc = Minecraft.getInstance();
        Soul soul = localSoul(mc);
        if (soul == null || camera.getEntity() != mc.player) return null;
        var player = mc.player;
        double now = level.getGameTime() + partial;
        float strength = strength(soul, now);
        Vec3 body = player.getEyePosition(partial);
        Vec3 drift = soul.offset().multiply(1, 0, 1).normalize().scale(4.8).add(0, 1.7, 0);
        Vec3 desired = body.lerp(soul.origin().add(0, player.getEyeHeight(), 0).add(drift), strength);
        Vec3 position = clip(player, body, desired);
        // Anchor the look direction on impact, then let the player look around during the hold.
        float facing = (float) Math.toDegrees(Math.atan2(soul.offset().x, -soul.offset().z));
        float yaw = player.getViewYRot(partial);
        float offset = Mth.wrapDegrees(facing - soul.yaw());
        yaw += offset * strength;
        float pitch = Mth.clamp(player.getViewXRot(partial) + (25F - soul.initialPitch()) * strength, -90, 90);
        if (camera.isDetached()) {
            position = camera.getPosition().lerp(position, strength);
            position = clip(player, body, position);
            yaw = Mth.rotLerp(strength, camera.getYRot(), yaw);
            pitch = Mth.lerp(strength, camera.getXRot(), pitch);
        }
        return new View(position, yaw, pitch, camera.getRoll() * (1 - strength), position.distanceToSqr(body) > .64);
    }

    @SubscribeEvent
    public static void soulEdges(RenderGuiEvent.Pre event) {
        Soul soul = localSoul(Minecraft.getInstance());
        if (soul == null) return;
        double now = level.getGameTime() + event.getPartialTick().getGameTimeDeltaPartialTick(false);
        int alpha = (int) ((51 + 7 * Math.sin((now - soul.start()) * .16)) * strength(soul, now));
        if (alpha <= 0) return;
        var gui = event.getGuiGraphics();
        int width = gui.guiWidth(), height = gui.guiHeight();
        int inset = Math.max(1, Math.round(Math.min(width, height) * .16F));
        var type = RenderType.guiOverlay();
        var buffer = gui.bufferSource().getBuffer(type);
        var matrix = gui.pose().last().pose();
        int edge = FastColor.ARGB32.color(alpha, 135, 71, 190);
        int clear = edge & 0xFFFFFF;
        edgeGradient(buffer, matrix, 0, 0, width, 0, width - inset, inset, inset, inset, edge, clear);
        edgeGradient(buffer, matrix, width, 0, width, height, width - inset, height - inset, width - inset, inset, edge, clear);
        edgeGradient(buffer, matrix, width, height, 0, height, inset, height - inset, width - inset, height - inset, edge, clear);
        edgeGradient(buffer, matrix, 0, height, 0, 0, inset, inset, inset, height - inset, edge, clear);
        gui.bufferSource().endBatch(type);
    }

    private static void edgeGradient(VertexConsumer out, Matrix4f matrix, int ax, int ay, int bx, int by,
                                     int cx, int cy, int dx, int dy, int edge, int clear) {
        out.addVertex(matrix, ax, ay, 0).setColor(edge);
        out.addVertex(matrix, dx, dy, 0).setColor(clear);
        out.addVertex(matrix, cx, cy, 0).setColor(clear);
        out.addVertex(matrix, bx, by, 0).setColor(edge);
    }

    private static float strength(Soul soul, double now) {
        float out = Mth.clamp((float) (now - soul.start()) / 5, 0, 1);
        float back = Mth.clamp((float) (soul.end() - now) / 8, 0, 1);
        return out * (2 - out) * back * back * (3 - 2 * back);
    }

    private static Vec3 clip(AbstractClientPlayer player, Vec3 start, Vec3 end) {
        Vec3 travel = end.subtract(start);
        double fraction = 1, length = travel.length();
        if (length < 1e-4) return start;
        for (int i = 0; i < 8; i++) {
            Vec3 offset = new Vec3((i & 1) == 0 ? -.1 : .1, (i & 2) == 0 ? -.1 : .1, (i & 4) == 0 ? -.1 : .1);
            Vec3 from = start.add(offset);
            var hit = player.level().clip(new ClipContext(from, end.add(offset),
                    ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, player));
            if (hit.getType() != HitResult.Type.MISS) {
                fraction = Math.min(fraction, Math.max(0, (from.distanceTo(hit.getLocation()) - .08) / length));
            }
        }
        return start.add(travel.scale(fraction));
    }

    @SubscribeEvent
    public static void render(RenderLevelStageEvent event) {
        var mc = Minecraft.getInstance();
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES || SOULS.isEmpty() || mc.level != level) return;
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        double now = level.getGameTime() + partial;
        Vec3 eye = event.getCamera().getPosition();
        var buffers = mc.renderBuffers().bufferSource();
        var pose = event.getPoseStack();
        for (var entry : SOULS.entrySet()) {
            if (!(level.getEntity(entry.getKey()) instanceof AbstractClientPlayer player) || !player.isAlive()) continue;
            if (player == mc.player && event.getCamera().getEntity() == player) continue;
            Soul soul = entry.getValue();
            float alpha = strength(soul, now);
            if (alpha < .05) continue;
            Vec3 body = player.getPosition(partial);
            Vec3 destination = soul.origin().add(soul.offset());
            Vec3 ghost = body.lerp(destination, alpha);
            if (ghost.distanceToSqr(eye) > 36 * 36 || ghost.add(0, 1.15, 0).distanceToSqr(eye) < 1.1) continue;
            if (wideSoul == null) {
                var models = mc.getEntityModels();
                wideSoul = new PlayerModel<>(models.bakeLayer(ModelLayers.PLAYER), false);
                slimSoul = new PlayerModel<>(models.bakeLayer(ModelLayers.PLAYER_SLIM), true);
            }
            var skin = player.getSkin();
            PlayerModel<AbstractClientPlayer> model = skin.model() == PlayerSkin.Model.SLIM ? slimSoul : wideSoul;
            model.setupAnim(player, 0, 0, (float) (now - soul.start()), 0, 0);
            model.rightArm.xRot -= .29F;
            model.leftArm.xRot -= .36F;
            model.rightArm.zRot += .30F;
            model.leftArm.zRot -= .30F;
            model.rightLeg.xRot -= .20F;
            model.leftLeg.xRot += .16F;
            model.rightSleeve.copyFrom(model.rightArm);
            model.leftSleeve.copyFrom(model.leftArm);
            model.rightPants.copyFrom(model.rightLeg);
            model.leftPants.copyFrom(model.leftLeg);
            pose.pushPose();
            pose.translate(ghost.x - eye.x, ghost.y - eye.y, ghost.z - eye.z);
            pose.mulPose(Axis.YP.rotationDegrees(180 - soul.yaw()));
            pose.mulPose(Axis.XP.rotationDegrees(-14 * alpha));
            pose.scale(-1, -1, 1);
            pose.translate(0, -1.501, 0);
            var type = RenderType.entityTranslucent(skin.texture());
            model.renderToBuffer(pose, buffers.getBuffer(type), LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY,
                    FastColor.ARGB32.color((int) (142 * alpha), 187, 154, 255));
            pose.popPose();
        }
    }
}
