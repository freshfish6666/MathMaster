package com.freshfish.mathmaster.tree;

import com.freshfish.mathmaster.block.CollatzSaplingBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

final class CollatzSaplingProximity {
    private static final int RADIUS = 10;
    private static final int CHECK_INTERVAL = 10;

    private CollatzSaplingProximity() {}

    static void tick(ServerLevel level) {
        for (var player : level.players()) {
            if (!player.isSpectator() && player.isAlive() && Math.floorMod(level.getGameTime() + player.getId(), CHECK_INTERVAL) == 0) {
                scan(level, player);
            }
        }
    }

    static void scan(ServerLevel level, ServerPlayer player) {
        var feet = player.blockPosition();
        int minX = feet.getX() - RADIUS, maxX = feet.getX() + RADIUS;
        int minY = Math.max(level.getMinBuildHeight(), feet.getY() - RADIUS);
        int maxY = Math.min(level.getMaxBuildHeight() - 1, feet.getY() + RADIUS);
        int minZ = feet.getZ() - RADIUS, maxZ = feet.getZ() + RADIUS;
        var pos = new BlockPos.MutableBlockPos();
        for (int cz = minZ >> 4; cz <= maxZ >> 4; cz++) {
            for (int cx = minX >> 4; cx <= maxX >> 4; cx++) {
                var chunk = level.getChunkSource().getChunkNow(cx, cz);
                if (chunk == null) continue;
                for (int sy = minY >> 4; sy <= maxY >> 4; sy++) {
                    var section = chunk.getSection(chunk.getSectionIndexFromSectionY(sy));
                    if (!section.getStates().maybeHas(CollatzSaplingBlock::dormant)) continue;
                    for (int y = Math.max(minY, sy << 4); y <= Math.min(maxY, (sy << 4) + 15); y++) {
                        for (int z = Math.max(minZ, cz << 4); z <= Math.min(maxZ, (cz << 4) + 15); z++) {
                            for (int x = Math.max(minX, cx << 4); x <= Math.min(maxX, (cx << 4) + 15); x++) {
                                var state = section.getBlockState(x & 15, y & 15, z & 15);
                                if (CollatzSaplingBlock.dormant(state)
                                        && player.distanceToSqr(x + .5, y + .5, z + .5) <= RADIUS * RADIUS) {
                                    CollatzSaplingBlock.wake(level, pos.set(x, y, z), state);
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
