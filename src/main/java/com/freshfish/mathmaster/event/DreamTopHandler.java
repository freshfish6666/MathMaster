package com.freshfish.mathmaster.event;

import com.freshfish.mathmaster.MathMaster;
import com.freshfish.mathmaster.advancement.MathAdvancements;
import com.freshfish.mathmaster.dimension.ZenosDream;
import com.freshfish.mathmaster.init.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/** Intercept before vanilla bed use (including explosions); the top only enters, never exits. */
@EventBusSubscriber(modid=MathMaster.MODID)
public final class DreamTopHandler {
    private DreamTopHandler() {}
    @SubscribeEvent public static void useBed(PlayerInteractEvent.RightClickBlock event) {
        // Bed use normally consumes the main-hand attempt before vanilla reaches the offhand.
        if(!event.getItemStack().is(ModItems.DREAM_TOP.get())
                &&!(event.getHand()==net.minecraft.world.InteractionHand.MAIN_HAND
                &&event.getEntity().getOffhandItem().is(ModItems.DREAM_TOP.get())))return;
        var level=event.getLevel();var state=level.getBlockState(event.getPos());
        if(!(state.getBlock() instanceof BedBlock))return;
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.sidedSuccess(level.isClientSide));
        if(!(event.getEntity() instanceof ServerPlayer player)||!player.isAlive()||player.isSpectator())return;
        BlockPos head=state.getValue(BedBlock.PART)==BedPart.HEAD?event.getPos():event.getPos().relative(state.getValue(BedBlock.FACING));
        var other=level.getBlockState(head);
        var foot=level.getBlockState(head.relative(state.getValue(BedBlock.FACING).getOpposite()));
        if(other.getBlock()!=state.getBlock()||other.getValue(BedBlock.PART)!=BedPart.HEAD
                ||other.getValue(BedBlock.FACING)!=state.getValue(BedBlock.FACING)
                ||foot.getBlock()!=state.getBlock()||foot.getValue(BedBlock.PART)!=BedPart.FOOT
                ||foot.getValue(BedBlock.FACING)!=state.getValue(BedBlock.FACING)) {
            player.displayClientMessage(Component.translatable("message.mathmaster.dream_top.incomplete"),true);return;
        }
        if(other.getValue(BedBlock.OCCUPIED)) {
            player.displayClientMessage(Component.translatable("block.minecraft.bed.occupied"),true);return;
        }
        if (ZenosDream.isDream(level)) {
            player.displayClientMessage(Component.translatable("message.mathmaster.dream_top.inside"), true);
            MathAdvancements.award(player, "end/inception");
        } else if (ZenosDream.enter(player)) {
            MathAdvancements.award(player, "end/dream");
        } else {
            player.displayClientMessage(Component.translatable("commands.mathmaster.zenos_dream.failed"), true);
        }
    }
}
