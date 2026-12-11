package com.dianbaobao.app;

import android.content.pm.ActivityInfo;
import android.service.dreams.DreamService;
import android.view.WindowManager;

/** Android's supported charging-idle screensaver entry. The system owns activation and locking. */
public final class StandbyDreamService extends DreamService {
    private StandbyPanel panel;
    private StandbySession session;
    @Override public void onAttachedToWindow(){
        super.onAttachedToWindow();setInteractive(true);setFullscreen(true);setScreenBright(false);
        WindowManager.LayoutParams a=getWindow().getAttributes();a.screenOrientation=ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE;getWindow().setAttributes(a);
        panel=new StandbyPanel(this,this::finish,this::updateBrightness);setContentView(panel);
        session=new StandbySession(this,panel,false,this::finish,this::updateBrightness);updateBrightness();
    }
    private void updateBrightness(){if(panel!=null&&getWindow()!=null){WindowManager.LayoutParams a=getWindow().getAttributes();a.screenBrightness=panel.night?.06f:.22f;getWindow().setAttributes(a);}}
    @Override public void onDreamingStarted(){super.onDreamingStarted();if(session!=null)session.start();}
    @Override public void onDreamingStopped(){if(session!=null)session.stop();super.onDreamingStopped();}
    @Override public void onDetachedFromWindow(){if(session!=null)session.stop();session=null;panel=null;super.onDetachedFromWindow();}
}
