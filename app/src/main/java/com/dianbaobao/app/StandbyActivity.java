package com.dianbaobao.app;

import android.app.Activity;
import android.content.pm.ActivityInfo;
import android.os.*;
import android.view.*;

/** User-opened landscape dashboard; never draws over or dismisses the secure keyguard. */
public final class StandbyActivity extends Activity {
    static long autoBlockedUntil;
    static boolean autoSuppressed;
    private StandbyPanel panel;
    private StandbySession session;
    @Override public void onCreate(Bundle state){
        super.onCreate(state);setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE);
        getWindow().setStatusBarColor(0xFF000000);getWindow().setNavigationBarColor(0xFF000000);
        panel=new StandbyPanel(this,this::finish,this::updateWindow);setContentView(panel);
        session=new StandbySession(this,panel,true,this::finish,this::updateWindow);updateWindow();hideBars();
    }
    private void updateWindow(){
        if(panel==null)return;WindowManager.LayoutParams a=getWindow().getAttributes();a.screenBrightness=panel.night?.06f:.22f;getWindow().setAttributes(a);
        boolean powered=session!=null&&session.powered();panel.setKeepScreenOn(powered);
    }
    private void hideBars(){
        if(Build.VERSION.SDK_INT>=30){WindowInsetsController c=getWindow().getInsetsController();if(c!=null){c.hide(WindowInsets.Type.systemBars());c.setSystemBarsBehavior(WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);}}
        else getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY|View.SYSTEM_UI_FLAG_FULLSCREEN|View.SYSTEM_UI_FLAG_HIDE_NAVIGATION|View.SYSTEM_UI_FLAG_LAYOUT_STABLE|View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN|View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION);
    }
    @Override protected void onResume(){super.onResume();session.start();hideBars();}
    @Override protected void onPause(){session.stop();panel.setKeepScreenOn(false);super.onPause();}
    @Override protected void onDestroy(){session.stop();if(isFinishing()){autoBlockedUntil=SystemClock.elapsedRealtime()+30000;autoSuppressed=true;}super.onDestroy();}
}
