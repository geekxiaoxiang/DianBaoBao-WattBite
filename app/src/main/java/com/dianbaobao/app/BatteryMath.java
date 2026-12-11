package com.dianbaobao.app;

/** Android-independent units and sampled-energy math, reusable by another client. */
public final class BatteryMath {
    private BatteryMath() {}
    public static Double currentMa(int rawUa, boolean sourceIsMa, boolean reverse) {
        if (rawUa == Integer.MIN_VALUE) return null;
        return rawUa * (reverse ? -1.0 : 1.0) / (sourceIsMa ? 1.0 : 1000.0);
    }
    public static Double powerWatts(Double volts, Double milliamps) {
        return volts == null || milliamps == null ? null : volts * milliamps / 1000.0;
    }
    public static double sampledWh(double previousWatts, double currentWatts, long elapsedMillis) {
        if (elapsedMillis <= 0 || elapsedMillis > 90000) return 0;
        return (Math.max(0, previousWatts) + Math.max(0, currentWatts)) * .5 * elapsedMillis / 3600000.0;
    }
}
