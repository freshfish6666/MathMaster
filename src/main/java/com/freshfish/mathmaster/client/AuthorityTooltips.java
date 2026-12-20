package com.freshfish.mathmaster.client;

import com.freshfish.mathmaster.dimension.CelestialDial;
import com.freshfish.mathmaster.event.ValleyTrinkets;
import com.freshfish.mathmaster.init.ModItems;
import java.util.function.IntSupplier;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

/** Read the icon state only for the item being inspected. Never persist viewer colors on the stack. */
public final class AuthorityTooltips {
    private AuthorityTooltips() {}

    public static void add(ItemTooltipEvent event, IntSupplier pollution, IntSupplier dialPhase) {
        var stack = event.getItemStack();
        if (event.getToolTip().isEmpty() || stack.has(DataComponents.HIDE_ADDITIONAL_TOOLTIP)) return;
        if (stack.is(ModItems.FLOWER_MASK.get())) {
            int color = switch (ValleyTrinkets.maskTier(pollution.getAsInt())) {
                case 1 -> 0xFFCC51;
                case 2 -> 0xFF9154;
                case 3 -> 0xFF5945;
                default -> 0xFFE498;
            };
            event.getToolTip().add(1, Component.translatable("tooltip.mathmaster.flower_mask.power").withColor(color));
        } else if (stack.is(ModItems.OLD_GROUP_PHOTO.get())) {
            event.getToolTip().add(1, Component.translatable("tooltip.mathmaster.old_group_photo.power").withColor(0xEDD9AC));
        } else if (stack.is(ModItems.CELESTIAL_DIAL.get())) {
            int color = switch (dialPhase.getAsInt()) {
                case CelestialDial.SUN -> 0xFFCF3D;
                case CelestialDial.MOON -> 0x75BFEA;
                default -> 0xCEE4EC;
            };
            event.getToolTip().add(1, Component.translatable("tooltip.mathmaster.celestial_dial.power").withColor(color));
        }
    }
}
