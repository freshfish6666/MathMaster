package com.freshfish.mathmaster.worldgen;

import com.freshfish.mathmaster.init.ModStructures;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.pools.StructurePoolElement;
import net.minecraft.world.level.levelgen.structure.pools.StructureTemplatePool;
import net.minecraft.world.level.levelgen.structure.templatesystem.BlockIgnoreProcessor;
import net.minecraft.world.level.levelgen.structure.templatesystem.LiquidSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessorList;

public final class CorruptedSkyIslandStructure extends Structure {
    public static final MapCodec<CorruptedSkyIslandStructure> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            settingsCodec(instance), ResourceLocation.CODEC.fieldOf("template").forGetter(value -> value.template))
            .apply(instance, CorruptedSkyIslandStructure::new));
    private final ResourceLocation template;

    public CorruptedSkyIslandStructure(StructureSettings settings, ResourceLocation template) {
        super(settings); this.template = template;
    }

    @Override protected Optional<GenerationStub> findGenerationPoint(GenerationContext context) {
        var manager = context.structureTemplateManager();
        var original = manager.get(template);
        if (original.isEmpty()) return Optional.empty();
        Rotation rotation = Rotation.getRandom(context.random());
        var solid = SkyIslandTerrain.solidBounds(original.get(), rotation);
        int x = context.chunkPos().getMiddleBlockX() - ((solid.minX() + solid.maxX()) >> 1);
        int z = context.chunkPos().getMiddleBlockZ() - ((solid.minZ() + solid.maxZ()) >> 1);
        var footprint = solid.moved(x, 0, z);
        if (!SkyIslandTerrain.outsideCenter(footprint)
                || getLowestYIn5by5BoxOffset7Blocks(context, rotation).getY() < 60) return Optional.empty();
        var chests = original.get().filterBlocks(BlockPos.ZERO, new StructurePlaceSettings(), Blocks.CHEST)
                .stream().map(info -> info.pos()).toList();
        if (chests.size() != 5) return Optional.empty();
        var y = SkyIslandTerrain.originY(footprint, solid.minY(), original.get().getSize().getY(),
                context.heightAccessor().getMinBuildHeight(), context.heightAccessor().getMaxBuildHeight(),
                (cx, cz) -> context.chunkGenerator().getBaseHeight(cx, cz, Heightmap.Types.WORLD_SURFACE_WG,
                        context.heightAccessor(), context.randomState()) - 1);
        if (y.isEmpty()) return Optional.empty();
        var processors = Holder.direct(new StructureProcessorList(List.of(BlockIgnoreProcessor.AIR,
                new SkyIslandRewards(context.random().nextLong(), chests))));
        var element = StructurePoolElement.single(template.toString(), processors).apply(StructureTemplatePool.Projection.RIGID);
        var origin = new BlockPos(x, y.getAsInt(), z);
        var box = element.getBoundingBox(manager, origin, rotation);
        var center = new BlockPos(context.chunkPos().getMiddleBlockX(), origin.getY() + solid.minY(),
                context.chunkPos().getMiddleBlockZ());
        return Optional.of(new GenerationStub(center, builder -> builder.addPiece(new PoolElementStructurePiece(
                manager, element, origin, 0, rotation, box, LiquidSettings.IGNORE_WATERLOGGING))));
    }

    @Override public StructureType<?> type() { return ModStructures.CORRUPTED_SKY_ISLAND.get(); }
}
