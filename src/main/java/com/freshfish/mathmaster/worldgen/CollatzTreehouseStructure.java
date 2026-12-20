package com.freshfish.mathmaster.worldgen;

import com.freshfish.mathmaster.MathMaster;
import com.freshfish.mathmaster.init.ModStructures;
import com.mojang.serialization.MapCodec;
import java.util.ArrayList;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.TemplateStructurePiece;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import net.minecraft.world.level.levelgen.structure.templatesystem.LiquidSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;

public final class CollatzTreehouseStructure extends Structure {
    public static final MapCodec<CollatzTreehouseStructure> CODEC = simpleCodec(CollatzTreehouseStructure::new);
    private static final int TILES = 7;
    private static final int GROUND = 4;
    private static final int TILED_CENTER = (TILES / 2) * 16 + 8;
    private static final String TEMPLATE_V2 = "collatz_treehouse/v2/";
    private static final String TEMPLATE_V3 = "collatz_treehouse/v3/";

    private CollatzTreehouseStructure(StructureSettings settings) { super(settings); }

    @Override
    protected Optional<GenerationStub> findGenerationPoint(GenerationContext context) {
        int x = context.chunkPos().getMiddleBlockX(), z = context.chunkPos().getMiddleBlockZ();
        if (x != CollatzForestLayout.center(x) || z != CollatzForestLayout.center(z)
                || !CollatzForestLayout.hasForest(x, z)) return Optional.empty();

        int surface = context.chunkGenerator().getBaseHeight(x, z, Heightmap.Types.WORLD_SURFACE_WG,
                context.heightAccessor(), context.randomState()) - 1;
        if (surface - GROUND <= 56) return Optional.empty();
        var origin = new BlockPos(x - TILED_CENTER, surface - GROUND, z - TILED_CENTER);
        var manager = context.structureTemplateManager();
        var tiles = new ArrayList<Tile>(TILES * TILES);
        for (int tz = 0; tz < TILES; tz++) {
            for (int tx = 0; tx < TILES; tx++) {
                var id = ResourceLocation.fromNamespaceAndPath(MathMaster.MODID, TEMPLATE_V3 + tx + "_" + tz);
                if (manager.get(id).isEmpty()) return Optional.empty();
                tiles.add(new Tile(manager, id, origin.offset(tx * 16, 0, tz * 16), origin));
            }
        }
        return Optional.of(new GenerationStub(new BlockPos(x, surface + 1, z), builder -> tiles.forEach(builder::addPiece)));
    }

    @Override public StructureType<?> type() { return ModStructures.COLLATZ_TREEHOUSE.get(); }

    public static final class Tile extends TemplateStructurePiece {
        private final int houseX;
        private final int houseZ;

        private Tile(StructureTemplateManager manager, ResourceLocation id, BlockPos anchor, BlockPos origin) {
            super(ModStructures.COLLATZ_TREEHOUSE_TILE.get(), 0, manager, id, id.toString(), settings(), anchor);
            houseX = origin.getX();
            houseZ = origin.getZ();
        }

        public Tile(StructurePieceSerializationContext context, CompoundTag tag) {
            super(ModStructures.COLLATZ_TREEHOUSE_TILE.get(), tag, context.structureTemplateManager(), id -> settings());
            houseX = tag.getInt("HouseX");
            houseZ = tag.getInt("HouseZ");
        }

        private static StructurePlaceSettings settings() {
            return new StructurePlaceSettings().setLiquidSettings(LiquidSettings.IGNORE_WATERLOGGING).setIgnoreEntities(true);
        }

        @Override
        protected void addAdditionalSaveData(StructurePieceSerializationContext context, CompoundTag tag) {
            super.addAdditionalSaveData(context, tag);
            tag.putInt("HouseX", houseX);
            tag.putInt("HouseZ", houseZ);
        }

        @Override
        public void postProcess(WorldGenLevel level, StructureManager structures, ChunkGenerator generator,
                                RandomSource random, BoundingBox box, ChunkPos chunk, BlockPos pivot) {
            int ground = templatePosition.getY() + GROUND;
            // Stored starts still name their original tiles, including starts that span unfinished chunks.
            if (templateName.startsWith(MathMaster.MODID + ":" + TEMPLATE_V3)
                    || templateName.startsWith(MathMaster.MODID + ":" + TEMPLATE_V2)) {
                SurfaceStructureTerrain.gradeTreehouse(level, box, getBoundingBox(),
                        houseX + TILED_CENTER, houseZ + TILED_CENTER, ground);
            } else {
                SurfaceStructureTerrain.grade(level, box, getBoundingBox(), houseX, houseZ, TILES * 16, 14, ground);
            }
            super.postProcess(level, structures, generator, random, box, chunk, pivot);
        }

        @Override
        protected void handleDataMarker(String name, BlockPos pos, ServerLevelAccessor level, RandomSource random, BoundingBox box) {}
    }
}
