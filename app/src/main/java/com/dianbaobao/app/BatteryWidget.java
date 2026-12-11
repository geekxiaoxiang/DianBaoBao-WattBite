package com.dianbaobao.app;

import android.app.*;
import android.appwidget.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.os.Build;
import android.widget.RemoteViews;
import java.text.SimpleDateFormat;
import java.util.*;

public final class BatteryWidget extends AppWidgetProvider {
    static final String REFRESH = "com.dianbaobao.app.REFRESH", SWITCH = "com.dianbaobao.app.SWITCH", TOGGLE = "com.dianbaobao.app.TOGGLE", ALERT = "com.dianbaobao.app.ALERT", SCHEDULED_REFRESH = "com.dianbaobao.app.SCHEDULED_REFRESH";
    @Override public void onUpdate(Context c, AppWidgetManager manager, int[] ids) {
        PowerStateReceiver.startIfNeeded(c);
        BatterySnapshot s = BatterySnapshot.read(c);
        for (int id : ids) update(c, manager, id, s);
        WidgetScheduler.schedule(c, s.plugged != 0);
    }
    @Override public void onDisabled(Context c) {
        PowerStateReceiver.stop();
        WidgetScheduler.cancel(c);
        super.onDisabled(c);
    }
    @Override public void onAppWidgetOptionsChanged(Context c, AppWidgetManager m, int id, android.os.Bundle options) { update(c, m, id, BatterySnapshot.read(c)); }
    @Override public void onDeleted(Context c, int[] ids) {
        android.content.SharedPreferences.Editor e = Prefs.get(c).edit();
        for (int id : ids) e.remove("widget_mode_" + id);
        e.apply();
    }
    @Override public void onReceive(Context c, Intent i) {
        super.onReceive(c, i);
        String action = i.getAction();
        if(Intent.ACTION_LOCALE_CHANGED.equals(action)) {
            MonitorService.refreshChannels(c);updateAll(c,BatterySnapshot.read(c));return;
        }
        if (SCHEDULED_REFRESH.equals(action)) {
            if (!PowerStateReceiver.hasWidgets(c)) {
                WidgetScheduler.cancel(c);
                return;
            }
            PowerStateReceiver.startIfNeeded(c);
            if (WidgetScheduler.isInteractive(c)) {
                BatterySnapshot s = BatterySnapshot.read(c);
                if (!MonitorService.running) updateAll(c, s);
                WidgetScheduler.schedule(c, s.plugged != 0);
            } else {
                WidgetScheduler.schedule(c);
            }
            return;
        }
        if (REFRESH.equals(action) || SWITCH.equals(action) || TOGGLE.equals(action) || ALERT.equals(action)) {
            int id = i.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, -1);
            if (SWITCH.equals(action)) {
                boolean mode = Prefs.get(c).getBoolean("widget_mode_" + id, false);
                Prefs.get(c).edit().putBoolean("widget_mode_" + id, !mode).apply();
            }
            if (TOGGLE.equals(action)) {
                if (MonitorService.running) c.stopService(new Intent(c, MonitorService.class));
                else {
                    Prefs.get(c).edit().remove("monitor_error").apply();
                    try { MonitorService.start(c); }
                    catch (RuntimeException ex) { Prefs.get(c).edit().putString("monitor_error", L.t(R.string.monitor_error)).apply(); }
                }
            }
            if (ALERT.equals(action)) {
                if (alertActive(c)) {
                    Prefs.get(c).edit().putBoolean("alert_enabled",false).apply();
                    c.getSystemService(NotificationManager.class).cancel(2);
                } else if (alertNotificationsAllowed(c)) {
                    Prefs.get(c).edit().putBoolean("alert_enabled",true).remove("monitor_error").apply();
                    try { MonitorService.startForAlert(c); }
                    catch(RuntimeException ex){Prefs.get(c).edit().putString("monitor_error",L.t(R.string.alert_error)).apply();}
                } else Prefs.get(c).edit().putString("monitor_error",L.t(R.string.allow_alert_error)).apply();
            }
            BatterySnapshot s = BatterySnapshot.read(c);
            updateAll(c, s);
            WidgetScheduler.schedule(c, s.plugged != 0);
        }
    }
    static void updateAll(Context c, BatterySnapshot s) {
        AppWidgetManager manager = AppWidgetManager.getInstance(c);
        for (int id : manager.getAppWidgetIds(new ComponentName(c, BatteryWidget.class))) update(c, manager, id, s);
    }
    private static PendingIntent broadcast(Context c, int id, String action) {
        Intent i = new Intent(c, BatteryWidget.class).setAction(action).setData(android.net.Uri.parse("dianbaobao://widget/" + id + "/" + action));
        i.putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id);
        return PendingIntent.getBroadcast(c, id, i, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }
    private static void update(Context c, AppWidgetManager manager, int id, BatterySnapshot s) {
        manager.updateAppWidget(id, buildViews(c,id,s));
    }
    public static RemoteViews buildViews(Context c,int id,BatterySnapshot s) {
        RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.battery_widget_compact);
        boolean thermal = Prefs.get(c).getBoolean("widget_mode_" + id, false);
        String state=s.status==android.os.BatteryManager.BATTERY_STATUS_CHARGING?L.t(R.string.state_charging):s.status==android.os.BatteryManager.BATTERY_STATUS_FULL?L.t(R.string.widget_full):s.plugged!=0?L.t(R.string.widget_plugged):s.level>=0?L.t(R.string.state_battery):L.t(R.string.widget_loading);
        v.setTextViewText(R.id.widget_status,state+(s.isCharging()?"   "+s.chargingLabel():""));
        v.setContentDescription(R.id.widget_status,s.stateWithMode()+L.t(R.string.mode_note));
        v.setImageViewBitmap(R.id.widget_gauge, GaugeView.compactBitmap(s));
        v.setContentDescription(R.id.widget_gauge, L.t(R.string.battery_prefix) + (s.level < 0 ? L.t(R.string.unknown) : s.level + "%") + L.t(R.string.open_suffix));
        v.setTextViewText(R.id.widget_label1, thermal ? L.t(R.string.metric_temp) : L.t(R.string.metric_voltage));
        v.setTextViewText(R.id.widget_label2, thermal ? L.t(R.string.metric_source) : L.t(R.string.metric_current));
        v.setTextViewText(R.id.widget_label3, thermal ? L.t(R.string.metric_health) : L.t(R.string.metric_power));
        v.setTextViewText(R.id.widget_label4, thermal ? L.t(R.string.metric_charge) : L.t(R.string.metric_temp));
        v.setTextViewText(R.id.widget_metric1, thermal ? display(s.temperature,1,"°C") : display(s.voltage,2,"V"));
        v.setTextViewText(R.id.widget_metric2, thermal ? s.source() : currentDisplay(s.currentMa));
        v.setTextViewText(R.id.widget_metric3, thermal ? s.healthText().replace(L.t(R.string.metric_health), "").replace(L.t(R.string.health_prefix), "") : display(s.power,2,"W"));
        v.setTextViewText(R.id.widget_metric4, thermal ? display(s.counterMah,0,"mAh") : display(s.temperature,1,"°C"));
        String time = new SimpleDateFormat("HH:mm:ss", L.locale()).format(new Date(s.timestamp));
        boolean monitorError = !Prefs.get(c).getString("monitor_error", "").isEmpty();
        v.setTextViewText(R.id.widget_updated,monitorError&&!MonitorService.running?L.t(R.string.retry_app):time);
        v.setContentDescription(R.id.widget_updated,time+L.t(R.string.updated_suffix)+(MonitorService.running?L.t(R.string.monitor_running):L.t(R.string.manual_mode)));
        v.setTextColor(R.id.widget_updated,MonitorService.running?0xFF70C79A:0xFF789783);
        v.setTextViewText(R.id.widget_switch_label,L.t(R.string.switch_metrics));
        v.setTextViewText(R.id.widget_refresh_label,L.t(R.string.refresh_short));
        v.setContentDescription(R.id.widget_refresh,L.t(R.string.widget_refresh_accessibility));
        v.setContentDescription(R.id.widget_switch,L.t(R.string.widget_switch_accessibility));
        boolean active=alertActive(c);
        int target=Prefs.get(c).getInt("alert_level",80);
        v.setTextViewText(R.id.widget_monitor_label,active?target+L.t(R.string.alert_suffix):L.t(R.string.charge_alert));
        v.setTextColor(R.id.widget_monitor_label,active?0xFF45FFA5:0xFFA3B4AA);
        v.setImageViewResource(R.id.widget_monitor_icon,active?R.drawable.ic_bell_active:R.drawable.ic_bell);
        v.setContentDescription(R.id.widget_monitor,(active?L.t(R.string.off):L.t(R.string.on))+target+L.t(R.string.alert_accessibility_suffix));
        v.setOnClickPendingIntent(R.id.widget_refresh, broadcast(c, id, REFRESH));
        v.setOnClickPendingIntent(R.id.widget_switch, broadcast(c, id, SWITCH));
        if (!active&&!alertNotificationsAllowed(c)) {
            Intent start = new Intent(c, MainActivity.class).setAction(ALERT).putExtra("start_alert",true);
            v.setOnClickPendingIntent(R.id.widget_monitor, PendingIntent.getActivity(c,51,start,PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT));
        } else v.setOnClickPendingIntent(R.id.widget_monitor,broadcast(c,id,ALERT));
        PendingIntent open = PendingIntent.getActivity(c, 0, new Intent(c, MainActivity.class), PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        v.setOnClickPendingIntent(R.id.widget_header, open);
        v.setOnClickPendingIntent(R.id.widget_gauge, open);
        // Full updates replace the bitmap instead of accumulating partial image updates.
        return v;
    }
    static CharSequence display(Double value, int decimals, String unit) {
        String text=value==null?L.t(R.string.not_provided_short):BatterySnapshot.value(value,decimals,unit);
        android.text.SpannableString span=new android.text.SpannableString(text);
        if(value!=null) {
            int start=text.lastIndexOf(' ')+1;
            span.setSpan(new android.text.style.RelativeSizeSpan(.64f),start,text.length(),0);
            span.setSpan(new android.text.style.ForegroundColorSpan(0xFF9CB8A6),start,text.length(),0);
        }
        return span;
    }
    static CharSequence currentDisplay(Double ma) {
        return ma!=null&&Math.abs(ma)>=1000 ? display(ma/1000.0,2,"A") : display(ma,0,"mA");
    }
    static boolean alertNotificationsAllowed(Context c) {
        if(Build.VERSION.SDK_INT>=33&&c.checkSelfPermission("android.permission.POST_NOTIFICATIONS")!=PackageManager.PERMISSION_GRANTED)return false;
        NotificationManager manager=c.getSystemService(NotificationManager.class);
        if(!manager.areNotificationsEnabled())return false;
        NotificationChannel channel=manager.getNotificationChannel("charge_alerts");
        return channel==null||channel.getImportance()!=NotificationManager.IMPORTANCE_NONE;
    }
    static boolean alertActive(Context c) {
        return MonitorService.running&&Prefs.get(c).getBoolean("alert_enabled",true)&&alertNotificationsAllowed(c);
    }
}
