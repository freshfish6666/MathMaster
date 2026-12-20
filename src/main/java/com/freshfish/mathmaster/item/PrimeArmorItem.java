package com.freshfish.mathmaster.item;

import com.freshfish.mathmaster.init.ModArmorMaterials;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

public final class PrimeArmorItem extends ArmorItem {
    public PrimeArmorItem(Type type) {
        super(ModArmorMaterials.PRIME, type, new Properties().durability(type.getDurability(2 * 33)));
    }

    public static int wornPieces(Player player) {
        return pieceInSlot(player, EquipmentSlot.HEAD)
                + pieceInSlot(player, EquipmentSlot.CHEST)
                + pieceInSlot(player, EquipmentSlot.LEGS)
                + pieceInSlot(player, EquipmentSlot.FEET);
    }

    private static int pieceInSlot(Player player, EquipmentSlot slot) {
        return player.getItemBySlot(slot).getItem() instanceof PrimeArmorItem armor && armor.getEquipmentSlot() == slot
                ? 1 : 0;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        super.appendHoverText(stack, context, lines, flag);
        lines.add(Component.translatable("tooltip.mathmaster.prime_armor.flow").withStyle(ChatFormatting.AQUA));
        lines.add(Component.translatable("tooltip.mathmaster.prime_armor.set").withStyle(ChatFormatting.GRAY));
    }
}
