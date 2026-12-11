package com.dianbaobao.app;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.app.job.JobInfo;
import android.app.job.JobScheduler;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.BatteryManager;
import android.os.PowerManager;
import android.os.SystemClock;

/** Non-wakeup periodic widget refresh: 5 min on battery, 2 min charging (interactive only), plus 15 min JobScheduler fallback. */
final class WidgetScheduler {
    static final long IDLE_INTERVAL_MS = 5 * 60 * 1000L;
    static final long CHARGING_INTERVAL_MS = 2 * 60 * 1000L;
    static final long FALLBACK_JOB_INTERVAL_MS = 15 * 60 * 1000L;
    private static final int ALARM_REQUEST_CODE = 101;
    private static final int JOB_ID = 1001;

    static boolean isInteractive(Context context) {
        PowerManager pm = (PowerManager) context.getSystemService(Context.POWER_SERVICE);
        return pm == null || pm.isInteractive();
    }

    static boolean isPlugged(Context context) {
        Intent sticky = context.getApplicationContext().registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
        return sticky != null && sticky.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) != 0;
    }

    static void schedule(Context context) {
        schedule(context, isPlugged(context));
    }

    static void schedule(Context context, boolean plugged) {
        Context app = context.getApplicationContext();
        if (!PowerStateReceiver.hasWidgets(app)) {
            cancel(app);
            return;
        }
        AlarmManager am = (AlarmManager) app.getSystemService(Context.ALARM_SERVICE);
        if (am != null) {
            long interval = plugged ? CHARGING_INTERVAL_MS : IDLE_INTERVAL_MS;
            long triggerAt = SystemClock.elapsedRealtime() + interval;
            // Non-wakeup ELAPSED_REALTIME: never wakes a sleeping CPU while screen is off.
            am.setAndAllowWhileIdle(AlarmManager.ELAPSED_REALTIME, triggerAt, alarmIntent(app, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE));
        }
        JobScheduler js = (JobScheduler) app.getSystemService(Context.JOB_SCHEDULER_SERVICE);
        if (js != null && js.getPendingJob(JOB_ID) == null) {
            JobInfo job = new JobInfo.Builder(JOB_ID, new ComponentName(app, WidgetRefreshJobService.class))
                    .setPeriodic(FALLBACK_JOB_INTERVAL_MS)
                    .build();
            js.schedule(job);
        }
    }

    static void cancel(Context context) {
        Context app = context.getApplicationContext();
        AlarmManager am = (AlarmManager) app.getSystemService(Context.ALARM_SERVICE);
        PendingIntent pi = alarmIntent(app, PendingIntent.FLAG_NO_CREATE | PendingIntent.FLAG_IMMUTABLE);
        if (am != null && pi != null) {
            am.cancel(pi);
            pi.cancel();
        }
        JobScheduler js = (JobScheduler) app.getSystemService(Context.JOB_SCHEDULER_SERVICE);
        if (js != null) js.cancel(JOB_ID);
    }

    private static PendingIntent alarmIntent(Context app, int flags) {
        Intent i = new Intent(app, BatteryWidget.class).setAction(BatteryWidget.SCHEDULED_REFRESH);
        return PendingIntent.getBroadcast(app, ALARM_REQUEST_CODE, i, flags);
    }
}
