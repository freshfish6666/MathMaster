package com.freshfish.mathmaster.worldgen;

import com.freshfish.mathmaster.init.ModStructures;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessor;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessorType;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate.StructureBlockInfo;

/** Uses the piece's saved seed and original template positions for every chunk of the hall. */
public final class HallStructureRewards extends StructureProcessor {
    static final int CHEST_COUNT = 16;
    private static final Codec<List<BlockPos>> CHESTS = BlockPos.CODEC.listOf().validate(positions ->
            positions.size() == CHEST_COUNT && positions.stream().distinct().count() == CHEST_COUNT
                    ? DataResult.success(positions) : DataResult.error(() -> "Hall requires 16 distinct chest positions"));
    public static final MapCodec<HallStructureRewards> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            Codec.LONG.fieldOf("seed").forGetter(rewards -> rewards.seed),
            CHESTS.fieldOf("chests").forGetter(rewards -> rewards.chests)
    ).apply(instance, HallStructureRewards::new));

    private final long seed;
    private final List<BlockPos> chests;
    private final List<String> tiers;

    HallStructureRewards(long seed, List<BlockPos> chests) {
        this.seed = seed;
        this.chests = chests.stream().map(BlockPos::immutable).toList();
        this.tiers = HallChestRewards.roll(CHEST_COUNT, RandomSource.create(seed));
    }

    @Override
    public StructureBlockInfo process(LevelReader level, BlockPos offset, BlockPos pivot,
                                      StructureBlockInfo original, StructureBlockInfo placed,
                                      StructurePlaceSettings settings, StructureTemplate template) {
        if (!HallChestRewards.isRewardChest(placed)) return placed;

        int index = chests.indexOf(original.pos());
        if (index >= 0) HallChestRewards.setTier(placed.nbt(), tiers.get(index));
        return placed;
    }

    @Override
    protected StructureProcessorType<?> getType() {
        return ModStructures.HALL_STRUCTURE_REWARDS.get();
    }
}
