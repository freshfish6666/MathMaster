package com.freshfish.mathmaster.mixin;

import com.freshfish.mathmaster.block.HarmonicJukebox;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.JukeboxBlock;
import net.minecraft.world.level.block.entity.JukeboxBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(JukeboxBlock.class)
abstract class HarmonicJukeboxBlockMixin {
    @Inject(method = "useItemOn", at = @At("HEAD"), cancellable = true)
    private void mathmaster$insertEchoShard(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                           Player player, InteractionHand hand, BlockHitResult hit,
                                           CallbackInfoReturnable<ItemInteractionResult> callback) {
        if (!HarmonicJukebox.isInput(stack) || state.getValue(JukeboxBlock.HAS_RECORD)
                || !(level.getBlockEntity(pos) instanceof JukeboxBlockEntity jukebox) || !jukebox.getTheItem().isEmpty())
            return;
        if (HarmonicJukebox.start(level, jukebox, stack, player))
            callback.setReturnValue(ItemInteractionResult.sidedSuccess(level.isClientSide));
    }

    @Inject(method = "useWithoutItem", at = @At("HEAD"), cancellable = true)
    private void mathmaster$keepInputWhilePlaying(BlockState state, Level level, BlockPos pos, Player player,
                                                  BlockHitResult hit, CallbackInfoReturnable<InteractionResult> callback) {
        if (state.getValue(JukeboxBlock.HAS_RECORD) && level.getBlockEntity(pos) instanceof JukeboxBlockEntity jukebox
                && HarmonicJukebox.isInput(jukebox.getTheItem()) && jukebox.getSongPlayer().isPlaying())
            callback.setReturnValue(InteractionResult.CONSUME);
    }
}
