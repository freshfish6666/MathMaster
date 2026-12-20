package com.freshfish.mathmaster.client.dialogue;

import com.freshfish.mathmaster.MathMaster;
import com.freshfish.mathmaster.dialogue.DialogueScript;
import com.freshfish.mathmaster.entity.FourHallChallenge;
import com.mojang.logging.LogUtils;
import java.io.IOException;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.RegisterClientCommandsEvent;
import org.slf4j.Logger;

/** Local showcase for dialogue assets and navigation. */
@EventBusSubscriber(modid = MathMaster.MODID, value = Dist.CLIENT)
public final class DialoguePreview {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static DialogueScreen preview;
    private static ClientLevel openedIn;

    private DialoguePreview() {}

    @SubscribeEvent
    public static void register(RegisterClientCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("mathmasterdialogue")
                .then(Commands.literal("preview").executes(context -> open(false)))
                .then(Commands.literal("restart").executes(context -> open(true))));
    }

    private static int open(boolean restart) {
        var game = Minecraft.getInstance();
        if (game.player == null || game.level == null) return 0;
        if (restart || preview == null || openedIn != game.level) {
            try {
                var script = DialogueScript.load(game.getResourceManager(), FourHallChallenge.SCRIPT);
                preview = new DialogueScreen(script, script.start(), (screen, node, choice) -> {
                    if (preview != screen || game.screen != screen) return;
                    String target = script.nodes().get(node).target(choice).orElseThrow();
                    if (target.isEmpty()) {
                        preview = null;
                        openedIn = null;
                        screen.onClose();
                    } else {
                        screen.showNode(target);
                    }
                }, () -> game.setScreen(null));
                openedIn = game.level;
            } catch (IOException exception) {
                LOGGER.error("Could not load dialogue preview {}", FourHallChallenge.SCRIPT, exception);
                game.gui.getChat().addMessage(Component.translatable("gui.mathmaster.dialogue.load_error"));
                return 0;
            }
        }
        game.setScreen(preview);
        return 1;
    }

    @SubscribeEvent
    public static void logout(ClientPlayerNetworkEvent.LoggingOut event) {
        preview = null;
        openedIn = null;
    }
}
