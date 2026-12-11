package com.dianbaobao.app;

import android.app.job.JobParameters;
import android.app.job.JobService;

/** 15-minute fallback to re-arm widget scheduling if the process was reclaimed; skips redraw while screen is off. */
public final class WidgetRefreshJobService extends JobService {
    @Override public boolean onStartJob(JobParameters params) {
        if (!PowerStateReceiver.hasWidgets(this)) {
            WidgetScheduler.cancel(this);
            return false;
        }
        PowerStateReceiver.startIfNeeded(this);
        if (WidgetScheduler.isInteractive(this)) {
            BatterySnapshot s = BatterySnapshot.read(this);
            if (!MonitorService.running) BatteryWidget.updateAll(this, s);
            WidgetScheduler.schedule(this, s.plugged != 0);
        } else {
            WidgetScheduler.schedule(this);
        }
        return false;
    }

    @Override public boolean onStopJob(JobParameters params) {
        return false;
    }
}
