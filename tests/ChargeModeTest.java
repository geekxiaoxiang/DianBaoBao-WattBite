import com.dianbaobao.app.ChargeMode;

public final class ChargeModeTest {
    private static void equal(Object expected,Object actual) {
        if(!java.util.Objects.equals(expected,actual))throw new AssertionError(expected+" != "+actual);
    }
    public static void main(String[] args) {
        equal(null,ChargeMode.capabilityWatts(3000000,-1)); // never assume 5V
        equal(null,ChargeMode.capabilityWatts(-1,20000000));
        equal(null,ChargeMode.capabilityWatts(Integer.MAX_VALUE,Integer.MAX_VALUE));
        equal(100.0,ChargeMode.capabilityWatts(5000000,20000000)); // multiply without int overflow
        equal(ChargeMode.SLOW,ChargeMode.band(9.99));
        equal(ChargeMode.SLOW,ChargeMode.band(0.0));
        equal(ChargeMode.SLOW,ChargeMode.band(10.0));
        equal(ChargeMode.FAST,ChargeMode.band(10.001));
        equal(ChargeMode.FAST,ChargeMode.band(25.0));
        equal(ChargeMode.SUPER,ChargeMode.band(25.001));
        equal(ChargeMode.SUPER,ChargeMode.band(35.38));
        equal(ChargeMode.UNKNOWN,ChargeMode.band(-1.0));
        equal(ChargeMode.UNKNOWN,ChargeMode.band(501.0));
        equal(ChargeMode.UNKNOWN,ChargeMode.band(Double.NaN));
        ChargeMode session=new ChargeMode();
        equal(null,session.observe(1,5.0,0)); // handshake grace
        equal(100.0,session.observe(1,100.0,5000));
        equal(100.0,session.observe(1,5.0,6000)); // throttling must not demote the observed capability
        equal(100.0,session.observe(1,null,7000));
        equal(null,session.observe(0,null,8000)); // unplug clears previous charger
        equal(null,session.observe(1,5.0,9000));
        equal(5.0,session.observe(1,5.0,24000));
        equal(20.0,session.observe(4,20.0,25000)); // switch to wireless clears wired peak
        equal(null,session.observe(4,null,116000)); // missed-observation interval cannot retain stale peak
        equal(null,session.observe(1,null,117000));
        equal(ChargeMode.UNKNOWN,ChargeMode.band(null));
        System.out.println("Charging capability, handshake grace, throttling, disconnect and stale-session checks passed.");
    }
}
