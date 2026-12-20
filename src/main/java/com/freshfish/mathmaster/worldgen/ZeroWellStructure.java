package com.freshfish.mathmaster.worldgen;

import com.freshfish.mathmaster.MathMaster;
import com.freshfish.mathmaster.dimension.DigitalDimension;
import com.freshfish.mathmaster.entity.WellKeeperEntity;
import com.freshfish.mathmaster.init.ModStructures;
import com.mojang.serialization.MapCodec;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import net.minecraft.Util;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ChunkLevel;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.TicketType;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.TemplateStructurePiece;
import net.minecraft.world.level.levelgen.structure.pieces.PiecesContainer;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import net.minecraft.world.level.levelgen.structure.templatesystem.LiquidSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;

public final class ZeroWellStructure extends Structure {
    public static final MapCodec<ZeroWellStructure> CODEC = simpleCodec(ZeroWellStructure::new);
    private static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath(MathMaster.MODID, "zero_well");
    private static final int FLOOR_Y = 62;
    static final int RIM_Y = 100;
    private static final int RADIUS = 3;
    private static final Vec3i TILE_SIZE = new Vec3i(16, 73, 16);
    private static final TicketType<UUID> LOOKUP = TicketType.create("mathmaster_well_lookup", UUID::compareTo, 200);
    private static final int LOOKUP_RADIUS = ChunkLevel.byStatus(ChunkStatus.FULL) - ChunkLevel.byStatus(ChunkStatus.STRUCTURE_STARTS);

    private ZeroWellStructure(StructureSettings settings) { super(settings); }

    private static BlockPos center(ChunkPos chunk) {
        return new BlockPos(chunk.getMiddleBlockX(), FLOOR_Y, chunk.getMiddleBlockZ());
    }

    /** Compute possible locations on a worker, then confirm actual starts one at a time. */
    public static CompletableFuture<Optional<BlockPos>> findNearest(ServerLevel level, BlockPos origin) {
        var registry = level.registryAccess();
        var structure = registry.registryOrThrow(Registries.STRUCTURE).get(ID);
        if (!level.dimension().equals(DigitalDimension.LEVEL) || !(structure instanceof ZeroWellStructure)
                || !level.getServer().getWorldData().worldGenOptions().generateStructures()) {
            return CompletableFuture.completedFuture(Optional.empty());
        }
        var state = level.getChunkSource().randomState();
        long seed = level.getSeed();
        return CompletableFuture.supplyAsync(() -> {
            var sites = ZeroWellSites.forWorld(registry, state, seed);
            return sites == null ? List.<ChunkPos>of() : sites.candidates(state, origin);
        }, Util.backgroundExecutor()).thenComposeAsync(sites -> confirm(level, structure, sites.iterator()), level.getServer());
    }

    private static CompletableFuture<Optional<BlockPos>> confirm(ServerLevel level, Structure structure,
                                                                Iterator<ChunkPos> sites) {
        var server = level.getServer();
        if (!sites.hasNext() || !server.isRunning()) return CompletableFuture.completedFuture(Optional.empty());
        var pos = sites.next();
        if (!level.getWorldBorder().isWithinBounds(center(pos))) return confirm(level, structure, sites);
        var chunks = level.getChunkSource();
        // The vanilla one-tick UNKNOWN ticket can expire while reading an existing start from disk.
        var ticket = UUID.randomUUID();
        chunks.addRegionTicket(LOOKUP, pos, LOOKUP_RADIUS, ticket);
        // In 1.21.1 getChunkFuture on the main thread waits for completion. The off-thread path
        // enqueues the request on the chunk executor and returns immediately. Inspect it back on the server.
        return CompletableFuture.supplyAsync(() -> chunks.getChunkFuture(
                        pos.x, pos.z, ChunkStatus.STRUCTURE_STARTS, true), Util.backgroundExecutor())
                .thenCompose(request -> request)
                .whenCompleteAsync((result, error) -> chunks.removeRegionTicket(LOOKUP, pos, LOOKUP_RADIUS, ticket), server)
                .thenComposeAsync(result -> {
                    // A failed read is not evidence that an existing well is absent.
                    var chunk = result.orElseThrow(() -> new IllegalStateException("Well lookup " + pos + ": " + result.getError()));
                    var start = chunk.getStartForStructure(structure);
                    if (start != null && start.isValid()) {
                        return CompletableFuture.completedFuture(Optional.of(center(pos)));
                    }
                    return confirm(level, structure, sites);
                }, server);
    }

    @Override
    protected Optional<GenerationStub> findGenerationPoint(GenerationContext context) {
        var chunk = context.chunkPos();
        if (context.heightAccessor().isOutsideBuildHeight(FLOOR_Y)
                || context.heightAccessor().isOutsideBuildHeight(FLOOR_Y + TILE_SIZE.getY() - 1)) return Optional.empty();
        var sites = ZeroWellSites.forWorld(context.registryAccess(), context.randomState(), context.seed());
        if (sites == null || !sites.selected(context.randomState(), chunk)) return Optional.empty();

        var well = center(chunk);
        var manager = context.structureTemplateManager();
        var tiles = new ArrayList<Tile>();
        for (int z = 0; z <= RADIUS * 2; z++) {
            for (int x = 0; x <= RADIUS * 2; x++) {
                var id = ID.withPath("zero_well/v1/" + x + "_" + z);
                var template = manager.get(id);
                if (template.isEmpty() || !template.get().getSize().equals(TILE_SIZE)) return Optional.empty();
                var anchor = new BlockPos((chunk.x + x - RADIUS) * 16, FLOOR_Y, (chunk.z + z - RADIUS) * 16);
                tiles.add(new Tile(manager, id, anchor, well));
            }
        }
        return Optional.of(new GenerationStub(well.atY(RIM_Y + 1), builder -> tiles.forEach(builder::addPiece)));
    }

    @Override public StructureType<?> type() { return ModStructures.ZERO_WELL.get(); }

    @Override
    public BoundingBox adjustBoundingBox(BoundingBox bounds) {
        // The house and southern path end within five blocks of the template edge.
        return bounds.inflatedBy(16, 0, 16);
    }

    @Override
    public void afterPlace(WorldGenLevel level, StructureManager structures, ChunkGenerator generator,
                           RandomSource random, BoundingBox box, ChunkPos chunk, PiecesContainer pieces) {
        if (!(pieces.pieces().getFirst() instanceof Tile first)) return;
        var start = new ChunkPos(first.well);
        // The outer ring only grades the slope. Interior tiles have already graded before placing blocks.
        if (Math.max(Math.abs(chunk.x - start.x), Math.abs(chunk.z - start.z)) == RADIUS + 1) {
            SurfaceStructureTerrain.gradeWell(level, box, first.well);
        }
    }

    public static final class Tile extends TemplateStructurePiece {
        private final BlockPos well;
        private boolean keeperPlaced;

        private Tile(StructureTemplateManager manager, ResourceLocation id, BlockPos anchor, BlockPos well) {
            super(ModStructures.ZERO_WELL_TILE.get(), 0, manager, id, id.toString(), settings(), anchor);
            this.well = well;
        }

        public Tile(StructurePieceSerializationContext context, CompoundTag tag) {
            super(ModStructures.ZERO_WELL_TILE.get(), tag, context.structureTemplateManager(), id -> settings());
            well = BlockPos.of(tag.getLong("Well"));
            keeperPlaced = tag.getBoolean("KeeperPlaced");
        }

        private static StructurePlaceSettings settings() {
            // Explicit air excavates the shaft. The authored states also cover connections across tile edges.
            return new StructurePlaceSettings().setIgnoreEntities(true).setKnownShape(true)
                    .setLiquidSettings(LiquidSettings.IGNORE_WATERLOGGING);
        }

        @Override
        protected void addAdditionalSaveData(StructurePieceSerializationContext context, CompoundTag tag) {
            super.addAdditionalSaveData(context, tag);
            tag.putLong("Well", well.asLong());
            if (keeperPlaced) tag.putBoolean("KeeperPlaced", true);
        }

        @Override
        public void postProcess(WorldGenLevel level, StructureManager structures, ChunkGenerator generator,
                                RandomSource random, BoundingBox box, ChunkPos chunk, BlockPos pivot) {
            SurfaceStructureTerrain.gradeWell(level, box, well);
            super.postProcess(level, structures, generator, random, box, chunk, pivot);
            var feet = well.offset(-41, RIM_Y + 2 - FLOOR_Y, 29);
            if (!keeperPlaced && getBoundingBox().isInside(feet) && box.isInside(feet)
                    && ChunkPos.asLong(feet) == chunk.toLong()) {
                keeperPlaced = WellKeeperEntity.spawn(level, feet, well, Rotation.NONE);
            }
        }

        @Override
        protected void handleDataMarker(String name, BlockPos pos, ServerLevelAccessor level, RandomSource random, BoundingBox box) {}
    }
}
