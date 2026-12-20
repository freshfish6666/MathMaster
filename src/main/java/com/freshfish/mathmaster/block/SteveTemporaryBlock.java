package com.freshfish.mathmaster.block;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.material.PushReaction;

/** No item form or loot. Expiry belongs to the chunk even after Steve leaves. */
public abstract class SteveTemporaryBlock extends Block {
    private SteveTemporaryBlock(Block source) {
        super(Properties.ofFullCopy(source).noLootTable().pushReaction(PushReaction.BLOCK));
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState old, boolean moving) {
        if (level instanceof ServerLevel server && !old.is(this)) {
            server.scheduleTick(pos, this, 120);
        }
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (level.getBlockState(pos).is(this)) level.removeBlock(pos, false);
    }

    public static final class Cover extends SteveTemporaryBlock {
        public static final IntegerProperty SHADE = IntegerProperty.create("shade", 0, 2);

        public Cover() {
            super(Blocks.CHERRY_PLANKS);
        }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
            builder.add(SHADE);
        }
    }

    public static final class Cobweb extends SteveTemporaryBlock {
        public Cobweb() {
            super(Blocks.COBWEB);
        }

        @Override
        protected void entityInside(BlockState state, Level level, BlockPos pos, Entity entity) {
            Blocks.COBWEB.defaultBlockState().entityInside(level, pos, entity);
        }

        @Override
        protected float getDestroyProgress(BlockState state, Player player, BlockGetter level, BlockPos pos) {
            // Sword and shears tool rules refer to the vanilla web by exact block ID.
            return Blocks.COBWEB.defaultBlockState().getDestroyProgress(player, level, pos);
        }
    }
}
