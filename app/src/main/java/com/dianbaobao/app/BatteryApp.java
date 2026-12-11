package com.dianbaobao.app;

import android.app.Application;
import android.content.res.Configuration;

public final class BatteryApp extends Application {
    @Override public void onCreate(){super.onCreate();L.init(this);MonitorService.refreshChannels(this);PowerStateReceiver.startIfNeeded(this);WidgetScheduler.schedule(this);}
    @Override public void onConfigurationChanged(Configuration configuration){
        super.onConfigurationChanged(configuration);
        MonitorService.refreshChannels(this);
        BatteryWidget.updateAll(this,BatterySnapshot.read(this));
    }
}
