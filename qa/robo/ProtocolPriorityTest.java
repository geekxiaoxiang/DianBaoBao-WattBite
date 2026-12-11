package com.dianbaobao.app;

import android.app.Application;
import android.content.Intent;
import android.graphics.*;
import android.os.*;
import android.view.View;
import android.widget.TextView;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.*;
import java.io.*;
import java.lang.reflect.Field;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=34,qualifiers="zh-rCN-w411dp-h914dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@LooperMode(LooperMode.Mode.PAUSED)
public class ProtocolPriorityTest {
    @Test public void onlyActiveRecognizableTypesCanReplacePowerBands(){
        Assert.assertEquals("USB PD PPS",ChargeProtocol.label("SDP DCP [PD_PPS] PD"));
        Assert.assertEquals("USB PD",ChargeProtocol.label("PD"));
        Assert.assertEquals("QC 3",ChargeProtocol.label("USB_HVDCP_3"));
        Assert.assertNull(ChargeProtocol.label("DCP"));
        Assert.assertNull(ChargeProtocol.label("SDP"));
        Assert.assertNull(ChargeProtocol.label("TYPE_C"));
        Assert.assertNull(ChargeProtocol.label("SDP DCP PD PPS"));
        Assert.assertNull(ChargeProtocol.label("[PD] [PPS]"));
        Assert.assertNull(ChargeProtocol.label("3"));
        Assert.assertNull(ChargeProtocol.label("vendor_unsupported"));
        Assert.assertEquals("USB PD PPS",ChargeProtocol.preferredLabel("DCP","SDP DCP [PD_PPS] PD","3"));
    }
    private BatterySnapshot fixture(){
        BatterySnapshot s=new BatterySnapshot();s.level=75;s.plugged=1;s.status=BatteryManager.BATTERY_STATUS_CHARGING;
        s.power=35.38;s.voltage=4.33;s.currentMa=8170.0;s.temperature=25.4;s.timestamp=System.currentTimeMillis();
        return s;
    }
    @Test public void snapshotAndWidgetUseTheSamePriorityAndBoundaryRules()throws Exception{
        Application app=RuntimeEnvironment.getApplication();
        BatterySnapshot s=fixture();
        double[] watts={0,10,10.01,25,25.01,35.38};
        int[] expected={R.string.mode_slow,R.string.mode_slow,R.string.mode_fast,R.string.mode_fast,R.string.mode_super,R.string.mode_super};
        for(int i=0;i<watts.length;i++){
            s.power=watts[i];s.sessionCapabilityWatts=100.0;
            Assert.assertEquals(L.t(expected[i]),s.chargingLabel()); // capability hints must not override fallback power
            View widget=BatteryWidget.buildViews(app,812,s).apply(app,null);
            Assert.assertEquals(s.stateWithMode(),((TextView)widget.findViewById(R.id.widget_status)).getText().toString());
            Assert.assertFalse(s.chargingLabel().contains("估"));
        }
        s.protocolLabel="USB PD PPS";s.power=2.0;
        Assert.assertEquals("USB PD PPS",s.chargingLabel());
        View protocol=BatteryWidget.buildViews(app,812,s).apply(app,null);
        Assert.assertEquals(s.stateWithMode(),((TextView)protocol.findViewById(R.id.widget_status)).getText().toString());
        s.protocolLabel=null;s.power=null;Assert.assertEquals(L.t(R.string.mode_unknown),s.chargingLabel());
        s.power=-2.0;Assert.assertEquals(L.t(R.string.mode_unknown),s.chargingLabel());
        s.protocolLabel="USB PD PPS";s.plugged=0;Assert.assertEquals("",s.chargingLabel());
        s.plugged=1;s.status=BatteryManager.BATTERY_STATUS_FULL;Assert.assertEquals("",s.chargingLabel());
    }
    @Test public void foregroundReadWithNoProtocolShowsThePowerBand()throws Exception{
        Application app=RuntimeEnvironment.getApplication();MonitorService.running=false;
        Prefs.get(app).edit().clear().commit();
        Shadows.shadowOf(app.getSystemService(BatteryManager.class)).setIntProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW,8170000);
        app.sendStickyBroadcast(new Intent(Intent.ACTION_BATTERY_CHANGED)
                .putExtra(BatteryManager.EXTRA_PLUGGED,1).putExtra(BatteryManager.EXTRA_STATUS,2)
                .putExtra(BatteryManager.EXTRA_LEVEL,75).putExtra(BatteryManager.EXTRA_SCALE,100)
                .putExtra(BatteryManager.EXTRA_VOLTAGE,4330).putExtra(BatteryManager.EXTRA_TEMPERATURE,254));
        ActivityController<MainActivity> controller=Robolectric.buildActivity(MainActivity.class).setup();
        try {
            Field field=MainActivity.class.getDeclaredField("state");field.setAccessible(true);
            Assert.assertEquals(L.t(R.string.state_charging)+"   "+L.t(R.string.mode_super),((TextView)field.get(controller.get())).getText().toString());
            capture(controller.get().findViewById(android.R.id.content),411,914,"app-main-power-fallback-native-preview.png");
        } finally {controller.pause().stop().destroy();}
    }
    @Test public void powerAndProtocolHeadersFitCompactWidget()throws Exception{headers();}
    @Test @Config(qualifiers="en-rUS-w411dp-h914dp-xhdpi") public void englishProtocolHeadersFit()throws Exception{headers();}
    private void headers()throws Exception{
        Application app=RuntimeEnvironment.getApplication();BatterySnapshot s=fixture();
        for(String type:new String[]{"slow","fast","super","protocol"}){
            s.protocolLabel=type.equals("protocol")?"USB PD PPS":null;
            s.power=type.equals("slow")?8.0:type.equals("fast")?18.0:35.38;
            View widget=BatteryWidget.buildViews(app,812,s).apply(app,null);
            ((TextView)widget.findViewById(R.id.widget_updated)).setText("12:34:56");
            for(int width:new int[]{360,250}){
                capture(widget,width,width==360?144:110,"widget-"+type+"-"+L.locale().getLanguage()+"-"+width+"-native-preview.png");
                TextView status=widget.findViewById(R.id.widget_status);
                Assert.assertTrue("Status text must fit: "+status.getText(),status.getPaint().measureText(status.getText().toString())<=status.getWidth()-status.getPaddingLeft()-status.getPaddingRight()+1);
            }
        }
    }
    private void capture(View view,int width,int height,String filename)throws Exception{
        float d=view.getResources().getDisplayMetrics().density;int w=Math.round(width*d),h=Math.round(height*d);
        view.measure(View.MeasureSpec.makeMeasureSpec(w,View.MeasureSpec.EXACTLY),View.MeasureSpec.makeMeasureSpec(h,View.MeasureSpec.EXACTLY));
        view.layout(0,0,w,h);Bitmap bitmap=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888);view.draw(new Canvas(bitmap));
        File directory=new File(System.getProperty("dianbaobao.output"));directory.mkdirs();
        try(FileOutputStream out=new FileOutputStream(new File(directory,filename))){Assert.assertTrue(bitmap.compress(Bitmap.CompressFormat.PNG,100,out));}
        bitmap.recycle();
    }
}
