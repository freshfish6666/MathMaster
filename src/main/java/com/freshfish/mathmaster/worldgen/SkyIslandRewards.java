package com.freshfish.mathmaster.worldgen;

import com.freshfish.mathmaster.init.ModStructures;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessor;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessorType;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;

/** One permutation per structure, serialized inside its vanilla pool piece, never per chunk. */
public final class SkyIslandRewards extends StructureProcessor {
    private static final List<String> REWARDS = List.of("mathmaster:dream_top", "minecraft:diamond_block",
            "minecraft:iron_block", "minecraft:gold_block", "mathmaster:lingxu_block");
    private static final Codec<List<BlockPos>> CHESTS = BlockPos.CODEC.listOf().validate(values ->
            values.size() == 5 && values.stream().distinct().count() == 5
                    ? DataResult.success(values) : DataResult.error(() -> "Sky island requires five distinct chests"));
    public static final MapCodec<SkyIslandRewards> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            Codec.LONG.fieldOf("seed").forGetter(value -> value.seed),
            CHESTS.fieldOf("chests").forGetter(value -> value.chests)).apply(instance, SkyIslandRewards::new));
    private final long seed;
    private final List<BlockPos> chests;
    private final int[] permutation = {0, 1, 2, 3, 4};

    public SkyIslandRewards(long seed, List<BlockPos> chests) {
        if (chests.size() != 5 || chests.stream().distinct().count() != 5)
            throw new IllegalArgumentException("Sky island requires five distinct chests");
        this.seed = seed;
        this.chests = chests.stream().map(BlockPos::immutable).toList();
        var random = RandomSource.create(seed);
        for (int i = 4; i > 0; i--) {
            int j = random.nextInt(i + 1), previous = permutation[i];
            permutation[i] = permutation[j]; permutation[j] = previous;
        }
    }

    @Override public StructureTemplate.StructureBlockInfo process(LevelReader level, BlockPos offset, BlockPos pivot,
            StructureTemplate.StructureBlockInfo original, StructureTemplate.StructureBlockInfo placed,
            StructurePlaceSettings settings, StructureTemplate template) {
        if (!original.state().is(Blocks.CHEST) || !placed.state().is(Blocks.CHEST)) return placed;
        int index = chests.indexOf(original.pos());
        if (index < 0) return placed;
        var nbt = placed.nbt() == null ? new CompoundTag() : placed.nbt().copy();
        nbt.remove("LootTable"); nbt.remove("LootTableSeed");
        var item = new CompoundTag();
        item.putString("id", REWARDS.get(permutation[index]));
        item.putInt("count", 1); item.putByte("Slot", (byte) 13);
        var items = new ListTag(); items.add(item); nbt.put("Items", items);
        return new StructureTemplate.StructureBlockInfo(placed.pos(), placed.state(), nbt);
    }

    @Override protected StructureProcessorType<?> getType() { return ModStructures.SKY_ISLAND_REWARDS.get(); }
}
