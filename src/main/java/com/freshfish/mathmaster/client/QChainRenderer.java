package com.freshfish.mathmaster.client;

import com.freshfish.mathmaster.MathMaster;
import com.freshfish.mathmaster.event.QChain;
import com.freshfish.mathmaster.init.ModItems;
import com.freshfish.mathmaster.network.QChainPayload;
import com.freshfish.mathmaster.network.QChainPayload.Phase;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.event.RenderPlayerEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.joml.Vector3f;
import org.lwjgl.glfw.GLFW;

@EventBusSubscriber(modid = MathMaster.MODID, value = Dist.CLIENT)
public final class QChainRenderer {
    // Server range starts at the eyes. Allow for the feet origin and interpolated movement.
    private static final int MAX_LINE_LENGTH = QChain.RANGE + 4;
    private static final Map<Integer, QChainRenderer> LINES = new HashMap<>();
    private static boolean held;
    private final ClientLevel level;
    private final QChainPayload cast;
    private long contact = -1, reel = -1;
    private Vec3 grip, end;

    private QChainRenderer(ClientLevel level, QChainPayload cast) {
        this.level = level;
        this.cast = cast;
    }

    public static void accept(QChainPayload packet) {
        var level = Minecraft.getInstance().level;
        if (level == null) return;
        var line = LINES.get(packet.owner());
        if (line == null || line.level != level || line.cast.start() != packet.start()) {
            if (packet.phase() == Phase.REEL) return;
            line = new QChainRenderer(level, packet);
            LINES.put(packet.owner(), line);
        }
        if (packet.phase() == Phase.LATCH && line.contact < 0) line.contact = level.getGameTime();
        if (packet.phase() == Phase.REEL && line.reel < 0) line.reel = level.getGameTime();
    }

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        var mc = Minecraft.getInstance();
        if (!mc.options.keyUse.isDown()) held = false;
        LINES.values().removeIf(line -> line.level != mc.level
                || line.level.getGameTime() - line.cast.start() > 30
                || line.reel >= 0 && line.level.getGameTime() - line.reel >= 3
                || !(line.level.getEntity(line.cast.owner()) instanceof Player player) || !player.isAlive());
    }

    @SubscribeEvent
    public static void logout(ClientPlayerNetworkEvent.LoggingOut event) {
        held = false;
        LINES.clear();
    }

    @SubscribeEvent
    public static void mouse(InputEvent.MouseButton.Pre event) {
        if (event.getAction() == GLFW.GLFW_RELEASE && Minecraft.getInstance().options.keyUse.matchesMouse(event.getButton())) {
            held = false;
        }
    }

    @SubscribeEvent
    public static void key(InputEvent.Key event) {
        if (event.getAction() == GLFW.GLFW_RELEASE && Minecraft.getInstance().options.keyUse.matches(event.getKey(), event.getScanCode())) {
            held = false;
        }
    }

    @SubscribeEvent
    public static void use(InputEvent.InteractionKeyMappingTriggered event) {
        if (!event.isUseItem()) return;
        var mc = Minecraft.getInstance();
        if (mc.player == null || mc.player.isSpectator() || mc.gameMode == null) return;
        var line = LINES.get(mc.player.getId());
        boolean live = line != null && line.level == mc.level && line.reel < 0;
        // Vanilla visits the main hand first. An offhand chain only gets a turn if that hand passed.
        if (!live && (!mc.player.getItemInHand(event.getHand()).is(ModItems.Q_CHAIN.get())
                || mc.player.getCooldowns().isOnCooldown(ModItems.Q_CHAIN.get()))) return;
        // Holding use produces another vanilla click every four ticks. Only a fresh press releases.
        event.setCanceled(true);
        event.setSwingHand(false);
        if (held) return;
        held = true;
        if (live) {
            if (mc.player.connection.hasChannel(QChainPayload.Release.TYPE)) {
                PacketDistributor.sendToServer(new QChainPayload.Release(line.cast.start()));
            }
            return;
        }
        // Use the ordinary packet carrying current yaw/pitch even when aiming at a chest or other usable block.
        // gameMode.useItem does not call onClickInput again.
        var result = mc.gameMode.useItem(mc.player, event.getHand());
        event.setSwingHand(result.shouldSwing());
    }

    private HumanoidArm arm(Player player) {
        var main = player.getMainArm();
        return cast.offhand() ? main.getOpposite() : main;
    }

    @SubscribeEvent
    public static void hand(RenderPlayerEvent.Post event) {
        var player = event.getEntity();
        var line = LINES.get(player.getId());
        if (line == null || line.level != player.level()) return;
        var arm = line.arm(player);
        var stack = new PoseStack();
        stack.mulPose(event.getPoseStack().last().pose());
        float scale = player.getScale();
        stack.scale(scale, scale, scale);
        stack.mulPose(Axis.YP.rotationDegrees(180 - Mth.rotLerp(event.getPartialTick(), player.yBodyRotO, player.yBodyRot)));
        stack.scale(-.9375F, -.9375F, .9375F);
        stack.translate(0, -1.501F, 0);
        // Sample the rendered hand (including the slim-arm pivot correction) at the held-item transform.
        event.getRenderer().getModel().translateToHand(arm, stack);
        stack.mulPose(Axis.XP.rotationDegrees(-90));
        stack.mulPose(Axis.YP.rotationDegrees(180));
        line.grip = new Vec3(stack.last().pose().transformPosition(arm == HumanoidArm.RIGHT ? .0625F : -.0625F,
                .125F, -.625F, new Vector3f()));
    }

    private Vec3 hand(Player player, Camera camera, float partial) {
        if (camera.getEntity() == player && !camera.isDetached()) {
            float side = arm(player) == HumanoidArm.RIGHT ? 1 : -1;
            float swing = Mth.sin(Mth.sqrt(player.getAttackAnim(partial)) * Mth.PI);
            return camera.getNearPlane().getPointOnPlane(side * (.52F - .22F * swing), -.53F + .14F * swing)
                    .scale(700.0 / Minecraft.getInstance().options.fov().get());
        }
        return grip != null ? grip : player.getRopeHoldPosition(partial).subtract(camera.getPosition());
    }

    @SubscribeEvent
    public static void render(RenderLevelStageEvent event) {
        if (LINES.isEmpty()) return;
        if (event.getStage() == RenderLevelStageEvent.Stage.AFTER_SKY) LINES.values().forEach(line -> line.grip = null);
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES) return;
        var mc = Minecraft.getInstance();
        var camera = event.getCamera();
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        var buffers = mc.renderBuffers().bufferSource();
        for (var line : LINES.values()) {
            if (line.level != mc.level || !(line.level.getEntity(line.cast.owner()) instanceof Player player)
                    || !player.isAlive() || camera.getPosition().distanceToSqr(player.position()) > 64 * 64) continue;
            Vec3 hand = line.hand(player, camera, partial);
            if (line.cast.target() < 0) line.end = line.cast.anchor();
            else {
                var target = line.level.getEntity(line.cast.target());
                if (target != null) line.end = target.getPosition(partial).add(line.cast.anchor());
            }
            if (line.end == null || line.end.distanceToSqr(player.position()) > MAX_LINE_LENGTH * MAX_LINE_LENGTH) continue;
            long now = line.level.getGameTime();
            float flight = Mth.clamp(((line.reel >= 0 ? line.reel : now) - line.cast.start() + partial)
                    / line.cast.flight(), 0, 1);
            if (line.contact >= 0) flight = 1;
            if (line.reel >= 0) flight *= 1 - Mth.clamp((now - line.reel + partial) / 3, 0, 1);
            float flash = line.contact < 0 ? 0 : 1 - Mth.clamp((now - line.contact + partial) / 4, 0, 1);
            Vec3 tip = hand.lerp(line.end.subtract(camera.getPosition()), flight);
            QChainMesh.draw(event.getPoseStack().last().pose(), buffers.getBuffer(QChainMesh.METAL), camera,
                    hand, tip, flash);
        }
        buffers.endBatch(QChainMesh.METAL);
    }
}
