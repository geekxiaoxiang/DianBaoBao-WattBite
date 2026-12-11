package com.dianbaobao.app;

import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.BatteryManager;
import java.util.Locale;

public final class BatterySnapshot {
    public long timestamp;
    public int level = -1, status, plugged, rawCurrent = Integer.MIN_VALUE, health;
    public Double voltage, currentMa, power, temperature, counterMah, averageMa;
    public long remainingMs = -1;
    public String technology = L.t(R.string.not_provided);
    public int maxChargingMicroAmps=-1,maxChargingMicroVolts=-1;
    public Double reportedCapabilityWatts,sessionCapabilityWatts;
    public String protocolLabel;
    private static final ChargeMode chargeMode=new ChargeMode();

    public static BatterySnapshot read(Context context) {
        BatterySnapshot s = new BatterySnapshot();
        s.timestamp = System.currentTimeMillis();
        Intent i = context.registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
        if (i != null) {
            int level = i.getIntExtra(BatteryManager.EXTRA_LEVEL, -1);
            int scale = i.getIntExtra(BatteryManager.EXTRA_SCALE, 100);
            if (level >= 0 && scale > 0) s.level = Math.min(100, Math.round(level * 100f / scale));
            s.status = i.getIntExtra(BatteryManager.EXTRA_STATUS, 0);
            s.plugged = i.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0);
            // AOSP hidden extras, optional on vendor builds. Never substitute battery voltage.
            s.maxChargingMicroAmps=i.getIntExtra("max_charging_current",-1);
            s.maxChargingMicroVolts=i.getIntExtra("max_charging_voltage",-1);
            s.reportedCapabilityWatts=ChargeMode.capabilityWatts(s.maxChargingMicroAmps,s.maxChargingMicroVolts);
            s.health = i.getIntExtra(BatteryManager.EXTRA_HEALTH, 0);
            int mv = i.getIntExtra(BatteryManager.EXTRA_VOLTAGE, 0);
            if (mv > 0) s.voltage = mv / 1000.0;
            if (i.hasExtra(BatteryManager.EXTRA_TEMPERATURE)) s.temperature = i.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) / 10.0;
            String technology = i.getStringExtra(BatteryManager.EXTRA_TECHNOLOGY);
            if (technology != null && !technology.isEmpty()) s.technology = technology;
        }
        BatteryManager bm = (BatteryManager) context.getSystemService(Context.BATTERY_SERVICE);
        if (bm != null) {
            s.rawCurrent = property(bm, BatteryManager.BATTERY_PROPERTY_CURRENT_NOW);
            boolean sourceMa = Prefs.get(context).getBoolean("current_is_ma", false);
            boolean reverse = Prefs.get(context).getBoolean("current_reverse", false);
            s.currentMa = BatteryMath.currentMa(s.rawCurrent, sourceMa, reverse);
            s.averageMa = BatteryMath.currentMa(property(bm, BatteryManager.BATTERY_PROPERTY_CURRENT_AVERAGE), sourceMa, reverse);
            int charge = property(bm, BatteryManager.BATTERY_PROPERTY_CHARGE_COUNTER);
            if (charge != Integer.MIN_VALUE && charge > 0) s.counterMah = charge / 1000.0;
            if (android.os.Build.VERSION.SDK_INT >= 28 && s.status == BatteryManager.BATTERY_STATUS_CHARGING) {
                try { s.remainingMs = bm.computeChargeTimeRemaining(); } catch (RuntimeException ignored) { }
            }
        }
        s.power = BatteryMath.powerWatts(s.voltage, s.currentMa);
        long elapsed=android.os.SystemClock.elapsedRealtime();
        s.sessionCapabilityWatts=chargeMode.observe(s.plugged,s.reportedCapabilityWatts,elapsed);
        s.protocolLabel=ChargeProtocol.observe(context,s.plugged,elapsed);
        return s;
    }
    public boolean isCharging(){return plugged!=0&&status==BatteryManager.BATTERY_STATUS_CHARGING;}
    public String chargingLabel(){return !isCharging()?"":protocolLabel!=null?protocolLabel:L.mode(power);}
    public String stateWithMode(){return state()+(isCharging()?"   "+chargingLabel():"");}
    private static int property(BatteryManager bm, int id) {
        try { return bm.getIntProperty(id); } catch (RuntimeException ex) { return Integer.MIN_VALUE; }
    }
    public String state() {
        if (status == BatteryManager.BATTERY_STATUS_FULL) return L.t(R.string.state_full);
        if (status == BatteryManager.BATTERY_STATUS_CHARGING) return L.t(R.string.state_charging);
        if (plugged != 0) return L.t(R.string.state_waiting);
        if (status == BatteryManager.BATTERY_STATUS_DISCHARGING) return L.t(R.string.state_battery);
        return L.t(R.string.state_unknown);
    }
    public String source() {
        switch (plugged) {
            case BatteryManager.BATTERY_PLUGGED_AC: return L.t(R.string.source_charger);
            case BatteryManager.BATTERY_PLUGGED_USB: return "USB";
            case BatteryManager.BATTERY_PLUGGED_WIRELESS: return L.t(R.string.source_wireless);
            case 0: return L.t(R.string.source_none);
            default: return L.t(R.string.source_external);
        }
    }
    public String eta() {
        if (status == BatteryManager.BATTERY_STATUS_FULL) return L.t(R.string.full_message);
        if (status != BatteryManager.BATTERY_STATUS_CHARGING) return plugged != 0 ? L.t(R.string.wait_resume) : L.t(R.string.feed_message);
        if (remainingMs <= 0) return L.t(R.string.eta_unavailable);
        return String.format(L.locale(),L.t(R.string.eta_format),L.duration(remainingMs));
    }
    public String healthText() {
        switch (health) {
            case BatteryManager.BATTERY_HEALTH_GOOD: return L.t(R.string.health_good);
            case BatteryManager.BATTERY_HEALTH_OVERHEAT: return L.t(R.string.health_hot);
            case BatteryManager.BATTERY_HEALTH_COLD: return L.t(R.string.health_cold);
            case BatteryManager.BATTERY_HEALTH_DEAD: return L.t(R.string.health_dead);
            case BatteryManager.BATTERY_HEALTH_OVER_VOLTAGE: return L.t(R.string.health_voltage);
            case BatteryManager.BATTERY_HEALTH_UNSPECIFIED_FAILURE: return L.t(R.string.health_failure);
            default: return L.t(R.string.not_provided);
        }
    }
    public static String value(Double value, int decimals, String unit) {
        return value == null ? L.t(R.string.not_provided) : String.format(L.locale(), "%." + decimals + "f %s", value, unit);
    }
}
