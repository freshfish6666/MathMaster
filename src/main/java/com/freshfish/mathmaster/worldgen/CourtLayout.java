package com.freshfish.mathmaster.worldgen;

import com.freshfish.mathmaster.MathMaster;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;

/** Origin is the minimum corner of the 176 × 176 footprint, before padding the source template. */
public record CourtLayout(BlockPos origin, Rotation rotation) {
    static final Vec3i TILE_SIZE = new Vec3i(16, ReturningCourtStructure.HEIGHT, 16);
    private static final ResourceLocation COURT = ResourceLocation.fromNamespaceAndPath(MathMaster.MODID, "returning_court");
    private static final int SIDE = ReturningCourtStructure.SIDE;
    private static final int PADDING_X = (SIDE - 140) / 2;
    private static final int PADDING_Z = (SIDE - 164) / 2;

    public CourtLayout {
        origin = origin.immutable();
    }

    /** Convert the original template coordinates, including the local ground level at y=4. */
    public BlockPos at(int x, int y, int z) {
        return transform(x + PADDING_X, y, z + PADDING_Z);
    }

    BlockPos tileAnchor(int tileX, int tileZ) {
        return transform(tileX * 16, 0, tileZ * 16);
    }

    private BlockPos transform(int x, int y, int z) {
        var zero = StructureTemplate.getZeroPositionWithTransform(origin, Mirror.NONE, rotation, SIDE, SIDE);
        return zero.offset(new BlockPos(x, y, z).rotate(rotation));
    }

    /** Only consult already-loaded chunks. Older starts continue using the v1 templates. */
    public static Optional<CourtLayout> find(ServerLevel level, BlockPos pos) {
        var source = level.getChunkSource();
        var chunk = source.getChunkNow(pos.getX() >> 4, pos.getZ() >> 4);
        if (chunk == null) return Optional.empty();
        var court = level.registryAccess().registryOrThrow(Registries.STRUCTURE).get(COURT);
        if (court == null) return Optional.empty();
        for (long ref : chunk.getReferencesForStructure(court)) {
            var startChunk = source.getChunkNow(ChunkPos.getX(ref), ChunkPos.getZ(ref));
            if (startChunk == null) continue;
            var start = startChunk.getStartForStructure(court);
            if (start != null && start.isValid() && start.getBoundingBox().isInside(pos)
                    && start.getPieces().getFirst() instanceof ReturningCourtStructure.Tile tile) {
                return tile.zenithLayout();
            }
        }
        return Optional.empty();
    }
}
