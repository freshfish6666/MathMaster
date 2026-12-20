package com.freshfish.mathmaster.block;

import com.freshfish.mathmaster.pollution.PollutedEndStoneMovement;
import com.freshfish.mathmaster.pollution.PollutedEndStoneSpread;
import com.freshfish.mathmaster.pollution.DigitalPollutionManager;
import com.freshfish.mathmaster.intelligence.IntelligenceManager;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.PushReaction;

/** A real solid block: native digging, collision and suffocation remain authoritative. */
public final class DigitallyPollutedEndStoneBlock extends Block {
    public static final MapCodec<DigitallyPollutedEndStoneBlock> CODEC = simpleCodec(DigitallyPollutedEndStoneBlock::new);
    public static final BooleanProperty ACTIVE = BooleanProperty.create("active");
    public static final BooleanProperty TEMPORARY = BooleanProperty.create("temporary");

    public DigitallyPollutedEndStoneBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(ACTIVE, false).setValue(TEMPORARY, false));
    }

    @Override protected MapCodec<? extends Block> codec() { return CODEC; }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(ACTIVE, TEMPORARY);
    }

    public static boolean isOrdinary(BlockState state) {
        return state.getBlock() instanceof DigitallyPollutedEndStoneBlock && !state.getValue(TEMPORARY);
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (state.getValue(TEMPORARY)) level.removeBlock(pos, false);
    }

    @Override
    public PushReaction getPistonPushReaction(BlockState state) {
        return state.getValue(TEMPORARY) ? PushReaction.BLOCK : super.getPistonPushReaction(state);
    }

    @Override protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState previous, boolean piston) {
        super.onPlace(state, level, pos, previous, piston);
        if (isOrdinary(state) && !isOrdinary(previous) && level instanceof ServerLevel server) {
            PollutedEndStoneMovement.add(server, pos);
            PollutedEndStoneSpread.add(server, pos);
        }
    }

    @Override protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState replacement, boolean piston) {
        if (isOrdinary(state) && !isOrdinary(replacement) && level instanceof ServerLevel server) {
            PollutedEndStoneMovement.remove(server, pos);
            PollutedEndStoneSpread.remove(server, pos);
        }
        super.onRemove(state, level, pos, replacement, piston);
    }

    @Override public boolean onDestroyedByPlayer(BlockState state, Level level, BlockPos pos, Player player, boolean willHarvest, FluidState fluid) {
        boolean wasThisBlock = isOrdinary(state);
        boolean removed = super.onDestroyedByPlayer(state, level, pos, player, willHarvest, fluid);
        // Count successful removals, including empty-hand breaks; BreakEvent alone can still be canceled.
        if (removed && wasThisBlock && !level.getBlockState(pos).is(this)
                && level instanceof ServerLevel && player instanceof ServerPlayer serverPlayer
                && serverPlayer.isAlive() && !serverPlayer.isRemoved()
                && serverPlayer.gameMode.getGameModeForPlayer() == GameType.SURVIVAL
                && serverPlayer.getRandom().nextInt(200) < IntelligenceManager.getEffectiveIq(serverPlayer)) {
            DigitalPollutionManager.add(serverPlayer, 1);
        }
        return removed;
    }
}
