package com.freshfish.mathmaster.dimension;

import com.freshfish.mathmaster.init.ModItems;
import java.util.Locale;
import java.util.function.Supplier;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** The well retains only the identity of an artifact, never a stack or its components. */
public enum WellProjection implements StringRepresentable {
    EMPTY(() -> Items.AIR),
    GEOMETRIC_PRISM(ModItems.GEOMETRIC_PRISM),
    ALGEBRA_RING(ModItems.ALGEBRA_RING),
    FLOWER_MASK(ModItems.FLOWER_MASK),
    OLD_GROUP_PHOTO(ModItems.OLD_GROUP_PHOTO),
    CELESTIAL_DIAL(ModItems.CELESTIAL_DIAL);

    private final Supplier<Item> item;

    WellProjection(Supplier<Item> item) {
        this.item = item;
    }

    public Item item() { return item.get(); }

    @Override public String getSerializedName() { return name().toLowerCase(Locale.ROOT); }

    public static WellProjection of(ItemStack stack) {
        if (!stack.isEmpty()) {
            for (var projection : values()) if (stack.is(projection.item())) return projection;
        }
        return EMPTY;
    }
}
