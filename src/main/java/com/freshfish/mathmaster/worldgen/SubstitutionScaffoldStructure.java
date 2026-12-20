package com.freshfish.mathmaster.worldgen;

import com.freshfish.mathmaster.init.ModStructures;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.pools.StructurePoolElement;
import net.minecraft.world.level.levelgen.structure.pools.StructureTemplatePool;
import net.minecraft.world.level.levelgen.structure.templatesystem.LiquidSettings;

/** The original arena, including saved entities, in a vanilla serializable rigid piece. */
public final class SubstitutionScaffoldStructure extends Structure {
    public static final MapCodec<SubstitutionScaffoldStructure> CODEC = RecordCodecBuilder.mapCodec(instance ->
            instance.group(settingsCodec(instance), ResourceLocation.CODEC.fieldOf("template")
                    .forGetter(structure -> structure.template)).apply(instance, SubstitutionScaffoldStructure::new));
    private final ResourceLocation template;

    public SubstitutionScaffoldStructure(StructureSettings settings, ResourceLocation template) {
        super(settings);
        this.template = template;
    }

    @Override
    protected Optional<GenerationStub> findGenerationPoint(GenerationContext context) {
        var manager = context.structureTemplateManager();
        var original = manager.get(template);
        if (original.isEmpty()) return Optional.empty();
        var element = StructurePoolElement.single(template.toString()).apply(StructureTemplatePool.Projection.RIGID);
        Rotation rotation = Rotation.getRandom(context.random());
        var local = element.getBoundingBox(manager, BlockPos.ZERO, rotation);
        int x = context.chunkPos().getMiddleBlockX() - ((local.minX() + local.maxX()) >> 1);
        int z = context.chunkPos().getMiddleBlockZ() - ((local.minZ() + local.maxZ()) >> 1);
        var footprint = element.getBoundingBox(manager, new BlockPos(x, 0, z), rotation);
        var floor = SubstitutionScaffoldTerrain.findFloor(footprint, original.get().getSize().getY(),
                context.heightAccessor().getMinBuildHeight(), context.heightAccessor().getMaxBuildHeight(),
                context.random(), (columnX, columnZ) -> context.chunkGenerator().getBaseColumn(
                        columnX, columnZ, context.heightAccessor(), context.randomState()));
        if (floor.isEmpty()) return Optional.empty();
        var origin = new BlockPos(x, floor.getAsInt(), z);
        var box = element.getBoundingBox(manager, origin, rotation);
        var center = new BlockPos(context.chunkPos().getMiddleBlockX(), origin.getY() + 2,
                context.chunkPos().getMiddleBlockZ());
        return Optional.of(new GenerationStub(center, builder -> builder.addPiece(new PoolElementStructurePiece(
                manager, element, origin, 0, rotation, box, LiquidSettings.IGNORE_WATERLOGGING))));
    }

    @Override public StructureType<?> type() { return ModStructures.SUBSTITUTION_SCAFFOLD.get(); }
}
