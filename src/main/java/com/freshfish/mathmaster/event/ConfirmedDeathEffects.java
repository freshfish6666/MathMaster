package com.freshfish.mathmaster.event;

import com.freshfish.mathmaster.MathMaster;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

/** Death events are cancellable until every listener has returned, including later LOWEST listeners. */
@EventBusSubscriber(modid = MathMaster.MODID)
public final class ConfirmedDeathEffects {
    private static final Map<ServerLevel, Map<LivingEntity, Pending>> PENDING = new IdentityHashMap<>();
    private static final Map<LivingEntity, DeathAttempt> ATTEMPTS = new IdentityHashMap<>();

    private ConfirmedDeathEffects() {}

    /** Capture the actual synchronous event result; ServerPlayer.die does not set the mob DYING pose. */
    public static boolean hurtAndConfirm(LivingEntity victim, DamageSource source, float amount) {
        if (ATTEMPTS.containsKey(victim)) return false;
        var attempt = new DeathAttempt();
        ATTEMPTS.put(victim, attempt);
        try {
            victim.hurt(source, amount);
            return attempt.event != null && !attempt.event.isCanceled() && !victim.isAlive()
                    && (victim instanceof ServerPlayer || isConfirmed(victim));
        } finally {
            ATTEMPTS.remove(victim);
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST, receiveCanceled = true)
    public static void observe(LivingDeathEvent event) {
        var attempt = ATTEMPTS.get(event.getEntity());
        if (attempt != null) attempt.event = event;
    }

    public static void defer(LivingDeathEvent event, String effect, Runnable action) {
        queue(event, effect, action, false);
    }

    /** For effects that must finish before hurt() returns, but only after all death listeners have run. */
    public static void onMobDeath(LivingDeathEvent event, String effect, Runnable action) {
        queue(event, effect, action, true);
    }

    private static void queue(LivingDeathEvent event, String effect, Runnable action, boolean immediate) {
        if (!(event.getEntity().level() instanceof ServerLevel level) || isConfirmed(event.getEntity())) return;
        var deaths = PENDING.computeIfAbsent(level, ignored -> new LinkedHashMap<>());
        var pending = deaths.get(event.getEntity());
        if (pending == null || pending.event != event) {
            pending = new Pending(event);
            deaths.put(event.getEntity(), pending);
        }
        (immediate ? pending.immediate : pending.effects).putIfAbsent(effect, action);
    }

    public static void finishMobDeath(LivingEntity victim) {
        if (!(victim.level() instanceof ServerLevel level)) return;
        var deaths = PENDING.get(level);
        var pending = deaths == null ? null : deaths.get(victim);
        if (pending != null && !pending.event.isCanceled() && isConfirmed(victim)) pending.runImmediate();
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void tick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level)) return;
        // Remove before invoking actions: reentrant deaths form a new batch for the next tick.
        var deaths = PENDING.remove(level);
        if (deaths == null) return;
        deaths.forEach((victim, pending) -> {
            if (pending.event.isCanceled() || !isConfirmed(victim)) return;
            // Some modded mobs have a custom death path that never reaches LivingEntity.die.
            pending.runImmediate();
            pending.effects.values().forEach(Runnable::run);
        });
    }

    public static boolean isConfirmed(LivingEntity victim) {
        return !victim.isAlive() && (victim.getPose() == Pose.DYING
                || victim.getRemovalReason() == Entity.RemovalReason.KILLED);
    }

    @SubscribeEvent public static void unload(LevelEvent.Unload event) { PENDING.remove(event.getLevel()); }
    @SubscribeEvent public static void stop(ServerStoppedEvent event) { PENDING.clear(); }

    private static final class Pending {
        private final LivingDeathEvent event;
        private final Map<String, Runnable> immediate = new LinkedHashMap<>();
        private final Map<String, Runnable> effects = new LinkedHashMap<>();
        private Pending(LivingDeathEvent event) { this.event = event; }

        private void runImmediate() {
            if (immediate.isEmpty()) return;
            var actions = immediate.values().toArray(Runnable[]::new);
            immediate.clear(); // A linked death may synchronously re-enter die().
            for (var action : actions) action.run();
        }
    }

    private static final class DeathAttempt {
        private LivingDeathEvent event;
    }
}
