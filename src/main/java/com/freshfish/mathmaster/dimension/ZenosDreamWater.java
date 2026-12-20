package com.freshfish.mathmaster.dimension;

/** New terrain is generated directly; no chunk-load filling, queue or per-block network updates. */
public final class ZenosDreamWater {
    public static final int TOP = -4;
    public static final int DEPTH = 15;
    public static final int BOTTOM = TOP - DEPTH + 1;
    private ZenosDreamWater() {}
}
