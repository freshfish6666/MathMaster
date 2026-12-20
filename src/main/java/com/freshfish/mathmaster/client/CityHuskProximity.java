package com.freshfish.mathmaster.client;

final class CityHuskProximity {
    static final double PRESENCE_RANGE = 10;

    private CityHuskProximity() {}

    static float pressure(double distance) {
        return (float)Math.clamp(1 - distance / PRESENCE_RANGE, 0, 1);
    }

    static float innerRadius(float pressure) {
        return .76F - .24F * pressure;
    }

    static float edgeOpacity(float pressure, float radius) {
        float inner = innerRadius(pressure);
        float t = Math.clamp((radius - inner) / (1.08F - inner), 0, 1);
        return t * t * (3 - 2 * t) * .98F * (float)Math.pow(pressure, .82);
    }

    static float heartbeatVolume(float pressure) {
        return pressure > 0 ? .20F + .74F * (float)Math.sqrt(pressure) : 0;
    }

    static float heartbeatPitch(float pressure) {
        return .94F + .14F * pressure;
    }

    static int heartbeatInterval(float pressure) {
        return Math.round(23 - 11 * pressure);
    }
}
