package com.dianbaobao.app;

import android.content.*;
import android.os.*;

/** Samples only while its visible host is active; never starts a monitoring service or records Wh. */
final class StandbySession {
    private final Context context;
    private final StandbyPanel panel;
    private final boolean preview;
    private final Runnable exit,changed;
    private final Handler handler=new Handler(Looper.getMainLooper());
    private boolean running,registered,wasPowered;
    private BatterySnapshot snapshot;
    private final Runnable sample=new Runnable(){public void run(){if(!running)return;read();if(running)handler.postDelayed(this,10000);}};
    private final Runnable clock=new Runnable(){public void run(){if(!running)return;if(snapshot!=null)panel.instrument.update(snapshot,System.currentTimeMillis());handler.postDelayed(this,60000-System.currentTimeMillis()%60000);}};
    private final BroadcastReceiver events=new BroadcastReceiver(){public void onReceive(Context c,Intent i){if(running){read();handler.removeCallbacks(clock);handler.post(clock);}}};
    StandbySession(Context c,StandbyPanel p,boolean allowPreview,Runnable finish,Runnable updated){context=c;panel=p;preview=allowPreview;exit=finish;changed=updated;}
    void start(){
        if(running)return;running=true;read();if(!running)return;
        IntentFilter f=new IntentFilter(Intent.ACTION_BATTERY_CHANGED);f.addAction(Intent.ACTION_TIME_CHANGED);f.addAction(Intent.ACTION_TIMEZONE_CHANGED);
        if(Build.VERSION.SDK_INT>=33)context.registerReceiver(events,f,Context.RECEIVER_NOT_EXPORTED);else context.registerReceiver(events,f);
        registered=true;handler.postDelayed(sample,10000);handler.post(clock);panel.showControls();
    }
    private void read(){
        snapshot=BatterySnapshot.read(context);boolean powered=snapshot.plugged!=0;
        if(!powered&&(wasPowered||!preview)){stop();exit.run();return;}
        wasPowered|=powered;panel.instrument.update(snapshot,System.currentTimeMillis());changed.run();
    }
    boolean powered(){return snapshot!=null&&snapshot.plugged!=0;}
    boolean active(){return running;}
    void stop(){running=false;handler.removeCallbacksAndMessages(null);if(registered){context.unregisterReceiver(events);registered=false;}panel.dispose();}
}
