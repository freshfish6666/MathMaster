package com.freshfish.mathmaster.command;

import com.freshfish.mathmaster.MathMaster;
import com.freshfish.mathmaster.dimension.ZenosDream;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import com.mojang.brigadier.exceptions.CommandSyntaxException;

/** Temporary test commands; the dimension lifecycle remains usable when these are removed. */
@EventBusSubscriber(modid = MathMaster.MODID)
public final class ZenosDreamCommand {
    private ZenosDreamCommand() {}
    @SubscribeEvent public static void register(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("zenodream").requires(source -> source.hasPermission(2))
                .then(Commands.literal("enter").executes(context -> run(context.getSource(), true)))
                .then(Commands.literal("leave").executes(context -> run(context.getSource(), false)))
                .then(Commands.literal("reset").executes(context -> {
                    boolean success=com.freshfish.mathmaster.dimension.ZenosDreamReset.reset(context.getSource().getServer());
                    if(success)context.getSource().sendSuccess(()->Component.translatable("commands.mathmaster.zenos_dream.reset"),true);
                    else context.getSource().sendFailure(Component.translatable("commands.mathmaster.zenos_dream.reset_failed"));
                    return success?1:0;
                })));
    }
    private static int run(CommandSourceStack source, boolean enter) throws CommandSyntaxException {
        var player = source.getPlayerOrException();
        boolean success = enter ? ZenosDream.enter(player) : ZenosDream.leave(player);
        if (success) source.sendSuccess(() -> Component.translatable(enter ? "commands.mathmaster.zenos_dream.entered" : "commands.mathmaster.zenos_dream.left"), false);
        else source.sendFailure(Component.translatable("commands.mathmaster.zenos_dream.failed"));
        return success ? 1 : 0;
    }
}
