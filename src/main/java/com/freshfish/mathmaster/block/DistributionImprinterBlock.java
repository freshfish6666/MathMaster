package com.freshfish.mathmaster.block;

import com.freshfish.mathmaster.menu.DistributionImprinterMenu;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

public final class DistributionImprinterBlock extends Block {
    public static final MapCodec<DistributionImprinterBlock> CODEC = simpleCodec(DistributionImprinterBlock::new);

    public DistributionImprinterBlock(Properties properties) {
        super(properties);
    }

    @Override
    public MapCodec<DistributionImprinterBlock> codec() {
        return CODEC;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (player instanceof ServerPlayer server) {
            server.openMenu(new SimpleMenuProvider(
                    (id, inventory, viewer) -> new DistributionImprinterMenu(id, inventory, ContainerLevelAccess.create(level, pos)),
                    Component.translatable(getDescriptionId())));
        }
        return InteractionResult.sidedSuccess(level.isClientSide());
    }
}
