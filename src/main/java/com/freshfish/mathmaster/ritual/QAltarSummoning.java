package com.freshfish.mathmaster.ritual;

import com.freshfish.mathmaster.block.QAltarBlock;
import com.freshfish.mathmaster.block.QAltarBlock.Part;
import com.freshfish.mathmaster.entity.QAltarRitualEntity;
import com.freshfish.mathmaster.entity.SteveEntity;
import com.freshfish.mathmaster.init.ModBlocks;
import com.freshfish.mathmaster.init.ModEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.Shapes;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.neoforge.event.level.BlockEvent;

/** One sculpture, one ritual. Keep the space occupied until the visible shell has shattered. */
public final class QAltarSummoning {
    private static final Part[] PARTS = Part.values();
    private static final int QUIET = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS;

    private QAltarSummoning() {}

    public static Vec3 center(BlockPos root, Direction facing) {
        return Vec3.atBottomCenterOf(root).relative(facing.getCounterClockWise(), .5);
    }

    private static BlockState state(Direction facing, Part part, boolean active) {
        return ModBlocks.Q_ALTAR.get().defaultBlockState().setValue(QAltarBlock.FACING, facing)
                .setValue(QAltarBlock.PART, part).setValue(QAltarBlock.SUMMONING, active);
    }

    public static boolean complete(ServerLevel level, BlockPos root, Direction facing, boolean active) {
        for (Part part : PARTS) {
            BlockPos pos = QAltarBlock.cell(root, facing, part);
            if (!level.hasChunkAt(pos) || level.getBlockState(pos) != state(facing, part, active)) return false;
        }
        return true;
    }

    public static boolean running(ServerLevel level, BlockPos root, Direction facing) {
        return !level.getEntitiesOfClass(QAltarRitualEntity.class, AABB.ofSize(center(root, facing), 1, 1, 1),
                ritual -> ritual.matches(root, facing)).isEmpty();
    }

    public static void summon(ServerLevel level, BlockPos clicked, BlockState clickedState, ServerPlayer player) {
        if (player.isSpectator() || !player.isAlive() || player.level() != level) return;
        BlockPos root = QAltarBlock.anchor(clicked, clickedState);
        Direction facing = clickedState.getValue(QAltarBlock.FACING);
        if (!SteveEntity.isInForest(level, BlockPos.containing(center(root, facing)))
                || !SteveEntity.isInForest(level, player.blockPosition())) {
            message(player, "forest_only");
            return;
        }
        if (level.getDifficulty() == Difficulty.PEACEFUL) { message(player, "peaceful"); return; }
        if (clickedState.getValue(QAltarBlock.SUMMONING) || running(level, root, facing)) {
            message(player, "active");
            return;
        }
        if (!complete(level, root, facing, false)) { message(player, "incomplete"); return; }
        for (Part part : PARTS) {
            if (!level.mayInteract(player, QAltarBlock.cell(root, facing, part))) { message(player, "failed"); return; }
        }

        var bounds = ModEntities.STEVE.get().getDimensions().makeBoundingBox(center(root, facing).add(0, .32, 0));
        if (!level.isUnobstructed(null, Shapes.create(bounds))) { message(player, "blocked"); return; }
        var ritual = QAltarRitualEntity.begin(level, root, facing, player);
        for (Part part : PARTS) {
            BlockPos pos = QAltarBlock.cell(root, facing, part);
            if (!level.setBlock(pos, state(facing, part, true), QUIET)) {
                restore(level, root, facing);
                message(player, "failed");
                return;
            }
            level.scheduleTick(pos, ModBlocks.Q_ALTAR.get(), 20);
        }
        if (!level.addFreshEntity(ritual) || ritual.isRemoved()) {
            ritual.discard();
            restore(level, root, facing);
            message(player, "failed");
        }
    }

    public static void restore(ServerLevel level, BlockPos root, Direction facing) {
        for (Part part : PARTS) {
            BlockPos pos = QAltarBlock.cell(root, facing, part);
            if (level.hasChunkAt(pos) && level.getBlockState(pos) == state(facing, part, true)) {
                level.setBlock(pos, state(facing, part, false), QUIET);
            }
        }
    }

    public static boolean finish(ServerLevel level, BlockPos root, Direction facing, ServerPlayer player) {
        Vec3 feet = center(root, facing).add(0, .32, 0);
        if (!SteveEntity.isInForest(level, BlockPos.containing(feet)) || !complete(level, root, facing, true)) return false;
        for (Part part : PARTS) {
            BlockPos pos = QAltarBlock.cell(root, facing, part);
            if (!level.mayInteract(player, pos) || NeoForge.EVENT_BUS.post(
                    new BlockEvent.BreakEvent(level, pos, level.getBlockState(pos), player)).isCanceled()) return false;
        }
        var boss = ModEntities.STEVE.get().create(level);
        if (boss == null) return false;
        float yaw = (float)Math.toDegrees(Math.atan2(player.getZ() - feet.z, player.getX() - feet.x)) - 90;
        boss.moveTo(feet.x, feet.y, feet.z, yaw, 12);
        boss.yHeadRot = boss.yBodyRot = yaw;
        EventHooks.finalizeMobSpawn(boss, level, level.getCurrentDifficultyAt(boss.blockPosition()), MobSpawnType.TRIGGERED, null);
        if (boss.isSpawnCancelled() || boss.isRemoved() || !complete(level, root, facing, true)) return false;

        // Clear without a neighbour cascade. Publish only the complete result, restoring our own cells on veto.
        int cleared = 0;
        boolean joined = false;
        try {
            for (Part part : PARTS) {
                BlockPos pos = QAltarBlock.cell(root, facing, part);
                if (level.getBlockState(pos) != state(facing, part, true)
                        || !level.setBlock(pos, Blocks.AIR.defaultBlockState(), QUIET)) return false;
                cleared++;
            }
            if (!level.noCollision(boss, boss.getBoundingBox()) || !level.isUnobstructed(boss)) return false;
            joined = level.addFreshEntity(boss) && !boss.isRemoved();
            return joined;
        } finally {
            if (!joined) {
                boss.discard();
                for (int i = 0; i < cleared; i++) {
                    BlockPos pos = QAltarBlock.cell(root, facing, PARTS[i]);
                    if (level.getBlockState(pos).isAir()) level.setBlock(pos, state(facing, PARTS[i], false), QUIET);
                }
            }
            for (Part part : PARTS) {
                BlockPos pos = QAltarBlock.cell(root, facing, part);
                level.getBlockState(pos).updateNeighbourShapes(level, pos, Block.UPDATE_ALL);
                level.updateNeighborsAt(pos, ModBlocks.Q_ALTAR.get());
            }
        }
    }

    public static void message(ServerPlayer player, String key) {
        player.displayClientMessage(Component.translatable("message.mathmaster.q_altar." + key), true);
    }
}
