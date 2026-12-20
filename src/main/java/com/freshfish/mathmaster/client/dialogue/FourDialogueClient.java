package com.freshfish.mathmaster.client.dialogue;

import com.freshfish.mathmaster.MathMaster;
import com.freshfish.mathmaster.dialogue.DialogueScript;
import com.freshfish.mathmaster.entity.FourHallChallenge;
import com.freshfish.mathmaster.network.FourDialoguePayload;
import com.mojang.logging.LogUtils;
import java.io.IOException;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.slf4j.Logger;

@EventBusSubscriber(modid = MathMaster.MODID, value = Dist.CLIENT)
public final class FourDialogueClient {
    private static final Logger LOGGER = LogUtils.getLogger();
    private record View(int guardian, UUID token, int revision, DialogueScript script, DialogueScreen screen) {}
    private static View active;

    private FourDialogueClient() {}

    public static void accept(FourDialoguePayload payload) {
        var game = Minecraft.getInstance();
        if (game.player == null || game.level == null) return;
        if (payload.node().isEmpty()) {
            if (matches(payload)) {
                var screen = active.screen();
                active = null;
                if (game.screen == screen) game.setScreen(null);
            }
            return;
        }
        if (payload.revision() == 0) {
            cancel();
            try {
                var script = DialogueScript.load(game.getResourceManager(), FourHallChallenge.SCRIPT);
                if (!script.nodes().containsKey(payload.node())) throw new IOException("Missing dialogue start");
                var screen = new DialogueScreen(script, payload.node(), FourDialogueClient::select, () -> {
                    cancel();
                    game.setScreen(null);
                });
                active = new View(payload.guardian(), payload.token(), 0, script, screen);
                game.setScreen(screen);
            } catch (IOException exception) {
                LOGGER.error("Could not open the hall guardian dialogue", exception);
                game.gui.getChat().addMessage(Component.translatable("gui.mathmaster.dialogue.load_error"));
                notifyClose(payload.guardian(), payload.token());
            }
        } else if (matches(payload) && game.screen == active.screen() && payload.revision() > active.revision()) {
            var view = active;
            if (!view.script().nodes().containsKey(payload.node())) {
                view.screen().onClose();
                return;
            }
            active = new View(view.guardian(), view.token(), payload.revision(), view.script(), view.screen());
            view.screen().showNode(payload.node());
        }
    }

    private static boolean matches(FourDialoguePayload payload) {
        return active != null && active.guardian() == payload.guardian() && active.token().equals(payload.token());
    }

    private static void select(DialogueScreen screen, String node, int choice) {
        if (active != null && active.screen() == screen) {
            PacketDistributor.sendToServer(new FourDialoguePayload.Select(active.guardian(), active.token(),
                    active.revision(), node, choice));
        }
    }

    private static void cancel() {
        if (active == null) return;
        var view = active;
        active = null;
        notifyClose(view.guardian(), view.token());
    }

    private static void notifyClose(int guardian, UUID token) {
        if (Minecraft.getInstance().getConnection() != null) {
            PacketDistributor.sendToServer(new FourDialoguePayload.Select(guardian, token, 0, "",
                    FourDialoguePayload.Select.CLOSE));
        }
    }

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        if (active != null && Minecraft.getInstance().screen != active.screen()) cancel();
    }

    @SubscribeEvent
    public static void logout(ClientPlayerNetworkEvent.LoggingOut event) { active = null; }
}
