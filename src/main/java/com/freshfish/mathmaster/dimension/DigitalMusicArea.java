package com.freshfish.mathmaster.dimension;

public enum DigitalMusicArea {
    WASTELAND, FRACTAL_CITY, RETURNING_COURT, SEA, CAVES, FAIRY_VALLEY, FOREST, OTHER;

    private static final DigitalMusicArea[] AREAS = values();

    public static DigitalMusicArea byId(int id) {
        return id >= 0 && id < AREAS.length ? AREAS[id] : OTHER;
    }
}
