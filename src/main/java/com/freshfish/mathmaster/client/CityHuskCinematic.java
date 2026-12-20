package com.freshfish.mathmaster.client;

import com.freshfish.mathmaster.MathMaster;
import com.freshfish.mathmaster.dimension.DigitalDimension;
import com.freshfish.mathmaster.entity.CityHusk;
import com.freshfish.mathmaster.init.ModSounds;
import com.freshfish.mathmaster.network.CityHuskFinalePayload;
import com.freshfish.mathmaster.worldgen.FractalCityLayout;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.multiplayer.ClientLevel;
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
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import org.lwjgl.glfw.GLFW;

/** One synchronized exposure per city. Leave the real camera entity, FOV and perspective untouched. */
@EventBusSubscriber(modid = MathMaster.MODID, value = Dist.CLIENT)
public final class CityHuskCinematic {
    private static CityHuskCinematic current;
    private final CityHuskFinalePayload session;
    private final ClientLevel level;
    private final LocalPlayer viewer;
    private final List<SoundInstance> sounds = new ArrayList<>();
    private int lastCue;

    private CityHuskCinematic(Minecraft mc, CityHuskFinalePayload session) {
        this.session = session;
        level = mc.level;
        viewer = mc.player;
        lastCue = age() - 1;
    }

    public static void accept(CityHuskFinalePayload payload) {
        if (payload.start() < 0) {
            if (current != null && current.session.city().equals(payload.city())) clear();
            return;
        }
        var mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null || !mc.level.dimension().equals(DigitalDimension.LEVEL)) return;
        if (active() && current.session.equals(payload)) return;
        var next = new CityHuskCinematic(mc, payload);
        if (!next.valid(mc)) return;
        clear();
        current = next;
        if (mc.gameMode != null && mc.gameMode.isDestroying()) mc.gameMode.stopDestroyBlock();
        if (mc.player.isUsingItem()) mc.player.stopUsingItem();
        mc.player.setSprinting(false);
        KeyMapping.releaseAll();
        next.update(mc);
    }

    private int age() {
        return (int) (level.getGameTime() - session.start());
    }

    private boolean valid(Minecraft mc) {
        return mc.level == level && mc.player == viewer && viewer.isAlive() && !viewer.isCreative() && !viewer.isSpectator()
                && age() < CityHusk.ZERO_TICKS && FractalCityLayout.containsCity(session.city(), viewer.blockPosition());
    }

    public static boolean active() {
        return current != null && current.valid(Minecraft.getInstance());
    }

    public static boolean showing() {
        return active() && current.age() >= 0;
    }

    private static void clear() {
        if (current == null) return;
        current.stopSounds();
        current = null;
    }

    @SubscribeEvent
    public static void disconnect(ClientPlayerNetworkEvent.LoggingOut event) {
        clear();
    }

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        if (current == null) return;
        if (!active()) clear();
        else current.update(Minecraft.getInstance());
    }

    private void update(Minecraft mc) {
        int age = age();
        // Keep the completed print on the table for its full exposure. Close via vanilla so
        // other viewers' containers (including unfinished puzzles) are returned normally.
        if (age >= 0 && mc.screen instanceof AbstractContainerScreen<?> menu) menu.onClose();
        // A time resync can skip or repeat a beat. Never replay the whole score on a late packet.
        for (int tick = Math.max(lastCue + 1, age - 2); tick <= age; tick++) {
            switch (tick) {
                case 20 - CityHuskFinalePayload.DELAY -> {
                    // LuoshuScreen already plays the shutter 1 s into its own exposure.
                    if (!(mc.screen instanceof LuoshuScreen table && table.getMenu().developed())) {
                        play(ModSounds.LUOSHU_SHUTTER.get(), .4F, 1);
                    }
                }
                case 0 -> play(SoundEvents.RESPAWN_ANCHOR_DEPLETE.value(), .75F, .56F);
                case 8 -> play(ModSounds.CITY_HUSK_GROWL.get(), .65F, .82F);
                case 20, 29, 38 -> play(SoundEvents.SCULK_CATALYST_BLOOM, .58F, 1.2F - tick * .014F);
                case 48 -> play(SoundEvents.CHAIN_BREAK, .72F, .62F);
                case 58 -> play(ModSounds.CITY_HUSK_STEP.get(), 1, .6F);
                case 63, 78, 89 -> play(SoundEvents.DEEPSLATE_BRICKS_BREAK, .56F, 1.55F - tick * .01F);
                case 67 -> play(ModSounds.CITY_HUSK_ROAR.get(), 1, .86F);
                case 84 -> play(SoundEvents.WARDEN_SONIC_CHARGE, .42F, 1.42F);
                case 106 -> {
                    stopSounds();
                    play(ModSounds.LUOSHU_SHUTTER.get(), .65F, .88F);
                }
            }
        }
        lastCue = Math.max(age, lastCue);
    }

    private void play(SoundEvent sound, float volume, float pitch) {
        var cue = new SimpleSoundInstance(sound.getLocation(), SoundSource.HOSTILE, volume, pitch,
                SoundInstance.createUnseededRandom(), false, 0, SoundInstance.Attenuation.NONE, 0, 0, 0, true);
        sounds.add(cue);
        Minecraft.getInstance().getSoundManager().play(cue);
    }

    private void stopSounds() {
        sounds.forEach(Minecraft.getInstance().getSoundManager()::stop);
        sounds.clear();
    }

    public static boolean hold(Player player) {
        if (!(player instanceof LocalPlayer) || !active() || current.viewer != player) return false;
        player.setDeltaMovement(Vec3.ZERO);
        player.resetFallDistance();
        return true;
    }

    @SubscribeEvent
    public static void movement(MovementInputUpdateEvent event) {
        if (!hold(event.getEntity())) return;
        var keys = event.getInput();
        keys.forwardImpulse = keys.leftImpulse = 0;
        keys.up = keys.down = keys.left = keys.right = keys.jumping = keys.shiftKeyDown = false;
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

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void mouse(InputEvent.MouseButton.Pre event) {
        if (active() && event.getAction() == GLFW.GLFW_PRESS && Minecraft.getInstance().screen == null) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void key(InputEvent.Key event) {
        // This callback follows KeyMapping.click. Never queue a drop, use or camera toggle for release.
        if (active() && event.getAction() != GLFW.GLFW_RELEASE && Minecraft.getInstance().screen == null) {
            KeyMapping.releaseAll();
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void render(RenderGuiEvent.Pre event) {
        if (!showing()) return;
        event.setCanceled(true);
        float age = current.age() + event.getPartialTick().getGameTimeDeltaPartialTick(false);
        CityHuskShot.render(event.getGuiGraphics(), age, current.session);
    }
}
