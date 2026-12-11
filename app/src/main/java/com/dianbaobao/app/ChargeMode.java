package com.dianbaobao.app;

/** App-defined power bands and separate system-capability diagnostic tracking. */
public final class ChargeMode {
    public static final int UNKNOWN=0, SLOW=1, FAST=2, SUPER=3;
    private int source;
    private long firstSeen=-1, lastSeen=-1;
    private Double highestCapability;

    public static Double capabilityWatts(int microAmps,int microVolts) {
        // Both must be supplied. Assuming 5V would incorrectly downgrade PD/PPS chargers.
        if(microAmps<=0||microVolts<=0)return null;
        double watts=(double)microAmps*microVolts/1_000_000_000_000.0;
        return Double.isFinite(watts)&&watts>0&&watts<=500 ? watts : null;
    }
    public static int band(Double watts) {
        if(watts==null||!Double.isFinite(watts)||watts<0||watts>500)return UNKNOWN;
        return watts<=10 ? SLOW : watts<=25 ? FAST : SUPER;
    }
    public synchronized Double observe(int plugged,Double reported,long elapsed) {
        // A missed disconnect cannot be reconstructed. After a sampling gap, start afresh.
        if(plugged==0||plugged!=source||lastSeen<0||elapsed<lastSeen||elapsed-lastSeen>90_000) {
            source=plugged; firstSeen=elapsed; highestCapability=null;
        }
        lastSeen=elapsed;
        if(plugged==0)return null;
        if(band(reported)!=UNKNOWN && (highestCapability==null||reported>highestCapability))highestCapability=reported;
        // Allow handshake to settle before suggesting a low capability.
        if(band(highestCapability)==SLOW&&elapsed-firstSeen<15_000)return null;
        return highestCapability;
    }
}
