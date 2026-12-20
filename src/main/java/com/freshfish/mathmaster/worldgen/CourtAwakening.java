package com.freshfish.mathmaster.worldgen;

import com.freshfish.mathmaster.MathMaster;
import com.freshfish.mathmaster.dimension.CourtShow;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import net.minecraft.Util;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessor;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessorType;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate.StructureBlockInfo;

/** Additive, chunk-local construction. The caller persists the completed mask and per-slice cursors. */
public final class CourtAwakening {
    // Positions in this list are saved bit indices. Keep the order stable for existing saves.
    private static final List<Slice> SLICES = List.of(
            new Slice(5, 5, 0), new Slice(6, 5, 0), // keystone
            new Slice(3, 1, 0), new Slice(7, 1, 0), new Slice(3, 0, 0), new Slice(7, 0, 0),
            new Slice(4, 1, 0), new Slice(6, 1, 0), new Slice(5, 1, 0), // piers
            new Slice(4, 0, 0), new Slice(6, 0, 0), new Slice(5, 0, 0), new Slice(5, 1, 1),
            new Slice(4, 2, 0), new Slice(6, 2, 0), new Slice(5, 2, 0), new Slice(5, 3, 0),
            new Slice(4, 1, 1), new Slice(6, 1, 1), new Slice(5, 1, 2)); // open arch and finials
    public static final int RING = 3;
    public static final int ALL = (1 << SLICES.size()) - 1;
    public static final int BUDGET = 64;
    // A server reload replaces the resource manager. Never carry a plan across data packs.
    private static final Map<ResourceManager, Blueprint> PLANS = new WeakHashMap<>();

    private CourtAwakening() {}

    public record Step(int built, boolean changed, int placed) {}

    /** Once per court per tick. Prepare during the opening, and use a bounded budget for late visits. */
    public static Step advance(ServerLevel level, CourtLayout layout, int completedMask, int[] cursors, int age) {
        int mask = completedMask & ALL;
        if (age < 1 || mask == ALL) return new Step(mask, false, 0);
        var plan = PLANS.computeIfAbsent(level.getServer().getResourceManager(), key -> new Blueprint());
        plan.prepare(level, age);
        if (age < CourtShow.CLOSE) return new Step(mask, false, 0);
        int budget = age == CourtShow.CLOSE ? 82 : BUDGET; // both small keystones close together
        int placed = 0;
        boolean changed = false;
        int limit = plan.ready && age >= CourtShow.BUILD ? SLICES.size() : 2;
        for (int i = 0; i < limit && budget > 0; i++) {
            int bit = 1 << i;
            if ((mask & bit) != 0) continue;
            var piece = plan.pieces[i];
            if (piece == null) continue;
            int index = cursors[i];
            if (index < 0 || index >= piece.length) index = 0;
            if (piece[index].tick > age) continue;
            var slice = SLICES.get(i);
            BlockPos anchor = layout.tileAnchor(slice.x, slice.z);
            var chunk = level.getChunkSource().getChunkNow(anchor.getX() >> 4, anchor.getZ() >> 4);
            if (chunk == null) continue;
            while (index < piece.length && piece[index].tick <= age && budget > 0) {
                budget--;
                var info = piece[index].info;
                BlockPos p = anchor.offset(info.pos().rotate(layout.rotation()));
                if (ChunkPos.asLong(p) == chunk.getPos().toLong() && !level.isOutsideBuildHeight(p)
                        && chunk.getBlockState(p).isAir()) {
                    // Pause only this slice at the occupied cell. A blocked visitor must not stall both arms.
                    if (occupied(level, p)) break;
                    // Preserve the template's authored stair shapes without loading neighbouring chunks.
                    if (!level.setBlock(p, info.state().rotate(level, p, layout.rotation()),
                            Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE)) break;
                    placed++;
                }
                changed = true;
                cursors[i] = ++index;
            }
            if (index == piece.length) mask |= bit;
        }
        return new Step(mask, changed, placed);
    }

    private static boolean occupied(ServerLevel level, BlockPos p) {
        int x = p.getX(), y = p.getY(), z = p.getZ();
        for (var player : level.players()) {
            if (player.isAlive() && !player.isSpectator() && player.getBoundingBox().intersects(
                    x, y, z, x + 1, y + 1, z + 1)) return true;
        }
        return false;
    }

    private record Slice(int x, int z, ResourceLocation id) {
        Slice(int x, int z, int part) {
            this(x, z, ResourceLocation.fromNamespaceAndPath(MathMaster.MODID,
                    ReturningCourtStructure.TEMPLATE_PATH + "awakening/" + x + "_" + z + "_" + part));
        }
    }

    private record Cell(StructureBlockInfo info, int tick) {}

    private static final class Blueprint {
        Cell[][] pieces = new Cell[SLICES.size()][];
        CompletableFuture<Cell[][]> ordering;
        long lastRead = Long.MIN_VALUE;
        int loaded;
        boolean ready, invalid;

        /** Read at most one template per tick while the arcs close. A late load can still close both keystones. */
        void prepare(ServerLevel level, int age) {
            if (ready || invalid) return;
            if (loaded < pieces.length) {
                long now = level.getGameTime();
                if (now == lastRead && (age < CourtShow.CLOSE || loaded >= 2)) return;
                lastRead = now;
                int limit = age < CourtShow.CLOSE ? loaded + 1 : Math.max(2, loaded + 1);
                while (loaded < limit) {
                    var id = SLICES.get(loaded).id;
                    var template = level.getStructureManager().get(id);
                    if (template.isEmpty() || !template.get().getSize().equals(CourtLayout.TILE_SIZE)) {
                        invalid = true;
                        MathMaster.LOGGER.warn("Missing or invalid court template {}", id);
                        return;
                    }
                    var reader = new PaletteReader();
                    var settings = new StructurePlaceSettings().setIgnoreEntities(true).setKnownShape(true)
                            .addProcessor(reader);
                    template.get().placeInWorld(level, BlockPos.ZERO, BlockPos.ZERO, settings, level.random, 0);
                    if (reader.cells == null || reader.cells.length == 0) {
                        invalid = true;
                        MathMaster.LOGGER.warn("No usable court blocks in {}", id);
                        return;
                    }
                    pieces[loaded++] = reader.cells;
                }
                return;
            }
            if (ordering == null) {
                // Snapshot local template cells only. The worker has no level, chunk or registry access.
                Cell[][] snapshot = pieces.clone();
                ordering = CompletableFuture.supplyAsync(() -> arrange(snapshot), Util.backgroundExecutor());
                return;
            }
            if (!ordering.isDone()) return;
            try {
                pieces = ordering.join();
                ordering = null;
                ready = true;
            } catch (CompletionException malformed) {
                invalid = true;
                MathMaster.LOGGER.warn("Cannot schedule observatory templates", malformed);
            }
        }

        private static Cell[][] arrange(Cell[][] pieces) {
            int count = 0;
            for (int i = 2; i < pieces.length; i++) count += pieces[i].length;
            int[] x = new int[count], y = new int[count], z = new int[count], tile = new int[count];
            StructureBlockInfo[] blocks = new StructureBlockInfo[count];
            int at = 0;
            for (int i = 2; i < pieces.length; i++) {
                var slice = SLICES.get(i);
                for (var cell : pieces[i]) {
                    var p = cell.info.pos();
                    x[at] = 16 * slice.x + p.getX() - 18;
                    y[at] = p.getY();
                    z[at] = 16 * slice.z + p.getZ() - 6;
                    tile[at] = i;
                    blocks[at++] = cell.info;
                }
                pieces[i] = new Cell[pieces[i].length];
            }
            int[] order = CourtGrowth.order(x, y, z);
            int[] next = new int[pieces.length];
            for (int i = 0; i < count; i++) {
                int index = order[i], slice = tile[index];
                pieces[slice][next[slice]++] = new Cell(blocks[index], CourtGrowth.tick(i, count));
            }
            return pieces;
        }
    }

    // 1.21.1 keeps the palette private. Capture the local positions before placement and return
    // no blocks to vanilla. Entity placement is disabled, so preparation never touches the world.
    private static final class PaletteReader extends StructureProcessor {
        Cell[] cells;

        @Override
        public List<StructureBlockInfo> finalizeProcessing(ServerLevelAccessor world, BlockPos offset, BlockPos pivot,
                List<StructureBlockInfo> original, List<StructureBlockInfo> placed, StructurePlaceSettings settings) {
            cells = original.stream().filter(info -> {
                BlockPos p = info.pos();
                return !info.state().isAir() && !info.state().hasBlockEntity() && info.nbt() == null
                        && p.getX() >= 0 && p.getX() < 16 && p.getZ() >= 0 && p.getZ() < 16
                        && p.getY() >= 0 && p.getY() < ReturningCourtStructure.HEIGHT;
            }).map(info -> new Cell(info, CourtShow.CLOSE)).toArray(Cell[]::new);
            return List.of();
        }

        @Override
        protected StructureProcessorType<?> getType() {
            throw new UnsupportedOperationException("Runtime-only court template reader");
        }
    }
}
