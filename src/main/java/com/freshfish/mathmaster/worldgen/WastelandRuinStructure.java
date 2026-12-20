package com.freshfish.mathmaster.worldgen;

import com.freshfish.mathmaster.MathMaster;
import com.freshfish.mathmaster.init.ModStructures;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;
import net.minecraft.world.level.levelgen.structure.templatesystem.LiquidSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.storage.loot.LootTable;

public final class WastelandRuinStructure extends Structure {
    public static final MapCodec<WastelandRuinStructure> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            settingsCodec(instance), Variant.CODEC.fieldOf("variant").forGetter(ruin -> ruin.variant)
    ).apply(instance, WastelandRuinStructure::new));
    private static final int GRADE_MARGIN = 8;
    private static final int COURT_BUFFER_CHUNKS = 8;
    private static final ResourceLocation COURT_SET = ResourceLocation.fromNamespaceAndPath(MathMaster.MODID, "returning_courts");
    private final Variant variant;

    private WastelandRuinStructure(StructureSettings settings, Variant variant) {
        super(settings);
        this.variant = variant;
    }

    @Override
    protected Optional<GenerationStub> findGenerationPoint(GenerationContext context) {
        if (nearCourtSite(context)) return Optional.empty();
        var site = RuinSite.choose(context, variant);
        if (site == null) return Optional.empty();
        var template = context.structureTemplateManager().get(variant.template);
        if (template.isEmpty()) return Optional.empty();
        int groundY = site.ground();
        if (groundY - variant.groundOffset <= 61) return Optional.empty();
        var rotation = site.rotation();
        var size = template.get().getSize(rotation);
        var corner = new BlockPos(site.x() - size.getX() / 2, groundY - variant.groundOffset, site.z() - size.getZ() / 2);
        var anchor = template.get().getZeroPositionWithTransform(corner, Mirror.NONE, rotation);
        var piece = new Piece(template.get(), variant, rotation, anchor);
        return Optional.of(new GenerationStub(new BlockPos(site.x(), groundY + 1, site.z()), builder -> builder.addPiece(piece)));
    }

    private static boolean nearCourtSite(GenerationContext context) {
        var courts = context.registryAccess().registryOrThrow(Registries.STRUCTURE_SET).get(COURT_SET);
        if (courts == null || !(courts.placement() instanceof RandomSpreadStructurePlacement placement)) return false;
        var chunk = context.chunkPos();
        int spacing = placement.spacing();
        int minCellX = Math.floorDiv(chunk.x - COURT_BUFFER_CHUNKS, spacing);
        int maxCellX = Math.floorDiv(chunk.x + COURT_BUFFER_CHUNKS, spacing);
        int minCellZ = Math.floorDiv(chunk.z - COURT_BUFFER_CHUNKS, spacing);
        int maxCellZ = Math.floorDiv(chunk.z + COURT_BUFFER_CHUNKS, spacing);
        for (int cz = minCellZ; cz <= maxCellZ; cz++) {
            for (int cx = minCellX; cx <= maxCellX; cx++) {
                var court = placement.getPotentialStructureChunk(context.seed(), cx * spacing, cz * spacing);
                // Ignore court candidates that cannot fit in the surrounding surface regions.
                if (Math.abs(court.x - chunk.x) <= COURT_BUFFER_CHUNKS
                        && Math.abs(court.z - chunk.z) <= COURT_BUFFER_CHUNKS
                        && DigitalGeography.structures(context.randomState())
                        .courtSite(court.getMiddleBlockX(), court.getMiddleBlockZ())) return true;
            }
        }
        return false;
    }

    @Override
    public StructureType<?> type() {
        return ModStructures.WASTELAND_RUIN.get();
    }

    enum Variant implements StringRepresentable {
        SURVEY_HOUSE("survey_house", 0,
                Map.of(new BlockPos(4, 1, 10), loot("survey_tools"), new BlockPos(14, 1, 6), loot("survey_charts")),
                new BlockPos(6, 1, 12), new BlockPos(10, 1, 10), new BlockPos(14, 1, 12)),
        DRY_CISTERN("dry_cistern", 3,
                Map.of(new BlockPos(18, 1, 8), loot("cistern_maintenance")),
                new BlockPos(11, 1, 11), new BlockPos(9, 1, 12), new BlockPos(16, 1, 9)),
        SIGNAL_TOWER("signal_tower", 0,
                Map.of(new BlockPos(12, 1, 5), loot("tower_watch"), new BlockPos(13, 1, 12), loot("tower_spares")),
                new BlockPos(9, 1, 10), new BlockPos(11, 1, 9), new BlockPos(10, 1, 13));

        private static final StringRepresentable.EnumCodec<Variant> CODEC = StringRepresentable.fromEnum(Variant::values);
        private final String name;
        private final ResourceLocation template;
        // Template Y of the ground directly outside the entrance.
        private final int groundOffset;
        private final Map<BlockPos, ResourceKey<LootTable>> chests;
        private final List<BlockPos> spawnPositions;

        Variant(String name, int groundOffset, Map<BlockPos, ResourceKey<LootTable>> chests, BlockPos... spawnPositions) {
            this.name = name;
            this.template = ResourceLocation.fromNamespaceAndPath(MathMaster.MODID, "wasteland_ruins/" + name);
            this.groundOffset = groundOffset;
            this.chests = chests;
            this.spawnPositions = List.of(spawnPositions);
        }

        private static ResourceKey<LootTable> loot(String name) {
            return ResourceKey.create(Registries.LOOT_TABLE,
                    ResourceLocation.fromNamespaceAndPath(MathMaster.MODID, "chests/wasteland_ruins/" + name));
        }

        @Override
        public String getSerializedName() {
            return name;
        }
    }

    public static final class Piece extends StructurePiece {
        private final StructureTemplate template;
        private final Variant variant;
        private final Rotation rotation;
        private final BlockPos anchor;

        private Piece(StructureTemplate template, Variant variant, Rotation rotation, BlockPos anchor) {
            super(ModStructures.WASTELAND_RUIN_PIECE.get(), 0, bounds(template, rotation, anchor));
            this.template = template;
            this.variant = variant;
            this.rotation = rotation;
            this.anchor = anchor;
        }

        public Piece(StructurePieceSerializationContext context, CompoundTag tag) {
            super(ModStructures.WASTELAND_RUIN_PIECE.get(), tag);
            variant = Variant.CODEC.byName(tag.getString("Variant"));
            if (variant == null) throw new IllegalArgumentException("Unknown wasteland ruin: " + tag.getString("Variant"));
            rotation = Rotation.valueOf(tag.getString("Rot"));
            anchor = new BlockPos(tag.getInt("X"), tag.getInt("Y"), tag.getInt("Z"));
            template = context.structureTemplateManager().getOrCreate(variant.template);
        }

        private static BoundingBox bounds(StructureTemplate template, Rotation rotation, BlockPos anchor) {
            var footprint = template.getBoundingBox(anchor, rotation, BlockPos.ZERO, Mirror.NONE);
            return new BoundingBox(footprint.minX() - GRADE_MARGIN, footprint.minY(), footprint.minZ() - GRADE_MARGIN,
                    footprint.maxX() + GRADE_MARGIN, footprint.maxY(), footprint.maxZ() + GRADE_MARGIN);
        }

        @Override
        protected void addAdditionalSaveData(StructurePieceSerializationContext context, CompoundTag tag) {
            tag.putString("Variant", variant.getSerializedName());
            tag.putString("Rot", rotation.name());
            tag.putInt("X", anchor.getX());
            tag.putInt("Y", anchor.getY());
            tag.putInt("Z", anchor.getZ());
        }

        @Override
        public Rotation getRotation() {
            return rotation;
        }

        public List<BlockPos> interiorSpawnPositions() {
            return variant.spawnPositions.stream()
                    .map(pos -> anchor.offset(StructureTemplate.transform(pos, Mirror.NONE, rotation, BlockPos.ZERO)))
                    .toList();
        }

        @Override
        public void postProcess(WorldGenLevel level, StructureManager structures, ChunkGenerator generator,
                                RandomSource random, BoundingBox box, ChunkPos chunk, BlockPos pivot) {
            var settings = new StructurePlaceSettings().setRotation(rotation).setBoundingBox(box)
                    .setIgnoreEntities(true).setLiquidSettings(LiquidSettings.IGNORE_WATERLOGGING);
            var footprint = template.getBoundingBox(settings, anchor);
            // Saved pieces keep their original grading radius, including five-block aprons.
            int margin = footprint.minX() - getBoundingBox().minX();
            SurfaceStructureTerrain.gradeFootprint(level, box, footprint, margin, anchor.getY() + variant.groundOffset);
            if (!template.placeInWorld(level, anchor, pivot, settings, random, Block.UPDATE_CLIENTS)) return;
            // Each chunk owns only its template chests. Querying isEmpty before getLootTable would roll pending loot.
            variant.chests.forEach((local, table) -> {
                var pos = anchor.offset(StructureTemplate.calculateRelativePosition(settings, local));
                if (box.isInside(pos) && level.getBlockEntity(pos) instanceof ChestBlockEntity chest
                        && chest.getLootTable() == null && chest.isEmpty()) {
                    long seed = level.getSeed() ^ Mth.getSeed(pos.getX(), pos.getY(), pos.getZ());
                    chest.setLootTable(table, seed == 0L ? 1L : seed);
                    chest.setChanged();
                }
            });
        }
    }
}
