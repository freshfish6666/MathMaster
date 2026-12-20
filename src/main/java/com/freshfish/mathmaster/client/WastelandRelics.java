package com.freshfish.mathmaster.client;

import com.freshfish.mathmaster.MathMaster;
import com.freshfish.mathmaster.dimension.CelestialDial;
import com.freshfish.mathmaster.dimension.DigitalDimension;
import com.freshfish.mathmaster.init.ModDataComponents;
import com.freshfish.mathmaster.init.ModItems;
import com.freshfish.mathmaster.network.HourglassRescuePayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.item.CompassItemPropertyFunction;
import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

public final class WastelandRelics {
    private WastelandRelics() {}

    public static int dialPhase(ClientLevel world) {
        if (world == null || !DigitalDimension.LEVEL.equals(world.dimension())) return CelestialDial.DORMANT;
        return CelestialDial.phase(ZenithSky.dialArea(), world.getTimeOfDay(0));
    }

    public static void register() {
        var bearing = new CompassItemPropertyFunction((level, stack, entity) -> {
            var tracker = stack.get(DataComponents.LODESTONE_TRACKER);
            return tracker == null ? null : tracker.target().orElse(null);
        });
        ItemProperties.register(ModItems.SUBTERRANEAN_COMPASS.get(), ResourceLocation.fromNamespaceAndPath(MathMaster.MODID, "well_bearing"),
                (stack, level, entity, seed) -> {
                    var viewer = entity != null ? entity : stack.getEntityRepresentation();
                    if (viewer == null || !DigitalDimension.LEVEL.equals(viewer.level().dimension())) return 0F;
                    var tracker = stack.get(DataComponents.LODESTONE_TRACKER);
                    if (tracker == null || tracker.target().isEmpty()
                            || !DigitalDimension.LEVEL.equals(tracker.target().get().dimension())) return 0F;
                    // Vanilla angle 0 points ahead. Offset the frame index by one to reserve property 0 for idle.
                    int frame = Math.round(bearing.call(stack, level, entity, seed) * 16F) & 15;
                    return (frame + 1) / 16F;
                });
        ItemProperties.register(ModItems.RETURNING_HOURGLASS.get(), ResourceLocation.fromNamespaceAndPath(MathMaster.MODID, "recorded"),
                (stack, level, entity, seed) -> stack.has(ModDataComponents.RETURN_POINT.get()) ? 1 : 0);
        ItemProperties.register(ModItems.CELESTIAL_DIAL.get(), ResourceLocation.fromNamespaceAndPath(MathMaster.MODID, "dial_phase"),
                (stack, level, entity, seed) -> dialPhase(level == null ? Minecraft.getInstance().level : level) * 0.5F);
        HourglassRescuePayload.setClientHandler(() -> {
            var client = Minecraft.getInstance();
            if (client.player == null) return;
            // The last use may have broken it. Animate a separate, recorded stack.
            var relic = new ItemStack(ModItems.RETURNING_HOURGLASS.get());
            relic.set(ModDataComponents.RETURN_POINT.get(), GlobalPos.of(client.player.level().dimension(), client.player.blockPosition()));
            client.gameRenderer.displayItemActivation(relic);
        });
    }
}
