package com.dianbaobao.app;

import android.app.*;
import android.content.*;
import android.graphics.*;
import android.os.*;
import android.view.*;
import android.widget.*;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.*;
import java.io.*;
import java.lang.reflect.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=34,qualifiers="zh-rCN-w411dp-h914dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@LooperMode(LooperMode.Mode.PAUSED)
public class NativeRenderTest {
    private final File output=new File(System.getProperty("dianbaobao.output"));
    private BatterySnapshot fixture() {
        BatterySnapshot s=new BatterySnapshot(); s.level=68; s.status=2; s.plugged=2;
        s.voltage=4.32; s.currentMa=2480.0; s.power=BatteryMath.powerWatts(s.voltage,s.currentMa);
        s.temperature=33.5; s.counterMah=3980.0; s.health=2; s.remainingMs=72*60000; s.sessionCapabilityWatts=100.0; s.timestamp=System.currentTimeMillis(); return s;
    }
    @Test public void nativeLayoutsAndPreviews() throws Exception {
        output.mkdirs();
        MonitorService.running=false;
        MainActivity activity=Robolectric.buildActivity(MainActivity.class).setup().get();
        BatterySnapshot s=fixture();
        ((GaugeView)field(activity,"gauge")).setSnapshot(s);
        ((TextView)field(activity,"state")).setText(s.stateWithMode());
        ((ImageView)field(activity,"headerBolt")).setColorFilter(GaugeView.ACCENT);
        ((TextView)field(activity,"eta")).setText(s.source()+"  ·  "+s.healthText());
        ((TextView)field(activity,"voltage")).setText(BatteryWidget.display(s.voltage,2,"V"));
        ((TextView)field(activity,"current")).setText(BatteryWidget.currentDisplay(s.currentMa));
        ((TextView)field(activity,"power")).setText(BatteryWidget.display(s.power,2,"W"));
        ((TextView)field(activity,"temperature")).setText(BatteryWidget.display(s.temperature,1,"°C"));
        ((TextView)field(activity,"updated")).setText("安卓原生布局预览 · 示例读数");
        View app=activity.findViewById(android.R.id.content);
        capture(app,411,914,"app-main-native-preview.png");
        Context c=activity;
        Prefs.get(c).edit().putBoolean("widget_mode_987654",false).commit();
        View widget=BatteryWidget.buildViews(c,987654,s).apply(c,null);
        ((TextView)widget.findViewById(R.id.widget_updated)).setText("示例读数");
        capture(widget,360,144,"widget-parameters-native-preview.png"); check(widget);
        capture(widget,360,180,"widget-tall-native-preview.png"); check(widget);
        // Run the shipped receiver's display-mode action and render the resulting state.
        new BatteryWidget().onReceive(c,new Intent(BatteryWidget.SWITCH).putExtra(android.appwidget.AppWidgetManager.EXTRA_APPWIDGET_ID,987654));
        Assert.assertTrue(Prefs.get(c).getBoolean("widget_mode_987654",false));
        View thermal=BatteryWidget.buildViews(c,987654,s).apply(c,null);
        ((TextView)thermal.findViewById(R.id.widget_updated)).setText("示例读数");
        capture(thermal,360,144,"widget-temperature-native-preview.png"); check(thermal);
        Assert.assertEquals("电池温度",((TextView)thermal.findViewById(R.id.widget_label1)).getText().toString());
        capture(thermal,250,110,"widget-temperature-minimum-native-preview.png");check(thermal);
        Prefs.get(c).edit().putBoolean("widget_mode_987654",false).commit();
        View minimum=BatteryWidget.buildViews(c,987654,s).apply(c,null);
        ((TextView)minimum.findViewById(R.id.widget_updated)).setText("示例读数");
        capture(minimum,250,110,"widget-minimum-native-preview.png"); check(minimum);
        // Unsupported readings must also fit the compact cards.
        BatterySnapshot missing=fixture();missing.currentMa=null;missing.voltage=null;missing.power=null;missing.temperature=null;
        View unknown=BatteryWidget.buildViews(c,987654,missing).apply(c,null);
        ((TextView)unknown.findViewById(R.id.widget_updated)).setText("无读数");
        capture(unknown,250,110,"widget-unsupported-native-preview.png"); check(unknown);
        // Exercise the shipped alert receiver with a running monitor and granted notifications.
        Shadows.shadowOf(activity.getApplication()).grantPermissions("android.permission.POST_NOTIFICATIONS");
        MonitorService.running=true;
        Prefs.get(c).edit().putBoolean("alert_enabled",true).putInt("alert_level",80).commit();
        Assert.assertTrue(BatteryWidget.alertActive(c));
        new BatteryWidget().onReceive(c,new Intent(BatteryWidget.ALERT));
        Assert.assertFalse(Prefs.get(c).getBoolean("alert_enabled",true));
        Assert.assertTrue("Disabling alerts should preserve telemetry",MonitorService.running);
        new BatteryWidget().onReceive(c,new Intent(BatteryWidget.ALERT));
        Assert.assertTrue(Prefs.get(c).getBoolean("alert_enabled",false));
        View armed=BatteryWidget.buildViews(c,987654,s).apply(c,null);
        ((TextView)armed.findViewById(R.id.widget_updated)).setText("示例读数");
        Assert.assertEquals("80% 提醒",((TextView)armed.findViewById(R.id.widget_monitor_label)).getText().toString());
        capture(armed,360,144,"widget-reminder-on-native-preview.png"); check(armed);
        s.plugged=0;s.status=BatteryManager.BATTERY_STATUS_DISCHARGING;s.power=-2.0;s.currentMa=-500.0;
        for(int level:new int[]{68,20,19,10,9,0}) {
            s.level=level;
            View idle=BatteryWidget.buildViews(c,987654,s).apply(c,null);
            ((TextView)idle.findViewById(R.id.widget_updated)).setText("示例读数");
            capture(idle,360,144,"widget-idle-"+level+"-native-preview.png");check(idle);
            Assert.assertFalse(((TextView)idle.findViewById(R.id.widget_status)).getText().toString().contains("快充"));
        }
        s.plugged=1;s.status=BatteryManager.BATTERY_STATUS_CHARGING;s.level=68;s.sessionCapabilityWatts=null;s.power=null;
        View unclassified=BatteryWidget.buildViews(c,987654,s).apply(c,null);
        ((TextView)unclassified.findViewById(R.id.widget_updated)).setText("示例读数");
        capture(unclassified,360,144,"widget-mode-unknown-native-preview.png");check(unclassified);
        Assert.assertTrue(((TextView)unclassified.findViewById(R.id.widget_status)).getText().toString().contains("档位未知"));
        MonitorService.running=false;
        Prefs.get(c).edit().remove("widget_mode_987654").commit();
    }
    private Object field(Object target,String name) throws Exception {Field f=target.getClass().getDeclaredField(name);f.setAccessible(true);return f.get(target);}
    private void capture(View view,int width,int height,String file) throws Exception {
        float d=view.getResources().getDisplayMetrics().density;
        int w=Math.round(width*d),h=Math.round(height*d);
        view.measure(View.MeasureSpec.makeMeasureSpec(w,View.MeasureSpec.EXACTLY),View.MeasureSpec.makeMeasureSpec(h,View.MeasureSpec.EXACTLY));
        view.layout(0,0,w,h);
        Bitmap bitmap=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888);
        Canvas canvas=new Canvas(bitmap); view.draw(canvas);
        try(FileOutputStream out=new FileOutputStream(new File(output,file))){Assert.assertTrue(bitmap.compress(Bitmap.CompressFormat.PNG,100,out));}
        bitmap.recycle();
    }
    private void check(View v) {
        Rect[] cards=new Rect[4]; int n=0;
        for(int id:new int[]{R.id.widget_card1,R.id.widget_card2,R.id.widget_card3,R.id.widget_card4}) {
            View card=v.findViewById(id);Rect r=new Rect(0,0,card.getWidth(),card.getHeight());
            ((ViewGroup)v).offsetDescendantRectToMyCoords(card,r);cards[n++]=r;
        }
        Assert.assertEquals(cards[0].left,cards[2].left);Assert.assertEquals(cards[0].right,cards[2].right);
        Assert.assertEquals(cards[1].left,cards[3].left);Assert.assertEquals(cards[1].right,cards[3].right);
        Assert.assertEquals(cards[0].top,cards[1].top);Assert.assertEquals(cards[2].top,cards[3].top);
        Assert.assertTrue(Math.abs(cards[0].height()-cards[2].height())<=1);
        Rect middle=rect(v,R.id.widget_switch),right=rect(v,R.id.widget_monitor);
        Assert.assertTrue("Left metric column and middle button must align",Math.abs(cards[0].left-middle.left)<=1&&Math.abs(cards[0].right-middle.right)<=1);
        Assert.assertTrue("Right metric column and right button must align",Math.abs(cards[1].left-right.left)<=1&&Math.abs(cards[1].right-right.right)<=1);
        Rect gauge=rect(v,R.id.widget_gauge),refresh=rect(v,R.id.widget_refresh);
        Assert.assertTrue("Gauge column and refresh button must align",Math.abs(gauge.left-refresh.left)<=1&&Math.abs(gauge.right-refresh.right)<=1);
        Rect updated=rect(v,R.id.widget_updated);
        Assert.assertTrue("Header text needs a safe trailing inset",v.getWidth()-updated.right>=17*v.getResources().getDisplayMetrics().density);
        for(int id:new int[]{R.id.widget_metric1,R.id.widget_metric2,R.id.widget_metric3,R.id.widget_metric4}) {
            TextView t=v.findViewById(id); Assert.assertTrue(t.getWidth()>0&&t.getHeight()>0);
            Assert.assertNotNull(t.getLayout());
            Assert.assertTrue("Clipped metric: "+t.getText(),t.getLayout().getLineWidth(0)<=t.getWidth()+1);
            Assert.assertTrue("Vertically clipped metric: "+t.getText(),t.getLayout().getHeight()<=t.getHeight()+1);
        }
        for(int id:new int[]{R.id.widget_refresh,R.id.widget_switch,R.id.widget_monitor}) {
            View b=v.findViewById(id); Assert.assertTrue(b.isClickable());
            Assert.assertTrue(b.getHeight()>=48*b.getResources().getDisplayMetrics().density);
        }
    }
    private Rect rect(View parent,int id) {
        View child=parent.findViewById(id);Rect r=new Rect(0,0,child.getWidth(),child.getHeight());
        ((ViewGroup)parent).offsetDescendantRectToMyCoords(child,r);return r;
    }
    @Test public void chargingTruthAndColorBoundaries() {
        Assert.assertEquals(GaugeView.ACCENT,GaugeView.ringColor(20));
        Assert.assertEquals(GaugeView.LOW,GaugeView.ringColor(19));
        Assert.assertEquals(GaugeView.LOW,GaugeView.ringColor(10));
        Assert.assertEquals(GaugeView.CRITICAL,GaugeView.ringColor(9));
        BatterySnapshot s=fixture();s.power=2.0;
        Assert.assertEquals("慢充",s.chargingLabel());
        s.sessionCapabilityWatts=null;s.power=100.0;
        Assert.assertEquals("超级快充",s.chargingLabel()); // app-defined power fallback, not a protocol claim
        s.protocolLabel="USB PD PPS";
        Assert.assertEquals("USB PD PPS",s.chargingLabel());
        s.plugged=0;Assert.assertFalse(s.isCharging());Assert.assertEquals("",s.chargingLabel());
        s.plugged=1;s.status=BatteryManager.BATTERY_STATUS_FULL;Assert.assertFalse(s.isCharging());
        s.status=BatteryManager.BATTERY_STATUS_NOT_CHARGING;Assert.assertFalse(s.isCharging());
        Assert.assertEquals("USB PD PPS",ChargeProtocol.describe("SDP DCP [PD_PPS] PD"));
        Assert.assertEquals("未明确当前类型（保留原始值）",ChargeProtocol.describe("SDP DCP PD PPS"));
        Assert.assertEquals("USB DCP（不代表完整快充协议）",ChargeProtocol.describe("USB_DCP"));
    }
    @Test @Config(qualifiers="en-rUS-w411dp-h914dp-xhdpi")
    public void englishLayouts() throws Exception {localizedLayouts("en","DianBaoBao","Charging","Voltage","Example");}
    @Test @Config(qualifiers="zh-rTW-w411dp-h914dp-xhdpi")
    public void traditionalLayouts() throws Exception {localizedLayouts("zh-Hant","電飽飽","正在充電","電池電壓","範例讀數");}
    @Test @Config(qualifiers="fr-rFR-w411dp-h914dp-xhdpi")
    public void unsupportedLanguageFallsBackToEnglish() throws Exception {
        localizedLayouts("fallback-fr","DianBaoBao","Charging","Voltage","Example");
        Assert.assertEquals("4,32 V",BatterySnapshot.value(4.32,2,"V"));
    }
    private void localizedLayouts(String language,String name,String charging,String voltageLabel,String example) throws Exception {
        output.mkdirs();MonitorService.running=false;
        MainActivity activity=Robolectric.buildActivity(MainActivity.class).setup().get();
        Assert.assertEquals(name,L.t(R.string.app_name));
        BatterySnapshot s=fixture();
        Assert.assertEquals(charging,s.state());
        ((GaugeView)field(activity,"gauge")).setSnapshot(s);
        ((TextView)field(activity,"state")).setText(s.stateWithMode());
        ((ImageView)field(activity,"headerBolt")).setColorFilter(GaugeView.ACCENT);
        ((TextView)field(activity,"eta")).setText(s.source()+" · "+s.healthText());
        ((TextView)field(activity,"voltage")).setText(BatteryWidget.display(s.voltage,2,"V"));
        ((TextView)field(activity,"current")).setText(BatteryWidget.currentDisplay(s.currentMa));
        ((TextView)field(activity,"power")).setText(BatteryWidget.display(s.power,2,"W"));
        ((TextView)field(activity,"temperature")).setText(BatteryWidget.display(s.temperature,1,"°C"));
        ((TextView)field(activity,"updated")).setText(example);
        capture(activity.findViewById(android.R.id.content),411,914,"app-"+language+"-native-preview.png");
        for(boolean thermal:new boolean[]{false,true}) {
            Prefs.get(activity).edit().putBoolean("widget_mode_987654",thermal).commit();
            View widget=BatteryWidget.buildViews(activity,987654,s).apply(activity,null);
            Assert.assertEquals(thermal?L.t(R.string.metric_temp):voltageLabel,((TextView)widget.findViewById(R.id.widget_label1)).getText().toString());
            ((TextView)widget.findViewById(R.id.widget_updated)).setText(example);
            capture(widget,360,144,"widget-"+language+(thermal?"-details":"")+"-native-preview.png");check(widget);
            // Use the production eight-character timestamp to check the narrowest header.
            ((TextView)widget.findViewById(R.id.widget_updated)).setText("09:56:40");
            capture(widget,250,110,"widget-"+language+(thermal?"-details":"")+"-minimum-native-preview.png");check(widget);
            TextView title=widget.findViewById(R.id.widget_status);
            Assert.assertTrue("Localized header is clipped",title.getLayout().getLineWidth(0)<=title.getWidth()+1);
            checkTextTree(widget);
        }
        Assert.assertTrue(s.eta().contains(L.duration(s.remainingMs)));
        MonitorService.refreshChannels(activity);
        Assert.assertEquals(L.t(R.string.channel_alert),activity.getSystemService(NotificationManager.class).getNotificationChannel("charge_alerts").getName());
        activity.finish();
    }
    private void checkTextTree(View view) {
        if(view instanceof TextView) {
            TextView t=(TextView)view;
            if(t.getLayout()!=null&&t.getText().length()>0) {
                Assert.assertTrue("Localized text is clipped: "+t.getText(),t.getLayout().getLineWidth(0)<=t.getWidth()-t.getPaddingLeft()-t.getPaddingRight()+1);
                Assert.assertTrue("Localized text is vertically clipped: "+t.getText(),t.getLayout().getHeight()<=t.getHeight()-t.getPaddingTop()-t.getPaddingBottom()+1);
            }
        }
        if(view instanceof ViewGroup)for(int i=0;i<((ViewGroup)view).getChildCount();i++)checkTextTree(((ViewGroup)view).getChildAt(i));
    }
    @Test public void liveLanguageChangeRefreshesResourcesAndChannels() {
        Application app=RuntimeEnvironment.getApplication();
        Assert.assertEquals("电饱饱",L.t(R.string.app_name));
        RuntimeEnvironment.setQualifiers("en-rUS-w411dp-h914dp-xhdpi");
        app.onConfigurationChanged(app.getResources().getConfiguration());
        new BatteryWidget().onReceive(app,new Intent(Intent.ACTION_LOCALE_CHANGED));
        Assert.assertEquals("Charging",fixture().state());
        Assert.assertEquals("Charge alerts",app.getSystemService(NotificationManager.class).getNotificationChannel("charge_alerts").getName());
        RuntimeEnvironment.setQualifiers("zh-rTW-w411dp-h914dp-xhdpi");
        app.onConfigurationChanged(app.getResources().getConfiguration());
        Assert.assertEquals("電飽飽",L.t(R.string.app_name));
        Assert.assertEquals("充電器",fixtureWithCharger().source());
    }
    private BatterySnapshot fixtureWithCharger(){BatterySnapshot s=fixture();s.plugged=1;return s;}
}
