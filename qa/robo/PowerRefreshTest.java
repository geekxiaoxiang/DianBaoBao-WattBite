package com.dianbaobao.app;

import android.app.Application;
import android.appwidget.AppWidgetManager;
import android.content.Intent;
import android.os.BatteryManager;
import android.os.Looper;
import android.widget.TextView;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.*;
import org.robolectric.shadows.ShadowAppWidgetManager;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=34,qualifiers="zh-rCN-w411dp-h914dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@LooperMode(LooperMode.Mode.PAUSED)
public class PowerRefreshTest {
    private Application app;
    private ShadowAppWidgetManager widgets;

    @Before public void setup() {
        app = RuntimeEnvironment.getApplication();
        PowerStateReceiver.stop();
        MonitorService.running = false;
        Prefs.get(app).edit().clear().putBoolean("alert_enabled",false)
                .putFloat("sample_wh",1.25f).putInt("samples",7).commit();
        widgets = Shadows.shadowOf(AppWidgetManager.getInstance(app));
    }

    @After public void cleanup() { PowerStateReceiver.stop(); }

    private int widget() {
        int id = widgets.createWidget(BatteryWidget.class,R.layout.battery_widget_compact);
        Shadows.shadowOf(Looper.getMainLooper()).idle();
        return id;
    }

    private void battery(int plugged,int status,int level) {
        app.sendStickyBroadcast(new Intent(Intent.ACTION_BATTERY_CHANGED)
                .putExtra(BatteryManager.EXTRA_PLUGGED,plugged)
                .putExtra(BatteryManager.EXTRA_STATUS,status)
                .putExtra(BatteryManager.EXTRA_LEVEL,level)
                .putExtra(BatteryManager.EXTRA_SCALE,100));
        Shadows.shadowOf(Looper.getMainLooper()).idle();
    }

    private String status(int id) {
        return ((TextView)widgets.getViewFor(id).findViewById(R.id.widget_status)).getText().toString();
    }

    private void noMonitoringSideEffects() {
        Assert.assertFalse(MonitorService.running);
        Assert.assertFalse(Prefs.get(app).getBoolean("alert_enabled",true));
        Assert.assertEquals(7,Prefs.get(app).getInt("samples",0));
        Assert.assertEquals(1.25f,Prefs.get(app).getFloat("sample_wh",0),0);
        Assert.assertNull("Power events must not start any service",Shadows.shadowOf(app).getNextStartedService());
    }

    @Test public void batteryEventsRefreshAllWidgetsWithoutMonitoring() {
        int first = widget(), second = widget();
        battery(BatteryManager.BATTERY_PLUGGED_AC,BatteryManager.BATTERY_STATUS_CHARGING,72);
        for (int id : new int[]{first,second}) {
            Assert.assertTrue(status(id).startsWith(L.t(R.string.state_charging)));
            Assert.assertTrue(widgets.getViewFor(id).findViewById(R.id.widget_gauge)
                    .getContentDescription().toString().contains("72%"));
        }
        battery(0,BatteryManager.BATTERY_STATUS_DISCHARGING,71);
        Assert.assertEquals(L.t(R.string.state_battery),status(first));
        Assert.assertEquals(L.t(R.string.state_battery),status(second));
        noMonitoringSideEffects();
    }

    @Test public void powerEventReceiverReadsCurrentStateWithoutAssumingCharging() {
        int id = widget();
        PowerStateReceiver.stop();
        battery(BatteryManager.BATTERY_PLUGGED_WIRELESS,BatteryManager.BATTERY_STATUS_NOT_CHARGING,80);
        new PowerStateReceiver().onReceive(app,new Intent(Intent.ACTION_POWER_CONNECTED));
        Assert.assertEquals(L.t(R.string.widget_plugged),status(id));
        battery(0,BatteryManager.BATTERY_STATUS_DISCHARGING,79);
        new PowerStateReceiver().onReceive(app,new Intent(Intent.ACTION_POWER_DISCONNECTED));
        Assert.assertEquals(L.t(R.string.state_battery),status(id));
        noMonitoringSideEffects();
    }

    @Test public void disablingWidgetsRemovesDynamicListener() {
        int id = widget();
        battery(0,BatteryManager.BATTERY_STATUS_DISCHARGING,70);
        new BatteryWidget().onDisabled(app);
        battery(BatteryManager.BATTERY_PLUGGED_AC,BatteryManager.BATTERY_STATUS_CHARGING,71);
        Assert.assertEquals(L.t(R.string.state_battery),status(id));
        noMonitoringSideEffects();
    }

    @Test public void eventsWithoutWidgetsDoNotStartMonitoring() {
        PowerStateReceiver.startIfNeeded(app);
        new PowerStateReceiver().onReceive(app,new Intent(Intent.ACTION_POWER_CONNECTED));
        new PowerStateReceiver().onReceive(app,new Intent("unrelated.action"));
        noMonitoringSideEffects();
    }
}
