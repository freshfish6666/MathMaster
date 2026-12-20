package com.freshfish.mathmaster.client;

/** Cosmetic tick-based motion with no knowledge of the hidden prime sequence. */
public final class PrimePistolMotion {
    public static final int COUNT_TICKS = 4, FIRE_TICKS = 7;
    private double countStart = Double.NEGATIVE_INFINITY, fireStart = Double.NEGATIVE_INFINITY;
    private double pressStart = Double.NEGATIVE_INFINITY;
    public record Frame(float pitch, float rise, float recoil, boolean flash) {}
    public void count(double tick) { countStart = tick; }
    public void fire(double tick) { fireStart = tick; }
    public void press(double tick) { pressStart = tick; }
    public void clear() { countStart = fireStart = pressStart = Double.NEGATIVE_INFINITY; }
    public boolean muzzle(double tick) { return tick>=fireStart && tick-fireStart<1; }
    public float camera(double tick) { return .6F * kick(tick-fireStart,4,false); }
    public Frame sample(double tick) {
        float count = pulse(tick - countStart, COUNT_TICKS), fire = kick(tick - fireStart, FIRE_TICKS,true);
        return new Frame(3 * count + 12 * fire + .35F*pulse(tick-pressStart,2), .018F * count + .018F * fire, .085F * fire,
                tick >= countStart && tick - countStart < COUNT_TICKS);
    }
    private static float kick(double elapsed,int duration,boolean rebound) {
        if(!Double.isFinite(elapsed)||elapsed<=0||elapsed>=duration)return 0;
        if(elapsed<=1)return (float)(1-Math.pow(1-elapsed,3));
        double end=rebound?duration-1:duration;
        if(elapsed<end)return (float)Math.pow(1-(elapsed-1)/(end-1),2);
        return rebound?(float)(-.04*Math.sin(Math.PI*(elapsed-end))):0;
    }
    private static float pulse(double elapsed, int duration) {
        if (elapsed <= 0 || elapsed >= duration || !Double.isFinite(elapsed)) return 0;
        // Fast rise, gentle return; successive actions restart instead of accumulating motion.
        return (float)Math.sin(Math.PI * Math.sqrt(elapsed / duration));
    }
}
