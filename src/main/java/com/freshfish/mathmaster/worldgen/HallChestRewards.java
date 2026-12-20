package com.freshfish.mathmaster.worldgen;

import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate.StructureBlockInfo;

public final class HallChestRewards {
    private static final String MARKER = "MathMasterHallReward";
    private static final String TABLE_PREFIX = "mathmaster:chests/mathematics_hall/";
    private static final String COMMON = TABLE_PREFIX + "common";
    private static final String MEDIUM = TABLE_PREFIX + "medium";
    private static final String LUXURY = TABLE_PREFIX + "luxury";

    private HallChestRewards() {}

    public static void assign(List<StructureBlockInfo> blocks, @Nullable BoundingBox bounds, RandomSource random) {
        List<CompoundTag> rewards = new ArrayList<>();
        for (StructureBlockInfo block : blocks) {
            if (isRewardChest(block) && (bounds == null || bounds.isInside(block.pos()))) {
                rewards.add(block.nbt());
            }
        }
        if (rewards.isEmpty()) return;

        var tiers = roll(rewards.size(), random);
        for (int i = 0; i < rewards.size(); i++) setTier(rewards.get(i), tiers.get(i));
    }

    static boolean isRewardChest(StructureBlockInfo block) {
        return block.nbt() != null && block.nbt().getBoolean(MARKER) && block.state().is(Blocks.CHEST);
    }

    static List<String> roll(int count, RandomSource random) {
        // A uniformly chosen luxury chest leaves 15 independent draws in the complete hall.
        int guaranteed = random.nextInt(count);
        List<String> tiers = new ArrayList<>(count);
        for (int i = 0; i < count; i++) tiers.add(i == guaranteed ? LUXURY : rollTier(random));
        return tiers;
    }

    static void setTier(CompoundTag tag, String table) {
        tag.remove(MARKER);
        tag.putString("LootTable", table);
    }

    private static String rollTier(RandomSource random) {
        int roll = random.nextInt(15);
        if (roll < 8) return COMMON;
        if (roll < 14) return MEDIUM;
        return LUXURY;
    }
}
