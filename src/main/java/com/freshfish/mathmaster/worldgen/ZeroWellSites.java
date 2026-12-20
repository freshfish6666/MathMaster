package com.freshfish.mathmaster.worldgen;

import com.freshfish.mathmaster.MathMaster;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.DensityFunction;
import net.minecraft.world.level.levelgen.NoiseRouter;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.structure.StructureSet;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;

/** Choose at most one vanilla start per region using seeded terrain alone. Never query neighbouring chunks. */
final class ZeroWellSites {
    private static final int CELLS = 27;
    private static final int INSET = 3;
    private static final ThreadLocal<ZeroWellSites> WORKER = new ThreadLocal<>();
    private final long seed;
    private final RandomSpreadStructurePlacement wells, ruins, courts;
    private final int regionChunks;
    private final DigitalGeography geography;
    private final CaveNetwork caves;
    private final Region[] regions = new Region[16];

    private record Region(int x, int z, ChunkPos site) {}
    private record Candidate(ChunkPos chunk, double score) {}

    private ZeroWellSites(long seed, RandomSpreadStructurePlacement wells, Registry<StructureSet> sets,
                          DigitalGeography geography) {
        this.seed = seed;
        this.wells = wells;
        this.ruins = placement(sets, "wasteland_ruins");
        this.courts = placement(sets, "returning_courts");
        this.regionChunks = CELLS * wells.spacing();
        this.geography = geography;
        this.caves = new CaveNetwork(geography.relief());
    }

    private static RandomSpreadStructurePlacement placement(Registry<StructureSet> sets, String name) {
        var set = sets.get(ResourceLocation.fromNamespaceAndPath(MathMaster.MODID, name));
        return set != null && set.placement() instanceof RandomSpreadStructurePlacement spread ? spread : null;
    }

    static ZeroWellSites forWorld(RegistryAccess registry, RandomState state, long seed) {
        var sets = registry.registryOrThrow(Registries.STRUCTURE_SET);
        var wells = placement(sets, "zero_wells");
        if (wells == null) return null;
        var geography = DigitalGeography.structures(state);
        var sites = WORKER.get();
        if (sites == null || sites.seed != seed || sites.wells != wells || sites.geography != geography) {
            sites = new ZeroWellSites(seed, wells, sets, geography);
            WORKER.set(sites);
        }
        return sites;
    }

    boolean selected(RandomState state, ChunkPos chunk) {
        int rx = Math.floorDiv(chunk.x, regionChunks);
        int rz = Math.floorDiv(chunk.z, regionChunks);
        return chunk.equals(site(state.router(), rx, rz));
    }

    // Pure terrain sampling. Only the server's chunk pipeline may confirm actual starts in an old save.
    List<ChunkPos> candidates(RandomState state, BlockPos origin) {
        int side = regionChunks * 16;
        int rx = Math.floorDiv(origin.getX(), side), rz = Math.floorDiv(origin.getZ(), side);
        var result = new ArrayList<ChunkPos>(9);
        for (int x = rx - 1; x <= rx + 1; x++) {
            for (int z = rz - 1; z <= rz + 1; z++) {
                var candidate = site(state.router(), x, z);
                if (candidate != null) result.add(candidate);
            }
        }
        result.sort(Comparator.comparingDouble(c -> Math.hypot(origin.getX() - c.getMiddleBlockX(),
                origin.getZ() - c.getMiddleBlockZ())));
        return result;
    }

    private ChunkPos site(NoiseRouter router, int rx, int rz) {
        int index = (rx & 3) | ((rz & 3) << 2);
        Region region = regions[index];
        if (region == null || region.x != rx || region.z != rz) {
            region = new Region(rx, rz, choose(router, rx, rz));
            regions[index] = region;
        }
        return region.site;
    }

    private ChunkPos choose(NoiseRouter router, int rx, int rz) {
        int centerX = (2 * rx + 1) * regionChunks * 8, centerZ = (2 * rz + 1) * regionChunks * 8;
        boolean first = (rx == -1 || rx == 0) && (rz == -1 || rz == 0);
        var candidates = new ArrayList<Candidate>();
        for (int i = INSET; i < CELLS - INSET; i++) {
            for (int j = INSET; j < CELLS - INSET; j++) {
                var chunk = wells.getPotentialStructureChunk(seed, rx * regionChunks + i * wells.spacing(),
                        rz * regionChunks + j * wells.spacing());
                int x = chunk.getMiddleBlockX(), z = chunk.getMiddleBlockZ();
                double arrival = Math.hypot(x - 8, z - 10);
                if (arrival < 800 || FractalCityLayout.distanceToCity(x, z) < 96) continue;
                double score = Math.hypot(x - centerX, z - centerZ);
                if (first && arrival > 1600) score += regionChunks * 16;
                candidates.add(new Candidate(chunk, score));
            }
        }
        candidates.sort(Comparator.comparingDouble(Candidate::score));
        for (var candidate : candidates) {
            if (fits(router, candidate.chunk)) return candidate.chunk;
        }
        return null;
    }

    private boolean fits(NoiseRouter router, ChunkPos chunk) {
        int x = chunk.getMiddleBlockX(), z = chunk.getMiddleBlockZ();
        if (overlaps(chunk, ruins, 6) || overlaps(chunk, courts, 10)
                || geography.near(x, z, ArchGallery.REACH + 72) != null) return false;

        // Use the actual wet valleys and seeded grove arms. Keep the shaft clear of the regional galleries.
        for (int dx = -64; dx <= 64; dx += 8) {
            for (int dz = -64; dz <= 64; dz += 8) {
                var point = new DensityFunction.SinglePointContext(x + dx, ZeroWellStructure.RIM_Y, z + dz);
                if (router.continents().compute(point) >= 0.16 || router.temperature().compute(point) >= 0.35) return false;
            }
        }
        for (int dx = -30; dx <= 30; dx += 6) {
            for (int dz = -30; dz <= 30; dz += 6) {
                if (Math.abs(dx) + Math.abs(dz) <= 43 && caves.gallery(x + dx, z + dz).floor() != 0) return false;
            }
        }

        // At most four 384-block cells meet the apron. Protect the full curved descent in each of them.
        var surface = router.initialDensityWithoutJaggedness();
        for (int dx = -72; dx <= 72; dx += 144) {
            for (int dz = -72; dz <= 72; dz += 144) {
                var slope = caves.entrances.at(x + dx, z + dz, caves, surface);
                int half = CaveEntrances.LENGTH / 2;
                if (slope != null && Math.abs(slope.xAt(half) - x) <= 84 + half * Math.abs(slope.dx())
                        && Math.abs(slope.zAt(half) - z) <= 84 + half * Math.abs(slope.dz())) return false;
            }
        }
        for (int dx = -48; dx <= 48; dx += 16) {
            for (int dz = -48; dz <= 48; dz += 16) {
                var point = new DensityFunction.SinglePointContext(x + dx, ZeroWellStructure.RIM_Y, z + dz);
                int ground = (int) Math.ceil(ZeroWellStructure.RIM_Y + surface.compute(point) / 0.12) - 1;
                if (ground < 90 || ground > 114) return false;
            }
        }
        // A sparse rejection pass above keeps this exact octagonal wall check off the common path.
        for (int dx = -30; dx <= 30; dx++) {
            int span = Math.min(30, 43 - Math.abs(dx));
            for (int dz = -span; dz <= span; dz++) {
                if (caves.gallery(x + dx, z + dz).floor() != 0) return false;
            }
        }
        return true;
    }

    private boolean overlaps(ChunkPos chunk, RandomSpreadStructurePlacement placement, int margin) {
        if (placement == null) return false;
        int step = placement.spacing();
        for (int x = Math.floorDiv(chunk.x - margin, step); x <= Math.floorDiv(chunk.x + margin, step); x++) {
            for (int z = Math.floorDiv(chunk.z - margin, step); z <= Math.floorDiv(chunk.z + margin, step); z++) {
                var other = placement.getPotentialStructureChunk(seed, x * step, z * step);
                if (Math.abs(chunk.x - other.x) > margin || Math.abs(chunk.z - other.z) > margin) continue;
                if (placement != courts || geography.courtSite(other.getMiddleBlockX(), other.getMiddleBlockZ())) return true;
            }
        }
        return false;
    }
}
