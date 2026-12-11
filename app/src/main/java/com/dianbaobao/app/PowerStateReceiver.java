package com.dianbaobao.app;

import android.appwidget.AppWidgetManager;
import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.Build;

/** Event-driven widget refresh; does not start monitoring or keep the process alive. */
public final class PowerStateReceiver extends BroadcastReceiver {
    private static PowerStateReceiver registered;
    private static Context registrationContext;

    static void startIfNeeded(Context context) {
        if (registered != null || !hasWidgets(context)) return;
        Context app = context.getApplicationContext();
        IntentFilter filter = new IntentFilter(Intent.ACTION_BATTERY_CHANGED);
        filter.addAction(Intent.ACTION_POWER_CONNECTED);
        filter.addAction(Intent.ACTION_POWER_DISCONNECTED);
        PowerStateReceiver receiver = new PowerStateReceiver();
        if (Build.VERSION.SDK_INT >= 33) app.registerReceiver(receiver, filter, Context.RECEIVER_NOT_EXPORTED);
        else app.registerReceiver(receiver, filter);
        registered = receiver;
        registrationContext = app;
    }

    static void stop() {
        if (registered == null) return;
        registrationContext.unregisterReceiver(registered);
        registered = null;
        registrationContext = null;
    }

    static boolean hasWidgets(Context context) {
        return AppWidgetManager.getInstance(context)
                .getAppWidgetIds(new ComponentName(context, BatteryWidget.class)).length != 0;
    }

    @Override public void onReceive(Context context, Intent intent) {
        if (intent == null) return;
        String action = intent.getAction();
        boolean powerTransition = Intent.ACTION_POWER_CONNECTED.equals(action) || Intent.ACTION_POWER_DISCONNECTED.equals(action);
        if (!Intent.ACTION_BATTERY_CHANGED.equals(action) && !powerTransition) return;
        if (!hasWidgets(context)) {
            WidgetScheduler.cancel(context);
            return;
        }
        // Skip redrawing on passive battery broadcasts while the screen is off.
        if (!powerTransition && !WidgetScheduler.isInteractive(context)) return;
        // Read the system state: connected power does not necessarily mean charging.
        // Manifest delivery and a cached process may be restricted by Android/OEM policy.
        BatterySnapshot s = BatterySnapshot.read(context);
        if (powerTransition || WidgetScheduler.isInteractive(context)) BatteryWidget.updateAll(context, s);
        if (powerTransition) WidgetScheduler.schedule(context, s.plugged != 0);
    }
}
