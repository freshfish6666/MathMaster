package com.freshfish.mathmaster.ritual;

import com.freshfish.mathmaster.advancement.ScaffoldWitness;
import com.freshfish.mathmaster.block.ZAltarBlock;
import com.freshfish.mathmaster.entity.AlgebraCondemnedEntity;
import com.freshfish.mathmaster.entity.ZAltarRitualEntity;
import com.freshfish.mathmaster.init.ModBlocks;
import com.freshfish.mathmaster.init.ModEntities;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.BlockCollisions;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.neoforge.event.level.BlockEvent;

/** The altar itself is the offering. Keep it intact until the Boss has actually joined the level. */
public final class ZAltarSummoning {
    private ZAltarSummoning() {}
    public static boolean allowedDimension(Level level) { return level.dimension().equals(Level.NETHER); }
    public static Vec3 spawnPosition(BlockPos root, Direction facing) {
        Direction across = facing.getClockWise();
        return Vec3.atBottomCenterOf(root).add(across.getStepX() * .5, 0, across.getStepZ() * .5);
    }
    public static boolean complete(ServerLevel level, BlockPos root, Direction facing) {
        for (var part : ZAltarBlock.Part.values()) {
            BlockPos pos = ZAltarBlock.cell(root, facing, part);
            if (!level.hasChunkAt(pos) || level.getBlockState(pos) != ModBlocks.Z_ALTAR.get().defaultBlockState()
                    .setValue(ZAltarBlock.FACING, facing).setValue(ZAltarBlock.PART, part)) return false;
        }
        return true;
    }
    public static boolean hasSpace(ServerLevel level, BlockPos root, Direction facing) {
        Vec3 feet = spawnPosition(root, facing);
        AABB box = AABB.ofSize(feet.add(0, AlgebraCondemnedEntity.HEIGHT / 2D, 0),
                AlgebraCondemnedEntity.WIDTH, AlgebraCondemnedEntity.HEIGHT, AlgebraCondemnedEntity.WIDTH).deflate(1.e-6);
        if (box.minY < level.getMinBuildHeight() || box.maxY > level.getMaxBuildHeight()
                || !level.getWorldBorder().isWithinBounds(box)
                || !level.hasChunksAt(BlockPos.containing(box.minX - 1, box.minY - 1, box.minZ - 1),
                        BlockPos.containing(box.maxX + 1, box.maxY + 1, box.maxZ + 1))) return false;
        Set<BlockPos> ownCells = new HashSet<>();
        for (var part : ZAltarBlock.Part.values()) ownCells.add(ZAltarBlock.cell(root, facing, part));
        // Native collision iterator also catches fences/large shapes extending in from neighboring cells.
        var collisions = new BlockCollisions<Boolean>(level, null, box, false, (pos, shape) -> !ownCells.contains(pos));
        while (collisions.hasNext()) if (collisions.next()) return false;
        return true;
    }
    public static void begin(ServerLevel level, BlockPos clicked, BlockState state, ServerPlayer player) {
        if (!state.is(ModBlocks.Z_ALTAR.get()) || player.isSpectator() || !player.isAlive() || player.level() != level) return;
        BlockPos root = ZAltarBlock.anchor(clicked, state);
        Direction facing = state.getValue(ZAltarBlock.FACING);
        Vec3 center = spawnPosition(root, facing).add(0, 1, 0);
        if (!level.getEntitiesOfClass(ZAltarRitualEntity.class, AABB.ofSize(center, 1, 1, 1),
                ritual -> ritual.matches(root, facing) && !ritual.isRemoved()).isEmpty()) return;
        String failure = !allowedDimension(level) ? "nether_only" : level.getDifficulty() == Difficulty.PEACEFUL ? "peaceful"
                : !complete(level, root, facing) ? "incomplete" : !hasSpace(level, root, facing) ? "blocked" : null;
        if (failure != null) { message(player, failure); return; }
        for (var part : ZAltarBlock.Part.values()) if (!level.mayInteract(player, ZAltarBlock.cell(root, facing, part))) {
            message(player, "failed"); return;
        }
        var ritual = ZAltarRitualEntity.begin(level, root, facing, player.getUUID());
        if (!level.addFreshEntity(ritual)) { ritual.discard(); message(player, "failed"); }
    }

    public static boolean finish(ServerLevel level, BlockPos root, Direction facing, ServerPlayer player) {
        if (!allowedDimension(level) || level.getDifficulty() == Difficulty.PEACEFUL
                || !complete(level, root, facing) || !hasSpace(level, root, facing)) return false;
        BlockPos[] positions = new BlockPos[4];
        BlockState[] previous = new BlockState[4];
        var parts = ZAltarBlock.Part.values();
        for (int i = 0; i < parts.length; i++) {
            positions[i] = ZAltarBlock.cell(root, facing, parts[i]);
            previous[i] = level.getBlockState(positions[i]);
            // This is ritual consumption, not tool harvesting; protection mods still get a veto for every cell.
            if (!level.mayInteract(player, positions[i]) || NeoForge.EVENT_BUS.post(
                    new BlockEvent.BreakEvent(level, positions[i], previous[i], player)).isCanceled()) return false;
        }
        if (!complete(level, root, facing) || !hasSpace(level, root, facing)) return false;
        Vec3 feet = spawnPosition(root, facing);
        var boss = ModEntities.ALGEBRA_CONDEMNED.get().create(level);
        if (boss == null) return false;
        float yaw = (float)Math.toDegrees(Math.atan2(player.getZ() - feet.z, player.getX() - feet.x)) - 90;
        boss.moveTo(feet.x, feet.y, feet.z, yaw, 0);
        boss.yHeadRot = boss.yBodyRot = yaw;
        EventHooks.finalizeMobSpawn(boss, level, level.getCurrentDifficultyAt(boss.blockPosition()), MobSpawnType.TRIGGERED, null);
        if (boss.isSpawnCancelled() || boss.isRemoved() || !complete(level, root, facing) || !hasSpace(level, root, facing)
                || !level.addFreshEntity(boss)) { boss.discard(); return false; }
        // Join hooks can replace/remove altar cells. Do not consume their replacement or leave a free Boss.
        if (boss.isRemoved() || !complete(level, root, facing) || !hasSpace(level, root, facing)) { boss.discard(); return false; }
        int quiet = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS;
        for (int i = 0; i < positions.length; i++) {
            if (!level.setBlock(positions[i], Blocks.AIR.defaultBlockState(), quiet)) {
                for (int j = 0; j < i; j++) if (level.getBlockState(positions[j]).isAir()) level.setBlock(positions[j], previous[j], quiet);
                publishNeighbors(level, positions);
                boss.discard();
                return false;
            }
        }
        publishNeighbors(level, positions);
        ScaffoldWitness.onSummoned(level, root, boss);
        Vec3 center = feet.add(0, 1, 0);
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, previous[0]), center.x, center.y, center.z,
                60, .75, .8, .35, .06);
        level.playSound(null, center.x, center.y, center.z, SoundEvents.STONE_BREAK, SoundSource.BLOCKS, .9F, .8F);
        return true;
    }
    private static void publishNeighbors(ServerLevel level, BlockPos[] positions) {
        for (BlockPos pos : positions) {
            level.getBlockState(pos).updateNeighbourShapes(level, pos, Block.UPDATE_ALL);
            level.updateNeighborsAt(pos, ModBlocks.Z_ALTAR.get());
        }
    }
    public static void message(ServerPlayer player, String key) {
        player.displayClientMessage(Component.translatable("message.mathmaster.z_altar." + key), true);
    }
}
