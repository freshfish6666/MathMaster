package com.freshfish.mathmaster.event;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;

/** A single Better Combat server task, independent of tick number and of other players. */
public final class BetterCombatSwing {
    private static final ThreadLocal<BetterCombatSwing> CURRENT = new ThreadLocal<>();
    private final ServerPlayer player;
    private final int cursor;
    private boolean selected;
    private boolean charged;
    private boolean waveCommitted;
    private Entity primary;

    private BetterCombatSwing(ServerPlayer player, boolean offHand, int cursor) {
        this.player = player;
        this.cursor = cursor;
        selected = offHand; // Off-hand attacks cannot spend main-hand charges.
    }

    public static Runnable wrap(ServerPlayer player, boolean offHand, int cursor, int[] targets, Runnable task) {
        // Never resolve an entity from the packet. Only an attack accepted by BC can run our effects.
        int preferred = -1;
        for (int id : targets) if (id == cursor) {
            preferred = cursor;
            break;
        }
        var swing = new BetterCombatSwing(player, offHand, preferred);
        return () -> {
            var previous = CURRENT.get();
            CURRENT.set(swing);
            try {
                task.run();
            } finally {
                if (previous == null) CURRENT.remove();
                else CURRENT.set(previous);
            }
        };
    }

    public static void withTarget(Player attacker, Entity target, Runnable attack) {
        var swing = CURRENT.get();
        if (swing == null || swing.player != attacker) {
            HarmonicSwordAttack.withAttack(attacker, target, attack);
            return;
        }
        Entity previous = swing.primary;
        swing.primary = null;
        if (!swing.selected && (swing.cursor == -1 || swing.cursor == target.getId())
                && target instanceof LivingEntity && !(target instanceof ArmorStand)) {
            swing.selected = true;
            swing.primary = target;
        }
        try {
            HarmonicSwordAttack.withAttack(attacker, target, attack);
        } finally {
            swing.primary = previous;
        }
    }

    static boolean isPrimary(Player player, Entity target) {
        var swing = CURRENT.get();
        return swing == null || swing.player != player || swing.primary == target;
    }

    // A boat or stand can trigger the sword's wave but cannot supply a sample or combo.
    // With no cursor the first living target may still be sampled after the wave fired.
    static boolean canSwingSword(ServerPlayer player, Entity target) {
        var swing = CURRENT.get();
        return swing == null || swing.player != player || swing.primary == target
                || (!swing.selected && !swing.waveCommitted && (swing.cursor == -1 || swing.cursor == target.getId()));
    }

    static boolean claimWave(ServerPlayer player) {
        var swing = CURRENT.get();
        if (swing == null || swing.player != player) return true;
        if (swing.waveCommitted) return false;
        swing.waveCommitted = true;
        return true;
    }

    static boolean claimShieldCharge(ServerPlayer player) {
        var swing = CURRENT.get();
        if (swing == null || swing.player != player) return true;
        if (swing.charged) return false;
        swing.charged = true;
        return true;
    }
}
