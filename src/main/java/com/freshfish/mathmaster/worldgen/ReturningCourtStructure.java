package com.freshfish.mathmaster.worldgen;

import com.freshfish.mathmaster.MathMaster;
import com.freshfish.mathmaster.init.ModStructures;
import com.mojang.serialization.MapCodec;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Rotation;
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

public final class ReturningCourtStructure extends Structure {
    public static final MapCodec<ReturningCourtStructure> CODEC = simpleCodec(ReturningCourtStructure::new);
    private static final int TILE_RADIUS = 5;
    private static final int TILE_SIDE = TILE_RADIUS * 2 + 1;
    static final int SIDE = TILE_SIDE * 16;
    static final int HEIGHT = 104;
    static final String TEMPLATE_PATH = "returning_court/v2/";
    private static final int GROUND = 4;
    private static final int GRADE_EDGE = 16;

    private ReturningCourtStructure(StructureSettings settings) { super(settings); }

    @Override
    protected Optional<GenerationStub> findGenerationPoint(GenerationContext context) {
        var chunk = context.chunkPos();
        int x = chunk.getMiddleBlockX();
        int z = chunk.getMiddleBlockZ();
        if (!DigitalGeography.structures(context.randomState()).courtSite(x, z)) return Optional.empty();

        int[] heights = {surface(context, x, z), surface(context, x - 56, z), surface(context, x + 56, z),
                surface(context, x, z - 56), surface(context, x, z + 56)};
        Arrays.sort(heights);
        if (heights[4] - heights[0] > 16) return Optional.empty();
        int baseY = heights[2] - GROUND;
        if (baseY <= 56 || context.heightAccessor().isOutsideBuildHeight(baseY)
                || context.heightAccessor().isOutsideBuildHeight(baseY + HEIGHT - 1)) return Optional.empty();
        var origin = new BlockPos((chunk.x - TILE_RADIUS) * 16, baseY, (chunk.z - TILE_RADIUS) * 16);
        var rotation = Rotation.getRandom(context.random());
        var layout = new CourtLayout(origin, rotation);
        var manager = context.structureTemplateManager();
        var tiles = new ArrayList<Tile>(TILE_SIDE * TILE_SIDE);
        for (int tileZ = 0; tileZ < TILE_SIDE; tileZ++) {
            for (int tileX = 0; tileX < TILE_SIDE; tileX++) {
                var id = ResourceLocation.fromNamespaceAndPath(MathMaster.MODID, TEMPLATE_PATH + tileX + "_" + tileZ);
                var template = manager.get(id);
                if (template.isEmpty() || !template.get().getSize().equals(CourtLayout.TILE_SIZE)) return Optional.empty();
                tiles.add(new Tile(manager, id, rotation, layout.tileAnchor(tileX, tileZ), origin));
            }
        }
        return Optional.of(new GenerationStub(new BlockPos(x, heights[2] + 1, z), builder -> tiles.forEach(builder::addPiece)));
    }

    static boolean allowsSite(int x, int z) {
        if (Math.abs(x - 8) < 176 && Math.abs(z - 10) < 176) return false;
        for (int dz = -80; dz <= 80; dz += 20) {
            for (int dx = -80; dx <= 80; dx += 20) {
                if (FairyValleyLayout.at(x + dx, z + dz).weight() >= 0.16
                        || FractalCityLayout.weight(x + dx, z + dz) > 0.0
                        || CollatzForestLayout.weight(x + dx, z + dz) >= 0.35) return false;
            }
        }
        return true;
    }

    private static int surface(GenerationContext context, int x, int z) {
        return context.chunkGenerator().getBaseHeight(x, z, Heightmap.Types.WORLD_SURFACE_WG,
                context.heightAccessor(), context.randomState()) - 1;
    }

    @Override public StructureType<?> type() { return ModStructures.RETURNING_COURT.get(); }

    public static final class Tile extends TemplateStructurePiece {
        private final int courtX;
        private final int courtZ;

        private Tile(StructureTemplateManager manager, ResourceLocation id, Rotation rotation, BlockPos anchor, BlockPos origin) {
            super(ModStructures.RETURNING_COURT_TILE.get(), 0, manager, id, id.toString(), settings(rotation), anchor);
            courtX = origin.getX();
            courtZ = origin.getZ();
        }

        public Tile(StructurePieceSerializationContext context, CompoundTag tag) {
            super(ModStructures.RETURNING_COURT_TILE.get(), tag, context.structureTemplateManager(),
                    id -> settings(Rotation.valueOf(tag.getString("Rot"))));
            courtX = tag.getInt("CourtX");
            courtZ = tag.getInt("CourtZ");
        }

        // The saved template name belongs to the structure start, including in ungenerated v1 chunks.
        Optional<CourtLayout> zenithLayout() {
            if (!templateName.startsWith(MathMaster.MODID + ":" + TEMPLATE_PATH)) return Optional.empty();
            return Optional.of(new CourtLayout(new BlockPos(courtX, templatePosition.getY(), courtZ), getRotation()));
        }

        private static StructurePlaceSettings settings(Rotation rotation) {
            return new StructurePlaceSettings().setRotation(rotation)
                    .setLiquidSettings(LiquidSettings.IGNORE_WATERLOGGING).setIgnoreEntities(true);
        }

        @Override
        protected void addAdditionalSaveData(StructurePieceSerializationContext context, CompoundTag tag) {
            super.addAdditionalSaveData(context, tag);
            tag.putString("Rot", getRotation().name());
            tag.putInt("CourtX", courtX);
            tag.putInt("CourtZ", courtZ);
        }

        @Override
        public void postProcess(WorldGenLevel level, StructureManager structures, ChunkGenerator generator,
                                RandomSource random, BoundingBox box, ChunkPos chunk, BlockPos pivot) {
            SurfaceStructureTerrain.grade(level, box, getBoundingBox(), courtX, courtZ, SIDE, GRADE_EDGE,
                    templatePosition.getY() + GROUND);
            super.postProcess(level, structures, generator, random, box, chunk, pivot);
        }

        @Override
        protected void handleDataMarker(String name, BlockPos pos, ServerLevelAccessor level, RandomSource random, BoundingBox box) {}
    }
}
