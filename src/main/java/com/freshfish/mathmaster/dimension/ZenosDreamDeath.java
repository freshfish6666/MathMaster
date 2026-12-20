package com.freshfish.mathmaster.dimension;

import com.freshfish.mathmaster.MathMaster;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;

/** Effective keepInventory is scoped to one native death/clone, never written to world gamerules. */
@EventBusSubscriber(modid = MathMaster.MODID)
public final class ZenosDreamDeath {
    private static final String RETAIN = "mathmaster_zenos_dream_death_keeps_inventory";
    private static final ThreadLocal<Scope> CURRENT = new ThreadLocal<>();
    private ZenosDreamDeath() {}

    public static boolean keeping() { var scope = CURRENT.get(); return scope != null && scope.keep; }
    public static void die(ServerPlayer player, Runnable nativeDeath) {
        var previous = CURRENT.get();
        var scope = new Scope(player, ZenosDream.isDream(player.level()) || pending(player));
        CURRENT.set(scope);
        try {
            nativeDeath.run();
            // The event is finally resolved now; cancellation without health restoration is not a confirmed death.
            if (scope.keep && scope.event != null && !scope.event.isCanceled() && !player.isAlive())
                player.getPersistentData().putBoolean(RETAIN, true);
        } finally { restore(previous); }
    }
    public static void cloneFrom(ServerPlayer oldPlayer, ServerPlayer newPlayer, Runnable nativeClone) {
        var previous = CURRENT.get();
        CURRENT.set(new Scope(oldPlayer, pending(oldPlayer)));
        try {
            nativeClone.run();
            oldPlayer.getPersistentData().remove(RETAIN);
            newPlayer.getPersistentData().remove(RETAIN);
        } finally { restore(previous); }
    }
    public static boolean pending(ServerPlayer player) { return player.getPersistentData().getBoolean(RETAIN); }
    private static void restore(Scope previous) { if (previous == null) CURRENT.remove(); else CURRENT.set(previous); }
    @SubscribeEvent(priority = EventPriority.HIGHEST, receiveCanceled = true)
    public static void observe(LivingDeathEvent event) {
        var scope = CURRENT.get();
        if (scope != null && scope.player == event.getEntity()) scope.event = event;
    }
    private static final class Scope {
        final ServerPlayer player;
        final boolean keep;
        LivingDeathEvent event;
        Scope(ServerPlayer player, boolean keep) { this.player = player; this.keep = keep; }
    }
}
