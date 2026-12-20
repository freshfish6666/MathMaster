package com.freshfish.mathmaster.block;

import com.freshfish.mathmaster.menu.LuoshuMenu;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.BlockHitResult;

public final class LuoshuDevelopingTableBlock extends HorizontalDirectionalBlock {
    private static final MapCodec<LuoshuDevelopingTableBlock> CODEC = simpleCodec(LuoshuDevelopingTableBlock::new);

    public LuoshuDevelopingTableBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(FACING, Direction.NORTH));
    }

    @Override
    protected MapCodec<LuoshuDevelopingTableBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (player instanceof ServerPlayer server && !server.isSpectator()) {
            server.openMenu(new SimpleMenuProvider(
                    (id, inventory, viewer) -> new LuoshuMenu(id, inventory, ContainerLevelAccess.create(level, pos)),
                    Component.translatable(getDescriptionId())));
        }
        return InteractionResult.sidedSuccess(level.isClientSide());
    }
}
