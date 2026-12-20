package com.freshfish.mathmaster.pollution;

import com.freshfish.mathmaster.init.ModItems;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.common.util.INBTSerializable;

/** Per-player game time. Neither a new stack nor sleeping through the night resets a drink. */
public final class PurifyingDrinks implements INBTSerializable<CompoundTag> {
    public static final int SHARED_SECONDS = 60;
    public static final int TEA_SECONDS = 30;
    public static final int PULSE_SECONDS = 3;
    public static final int TEA_INSTANT = 5;
    private static final int TEA_TICKS = TEA_SECONDS * 20;
    private static final int PULSE_TICKS = PULSE_SECONDS * 20;
    private long sharedReadyAt;
    private long teaReadyAt;
    private long nextPulseAt;

    public void milkOrHoney(ServerPlayer player, int points) {
        long now = player.level().getGameTime();
        if (now >= sharedReadyAt && DigitalPollutionManager.reduceAndCount(player, points) > 0) {
            sharedReadyAt = now + SHARED_SECONDS * 20;
        }
    }

    public boolean canDrinkTea(ServerPlayer player) {
        return player.level().getGameTime() >= teaReadyAt;
    }

    public boolean drinkTea(ServerPlayer player) {
        if (!canDrinkTea(player) || !player.isAlive()) return false;
        long now = player.level().getGameTime();
        teaReadyAt = now + TEA_TICKS;
        nextPulseAt = now + PULSE_TICKS;
        player.getCooldowns().addCooldown(ModItems.FAIRY_VALLEY_TEA.get(), TEA_TICKS);
        DigitalPollutionManager.reduce(player, TEA_INSTANT);
        return true;
    }

    public void tick(ServerPlayer player) {
        if (nextPulseAt == 0) return;
        long now = player.level().getGameTime();
        if (now < nextPulseAt) return;
        // Keep the original cadence across logins. Missed beats are not paid out on return.
        long late = (now - nextPulseAt) % PULSE_TICKS;
        if (now <= teaReadyAt && late == 0) DigitalPollutionManager.reduce(player, 1);
        nextPulseAt = now >= teaReadyAt ? 0 : now + (PULSE_TICKS - late);
    }

    public void restoreCooldown(ServerPlayer player, boolean died) {
        if (died) nextPulseAt = 0;
        int remaining = Math.clamp(teaReadyAt - player.level().getGameTime(), 0, TEA_TICKS);
        if (remaining > 0) player.getCooldowns().addCooldown(ModItems.FAIRY_VALLEY_TEA.get(), remaining);
    }

    @Override
    public CompoundTag serializeNBT(HolderLookup.Provider provider) {
        var tag = new CompoundTag();
        tag.putLong("shared_ready_at", sharedReadyAt);
        tag.putLong("tea_ready_at", teaReadyAt);
        tag.putLong("next_pulse_at", nextPulseAt);
        return tag;
    }

    @Override
    public void deserializeNBT(HolderLookup.Provider provider, CompoundTag tag) {
        sharedReadyAt = tag.getLong("shared_ready_at");
        teaReadyAt = tag.getLong("tea_ready_at");
        nextPulseAt = tag.getLong("next_pulse_at");
    }
}
