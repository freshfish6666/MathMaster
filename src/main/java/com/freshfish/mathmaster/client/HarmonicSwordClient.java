package com.freshfish.mathmaster.client;

import com.freshfish.mathmaster.init.ModItems;
import com.freshfish.mathmaster.item.HarmonicSwordItem;
import com.freshfish.mathmaster.network.HarmonicBlockSwingPayload;
import com.freshfish.mathmaster.network.HarmonicEmptySwingPayload;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.network.PacketDistributor;

public final class HarmonicSwordClient {
    private static final long MINE_HOLD_MS = 150;
    private static BlockPress blockPress;

    private HarmonicSwordClient() {}

    public static void emptyClick(PlayerInteractEvent.LeftClickEmpty event) {
        // Vanilla has already reset the local attack timer here; the server checks its pre-swing value.
        var player = event.getEntity();
        if (player.level().isClientSide && !CourtCinematic.active() && !CityHuskCinematic.active() && !MirrorInfluence.locked() && !player.isSpectator()
                && !HarmonicSwordItem.waveSource(player).isEmpty()
                && !(ModList.get().isLoaded("bettercombat") && BetterCombat.offHandSwing(player)))
            PacketDistributor.sendToServer(HarmonicEmptySwingPayload.INSTANCE);
    }

    // Better Combat also posts LeftClickEmpty for the second hand, before sending its attack.
    // Keep its optional API out of the base listener's class signatures.
    private static final class BetterCombat {
        static boolean offHandSwing(Player player) {
            if (!(player instanceof net.bettercombat.api.EntityPlayer_BetterCombat combat)) return false;
            var attack = combat.getCurrentAttack();
            return attack != null && attack.isOffHand();
        }
    }

    public static boolean deferBlockAttack(Minecraft minecraft) {
        var player = minecraft.player;
        if (player == null || !canTap(minecraft, player) || minecraft.gameMode.isDestroying()) return false;
        var sword = HarmonicSwordItem.waveSource(player);
        if (sword.isEmpty()) return false;
        blockPress = new BlockPress(minecraft.level, player, player.getInventory().selected,
                player.getMainHandItem().getItem(), sword == player.getMainHandItem(), Util.getMillis());
        return true;
    }

    public static boolean continueBlockAttack(Minecraft minecraft, boolean held) {
        cancelInvalidPress(minecraft);
        var press = blockPress;
        if (press == null) return false;
        boolean shortPress = Util.getMillis() - press.startedAt < MINE_HOLD_MS;
        if (held && shortPress) return true;
        blockPress = null;
        if (!held && shortPress && !minecraft.options.keyAttack.isDown()) {
            press.player.resetAttackStrengthTicker();
            PacketDistributor.sendToServer(HarmonicBlockSwingPayload.INSTANCE);
            press.player.swing(InteractionHand.MAIN_HAND);
        }
        return false;
    }

    public static void tick(ClientTickEvent.Post event) {
        if (blockPress != null) cancelInvalidPress(Minecraft.getInstance());
    }

    private static void cancelInvalidPress(Minecraft minecraft) {
        var press = blockPress;
        if (press == null) return;
        var player = press.player;
        if (minecraft.level != press.level || minecraft.player != player || !canTap(minecraft, player)
                || player.getInventory().selected != press.slot || player.getMainHandItem().getItem() != press.weapon) {
            blockPress = null;
            return;
        }
        var sword = HarmonicSwordItem.waveSource(player);
        if (sword.isEmpty() || (sword == player.getMainHandItem()) != press.mainHand) blockPress = null;
    }

    private static boolean canTap(Minecraft minecraft, LocalPlayer player) {
        return !CourtCinematic.active() && !CityHuskCinematic.active() && !MirrorInfluence.locked() && minecraft.screen == null
                && minecraft.getOverlay() == null && minecraft.mouseHandler.isMouseGrabbed()
                && minecraft.isWindowActive() && player.isAlive() && !player.isSpectator()
                && !player.isUsingItem() && !player.isHandsBusy();
    }

    public static void registerProperty() {
        ItemProperties.register(ModItems.HARMONIC_SWORD.get(), ResourceLocation.fromNamespaceAndPath("mathmaster", "harmonic_charged"),
                (stack, level, entity, seed) -> HarmonicSwordItem.charge(stack) == HarmonicSwordItem.MAX_CHARGE ? 1F : 0F);
    }

    private record BlockPress(ClientLevel level, LocalPlayer player, int slot, Item weapon, boolean mainHand,
                              long startedAt) {}
}
