package com.freshfish.mathmaster.client;

import com.freshfish.mathmaster.MathMaster;
import com.freshfish.mathmaster.dimension.MirrorClock;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.MovementInputUpdateEvent;

/** Movement speed is a synced server attribute. Scale only turn deltas here, never saved options. */
@EventBusSubscriber(modid = MathMaster.MODID, value = Dist.CLIENT)
public final class MirrorInfluence {
    private static final List<SoundInstance> voices = new ArrayList<>();
    private static LocalPlayer viewer;
    private static int last = -1;

    private MirrorInfluence() {}

    public static boolean locked() {
        double age = ZenithSky.mirrorAge(0);
        return age >= MirrorClock.LOCK && age < MirrorClock.RELEASE;
    }

    public static double turn(double delta) {
        return delta * MirrorClock.turn(ZenithSky.mirrorAge(0));
    }

    public static boolean hold(Player player) {
        if (player != Minecraft.getInstance().player || !locked()) return false;
        player.setDeltaMovement(Vec3.ZERO);
        player.resetFallDistance();
        return true;
    }

    @SubscribeEvent
    public static void movement(MovementInputUpdateEvent event) {
        if (event.getEntity() != Minecraft.getInstance().player || !locked()) return;
        var input = event.getInput();
        input.forwardImpulse = input.leftImpulse = 0;
        input.up = input.down = input.left = input.right = input.jumping = input.shiftKeyDown = false;
    }

    @SubscribeEvent
    public static void interact(InputEvent.InteractionKeyMappingTriggered event) {
        if (!locked()) return;
        event.setSwingHand(false);
        event.setCanceled(true);
    }

    @SubscribeEvent
    public static void scroll(InputEvent.MouseScrollingEvent event) {
        if (locked() && Minecraft.getInstance().screen == null) event.setCanceled(true);
    }

    private static void discard(KeyMapping key) {
        while (key.consumeClick()) { /* Do not queue actions to execute after release. */ }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void inputs(ClientTickEvent.Pre event) {
        var mc = Minecraft.getInstance();
        if (mc.player == null || !locked()) return;
        hold(mc.player);
        if (mc.player.isUsingItem()) mc.player.stopUsingItem();
        if (mc.gameMode != null && mc.gameMode.isDestroying()) mc.gameMode.stopDestroyBlock();
        if (mc.player.isSprinting()) mc.player.setSprinting(false);
        if (mc.screen != null) return;
        var keys = mc.options;
        discard(keys.keyDrop);
        discard(keys.keySwapOffhand);
        discard(keys.keyInventory);
        discard(keys.keyAttack);
        discard(keys.keyUse);
        discard(keys.keyPickItem);
        for (var key : keys.keyHotbarSlots) discard(key);
    }

    @SubscribeEvent
    public static void sounds(ClientTickEvent.Post event) {
        var mc = Minecraft.getInstance();
        int age = (int)ZenithSky.mirrorAge(0);
        if (viewer != null && (mc.player != viewer || age < last)) reset();
        if (age < 0 || mc.player == null || mc.isPaused() || age == last) return;
        viewer = mc.player;
        // A clock correction or late packet must not replay a burst of old sounds.
        if (age == 60 || age == 120 || age == 180 || age == 240 || age == 280 || age == MirrorClock.LOCK) {
            play(SoundEvents.WOODEN_BUTTON_CLICK_ON, .33F, .98F - age*.0013F);
            if (age == MirrorClock.LOCK) play(SoundEvents.WOODEN_TRAPDOOR_CLOSE, .31F, .66F);
        }
        if (age >= 150 && (age < 240 ? (age-150)%30 == 0 : age%20 == 0))
            play(SoundEvents.WARDEN_HEARTBEAT, .14F+.29F*(float)MirrorClock.strain(age), .92F);
        last = age;
    }

    private static void play(SoundEvent event, float volume, float pitch) {
        var manager = Minecraft.getInstance().getSoundManager();
        voices.removeIf(voice -> !manager.isActive(voice));
        var voice = new SimpleSoundInstance(event.getLocation(), SoundSource.WEATHER, volume, pitch,
                SoundInstance.createUnseededRandom(), false, 0, SoundInstance.Attenuation.NONE, 0, 0, 0, true);
        voices.add(voice);
        manager.play(voice);
    }

    @SubscribeEvent
    public static void logout(ClientPlayerNetworkEvent.LoggingOut event) { reset(); }

    private static void reset() {
        viewer = null;
        last = -1;
        MirrorBlur.release();
        if (voices.isEmpty()) return;
        voices.forEach(Minecraft.getInstance().getSoundManager()::stop);
        voices.clear();
    }
}
