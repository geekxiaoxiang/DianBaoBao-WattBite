package com.dianbaobao.app;

import android.app.*;
import android.content.*;
import android.os.*;
import java.util.Locale;

public final class MonitorService extends Service {
    static final String ACTION_STOP = "com.dianbaobao.app.STOP";
    static final String ACTION_ENABLE_ALERT = "com.dianbaobao.app.ENABLE_ALERT";
    static volatile boolean running;
    private static final String CHANNEL = "monitor", ALERTS = "charge_alerts";
    private final Handler handler = new Handler(Looper.getMainLooper());
    private Double previousPower;
    private long previousAt;
    private boolean alertSent, receiverRegistered, previousAlertEnabled;
    private int previousPlugged = -1;
    private double sampledWh;
    private int samples, validChargeSamples, lastThreshold = -1;
    private final Runnable tick = new Runnable() {
        @Override public void run() {
            sample();
            PowerManager pm = (PowerManager) getSystemService(POWER_SERVICE);
            handler.postDelayed(this, pm != null && pm.isInteractive() ? 10000 : 60000);
        }
    };
    private final BroadcastReceiver receiver = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) {
            handler.removeCallbacks(tick); handler.post(tick);
        }
    };
    static void start(Context c) { c.startForegroundService(new Intent(c, MonitorService.class)); }
    static void startForAlert(Context c){c.startForegroundService(new Intent(c,MonitorService.class).setAction(ACTION_ENABLE_ALERT));}
    @Override public void onCreate() {
        super.onCreate();
        refreshChannels(this);
        BatterySnapshot s = BatterySnapshot.read(this);
        if (Build.VERSION.SDK_INT >= 34) startForeground(1, notification(s), android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE);
        else startForeground(1, notification(s));
        running = true;
        Prefs.get(this).edit().remove("monitor_error").apply();
        Prefs.get(this).edit().putLong("sample_start", System.currentTimeMillis()).putFloat("sample_wh", 0).putInt("samples", 0).putInt("valid_charge_samples", 0).apply();
        IntentFilter filter = new IntentFilter(Intent.ACTION_BATTERY_CHANGED);
        filter.addAction(Intent.ACTION_SCREEN_ON); filter.addAction(Intent.ACTION_SCREEN_OFF);
        if (Build.VERSION.SDK_INT >= 33) registerReceiver(receiver, filter, Context.RECEIVER_NOT_EXPORTED);
        else registerReceiver(receiver, filter);
        receiverRegistered = true;
    }
    static void refreshChannels(Context context) {
        NotificationManager nm = context.getSystemService(NotificationManager.class);
        NotificationChannel monitor = new NotificationChannel(CHANNEL, L.t(R.string.channel_monitor), NotificationManager.IMPORTANCE_LOW);
        monitor.setDescription(L.t(R.string.channel_monitor_description));
        nm.createNotificationChannel(monitor);
        nm.createNotificationChannel(new NotificationChannel(ALERTS, L.t(R.string.channel_alert), NotificationManager.IMPORTANCE_DEFAULT));
    }
    @Override public void onConfigurationChanged(android.content.res.Configuration configuration) {
        super.onConfigurationChanged(configuration);
        handler.removeCallbacks(tick);handler.post(tick);
    }
    @Override public int onStartCommand(Intent i, int flags, int startId) {
        if (i != null && ACTION_STOP.equals(i.getAction())) { stopSelf(); return START_NOT_STICKY; }
        if(i!=null&&ACTION_ENABLE_ALERT.equals(i.getAction()))alertSent=false;
        handler.removeCallbacks(tick); handler.post(tick);
        return START_NOT_STICKY;
    }
    private void sample() {
        BatterySnapshot s = BatterySnapshot.read(this);
        long now = SystemClock.elapsedRealtime();
        if (s.plugged != previousPlugged) {
            previousPower = null;
            alertSent = false;
        }
        if (s.plugged != 0 && s.power != null) {
            if (previousPower != null) sampledWh += BatteryMath.sampledWh(previousPower, s.power, now - previousAt);
            previousPower = s.power;
            validChargeSamples++;
        } else previousPower = null;
        previousAt = now; previousPlugged = s.plugged; samples++;
        Prefs.get(this).edit().putFloat("sample_wh", (float) sampledWh).putInt("samples", samples).putInt("valid_charge_samples", validChargeSamples).putLong("sample_last", s.timestamp).apply();
        BatteryWidget.updateAll(this, s);
        NotificationManager nm = getSystemService(NotificationManager.class);
        nm.notify(1, notification(s));
        int threshold = Prefs.get(this).getInt("alert_level", 80);
        boolean alertEnabled=Prefs.get(this).getBoolean("alert_enabled",true);
        if (lastThreshold != threshold||alertEnabled!=previousAlertEnabled) { alertSent = false; lastThreshold = threshold; previousAlertEnabled=alertEnabled; }
        if (s.level >= 0 && s.level < threshold - 2) alertSent = false;
        if (s.plugged != 0 && s.level >= threshold && !alertSent && alertEnabled&&BatteryWidget.alertNotificationsAllowed(this)) {
            nm.notify(2, new Notification.Builder(this, ALERTS).setSmallIcon(R.drawable.ic_notification)
                    .setContentTitle(L.t(R.string.alert_notification_title) + threshold + "%")
                    .setContentText(L.t(R.string.current_level_prefix) + s.level + L.t(R.string.alert_notification_suffix))
                    .setContentIntent(openApp()).setAutoCancel(true).build());
            alertSent = true;
        }
    }
    private PendingIntent openApp() {
        return PendingIntent.getActivity(this, 1, new Intent(this, MainActivity.class), PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
    }
    private Notification notification(BatterySnapshot s) {
        PendingIntent stop = PendingIntent.getService(this, 2, new Intent(this, MonitorService.class).setAction(ACTION_STOP), PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        String level = s.level < 0 ? "—" : s.level + "%";
        String watts = s.power == null ? L.t(R.string.power_unavailable) : String.format(L.locale(), L.t(R.string.notification_power_format), s.power);
        Notification.Builder builder = new Notification.Builder(this, CHANNEL).setSmallIcon(R.drawable.ic_notification)
                .setContentTitle(L.t(R.string.notification_app_prefix) + level + " · " + s.state()).setContentText(watts + L.t(R.string.tap_details))
                .setContentIntent(openApp()).setOngoing(true).setOnlyAlertOnce(true)
                .addAction(new Notification.Action.Builder(null, L.t(R.string.pause_monitor_short), stop).build());
        if (Build.VERSION.SDK_INT >= 31) builder.setForegroundServiceBehavior(Notification.FOREGROUND_SERVICE_IMMEDIATE);
        return builder.build();
    }
    @Override public void onDestroy() {
        running = false; handler.removeCallbacksAndMessages(null);
        if (receiverRegistered) unregisterReceiver(receiver);
        stopForeground(STOP_FOREGROUND_REMOVE);
        BatteryWidget.updateAll(this, BatterySnapshot.read(this));
        super.onDestroy();
    }
    @Override public IBinder onBind(Intent intent) { return null; }
}
