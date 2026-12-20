package com.freshfish.mathmaster.imprint;

import com.freshfish.mathmaster.init.ModDataComponents;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

public record EquipmentImprint(List<ImprintAffix> affixes, int multiplier) {
    public static final Codec<EquipmentImprint> CODEC = RecordCodecBuilder.<EquipmentImprint>create(instance -> instance.group(
            ImprintAffix.CODEC.listOf(1, ImprintAffix.MAX_POOL_SIZE).fieldOf("affixes").forGetter(EquipmentImprint::affixes),
            ExtraCodecs.NON_NEGATIVE_INT.optionalFieldOf("multiplier", 0).forGetter(EquipmentImprint::multiplier)
    ).apply(instance, EquipmentImprint::new)).validate(value -> value.affixes().stream().distinct().count() == value.affixes().size()
            ? DataResult.success(value) : DataResult.error(() -> "Duplicate imprint affix"));

    public EquipmentImprint {
        affixes = List.copyOf(affixes);
    }

    public static EquipmentImprint of(ItemStack item) {
        return item.get(ModDataComponents.EQUIPMENT_IMPRINT.get());
    }

    public boolean active() { return multiplier > 0; }

    public EquipmentImprint withMultiplier(int multiplier) {
        return new EquipmentImprint(affixes, multiplier);
    }

    public static EquipmentImprint choose(ItemStack item, int count, RandomSource random) {
        List<ImprintAffix> pool = ImprintAffix.pool(item);
        int draws = Math.min(pool.size(), count);
        if (draws == pool.size()) return new EquipmentImprint(pool, 0);
        List<ImprintAffix> candidates = new ArrayList<>(pool);
        List<ImprintAffix> affixes = new ArrayList<>(draws);
        for (int i = 0; i < draws; i++) affixes.add(candidates.remove(random.nextInt(candidates.size())));
        return new EquipmentImprint(affixes, 0);
    }

    public static int activeMultiplier(LivingEntity entity, EquipmentSlot slot, ImprintAffix affix) {
        ItemStack item = entity.getItemBySlot(slot);
        EquipmentImprint imprint = of(item);
        return imprint != null && imprint.active() && imprint.affixes().contains(affix)
                && ImprintAffix.slot(item) == slot && ImprintAffix.pool(item).contains(affix) ? imprint.multiplier() : 0;
    }
}
