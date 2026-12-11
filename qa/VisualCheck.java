package com.dianbaobao.app;

import android.app.*;
import android.content.*;
import android.graphics.*;
import android.os.*;
import android.view.*;
import android.widget.*;
import java.io.*;

/** Separate instrumentation APK. It is not bundled with the distributed app. */
public final class VisualCheck extends Instrumentation {
    private File output;
    private StringBuilder report=new StringBuilder();
    @Override public void onCreate(Bundle args) {super.onCreate(args); start();}
    @Override public void onStart() {
        Bundle results=new Bundle();
        try {
            Context target=getTargetContext();
            output=new File(target.getExternalFilesDir(null),"captures");
            if(!output.exists()&&!output.mkdirs()) throw new IOException("Cannot create captures");
            Activity app=startActivitySync(new Intent(target,MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            waitForIdleSync(); SystemClock.sleep(600);
            Bitmap screen=getUiAutomation().takeScreenshot();
            save(screen,"app-main.png");
            BatterySnapshot s=BatterySnapshot.read(target);
            runOnMainSync(() -> {
                try {
                    captureWidget(target,s,360,180,false,"widget-parameters.png");
                    captureWidget(target,s,360,180,true,"widget-temperature.png");
                    captureWidget(target,s,280,160,false,"widget-minimum.png");
                } catch(Exception e){throw new RuntimeException(e);}
            });
            report.append("Native RemoteViews inflated and rendered at 360x180dp and 280x160dp.\n");
            report.append("All four metrics and all three clickable controls exist.\n");
            report.append("Readings originate from BatterySnapshot.read; no product fallback demo values.\n");
            results.putString("stream",report.toString()+"Captures: "+output.getAbsolutePath()+"\n");
            finish(Activity.RESULT_OK,results);
        } catch(Throwable e) {
            StringWriter trace=new StringWriter(); e.printStackTrace(new PrintWriter(trace));
            results.putString("stream",trace.toString()); finish(Activity.RESULT_CANCELED,results);
        }
    }
    private void captureWidget(Context c,BatterySnapshot s,int width,int height,boolean thermal,String file) throws Exception {
        int id=987654;
        Prefs.get(c).edit().putBoolean("widget_mode_"+id,thermal).commit();
        View view=BatteryWidget.buildViews(c,id,s).apply(c,null);
        float density=c.getResources().getDisplayMetrics().density;
        int w=Math.round(width*density), h=Math.round(height*density);
        view.measure(View.MeasureSpec.makeMeasureSpec(w,View.MeasureSpec.EXACTLY),View.MeasureSpec.makeMeasureSpec(h,View.MeasureSpec.EXACTLY));
        view.layout(0,0,w,h);
        for(int metric:new int[]{R.id.widget_metric1,R.id.widget_metric2,R.id.widget_metric3,R.id.widget_metric4}) {
            TextView text=view.findViewById(metric);
            if(text==null||text.getWidth()<=0||text.getHeight()<=0) throw new AssertionError("Metric is missing or collapsed");
            if(text.getLayout()!=null && text.getLayout().getLineCount()>0 && text.getLayout().getLineWidth(0)>text.getWidth()+1)
                throw new AssertionError("Metric clipped at "+width+"dp: "+text.getText());
        }
        for(int action:new int[]{R.id.widget_refresh,R.id.widget_switch,R.id.widget_monitor}) {
            View button=view.findViewById(action);
            if(button==null||!button.isClickable()||button.getHeight()<Math.round(48*density)) throw new AssertionError("Action target invalid");
        }
        Bitmap image=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888);
        view.draw(new Canvas(image)); save(image,file);
        Prefs.get(c).edit().remove("widget_mode_"+id).commit();
    }
    private void save(Bitmap bitmap,String name) throws IOException {
        if(bitmap==null) throw new IOException("Screenshot unavailable");
        try(FileOutputStream stream=new FileOutputStream(new File(output,name))) {bitmap.compress(Bitmap.CompressFormat.PNG,100,stream);}
        bitmap.recycle();
    }
}
