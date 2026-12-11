import com.dianbaobao.app.BatteryMath;

public final class BatteryMathTest {
    private static void near(double a, double b) { if (Math.abs(a-b) > 0.000001) throw new AssertionError(a + " != " + b); }
    public static void main(String[] args) {
        if (BatteryMath.currentMa(Integer.MIN_VALUE, false, false) != null) throw new AssertionError("unsupported must remain unknown");
        near(BatteryMath.currentMa(2500000, false, false), 2500);
        near(BatteryMath.currentMa(-420000, false, false), -420);
        near(BatteryMath.currentMa(-2500, true, true), 2500);
        near(BatteryMath.powerWatts(4.2, 2500.0), 10.5);
        near(BatteryMath.powerWatts(4.0, -500.0), -2.0);
        if (BatteryMath.powerWatts(null, 100.0) != null) throw new AssertionError("unknown voltage must not become zero power");
        near(BatteryMath.sampledWh(10, 10, 60000), 1.0/6);
        near(BatteryMath.sampledWh(-10, -5, 10000), 0);
        near(BatteryMath.sampledWh(10, 10, 120000), 0);
        near(BatteryMath.sampledWh(10, 10, -1), 0);
        System.out.println("Battery units, signed power and missing-sample energy checks passed.");
    }
}
