import com.dianbaobao.app.BatteryMath;
public final class AuditMathProbe {
    public static void main(String[] args) {
        double implementation=BatteryMath.sampledWh(-10,10,60000);
        double positiveAreaOfLinearSignal=10.0*30/2/3600;
        System.out.printf(java.util.Locale.ROOT,
            "Accuracy probe: net power -10W to +10W over 60s: implementation=%.8fWh, positive linear area=%.8fWh%n",
            implementation,positiveAreaOfLinearSignal);
        System.out.printf(java.util.Locale.ROOT,
            "Consistent units: 4.11V x 2850mA / 1000 = %.4fW; display rounding is not sensor calibration.%n",
            BatteryMath.powerWatts(4.11,2850.0));
    }
}
