package com.freshfish.mathmaster.dimension;

/** Personal progress restarts independently of the uninterruptible 30-second sky clock. */
public final class MirrorClock {
    public static final int DURATION = 600;
    public static final int LOCK = 300;
    public static final int RELEASE = 400;

    private MirrorClock() {}

    public static int age(long now, long start, long since) {
        if (start < 0 || since < start || now < since || now - start >= DURATION) return -1;
        // A late reset must not start a five-second seizure the remaining sky cannot finish.
        int limit = since - start > DURATION - RELEASE ? LOCK - 1 : RELEASE;
        return (int)Math.min(now - since, limit);
    }

    public static double strain(double age) {
        if (age < 0 || age >= RELEASE) return 0;
        return Math.min(1, age / LOCK);
    }

    public static double speed(double age) {
        if (age < 0 || age >= RELEASE) return 1;
        if (age >= LOCK) return 0;
        return 1 - .15*CourtShow.ease(0,60,age) - .20*CourtShow.ease(60,120,age)
                - .25*CourtShow.ease(120,180,age) - .25*CourtShow.ease(180,240,age);
    }

    public static double turn(double age) {
        if (age >= LOCK && age < RELEASE) return 0;
        return 1 - .74*CourtShow.ease(0,1,strain(age));
    }

    public static double food(double age) {
        return 1 + CourtShow.ease(.2,.9,strain(age));
    }
}
