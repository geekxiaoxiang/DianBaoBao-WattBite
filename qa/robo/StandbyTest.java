package com.dianbaobao.app;

import android.app.*;
import android.content.*;
import android.content.pm.*;
import android.graphics.*;
import android.os.*;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.lang.reflect.*;
import java.util.concurrent.TimeUnit;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=34,qualifiers="zh-rCN-w914dp-h411dp-land-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@LooperMode(LooperMode.Mode.PAUSED)
public class StandbyTest {
    private Application app;
    private ActivityController<StandbyActivity> controller;
    @Before public void setup(){
        app=RuntimeEnvironment.getApplication();L.init(app);MonitorService.running=false;StandbyActivity.autoBlockedUntil=0;StandbyActivity.autoSuppressed=false;
        Prefs.get(app).edit().clear().putInt("samples",17).putFloat("sample_wh",1.25f).commit();power(1,2);
        Shadows.shadowOf(app.getSystemService(BatteryManager.class)).setIntProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW,8170000);
    }
    @After public void finish(){if(controller!=null)controller.pause().stop().destroy();}
    private void power(int plugged,int state){app.sendStickyBroadcast(new Intent(Intent.ACTION_BATTERY_CHANGED).putExtra(BatteryManager.EXTRA_PLUGGED,plugged).putExtra(BatteryManager.EXTRA_STATUS,state).putExtra(BatteryManager.EXTRA_LEVEL,75).putExtra(BatteryManager.EXTRA_SCALE,100).putExtra(BatteryManager.EXTRA_VOLTAGE,4330).putExtra(BatteryManager.EXTRA_TEMPERATURE,254).putExtra(BatteryManager.EXTRA_HEALTH,2));}
    private StandbyActivity open(){controller=Robolectric.buildActivity(StandbyActivity.class).setup();return controller.get();}
    private Object field(Object o,String name)throws Exception{Field f=o.getClass().getDeclaredField(name);f.setAccessible(true);return f.get(o);}
    private StandbyPanel panel()throws Exception{return (StandbyPanel)field(controller.get(),"panel");}
    private StandbySession session()throws Exception{return (StandbySession)field(controller.get(),"session");}
    private void idle(long ms){Shadows.shadowOf(Looper.getMainLooper()).idleFor(ms,TimeUnit.MILLISECONDS);}
    @Test public void visibleWiredSessionKeepsScreenOnWithoutStartingMonitorOrRecordingWh()throws Exception{
        open();Assert.assertTrue(panel().getKeepScreenOn());Assert.assertTrue(session().active());idle(11000);
        Assert.assertFalse(MonitorService.running);Assert.assertEquals(17,Prefs.get(app).getInt("samples",0));Assert.assertEquals(1.25f,Prefs.get(app).getFloat("sample_wh",0),.001f);
        BatterySnapshot s=(BatterySnapshot)field(panel().instrument,"snapshot");Assert.assertEquals(75,s.level);Assert.assertEquals(35.3761,s.power,.0001);
    }
    @Test public void wirelessPowerWorksAndUnplugFinishes()throws Exception{
        power(4,2);StandbyActivity activity=open();Assert.assertTrue(session().powered());power(0,3);idle(10);Assert.assertTrue(activity.isFinishing());Assert.assertFalse(session().active());
    }
    @Test public void fullOrPausedWhilePluggedInRemainsVisible()throws Exception{
        power(4,5);StandbyActivity activity=open();Assert.assertFalse(activity.isFinishing());power(4,4);idle(10);Assert.assertFalse(activity.isFinishing());Assert.assertTrue(session().powered());
    }
    @Test public void unpoweredManualPreviewDoesNotHoldScreenAwake()throws Exception{
        power(0,3);StandbyActivity activity=open();Assert.assertFalse(activity.isFinishing());Assert.assertFalse(panel().getKeepScreenOn());
        Assert.assertEquals(0,activity.getWindow().getAttributes().flags&(WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED|WindowManager.LayoutParams.FLAG_DISMISS_KEYGUARD|WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON));
    }
    @Test public void pauseRemovesRefreshAndWakeRequest()throws Exception{
        open();StandbyPanel p=panel();StandbySession s=session();controller.pause();Assert.assertFalse(s.active());Assert.assertFalse(p.getKeepScreenOn());
        long stamp=((BatterySnapshot)field(p.instrument,"snapshot")).timestamp;power(4,2);idle(30000);Assert.assertEquals(stamp,((BatterySnapshot)field(p.instrument,"snapshot")).timestamp);
        controller.resume();Assert.assertTrue(s.active());Assert.assertTrue(p.getKeepScreenOn());
    }
    @Test public void dreamRequiresPowerAndStopsWithoutStartingBackgroundWork()throws Exception{
        power(0,3);boolean[] ended={false};StandbyPanel p=new StandbyPanel(app,()->{},()->{});StandbySession s=new StandbySession(app,p,false,()->ended[0]=true,()->{});
        s.start();Assert.assertTrue(ended[0]);Assert.assertFalse(s.active());Assert.assertFalse(MonitorService.running);
        power(4,2);ended[0]=false;s=new StandbySession(app,p,false,()->ended[0]=true,()->{});s.start();Assert.assertTrue(s.active());s.stop();power(0,3);idle(100);Assert.assertFalse(ended[0]);
    }
    @Test public void nativeControlsChangeClockAndNightBrightness()throws Exception{
        StandbyActivity a=open();StandbyPanel p=panel();LinearLayout controls=(LinearLayout)field(p,"controls");
        controls.getChildAt(0).performClick();Assert.assertTrue(p.night);Assert.assertEquals(.06f,a.getWindow().getAttributes().screenBrightness,.001f);
        controls.getChildAt(1).performClick();Assert.assertTrue(p.analog);idle(8100);Assert.assertEquals(View.INVISIBLE,controls.getVisibility());
        p.instrument.performClick();Assert.assertEquals(View.VISIBLE,controls.getVisibility());controls.getChildAt(2).performClick();Assert.assertTrue(a.isFinishing());
    }
    @Test public void manifestUsesProtectedDreamAndPrivateActivity()throws Exception{
        PackageManager pm=app.getPackageManager();
        ServiceInfo service=pm.getServiceInfo(new ComponentName(app,StandbyDreamService.class),0);Assert.assertTrue(service.exported);Assert.assertEquals("android.permission.BIND_DREAM_SERVICE",service.permission);
        Assert.assertFalse(pm.getActivityInfo(new ComponentName(app,StandbyActivity.class),0).exported);
        PackageInfo info=pm.getPackageInfo(app.getPackageName(),PackageManager.GET_PERMISSIONS);Assert.assertEquals(3,info.requestedPermissions.length);
    }
    @Test public void foregroundAutoEntryIsOptInAndBlockedAfterExit()throws Exception{
        ActivityController<MainActivity> main=Robolectric.buildActivity(MainActivity.class).setup();MainActivity a=main.get();
        idle(5000);Assert.assertNull(Shadows.shadowOf(a).getNextStartedActivity());
        Prefs.get(app).edit().putBoolean("standby_auto",true).commit();idle(5000);
        Intent i=Shadows.shadowOf(a).getNextStartedActivity();Assert.assertNotNull(i);Assert.assertEquals(StandbyActivity.class.getName(),i.getComponent().getClassName());
        main.pause().stop().destroy();
        StandbyActivity.autoBlockedUntil=SystemClock.elapsedRealtime()+30000;
        main=Robolectric.buildActivity(MainActivity.class).setup();idle(5000);Assert.assertNull(Shadows.shadowOf(main.get()).getNextStartedActivity());main.pause().stop().destroy();
    }
    @Test public void manualExitDoesNotAutomaticallyReopenUntilPoseOrPowerChanges()throws Exception{
        StandbyActivity a=open();a.finish();controller.pause().stop().destroy();controller=null;
        Assert.assertTrue(StandbyActivity.autoSuppressed);Prefs.get(app).edit().putBoolean("standby_auto",true).commit();idle(31000);
        ActivityController<MainActivity> main=Robolectric.buildActivity(MainActivity.class).setup();idle(5000);Assert.assertNull(Shadows.shadowOf(main.get()).getNextStartedActivity());
        power(0,3);idle(2100);Assert.assertFalse(StandbyActivity.autoSuppressed);main.pause().stop().destroy();
    }
    @Test public void portraitOrBackgroundDoesNotAutoLaunch()throws Exception{
        Prefs.get(app).edit().putBoolean("standby_auto",true).commit();
        RuntimeEnvironment.setQualifiers("zh-rCN-w411dp-h914dp-port-xhdpi");
        ActivityController<MainActivity> main=Robolectric.buildActivity(MainActivity.class).setup();idle(5000);Assert.assertNull(Shadows.shadowOf(main.get()).getNextStartedActivity());
        main.pause();RuntimeEnvironment.setQualifiers("zh-rCN-w914dp-h411dp-land-xhdpi");idle(6000);Assert.assertNull(Shadows.shadowOf(main.get()).getNextStartedActivity());main.stop().destroy();
    }
    @Test public void localizedLandscapeAndPortraitFallbackPreviews()throws Exception{
        String[] locales={"zh-rCN","en-rUS","b+zh+Hant"};String[] names={"zh","en","zh-Hant"};
        for(int i=0;i<locales.length;i++){
            RuntimeEnvironment.setQualifiers(locales[i]+"-w914dp-h411dp-land-xhdpi");L.init(app);
            StandbyPanel p=new StandbyPanel(app,()->{},()->{});BatterySnapshot s=fixture();p.instrument.update(s,s.timestamp);p.hideControls();
            capture(p,1000,440,"standby-digital-"+names[i]+"-native-preview.png");
            p.instrument.appearance(false,true);capture(p,1000,440,"standby-analog-"+names[i]+"-native-preview.png");
            p.instrument.appearance(true,false);capture(p,1000,440,"standby-night-"+names[i]+"-native-preview.png");
            if(i==0){p.instrument.appearance(false,false);capture(p,411,914,"standby-portrait-fallback-native-preview.png");s.voltage=null;s.currentMa=null;s.power=null;s.temperature=null;s.level=9;p.instrument.update(s,s.timestamp);capture(p,740,340,"standby-unsupported-native-preview.png");}
            p.dispose();
        }
    }
    private BatterySnapshot fixture(){BatterySnapshot s=new BatterySnapshot();s.level=75;s.status=2;s.plugged=4;s.voltage=4.33;s.currentMa=8170.;s.power=35.3761;s.temperature=25.4;s.timestamp=new java.util.GregorianCalendar(2026,10,24,22,18).getTimeInMillis();return s;}
    private void capture(View view,int width,int height,String name)throws Exception{
        int w=width*2,h=height*2;view.measure(View.MeasureSpec.makeMeasureSpec(w,View.MeasureSpec.EXACTLY),View.MeasureSpec.makeMeasureSpec(h,View.MeasureSpec.EXACTLY));view.layout(0,0,w,h);
        Bitmap bitmap=Bitmap.createBitmap(w,h+44,Bitmap.Config.ARGB_8888);Canvas c=new Canvas(bitmap);c.drawColor(Color.BLACK);view.draw(c);
        Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);p.setColor(0xFF6E8579);p.setTextSize(20);c.drawText("Native layout preview / sample readings",36,h+28,p);
        File folder=new File(System.getProperty("dianbaobao.output"));folder.mkdirs();try(FileOutputStream out=new FileOutputStream(new File(folder,name))){bitmap.compress(Bitmap.CompressFormat.PNG,100,out);}bitmap.recycle();
    }
}
