package com.freshfish.mathmaster.dimension;

import com.freshfish.mathmaster.MathMaster;
import com.freshfish.mathmaster.init.ModAttachments;
import com.freshfish.mathmaster.network.SolarPayload.Loft;
import com.freshfish.mathmaster.network.SolarPayload.Mark;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.CommonHooks;
import net.neoforged.neoforge.event.level.BlockEvent;

/** Six separate opportunities to lift one exposed grass block. No retries outside loaded terrain. */
@EventBusSubscriber(modid = MathMaster.MODID)
public final class SolarUplift {
    private SolarUplift() {}

    static int index(long age) {
        return age >= 255 && age <= 405 && (age-255)%30 == 0 ? (int)((age-255)/30) : -1;
    }

    // Four by four tiles, sixteen bits per touched chunk. Keep the protection after grass regrows.
    private static int bit(BlockPos pos) {
        return 1 << (((pos.getX() & 15) >> 2) + (pos.getZ() & 12));
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void placed(BlockEvent.EntityPlaceEvent event) {
        if (!(event.getLevel() instanceof ServerLevel level) || !(event.getEntity() instanceof ServerPlayer)
                || !DigitalDimension.LEVEL.equals(level.dimension())) return;
        if (event instanceof BlockEvent.EntityMultiPlaceEvent multi) {
            for (var snapshot : multi.getReplacedBlockSnapshots()) protect(level, snapshot.getPos());
        } else {
            protect(level, event.getPos());
        }
    }

    private static void protect(ServerLevel level, BlockPos pos) {
        if (pos.getY() < 72) return;
        var chunk = level.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4);
        if (chunk == null) return;
        int old = chunk.getData(ModAttachments.SOLAR_BUILD_MASK);
        int next = old | bit(pos);
        if (old != next) chunk.setData(ModAttachments.SOLAR_BUILD_MASK, next);
    }

    static Loft attempt(ServerLevel level, ServerPlayer target, int age, int index, List<Mark> marks) {
        if (!DigitalDimension.LEVEL.equals(level.dimension()) || !level.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING))
            return null;
        double phase = level.random.nextDouble()*Math.TAU;
        for (int i = 0; i < 32; i++) {
            double angle = phase + i*2.4;
            int radius = 7 + level.random.nextInt(16);
            int x = target.getBlockX() + (int)Math.round(radius*Math.cos(angle));
            int z = target.getBlockZ() + (int)Math.round(radius*Math.sin(angle));
            var chunk = level.getChunkSource().getChunkNow(x >> 4, z >> 4);
            if (chunk == null) continue;
            var pos = new BlockPos(x, chunk.getHeight(Heightmap.Types.WORLD_SURFACE, x, z), z);
            if (Math.abs(target.getY()-pos.getY()) > 32 || !natural(level, chunk, pos)) continue;
            Vec3 center = Vec3.atCenterOf(pos);
            if (marks.stream().anyMatch(mark -> mark.point().distanceToSqr(center) < 25)) continue;
            if (!CommonHooks.canEntityDestroy(level, pos, target) || !chunk.getBlockState(pos).is(Blocks.GRASS_BLOCK)
                    || !level.removeBlock(pos, false)) continue;
            double day = level.getTimeOfDay(0) * Math.TAU;
            Vec3 sun = new Vec3(-Math.sin(day), Math.cos(day), SolarPattern.TRIPLE.offset(index%3)/100).normalize();
            level.playSound(null, pos, SoundEvents.GRASS_BREAK, SoundSource.WEATHER, 1.35F, .65F);
            return new Loft(age, index, center, sun);
        }
        return null;
    }

    static boolean natural(ServerLevel level, LevelChunk chunk, BlockPos pos) {
        int x = pos.getX() & 15, z = pos.getZ() & 15;
        if (x < 2 || x > 13 || z < 2 || z > 13 || pos.getY() < 76 || !level.getWorldBorder().isWithinBounds(pos)
                || !chunk.getAllReferences().isEmpty() || !chunk.getAllStarts().isEmpty()
                || !chunk.getBlockState(pos).is(Blocks.GRASS_BLOCK)
                || !chunk.getBlockState(pos.below()).is(Blocks.DIRT)
                || !chunk.getBlockState(pos.below(2)).is(Blocks.DIRT)
                || !chunk.getBlockState(pos.above()).isAir()) return false;
        int built = chunk.hasData(ModAttachments.SOLAR_BUILD_MASK) ? chunk.getData(ModAttachments.SOLAR_BUILD_MASK) : 0;
        // A 5x5 buffer rejects roofs, paths, thin bridges, containers, crops and reinforced banks.
        for (int dx = -2; dx <= 2; dx++) for (int dz = -2; dz <= 2; dz++) {
            BlockPos at = pos.offset(dx, 0, dz);
            if ((built & bit(at)) != 0) return false;
            for (int dy = -2; dy <= 2; dy++) {
                var state = chunk.getBlockState(at.above(dy));
                if (state.is(Blocks.DIRT) || state.is(Blocks.GRASS_BLOCK) || state.is(Blocks.STONE)) continue;
                if (dy >= -1 && (state.isAir() || state.is(Blocks.SHORT_GRASS) || state.is(Blocks.TALL_GRASS))) continue;
                return false;
            }
        }
        if (!level.getEntitiesOfClass(LivingEntity.class, new AABB(pos).inflate(1, 2, 1)).isEmpty()) return false;
        // Match the unbuilt terrain height even in saves predating the placement mask.
        var source = level.getChunkSource();
        int surface = source.getGenerator().getBaseHeight(pos.getX(), pos.getZ(), Heightmap.Types.WORLD_SURFACE_WG,
                level, source.randomState());
        return surface == pos.getY()+1;
    }
}
