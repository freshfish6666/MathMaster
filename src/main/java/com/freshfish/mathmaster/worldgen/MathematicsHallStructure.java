package com.freshfish.mathmaster.worldgen;

import com.freshfish.mathmaster.init.ModStructures;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.QuartPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.pieces.PiecesContainer;
import net.minecraft.world.level.levelgen.structure.pools.StructurePoolElement;
import net.minecraft.world.level.levelgen.structure.pools.StructureTemplatePool;
import net.minecraft.world.level.levelgen.structure.templatesystem.LiquidSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessorList;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate.StructureBlockInfo;

public final class MathematicsHallStructure extends Structure {
    private static final int SITE_STEP = 32;
    private static final List<BlockPos> SITE_OFFSETS = List.of(
            BlockPos.ZERO,
            new BlockPos(0, 0, -SITE_STEP), new BlockPos(SITE_STEP, 0, 0),
            new BlockPos(0, 0, SITE_STEP), new BlockPos(-SITE_STEP, 0, 0),
            new BlockPos(-SITE_STEP, 0, -SITE_STEP), new BlockPos(SITE_STEP, 0, -SITE_STEP),
            new BlockPos(SITE_STEP, 0, SITE_STEP), new BlockPos(-SITE_STEP, 0, SITE_STEP));
    public static final MapCodec<MathematicsHallStructure> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            settingsCodec(instance), ResourceLocation.CODEC.fieldOf("template").forGetter(hall -> hall.template)
    ).apply(instance, MathematicsHallStructure::new));

    private final ResourceLocation template;

    public MathematicsHallStructure(StructureSettings settings, ResourceLocation template) {
        super(settings);
        this.template = template;
    }

    @Override
    protected Optional<GenerationStub> findGenerationPoint(GenerationContext context) {
        var manager = context.structureTemplateManager();
        var loaded = manager.get(template);
        if (loaded.isEmpty()) return Optional.empty();
        var hall = loaded.get();
        Rotation rotation = Rotation.getRandom(context.random());
        var foundation = HallTerrain.foundation(BlockPos.ZERO, rotation);
        var site = findSite(context, foundation, hall.getSize().getY());
        if (site.isEmpty()) return Optional.empty();

        var chests = hall.filterBlocks(BlockPos.ZERO, new StructurePlaceSettings(), Blocks.CHEST)
                .stream().filter(HallChestRewards::isRewardChest).map(StructureBlockInfo::pos).toList();
        if (chests.size() != HallStructureRewards.CHEST_COUNT) return Optional.empty();
        var rewards = new HallStructureRewards(context.random().nextLong(), chests);
        var processors = Holder.direct(new StructureProcessorList(List.of(rewards)));
        var element = StructurePoolElement.single(template.toString(), processors).apply(StructureTemplatePool.Projection.RIGID);
        var origin = site.get();
        var box = element.getBoundingBox(manager, origin, rotation);
        var center = foundation.getCenter().offset(origin);
        return Optional.of(new GenerationStub(center, builder -> builder.addPiece(new PoolElementStructurePiece(
                manager, element, origin, 0, rotation, box, LiquidSettings.IGNORE_WATERLOGGING))));
    }

    private Optional<BlockPos> findSite(GenerationContext context, BoundingBox foundation, int templateHeight) {
        int candidateX = context.chunkPos().getMiddleBlockX();
        int candidateZ = context.chunkPos().getMiddleBlockZ();
        int centerX = (foundation.minX() + foundation.maxX()) / 2;
        int centerZ = (foundation.minZ() + foundation.maxZ()) / 2;
        var height = context.heightAccessor();
        for (BlockPos shift : SITE_OFFSETS) {
            int x = candidateX + shift.getX() - centerX;
            int z = candidateZ + shift.getZ() - centerZ;
            var footprint = foundation.moved(x, 0, z);
            if (!SkyIslandTerrain.outsideCenter(footprint)) continue;

            var originY = HallTerrain.findOriginY(footprint, templateHeight,
                    height.getMinBuildHeight(), height.getMaxBuildHeight(),
                    (columnX, columnZ) -> context.chunkGenerator().getFirstOccupiedHeight(
                            columnX, columnZ, Heightmap.Types.WORLD_SURFACE_WG, height, context.randomState()));
            if (originY.isEmpty()) continue;
            var biome = context.biomeSource().getNoiseBiome(QuartPos.fromBlock(x + centerX),
                    QuartPos.fromBlock(originY.getAsInt() + foundation.minY()),
                    QuartPos.fromBlock(z + centerZ), context.randomState().sampler());
            if (context.validBiome().test(biome)) return Optional.of(new BlockPos(x, originY.getAsInt(), z));
        }
        return Optional.empty();
    }

    @Override
    public void afterPlace(WorldGenLevel level, StructureManager structureManager, ChunkGenerator generator,
                           RandomSource random, BoundingBox bounds, ChunkPos chunkPos, PiecesContainer pieces) {
        if (pieces.pieces().getFirst() instanceof PoolElementStructurePiece hall) {
            HallTerrain.supportFoundation(level, HallTerrain.foundation(hall.getPosition(), hall.getRotation()), bounds);
        }
    }

    @Override
    public StructureType<?> type() {
        return ModStructures.MATHEMATICS_HALL.get();
    }
}
