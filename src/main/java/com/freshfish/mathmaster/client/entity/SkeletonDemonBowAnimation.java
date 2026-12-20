package com.freshfish.mathmaster.client.entity;

import com.freshfish.mathmaster.entity.SkeletonDemonEntity;
import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

public final class SkeletonDemonBowAnimation {
    private SkeletonDemonBowAnimation() {}
    public static void register() {
        ResourceLocation pull = ResourceLocation.withDefaultNamespace("pull");
        var original = ItemProperties.getProperty(new ItemStack(Items.BOW), pull);
        ItemProperties.register(Items.BOW, pull, (stack, level, entity, seed) -> {
            if (entity instanceof SkeletonDemonEntity && entity.getUseItem() == stack) {
                return Mth.clamp(entity.getTicksUsingItem() / (float) SkeletonDemonEntity.DRAW_TICKS, 0F, 1F);
            }
            // Delegate the existing property for players, vanilla skeletons and other mods.
            return original == null ? 0F : original.call(stack, level, entity, seed);
        });
    }
}
