package com.freshfish.mathmaster.pollution;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.neoforged.neoforge.common.util.INBTSerializable;

public final class DigitalPollutionData implements INBTSerializable<CompoundTag> {
    public static final int MAX_VALUE = 100;
    public static final int EMPOWERED_MAX_VALUE = 150;
    public static final int CRITICAL_REMAINING = 5;

    public static final int OVERWORLD_REDUCTION_INTERVAL_TICKS = 20 * 60;
    public static final int OVERWORLD_REDUCTION_AMOUNT = 1;
    public static final int SLEEP_REDUCTION_AMOUNT = 10;
    // Three full intervals give exactly 20 points, including the fractional thirds.
    private static final int DIGITAL_SLEEP_CYCLE = 3 * OVERWORLD_REDUCTION_INTERVAL_TICKS;
    public static final int MOB_DECAY_INTERVAL_TICKS = 20 * 60;

    private int value;
    private int overworldTicks;
    private long digitalSleepDay = Long.MIN_VALUE;
    private int digitalSleepTicks;
    private double effectProgress;
    private int identityShields;
    private int identityShieldTicks;
    private int mobDecayTicks;
    private int mobDecayStage;
    // Runtime-only retry guard; existing NBT and attachment encoding remain unchanged.
    private long nextDeathAttemptTick = Long.MIN_VALUE;
    private boolean deathAttemptInProgress;

    public static int highThreshold(int capacity) {
        return capacity == EMPOWERED_MAX_VALUE ? 130 : 81;
    }

    public boolean beginDeathAttempt(long gameTime) {
        if (deathAttemptInProgress || gameTime < nextDeathAttemptTick) return false;
        deathAttemptInProgress = true;
        nextDeathAttemptTick = gameTime + 20;
        return true;
    }

    public void endDeathAttempt() { deathAttemptInProgress = false; }

    public int getValue() {
        return value;
    }

    public void add(int amount) {
        add(amount, MAX_VALUE);
    }

    void add(int amount, int capacity) {
        if (amount > 0) {
            if (value < capacity) nextDeathAttemptTick = Long.MIN_VALUE;
            value = (int) Math.min(capacity, (long) value + amount);
            resetMobDecay();
        }
    }

    public void reduce(int amount) {
        reduce(amount, 0);
    }

    public void reduce(int amount, int minimum) {
        if (amount <= 0) {
            return;
        }
        int previous = value;
        value = Math.max(Math.max(0, minimum), value - amount);
        if (value < previous) nextDeathAttemptTick = Long.MIN_VALUE;
        if (value == 0) {
            overworldTicks = 0;
            digitalSleepTicks = 0;
            resetMobDecay();
        }
    }

    public void reset() {
        value = 0;
        overworldTicks = 0;
        digitalSleepTicks = 0;
        effectProgress = 0.0D;
        identityShields = 0;
        identityShieldTicks = 0;
        nextDeathAttemptTick = Long.MIN_VALUE;
        deathAttemptInProgress = false;
        resetMobDecay();
    }

    public boolean tickPollutionEffect(double intervalTicks) {
        if (intervalTicks <= 0) {
            return false;
        }
        effectProgress += 1.0D / intervalTicks;
        if (effectProgress < 1.0D) {
            return false;
        }
        effectProgress -= 1.0D;
        return true;
    }

    public void resetPollutionEffectProgress() {
        effectProgress = 0.0D;
    }

    public void tickNonPlayerDecay(boolean blockedByPollutionEffect) {
        if (blockedByPollutionEffect) {
            resetMobDecay();
            return;
        }
        if (value <= 0) {
            resetMobDecay();
            return;
        }

        mobDecayTicks++;
        if (mobDecayTicks < MOB_DECAY_INTERVAL_TICKS) {
            return;
        }

        mobDecayTicks = 0;
        mobDecayStage = Math.min(MAX_VALUE, mobDecayStage + 1);
        reduce(mobDecayStage);
    }

    public void resetMobDecay() {
        mobDecayTicks = 0;
        mobDecayStage = 0;
    }

    public void tickInOverworld(int minimum) {
        advanceOverworldTime(1L, minimum, OVERWORLD_REDUCTION_AMOUNT);
    }

    public void advanceSleepTime(long ticks, int minimum) {
        // Sleep skips world time; its faster purification must not change awake decay.
        advanceOverworldTime(ticks, minimum, SLEEP_REDUCTION_AMOUNT);
    }

    public void advanceDigitalSleepTime(long day, long ticks, int minimum) {
        // DerivedLevelData ignores setDayTime, so another sleep can finish on the same night.
        if (ticks <= 0 || value <= minimum || digitalSleepDay == day) return;
        digitalSleepDay = day;
        long elapsed = digitalSleepTicks + Math.min(ticks, Integer.MAX_VALUE);
        int reduction = digitalSleepPoints(elapsed) - digitalSleepPoints(digitalSleepTicks);
        digitalSleepTicks = (int) (elapsed % DIGITAL_SLEEP_CYCLE);
        reduce(reduction, minimum);
    }

    private static int digitalSleepPoints(long ticks) {
        long intervals = ticks / OVERWORLD_REDUCTION_INTERVAL_TICKS;
        return (int) (intervals * SLEEP_REDUCTION_AMOUNT * 2 / 3);
    }

    private void advanceOverworldTime(long ticks, int minimum, int reductionAmount) {
        if (ticks <= 0L) {
            return;
        }
        if (value <= 0) {
            overworldTicks = 0;
            return;
        }

        long accumulatedTicks = overworldTicks + ticks;
        int completedIntervals = (int) Math.min(
                accumulatedTicks / OVERWORLD_REDUCTION_INTERVAL_TICKS,
                Integer.MAX_VALUE
        );
        overworldTicks = (int) (accumulatedTicks % OVERWORLD_REDUCTION_INTERVAL_TICKS);
        if (completedIntervals > 0) {
            long reduction = (long) completedIntervals * reductionAmount;
            reduce((int) Math.min(reduction, Integer.MAX_VALUE), minimum);
        }
    }

    public void tickAdditiveIdentity(int level) {
        if (level <= 0) {
            identityShields = 0;
            identityShieldTicks = 0;
            return;
        }
        value = Math.max(1, value);
        int maximumShields = (level + 1) / 2;
        identityShields = Math.min(identityShields, maximumShields);
        if (identityShields >= maximumShields) {
            identityShieldTicks = 0;
            return;
        }
        identityShieldTicks++;
        int interval = (6 - level) * 20 * 60;
        if (identityShieldTicks >= interval) {
            identityShieldTicks = 0;
            identityShields++;
        }
    }

    public boolean consumeIdentityShield(int level) {
        if (level <= 0 || identityShields <= 0) {
            return false;
        }
        identityShields = Math.min(identityShields, (level + 1) / 2) - 1;
        identityShieldTicks = 0;
        return true;
    }

    public int getIdentityShields() {
        return identityShields;
    }

    @Override
    public CompoundTag serializeNBT(HolderLookup.Provider provider) {
        CompoundTag tag = new CompoundTag();
        tag.putInt("value", value);
        tag.putInt("overworld_ticks", overworldTicks);
        if (digitalSleepDay != Long.MIN_VALUE) tag.putLong("digital_sleep_day", digitalSleepDay);
        if (digitalSleepTicks != 0) tag.putInt("digital_sleep_ticks", digitalSleepTicks);
        tag.putDouble("effect_progress", effectProgress);
        tag.putInt("identity_shields", identityShields);
        tag.putInt("identity_shield_ticks", identityShieldTicks);
        tag.putInt("mob_decay_ticks", mobDecayTicks);
        tag.putInt("mob_decay_stage", mobDecayStage);
        return tag;
    }

    @Override
    public void deserializeNBT(HolderLookup.Provider provider, CompoundTag tag) {
        nextDeathAttemptTick = Long.MIN_VALUE;
        deathAttemptInProgress = false;
        value = Math.clamp(tag.getInt("value"), 0, EMPOWERED_MAX_VALUE);
        overworldTicks = Math.max(0, Math.min(
                OVERWORLD_REDUCTION_INTERVAL_TICKS - 1,
                tag.getInt("overworld_ticks")
        ));
        digitalSleepDay = tag.contains("digital_sleep_day") ? tag.getLong("digital_sleep_day") : Long.MIN_VALUE;
        digitalSleepTicks = Math.clamp(tag.getInt("digital_sleep_ticks"), 0, DIGITAL_SLEEP_CYCLE - 1);
        effectProgress = Math.max(0.0D, Math.min(0.999999D, tag.getDouble("effect_progress")));
        identityShields = Math.max(0, Math.min(3, tag.getInt("identity_shields")));
        identityShieldTicks = Math.max(0, tag.getInt("identity_shield_ticks"));
        mobDecayTicks = Math.max(0, Math.min(
                MOB_DECAY_INTERVAL_TICKS - 1,
                tag.getInt("mob_decay_ticks")
        ));
        mobDecayStage = Math.max(0, Math.min(MAX_VALUE, tag.getInt("mob_decay_stage")));
    }
}
