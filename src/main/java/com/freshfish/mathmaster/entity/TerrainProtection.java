package com.freshfish.mathmaster.entity;

import com.freshfish.mathmaster.MathMaster;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.neoforged.fml.ModList;

/** Check the actual affected cell. The mob griefing event only identifies the acting entity. */
final class TerrainProtection {
    private static final boolean FTB_CHUNKS = ModList.get().isLoaded("ftbchunks");
    private static boolean incompatible;

    private TerrainProtection() {}

    static boolean allows(Level level, BlockPos pos) {
        return allows(level, pos, false);
    }

    static boolean allows(Level level, BlockPos pos, boolean explosion) {
        if (!level.getWorldBorder().isWithinBounds(pos) || !level.isLoaded(pos)) return false;
        if (!FTB_CHUNKS) return true;
        if (incompatible) return false;
        try {
            return Claims.allows(level, pos, explosion);
        } catch (LinkageError error) {
            incompatible = true;
            MathMaster.LOGGER.error("Incompatible FTB Chunks API. Disabling City Husk and Algebra Condemned terrain changes.", error);
            return false;
        }
    }

    // Keep optional types out of the base class. Never cache a manager, claim or permission across edits.
    private static final class Claims {
        static boolean allows(Level level, BlockPos pos, boolean explosion) {
            var api = dev.ftb.mods.ftbchunks.api.FTBChunksAPI.api();
            if (!api.isManagerLoaded()) return false;
            if (dev.ftb.mods.ftbchunks.FTBChunksWorldConfig.DISABLE_PROTECTION.get()) return true;
            var chunk = api.getManager().getChunk(new dev.ftb.mods.ftblibrary.math.ChunkDimPos(level, pos));
            if (chunk == null) return true;
            var team = chunk.getTeamData();
            return team.allowMobGriefing() && (!explosion || team.canExplosionsDamageTerrain());
        }
    }
}
