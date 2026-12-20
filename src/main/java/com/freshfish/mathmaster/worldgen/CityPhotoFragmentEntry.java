package com.freshfish.mathmaster.worldgen;

import com.freshfish.mathmaster.MathMaster;
import com.freshfish.mathmaster.dimension.DigitalDimension;
import com.freshfish.mathmaster.init.ModItems;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.entries.LootPoolEntryType;
import net.minecraft.world.level.storage.loot.entries.LootPoolSingletonContainer;
import net.minecraft.world.level.storage.loot.functions.LootItemFunction;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Player and hopper access both supply the chest origin. */
public final class CityPhotoFragmentEntry extends LootPoolSingletonContainer {
    public static final DeferredRegister<LootPoolEntryType> TYPES =
            DeferredRegister.create(Registries.LOOT_POOL_ENTRY_TYPE, MathMaster.MODID);
    private static final MapCodec<CityPhotoFragmentEntry> CODEC = RecordCodecBuilder.mapCodec(
            instance -> singletonFields(instance).apply(instance, CityPhotoFragmentEntry::new));
    private static final DeferredHolder<LootPoolEntryType, LootPoolEntryType> TYPE =
            TYPES.register("city_photo_fragment", () -> new LootPoolEntryType(CODEC));

    private CityPhotoFragmentEntry(int weight, int quality, List<LootItemCondition> conditions, List<LootItemFunction> functions) {
        super(weight, quality, conditions, functions);
    }

    @Override
    public LootPoolEntryType getType() {
        return TYPE.get();
    }

    @Override
    protected void createItemStack(Consumer<ItemStack> output, LootContext context) {
        var origin = context.getParamOrNull(LootContextParams.ORIGIN);
        var level = context.getLevel();
        if (origin == null || !level.dimension().equals(DigitalDimension.LEVEL)) return;
        int number = FractalCityRewards.photoFragment(level.getSeed(), BlockPos.containing(origin));
        if (number != 0) output.accept(new ItemStack(ModItems.photoFragment(number)));
    }
}
