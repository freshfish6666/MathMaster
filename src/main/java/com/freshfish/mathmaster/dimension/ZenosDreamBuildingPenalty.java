package com.freshfish.mathmaster.dimension;

import com.freshfish.mathmaster.MathMaster;
import com.freshfish.mathmaster.pollution.DigitalPollutionManager;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.context.UseOnContext;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.BlockEvent;

/** Commit once after a real player operation completes, including final cancellation/rollback. */
@EventBusSubscriber(modid=MathMaster.MODID)
public final class ZenosDreamBuildingPenalty {
    public static final int COST=5;
    private static final ThreadLocal<Scope> CURRENT=new ThreadLocal<>();
    private ZenosDreamBuildingPenalty() {}
    public static boolean breaking(ServerPlayer player,Supplier<Boolean> operation) {
        if(!ZenosDreamEncounter.eligible(player))return operation.get();
        var previous=CURRENT.get();var scope=new Scope(player,false);CURRENT.set(scope);
        try {
            boolean result=operation.get();
            if(result&&scope.removed)charge(scope);
            return result;
        } finally {restore(previous);}
    }
    public static void removed(boolean success) {
        var scope=CURRENT.get();if(scope!=null&&!scope.placing&&success)scope.removed=true;
    }
    public static InteractionResult placing(UseOnContext context,Supplier<InteractionResult> operation) {
        if(!(context.getPlayer() instanceof ServerPlayer player)||!ZenosDreamEncounter.eligible(player)
                ||!(context.getItemInHand().getItem() instanceof BlockItem))return operation.get();
        var previous=CURRENT.get();var scope=new Scope(player,true);CURRENT.set(scope);
        try {
            var result=operation.get();
            if(result.consumesAction()&&scope.events.stream().anyMatch(e->!e.isCanceled()))charge(scope);
            return result;
        } finally {restore(previous);}
    }
    @SubscribeEvent(priority=EventPriority.HIGHEST,receiveCanceled=true)
    public static void placed(BlockEvent.EntityPlaceEvent event) {
        var scope=CURRENT.get();
        if(scope!=null&&scope.placing&&event.getEntity()==scope.player)scope.events.add(event);
    }
    private static void charge(Scope scope) {
        if(!ZenosDreamEncounter.eligible(scope.player))return;
        // Chat is sent before pollution can cause death. Existing shields and confirmed-death rules remain authoritative.
        scope.player.sendSystemMessage(Component.translatable(scope.placing
                ?"message.mathmaster.zenos_dream.build_place":"message.mathmaster.zenos_dream.build_break",COST));
        DigitalPollutionManager.add(scope.player,COST);
    }
    private static void restore(Scope previous) {if(previous==null)CURRENT.remove();else CURRENT.set(previous);}
    private static final class Scope {
        final ServerPlayer player;final boolean placing;boolean removed;
        final List<BlockEvent.EntityPlaceEvent> events=new ArrayList<>();
        Scope(ServerPlayer player,boolean placing){this.player=player;this.placing=placing;}
    }
}
