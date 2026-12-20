package com.freshfish.mathmaster.dimension;

import com.freshfish.mathmaster.MathMaster;
import com.freshfish.mathmaster.worldgen.CourtLayout;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.phys.shapes.CollisionContext;

public final class CourtRewards {
    private static final String MARKER = MathMaster.MODID + ":returning_court_reward";
    // Bit positions are persisted. Each pair of sites shares a chunk in all four rotations.
    private static final Reward SUN = new Reward(60, 58, table("sun"), table("sun_with_dial"));
    private static final Reward MOON = new Reward(80, 82, table("moon"), table("moon_with_dial"));
    private static final Reward[] REWARDS = {SUN, new Reward(70, 68, table("zenith"), null), MOON};
    public static final int ALL = (1 << REWARDS.length) - 1;

    private CourtRewards() {}

    private static ResourceKey<LootTable> table(String name) {
        return ResourceKey.create(Registries.LOOT_TABLE,
                ResourceLocation.fromNamespaceAndPath(MathMaster.MODID, "chests/returning_court/" + name));
    }

    static boolean chooseMoon(int placedMask, boolean followMoon) {
        boolean sunPlaced = (placedMask & 1) != 0;
        boolean moonPlaced = (placedMask & 4) != 0;
        return sunPlaced == moonPlaced ? followMoon : sunPlaced;
    }

    /** Return the updated per-court mask. Missing chunks and blocked sites remain pending. */
    public static int place(ServerLevel level, CourtLayout layout, int placedMask, boolean dialMoon) {
        Reward selected = dialMoon ? MOON : SUN;
        for (int i = 0; i < REWARDS.length; i++) {
            int bit = 1 << i;
            if ((placedMask & bit) != 0) continue;
            Reward reward = REWARDS[i];
            BlockPos main = layout.at(reward.x, 31, 86);
            BlockPos spare = layout.at(reward.spareX, 31, 86);
            if (!loaded(level, main) || !loaded(level, spare)) continue;

            // Opening a vanilla chest clears its loot table. Keep a marker to recover either
            // site if the chunk was saved before the court mask, without rerolling inventory.
            if (reward.exists(level, main) || reward.exists(level, spare)) {
                placedMask |= bit;
                continue;
            }
            var table = reward.table;
            if (reward == selected) {
                // Both chunks can predate the saved mask and even the saved camera lock.
                // A marked dial on the other side wins, including after it has been taken.
                Reward other = dialMoon ? SUN : MOON;
                var opposite = layout.at(other.x, 31, 86);
                var backup = layout.at(other.spareX, 31, 86);
                if (!loaded(level, opposite) || !loaded(level, backup)) continue;
                if (!matches(level, opposite, other.withDial) && !matches(level, backup, other.withDial)) {
                    table = reward.withDial;
                }
            }
            var registry = level.getServer().reloadableRegistries();
            if (registry.getLootTable(reward.table) == LootTable.EMPTY || registry.getLootTable(table) == LootTable.EMPTY) continue;
            Direction front = layout.rotation().rotate(Direction.SOUTH);
            if (placeAt(level, main, front, table) || placeAt(level, spare, front, table)) placedMask |= bit;
        }
        return placedMask;
    }

    private static boolean loaded(ServerLevel level, BlockPos pos) {
        return level.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4) != null;
    }

    private record Reward(int x, int spareX, ResourceKey<LootTable> table, ResourceKey<LootTable> withDial) {
        boolean exists(ServerLevel level, BlockPos pos) {
            return matches(level, pos, table) || (withDial != null && matches(level, pos, withDial));
        }
    }

    private static boolean matches(ServerLevel level, BlockPos pos, ResourceKey<LootTable> table) {
        return level.getBlockEntity(pos) instanceof ChestBlockEntity chest
                && (table.equals(chest.getLootTable())
                || table.location().toString().equals(chest.getPersistentData().getString(MARKER)));
    }

    private static boolean placeAt(ServerLevel level, BlockPos pos, Direction front, ResourceKey<LootTable> table) {
        BlockPos floor = pos.below();
        if (!level.isEmptyBlock(pos) || !level.isEmptyBlock(pos.above())
                || !level.getBlockState(floor).isFaceSturdy(level, floor, Direction.UP)) return false;
        for (Direction direction : Direction.Plane.HORIZONTAL) {
            BlockPos neighbor = pos.relative(direction);
            if (!loaded(level, neighbor) || level.getBlockState(neighbor).getBlock() instanceof ChestBlock) return false;
        }
        var state = Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, front);
        if (!level.isEmptyBlock(pos.relative(front)) || !level.isUnobstructed(state, pos, CollisionContext.empty())
                || !level.setBlockAndUpdate(pos, state)
                || !(level.getBlockEntity(pos) instanceof ChestBlockEntity chest)) return false;
        chest.setLootTable(table, level.random.nextLong());
        chest.getPersistentData().putString(MARKER, table.location().toString());
        chest.setChanged();
        return true;
    }
}
