package com.dianbaobao.app;

import android.appwidget.AppWidgetManager;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.view.View;
import android.widget.TextView;
import org.junit.Test;
import org.junit.Assert;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.annotation.LooperMode;
import org.robolectric.shadows.ShadowAppWidgetManager;
import java.io.File;
import java.io.FileOutputStream;
import java.lang.reflect.Field;
import java.lang.reflect.Method;

/** Loads preserved 0.1.0 classes and APK resources, independently of the new UI. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk=34,qualifiers="zh-rCN-w411dp-h914dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@LooperMode(LooperMode.Mode.PAUSED)
public class InitialRenderTest {
    @Test public void originalVersionPreviews() throws Exception {
        MainActivity activity=Robolectric.buildActivity(MainActivity.class).setup().get();
        BatterySnapshot s=new BatterySnapshot();
        s.level=68; s.status=2; s.plugged=2; s.voltage=4.32; s.currentMa=2480.0;
        s.power=10.7136; s.temperature=33.5; s.counterMah=3980.0;
        s.health=2; s.remainingMs=72*60000; s.timestamp=System.currentTimeMillis();
        ((GaugeView)field(activity,"gauge")).setSnapshot(s);
        text(activity,"state",s.state()); text(activity,"eta",s.eta());
        text(activity,"voltage",BatterySnapshot.value(s.voltage,3,"V"));
        text(activity,"current",BatterySnapshot.value(s.currentMa,0,"mA"));
        text(activity,"power",BatterySnapshot.value(s.power,2,"W"));
        text(activity,"temperature",BatterySnapshot.value(s.temperature,1,"°C"));
        text(activity,"updated","0.1.0 初版渲染预览 · 示例读数");
        capture(activity.findViewById(android.R.id.content),411,914,"app-main-v0.1.0.png");
        AppWidgetManager manager=AppWidgetManager.getInstance(activity);
        ShadowAppWidgetManager shadow=Shadows.shadowOf(manager);
        int id=shadow.createWidget(BatteryWidget.class,R.layout.battery_widget);
        Method update=BatteryWidget.class.getDeclaredMethod("update",Context.class,AppWidgetManager.class,int.class,BatterySnapshot.class);
        update.setAccessible(true); update.invoke(null,activity,manager,id,s);
        View widget=shadow.getViewFor(id);
        Assert.assertNotNull(widget);
        ((TextView)widget.findViewById(R.id.widget_updated)).setText("0.1.0 初版渲染预览 · 示例读数");
        capture(widget,360,250,"widget-v0.1.0.png");
    }
    private Object field(Object target,String name) throws Exception {
        Field f=target.getClass().getDeclaredField(name);f.setAccessible(true);return f.get(target);
    }
    private void text(Object activity,String name,String value) throws Exception {((TextView)field(activity,name)).setText(value);}
    private void capture(View view,int width,int height,String file) throws Exception {
        float density=view.getResources().getDisplayMetrics().density;
        int w=Math.round(width*density),h=Math.round(height*density);
        view.measure(View.MeasureSpec.makeMeasureSpec(w,View.MeasureSpec.EXACTLY),View.MeasureSpec.makeMeasureSpec(h,View.MeasureSpec.EXACTLY));
        view.layout(0,0,w,h);
        Bitmap bitmap=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888);
        view.draw(new Canvas(bitmap));
        File destination=new File(System.getProperty("dianbaobao.output"),file);
        try(FileOutputStream output=new FileOutputStream(destination)){Assert.assertTrue(bitmap.compress(Bitmap.CompressFormat.PNG,100,output));}
        bitmap.recycle();
    }
}
