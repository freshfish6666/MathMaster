package com.freshfish.mathmaster.client.dialogue;

import com.freshfish.mathmaster.MathMaster;
import com.freshfish.mathmaster.dialogue.DialogueScript;
import com.freshfish.mathmaster.entity.WellKeeperEntity;
import com.freshfish.mathmaster.network.WellKeeperDialoguePayload;
import com.mojang.logging.LogUtils;
import java.io.IOException;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

public final class WellKeeperDialogueClient {
    private static final ResourceLocation SCRIPT = ResourceLocation.fromNamespaceAndPath(MathMaster.MODID, "well_keeper");

    private WellKeeperDialogueClient() {}

    public static void accept(WellKeeperDialoguePayload payload) {
        var game = Minecraft.getInstance();
        if (game.player == null || game.level == null || game.screen != null
                || !(game.level.getEntity(payload.keeper()) instanceof WellKeeperEntity)) return;
        try {
            var script = DialogueScript.load(game.getResourceManager(), SCRIPT);
            String start = payload.complete() ? "complete" : script.start();
            if (!script.nodes().containsKey(start)) throw new IOException("Missing dialogue node " + start);
            game.setScreen(new DialogueScreen(script, start, (screen, node, choice) -> {
                if (game.screen != screen) return;
                String target = script.nodes().get(node).target(choice).orElseThrow();
                if (target.isEmpty()) screen.onClose();
                else screen.showNode(target);
            }, () -> game.setScreen(null)));
        } catch (IOException exception) {
            LogUtils.getLogger().error("Could not open well keeper dialogue", exception);
            game.gui.getChat().addMessage(Component.translatable("gui.mathmaster.dialogue.load_error"));
        }
    }
}
