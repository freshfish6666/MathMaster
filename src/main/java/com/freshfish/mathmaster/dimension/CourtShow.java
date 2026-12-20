package com.freshfish.mathmaster.dimension;

/** Server milestones and the client/preview clock use game ticks, never frame counts. */
public final class CourtShow {
    public static final int CLOSE = 52;
    public static final int RELEASE = 130;
    public static final int BUILD = 190;
    /** Last tick when the camera can switch between the sun and the moon. */
    public static final int LOCK_SUBJECT = 201;
    public static final int SKY = 280;
    public static final int FINISH_BUILD = 370;
    public static final int REWARD = 380;
    public static final int DURATION = 400;
    public static final int SLICES = 20;

    private CourtShow() {}

    public static boolean followMoon(float timeOfDay) {
        return Math.cos(timeOfDay * 2 * Math.PI) < 0;
    }

    public static double ease(double start, double end, double time) {
        double t = Math.clamp((time - start) / (end - start), 0, 1);
        return t * t * (3 - 2 * t);
    }

    public static double veil(double age) {
        // The existing celestial sprites are fully hidden when the server changes the sky.
        return ease(70, RELEASE + 28, age) * (1 - ease(SKY, SKY + 20, age));
    }
}
