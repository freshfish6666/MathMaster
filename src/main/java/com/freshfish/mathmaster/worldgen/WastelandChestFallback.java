package com.freshfish.mathmaster.worldgen;

import com.freshfish.mathmaster.MathMaster;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import java.util.Map;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.valueproviders.IntProvider;
import net.minecraft.util.valueproviders.UniformInt;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootContext;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.loot.IGlobalLootModifier;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/** Check the completed roll once, before vanilla splits the stacks into chest slots. */
public record WastelandChestFallback(Map<ResourceLocation, Map<Holder<Item>, UniformInt>> supplies)
        implements IGlobalLootModifier {
    private static final MapCodec<WastelandChestFallback> CODEC = Codec.unboundedMap(ResourceLocation.CODEC,
            Codec.unboundedMap(ItemStack.ITEM_NON_AIR_CODEC, IntProvider.validateCodec(1, 64, UniformInt.CODEC.codec())))
            .fieldOf("supplies").xmap(WastelandChestFallback::new, WastelandChestFallback::supplies);

    public static void register(IEventBus bus) {
        var modifiers = DeferredRegister.create(NeoForgeRegistries.Keys.GLOBAL_LOOT_MODIFIER_SERIALIZERS, MathMaster.MODID);
        modifiers.register("wasteland_chest_fallback", () -> CODEC);
        modifiers.register(bus);
    }

    @Override
    public ObjectArrayList<ItemStack> apply(ObjectArrayList<ItemStack> loot, LootContext context) {
        if (!loot.isEmpty()) return loot;
        var fallback = supplies.get(context.getQueriedLootTableId());
        if (fallback != null) {
            fallback.forEach((item, count) -> loot.add(new ItemStack(item, count.sample(context.getRandom()))));
        }
        return loot;
    }

    @Override
    public MapCodec<WastelandChestFallback> codec() {
        return CODEC;
    }
}
