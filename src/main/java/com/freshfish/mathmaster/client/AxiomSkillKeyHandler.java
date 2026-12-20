package com.freshfish.mathmaster.client;

import com.freshfish.mathmaster.network.UseAxiomSkillPayload;
import com.freshfish.mathmaster.network.GeodesicControlPayload;
import com.freshfish.mathmaster.network.ReturnControlPayload;
import com.freshfish.mathmaster.axiom.AxiomDefinition;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

public final class AxiomSkillKeyHandler {
    public static final String CATEGORY = "key.categories.mathmaster";
    public static final KeyMapping USE_SKILL = new KeyMapping(
            "key.mathmaster.use_axiom_skill", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_C, CATEGORY
    );
    public static final KeyMapping OPEN_WHEEL = new KeyMapping(
            "key.mathmaster.open_axiom_wheel", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_X, CATEGORY
    );
    private static boolean skillPressed;
    private static boolean geodesicPressed;
    private static boolean returnPressed;
    private static boolean prismPressed;
    private static int heldTicks;

    private AxiomSkillKeyHandler() {
    }

    public static void registerKeys(RegisterKeyMappingsEvent event) {
        event.register(USE_SKILL);
        event.register(OPEN_WHEEL);
    }

    public static void onClientTick(ClientTickEvent.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        InvolutionClientController.tick(minecraft);
        GeodesicClientController.tick(minecraft);
        if (minecraft.player == null || minecraft.screen != null || !minecraft.isWindowActive()
                || FourSoulView.controlled() || CourtCinematic.active() || CityHuskCinematic.active() || MirrorInfluence.locked()) {
            if (skillPressed && minecraft.getConnection() != null) {
                PacketDistributor.sendToServer(new GeodesicControlPayload(false));
                PacketDistributor.sendToServer(new ReturnControlPayload(ReturnControlPayload.CANCEL, -1));
            }
            if ((skillPressed || PrismBeamRenderer.isCasting()) && minecraft.getConnection() != null)
                PacketDistributor.sendToServer(new com.freshfish.mathmaster.network.PrismControlPayload(false));
            skillPressed = false;
            geodesicPressed = false;
            returnPressed = false;
            prismPressed = false;
            heldTicks = 0;
            while (USE_SKILL.consumeClick()) { /* Discard clicks made inside a screen. */ }
            if (CourtCinematic.active() || CityHuskCinematic.active() || MirrorInfluence.locked()) {
                while (OPEN_WHEEL.consumeClick()) { /* Don't queue the wheel on return. */ }
            }
            return;
        }
        while (USE_SKILL.consumeClick()) {
            if (!skillPressed) {
                PacketDistributor.sendToServer(new UseAxiomSkillPayload(true));
                skillPressed = true;
                String selected = com.freshfish.mathmaster.axiom.GeometricPrism.selectedSkill(minecraft.player);
                prismPressed = com.freshfish.mathmaster.axiom.GeometricPrism.SKILL_ID.equals(selected);
                var pressedAxiom = selected.isEmpty() || prismPressed ? null
                        : AxiomDefinition.byId(net.minecraft.resources.ResourceLocation.parse(selected)).orElse(null);
                geodesicPressed = pressedAxiom == AxiomDefinition.GEODESIC;
                returnPressed = pressedAxiom == AxiomDefinition.RETURN;
                heldTicks = 0;
            }
        }
        if (skillPressed && !USE_SKILL.isDown()) {
            GeodesicClientController.stop();
            PacketDistributor.sendToServer(new UseAxiomSkillPayload(false));
            skillPressed = false;
            geodesicPressed = false;
            returnPressed = false;
            prismPressed = false;
        } else if (skillPressed && (geodesicPressed || returnPressed || prismPressed) && ++heldTicks % 5 == 0) {
            if (geodesicPressed) PacketDistributor.sendToServer(new GeodesicControlPayload(true));
            if (returnPressed) PacketDistributor.sendToServer(new ReturnControlPayload(ReturnControlPayload.HEARTBEAT, -1));
            if (prismPressed) PacketDistributor.sendToServer(new com.freshfish.mathmaster.network.PrismControlPayload(true));
        }
        if (OPEN_WHEEL.consumeClick()) {
            minecraft.setScreen(new AxiomWheelScreen());
        }
    }
}
