package com.freshfish.mathmaster.item;

/** Hidden, runtime-only cumulative counter. It has no client synchronization or timeout. */
public final class PrimePistolSequence {
    public static final int COUNT_INTERVAL = 8;
    private int count;
    private int nextPrime = 2;
    private long lastCount = Long.MIN_VALUE;

    public int count() { return count; }
    public boolean ready() { return count == nextPrime; }
    public boolean canCount(long tick, int interval) {
        return !ready() && (lastCount == Long.MIN_VALUE || tick - lastCount >= interval);
    }
    public boolean count(long tick, int interval) {
        if (!canCount(tick, interval)) { reset(); return false; }
        count++;
        lastCount = tick;
        return true;
    }
    public boolean fire() {
        if (!ready()) { reset(); return false; }
        nextPrime = nextPrimeAfter(nextPrime);
        return true;
    }
    public void reset() {
        count = 0;
        nextPrime = 2;
        // A failed input does not remove the interval since the last successful count.
    }
    public static int nextPrimeAfter(int value) {
        for (int n = value + 1; ; n++) {
            boolean prime = n >= 2;
            for (int d = 2; prime && d <= n / d; d++) if (n % d == 0) prime = false;
            if (prime) return n;
        }
    }
    public static double uncappedDamage(int effectiveIq, int count) {
        // cbrt(n)^2 is n^(2/3); integer cube roots keep exact cap boundaries stable.
        double cubeRoot = Math.cbrt(Math.max(0, count));
        return Math.max(0, effectiveIq) / 10.0 + 2 * cubeRoot * cubeRoot;
    }
}
