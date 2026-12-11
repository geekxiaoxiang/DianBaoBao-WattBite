package com.dianbaobao.app;

import android.app.*;
import android.appwidget.AppWidgetManager;
import android.content.*;
import android.graphics.*;
import android.graphics.drawable.*;
import android.os.*;
import android.view.*;
import android.widget.*;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.*;
import java.io.*;
import java.lang.reflect.*;
import java.util.concurrent.TimeUnit;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=34,qualifiers="zh-rCN-w411dp-h914dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@LooperMode(LooperMode.Mode.PAUSED)
public class GlassSheetTest {
    private ActivityController<MainActivity> controller;
    private MainActivity activity;
    @Before public void setup(){
        Application app=RuntimeEnvironment.getApplication();MonitorService.running=false;
        Prefs.get(app).edit().clear().putBoolean("alert_enabled",true).putInt("alert_level",80).commit();
        Shadows.shadowOf(app.getSystemService(BatteryManager.class)).setIntProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW,8170000);
        app.sendStickyBroadcast(new Intent(Intent.ACTION_BATTERY_CHANGED).putExtra(BatteryManager.EXTRA_PLUGGED,1)
            .putExtra(BatteryManager.EXTRA_STATUS,2).putExtra(BatteryManager.EXTRA_LEVEL,75).putExtra(BatteryManager.EXTRA_SCALE,100)
            .putExtra(BatteryManager.EXTRA_VOLTAGE,4330).putExtra(BatteryManager.EXTRA_TEMPERATURE,254).putExtra(BatteryManager.EXTRA_HEALTH,2));
        controller=Robolectric.buildActivity(MainActivity.class).setup();activity=controller.get();
    }
    @After public void finish(){if(controller!=null)controller.pause().stop().destroy();}
    private GlassSheet open(String method)throws Exception{
        Method m=MainActivity.class.getDeclaredMethod(method);m.setAccessible(true);m.invoke(activity);
        Field f=MainActivity.class.getDeclaredField("activeSheet");f.setAccessible(true);
        GlassSheet dialog=(GlassSheet)f.get(activity);Assert.assertNotNull(dialog);Assert.assertTrue(dialog.isShowing());return dialog;
    }
    @Test public void reminderDraftSavesOnlyWithDone()throws Exception{
        GlassSheet dialog=open("alertSettings");
        ((RadioButton)dialog.surface().findViewWithTag("glass-choice-1")).performClick();
        Assert.assertEquals(80,Prefs.get(activity).getInt("alert_level",0));
        dialog.actionButton(DialogInterface.BUTTON_NEGATIVE).performClick();
        Assert.assertEquals(80,Prefs.get(activity).getInt("alert_level",0));
        dialog=open("alertSettings");((RadioButton)dialog.surface().findViewWithTag("glass-choice-1")).performClick();
        dialog.actionButton(DialogInterface.BUTTON_POSITIVE).performClick();
        Assert.assertEquals(90,Prefs.get(activity).getInt("alert_level",0));Assert.assertTrue(Prefs.get(activity).getBoolean("alert_enabled",false));
        Assert.assertFalse(MonitorService.running);
    }
    @Test public void currentAdaptationCancelSaveAndRestore()throws Exception{
        GlassSheet dialog=open("currentSettings");
        ((RadioButton)dialog.surface().findViewWithTag("glass-unit-1")).performClick();((Switch)dialog.surface().findViewWithTag("glass-reverse")).performClick();
        dialog.actionButton(DialogInterface.BUTTON_NEGATIVE).performClick();
        Assert.assertFalse(Prefs.get(activity).getBoolean("current_is_ma",false));Assert.assertFalse(Prefs.get(activity).getBoolean("current_reverse",false));
        dialog=open("currentSettings");((RadioButton)dialog.surface().findViewWithTag("glass-unit-1")).performClick();((Switch)dialog.surface().findViewWithTag("glass-reverse")).performClick();
        dialog.actionButton(DialogInterface.BUTTON_POSITIVE).performClick();
        Assert.assertTrue(Prefs.get(activity).getBoolean("current_is_ma",false));Assert.assertTrue(Prefs.get(activity).getBoolean("current_reverse",false));
        dialog=open("currentSettings");dialog.actionButton(DialogInterface.BUTTON_NEUTRAL).performClick();
        Assert.assertFalse(Prefs.get(activity).contains("current_is_ma"));Assert.assertFalse(Prefs.get(activity).contains("current_reverse"));
    }
    @Test public void draggingGrabberDismissesWithoutSaving()throws Exception{
        GlassSheet dialog=open("alertSettings");((RadioButton)dialog.surface().findViewWithTag("glass-choice-1")).performClick();
        layoutSheet(dialog,411,914);View handle=dialog.surface().findViewWithTag("glass-grabber");int origin=dialog.getWindow().getAttributes().y;
        touch(handle,MotionEvent.ACTION_DOWN,0,0);touch(handle,MotionEvent.ACTION_MOVE,200,500);
        Assert.assertTrue(dialog.isShowing());Assert.assertEquals(origin-GlassSheet.dp(activity,200),dialog.getWindow().getAttributes().y);
        touch(handle,MotionEvent.ACTION_UP,200,1000);Shadows.shadowOf(Looper.getMainLooper()).idleFor(400,TimeUnit.MILLISECONDS);
        Assert.assertFalse(dialog.isShowing());Assert.assertEquals(80,Prefs.get(activity).getInt("alert_level",0));
    }
    @Test public void shortDragFollowsFingerAndSettlesBack()throws Exception{
        GlassSheet dialog=open("alertSettings");layoutSheet(dialog,411,914);View handle=dialog.surface().findViewWithTag("glass-grabber");int origin=dialog.getWindow().getAttributes().y;
        touch(handle,MotionEvent.ACTION_DOWN,0,0);touch(handle,MotionEvent.ACTION_MOVE,30,500);
        Assert.assertEquals(origin-GlassSheet.dp(activity,30),dialog.getWindow().getAttributes().y);
        touch(handle,MotionEvent.ACTION_UP,30,1000);Shadows.shadowOf(Looper.getMainLooper()).idleFor(400,TimeUnit.MILLISECONDS);
        Assert.assertTrue(dialog.isShowing());Assert.assertEquals(origin,dialog.getWindow().getAttributes().y);
        Assert.assertEquals(0,dialog.getWindow().getAttributes().flags&WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS);
        Assert.assertEquals(WindowManager.LayoutParams.WRAP_CONTENT,dialog.getWindow().getAttributes().height);
    }
    @Test public void cancelledDragReturnsWithoutClosing()throws Exception{
        GlassSheet dialog=open("alertSettings");layoutSheet(dialog,411,914);View handle=dialog.surface().findViewWithTag("glass-grabber");int origin=dialog.getWindow().getAttributes().y;
        touch(handle,MotionEvent.ACTION_DOWN,0,0);touch(handle,MotionEvent.ACTION_MOVE,200,500);touch(handle,MotionEvent.ACTION_CANCEL,200,1000);
        Shadows.shadowOf(Looper.getMainLooper()).idleFor(400,TimeUnit.MILLISECONDS);
        Assert.assertTrue(dialog.isShowing());Assert.assertEquals(origin,dialog.getWindow().getAttributes().y);
    }
    @Test public void newDragCanInterruptReboundWithoutJumping()throws Exception{
        GlassSheet dialog=open("alertSettings");layoutSheet(dialog,411,914);View handle=dialog.surface().findViewWithTag("glass-grabber");int origin=dialog.getWindow().getAttributes().y;
        touch(handle,MotionEvent.ACTION_DOWN,0,0);touch(handle,MotionEvent.ACTION_MOVE,30,500);touch(handle,MotionEvent.ACTION_UP,30,1000);
        Shadows.shadowOf(Looper.getMainLooper()).idleFor(80,TimeUnit.MILLISECONDS);int moving=dialog.getWindow().getAttributes().y;
        touch(handle,MotionEvent.ACTION_DOWN,0,1100);touch(handle,MotionEvent.ACTION_MOVE,20,1300);
        Assert.assertEquals(moving-GlassSheet.dp(activity,20),dialog.getWindow().getAttributes().y);
        touch(handle,MotionEvent.ACTION_CANCEL,20,1500);Shadows.shadowOf(Looper.getMainLooper()).idleFor(400,TimeUnit.MILLISECONDS);
        Assert.assertTrue(dialog.isShowing());Assert.assertEquals(origin,dialog.getWindow().getAttributes().y);
    }
    private void touch(View handle,int action,int distance,long elapsed){
        MotionEvent event=MotionEvent.obtain(0,elapsed,action,20,GlassSheet.dp(activity,distance),0);handle.dispatchTouchEvent(event);event.recycle();
    }
    @Test public void diagnosticCopiesOnlyOnExplicitAction()throws Exception{
        ClipboardManager clipboard=activity.getSystemService(ClipboardManager.class);clipboard.clearPrimaryClip();
        GlassSheet dialog=open("diagnostic");Assert.assertNull(clipboard.getPrimaryClip());
        dialog.actionButton(DialogInterface.BUTTON_POSITIVE).performClick();
        Assert.assertTrue(clipboard.getPrimaryClip().getItemAt(0).getText().toString().contains("CURRENT_NOW"));
    }
    @Test public void oneSheetAtATimeAndActivityCleanup()throws Exception{
        GlassSheet first=open("alertSettings"),second=open("currentSettings");Assert.assertFalse(first.isShowing());Assert.assertTrue(second.isShowing());
        controller.pause().stop().destroy();controller=null;Assert.assertFalse(second.isShowing());
    }
    @Test public void fallbackRemainsOpaqueWhenBlurDisabled()throws Exception{
        GlassSheet dialog=open("alertSettings");Method m=GlassSheet.class.getDeclaredMethod("applyBlur",boolean.class);m.setAccessible(true);m.invoke(dialog,false);
        int[] colors=((GradientDrawable)dialog.getWindow().getDecorView().getBackground()).getColors();
        Assert.assertNotNull(colors);for(int color:colors)Assert.assertEquals(255,Color.alpha(color));
    }
    @Test public void backgroundFrostingCanBeEnabledAndFullyDisabled()throws Exception{
        GlassSheet dialog=open("alertSettings");Method m=GlassSheet.class.getDeclaredMethod("applyBlur",boolean.class);m.setAccessible(true);
        m.invoke(dialog,true);WindowManager.LayoutParams enabled=dialog.getWindow().getAttributes();
        Assert.assertTrue((enabled.flags&WindowManager.LayoutParams.FLAG_BLUR_BEHIND)!=0);Assert.assertTrue(enabled.getBlurBehindRadius()>0);
        m.invoke(dialog,false);WindowManager.LayoutParams disabled=dialog.getWindow().getAttributes();
        Assert.assertEquals(0,disabled.flags&WindowManager.LayoutParams.FLAG_BLUR_BEHIND);Assert.assertEquals(0,disabled.getBlurBehindRadius());
    }
    @Test public void chineseSheetsRenderAndScroll()throws Exception{renderAll("zh",411,914);}
    @Test public void longContentScrollsWithoutLosingToolbar()throws Exception{
        GlassSheet dialog=open("showHelp");dialog.setMessage(L.t(R.string.help_body).repeat(6));
        capture(dialog,411,914,"long-content-zh-native-preview.png");
        ScrollView scroll=dialog.surface().findViewWithTag("glass-scroll");Assert.assertTrue(scroll.canScrollVertically(1));
        scroll.scrollTo(0,scroll.getChildAt(0).getHeight());Assert.assertTrue(scroll.getScrollY()>0);
        Assert.assertTrue(dialog.actionButton(DialogInterface.BUTTON_POSITIVE).getHeight()>=GlassSheet.dp(activity,48));
    }
    @Test public void scrollingBodyCannotPaintOverFixedHeader()throws Exception{
        for(String method:new String[]{"chargingDetails","diagnostic"}){
            GlassSheet dialog=open(method);TextView text=dialog.surface().findViewWithTag("glass-message");
            dialog.setMessage(text.getText()+"\n\n"+L.t(R.string.cap_explanation).repeat(3));layoutSheet(dialog,411,914);
            View viewport=dialog.surface().findViewWithTag("glass-scroll-viewport");ScrollView scroll=dialog.surface().findViewWithTag("glass-scroll");
            Bitmap before=panelBitmap(dialog);scroll.scrollTo(0,GlassSheet.dp(activity,180));Assert.assertTrue(scroll.getScrollY()>0);Bitmap after=panelBitmap(dialog);
            for(int y=0;y<viewport.getTop();y++)for(int x=0;x<before.getWidth();x++)Assert.assertEquals("Scrolled text must not enter the fixed header",before.getPixel(x,y),after.getPixel(x,y));
            boolean bodyChanged=false;
            for(int y=viewport.getTop();y<viewport.getBottom()&&!bodyChanged;y++)for(int x=0;x<before.getWidth();x++)if(before.getPixel(x,y)!=after.getPixel(x,y)){bodyChanged=true;break;}
            Assert.assertTrue("Body must really scroll",bodyChanged);
            boolean bottomHasText=false;
            for(int y=Math.max(viewport.getTop(),viewport.getBottom()-GlassSheet.dp(activity,100));y<viewport.getBottom()&&!bottomHasText;y++)
                for(int x=0;x<after.getWidth();x++)if(after.getPixel(x,y)==text.getCurrentTextColor()){bottomHasText=true;break;}
            Assert.assertTrue("Scrolling must fill the viewport without a blank lower region",bottomHasText);before.recycle();after.recycle();
            capture(dialog,411,914,method+"-scrolled-zh-native-preview.png");dialog.dismiss();
        }
    }
    private void layoutSheet(GlassSheet dialog,int width,int height){
        View surface=dialog.surface();int w=GlassSheet.dp(activity,width-24),h=GlassSheet.dp(activity,height-18);
        surface.measure(View.MeasureSpec.makeMeasureSpec(w,View.MeasureSpec.EXACTLY),View.MeasureSpec.makeMeasureSpec(h,View.MeasureSpec.AT_MOST));surface.layout(0,0,surface.getMeasuredWidth(),surface.getMeasuredHeight());
    }
    private Bitmap panelBitmap(GlassSheet dialog){
        View surface=dialog.surface();Bitmap bitmap=Bitmap.createBitmap(surface.getWidth(),surface.getHeight(),Bitmap.Config.ARGB_8888);Canvas canvas=new Canvas(bitmap);
        Drawable background=dialog.getWindow().getDecorView().getBackground();background.setBounds(0,0,surface.getWidth(),surface.getHeight());background.draw(canvas);surface.draw(canvas);return bitmap;
    }
    @Test @Config(qualifiers="en-rUS-w320dp-h640dp-xhdpi") public void englishNarrowSheetsRenderAndScroll()throws Exception{renderAll("en",320,640);}
    @Test @Config(qualifiers="zh-rTW-w411dp-h914dp-xhdpi") public void traditionalSheetsRenderAndScroll()throws Exception{renderAll("hant",411,914);}
    private void renderAll(String locale,int width,int height)throws Exception{
        Shadows.shadowOf(AppWidgetManager.getInstance(activity)).setRequestPinAppWidgetSupported(false);
        for(String method:new String[]{"alertSettings","currentSettings","chargingDetails","diagnostic","showHelp","pinWidget"}){
            GlassSheet dialog=open(method);
            if(method.equals("currentSettings"))((Switch)dialog.surface().findViewWithTag("glass-reverse")).performClick();
            capture(dialog,width,height,method+"-"+locale+"-native-preview.png");
            Assert.assertTrue(dialog.actionButton(DialogInterface.BUTTON_NEGATIVE).getHeight()>=GlassSheet.dp(activity,48));
            Assert.assertTrue(dialog.actionButton(DialogInterface.BUTTON_POSITIVE).getHeight()>=GlassSheet.dp(activity,48));
            for(int action:new int[]{DialogInterface.BUTTON_POSITIVE,DialogInterface.BUTTON_NEGATIVE,DialogInterface.BUTTON_NEUTRAL}){
                Button button=dialog.actionButton(action);if(button==null||button.getVisibility()!=View.VISIBLE)continue;
                Assert.assertTrue("No portrait oval: "+button.getText(),button.getWidth()>=button.getHeight());
                if("×".contentEquals(button.getText()))Assert.assertEquals(button.getHeight(),button.getWidth());
                else Assert.assertTrue("Text actions use horizontal capsules",button.getWidth()>button.getHeight());
                Assert.assertTrue("Button label fits: "+button.getText(),button.getPaint().measureText(button.getText().toString())<=button.getWidth()-button.getPaddingLeft()-button.getPaddingRight()+1);
            }
            ScrollView scroll=dialog.surface().findViewWithTag("glass-scroll");
            if(scroll.getChildAt(0).getHeight()>scroll.getHeight()){scroll.scrollTo(0,scroll.getChildAt(0).getHeight());Assert.assertTrue(scroll.getScrollY()>0);}
            dialog.dismiss();
        }
    }
    private void capture(GlassSheet dialog,int width,int height,String filename)throws Exception{
        int w=GlassSheet.dp(activity,width),h=GlassSheet.dp(activity,height),margin=GlassSheet.dp(activity,12),bottom=GlassSheet.dp(activity,18);
        View main=activity.findViewById(android.R.id.content);main.measure(View.MeasureSpec.makeMeasureSpec(w,View.MeasureSpec.EXACTLY),View.MeasureSpec.makeMeasureSpec(h,View.MeasureSpec.EXACTLY));main.layout(0,0,w,h);
        View surface=dialog.surface();surface.measure(View.MeasureSpec.makeMeasureSpec(w-2*margin,View.MeasureSpec.EXACTLY),View.MeasureSpec.makeMeasureSpec(h-bottom,View.MeasureSpec.AT_MOST));surface.layout(0,0,surface.getMeasuredWidth(),surface.getMeasuredHeight());
        Assert.assertTrue("Sheet fits viewport",surface.getHeight()<h-bottom);
        Bitmap bitmap=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888);Canvas canvas=new Canvas(bitmap);main.draw(canvas);canvas.drawColor(0x66000000);
        canvas.save();canvas.translate(margin,h-bottom-surface.getHeight());
        Drawable background=dialog.getWindow().getDecorView().getBackground();background.setBounds(0,0,surface.getWidth(),surface.getHeight());background.draw(canvas);surface.draw(canvas);canvas.restore();
        File output=new File(System.getProperty("dianbaobao.output"));output.mkdirs();
        try(FileOutputStream stream=new FileOutputStream(new File(output,filename))){bitmap.compress(Bitmap.CompressFormat.PNG,100,stream);}bitmap.recycle();
        Bitmap panel=Bitmap.createBitmap(surface.getWidth(),surface.getHeight(),Bitmap.Config.ARGB_8888);Canvas panelCanvas=new Canvas(panel);background.draw(panelCanvas);surface.draw(panelCanvas);
        try(FileOutputStream stream=new FileOutputStream(new File(output,filename.replace("-native-preview.png","-sheet-native-preview.png")))){panel.compress(Bitmap.CompressFormat.PNG,100,stream);}panel.recycle();
    }
}
