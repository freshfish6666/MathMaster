package com.freshfish.mathmaster.client;

import com.freshfish.mathmaster.item.PrimePistolItem;
import com.freshfish.mathmaster.network.PrimePistolInputPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.network.protocol.game.ServerboundSetCarriedItemPacket;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

/** Capture discrete physical presses before vanilla's held-button use/attack repetition. */
public final class PrimePistolInput {
    private PrimePistolInput() {}
    private static boolean holding() {
        var mc = Minecraft.getInstance();
        return mc.player != null && !CourtCinematic.active() && !CityHuskCinematic.active() && !MirrorInfluence.locked()
                && mc.screen == null && mc.isWindowActive() && mc.mouseHandler.isMouseGrabbed()
                && !mc.player.isSpectator() && mc.player.getMainHandItem().getItem() instanceof PrimePistolItem;
    }
    private static void send(byte action) {
        var player = Minecraft.getInstance().player;
        if (player.getCooldowns().isOnCooldown(player.getMainHandItem().getItem())) return;
        // Raw input can arrive before gameMode.tick synchronizes a newly selected hotbar slot.
        player.connection.send(new ServerboundSetCarriedItemPacket(player.getInventory().selected));
        PacketDistributor.sendToServer(new PrimePistolInputPayload(action, player.getInventory().selected,
                player.getYRot(), player.getXRot()));
        PrimePistolFeedback.press(); // Never predicts acceptance or consumes the hidden sequence.
    }
    public static void mouse(InputEvent.MouseButton.Pre event) {
        if (!holding()) return;
        var options = Minecraft.getInstance().options;
        boolean count = options.keyUse.matchesMouse(event.getButton());
        boolean fire = options.keyAttack.matchesMouse(event.getButton());
        if (!count && !fire) return;
        if (count) options.keyUse.setDown(false);
        if (fire) options.keyAttack.setDown(false);
        if (event.getAction() == GLFW.GLFW_PRESS) send(count ? PrimePistolInputPayload.COUNT : PrimePistolInputPayload.FIRE);
        event.setCanceled(true); // Also swallow releases, so vanilla cannot latch either mouse binding.
    }
    public static void key(InputEvent.Key event) {
        if (!holding() || event.getAction() != GLFW.GLFW_PRESS) return;
        var options = Minecraft.getInstance().options;
        if (options.keyUse.matches(event.getKey(), event.getScanCode())) send(PrimePistolInputPayload.COUNT);
        else if (options.keyAttack.matches(event.getKey(), event.getScanCode())) send(PrimePistolInputPayload.FIRE);
    }
    public static void vanillaInteraction(InputEvent.InteractionKeyMappingTriggered event) {
        if (holding() && (event.isAttack() || event.isUseItem())) {
            event.setCanceled(true);
            event.setSwingHand(false); // Keyboard repeat, block mining and offhand use never become extra inputs.
        }
    }
}
