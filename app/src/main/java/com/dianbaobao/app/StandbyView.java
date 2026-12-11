package com.dianbaobao.app;

import android.content.Context;
import android.graphics.*;
import android.os.SystemClock;
import android.text.format.DateFormat;
import android.view.View;
import java.util.*;

/** A quiet, minute-resolution dashboard. No animation loop or synthetic telemetry. */
final class StandbyView extends View {
    private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect=new RectF();
    private BatterySnapshot snapshot;
    private long time=System.currentTimeMillis();
    private boolean night,analog;
    private int ink,muted,accent;
    StandbyView(Context context){super(context);setBackgroundColor(Color.BLACK);setFocusable(true);}
    void update(BatterySnapshot value,long now){
        snapshot=value;time=now;
        setContentDescription(DateFormat.getTimeFormat(getContext()).format(new Date(now))+", "+value.stateWithMode()+", "+(value.level<0?L.t(R.string.unknown):value.level+"%")+", "+BatterySnapshot.value(value.power,2,"W"));
        invalidate();
    }
    void appearance(boolean dark,boolean dial){night=dark;analog=dial;invalidate();}
    @Override protected void onDraw(Canvas c){
        super.onDraw(c);if(snapshot==null)return;
        ink=night?0xFFEBA294:0xFFE9FFF3;muted=night?0xFF9D6057:0xFF789589;accent=night?0xFFE17262:0xFF45FFA5;
        // System dreams may ignore requested orientation; rotate the instrument, not the phone settings.
        boolean portrait=getHeight()>getWidth();int save=c.save();
        if(portrait){c.translate(getWidth(),0);c.rotate(90);}
        float w=portrait?getHeight():getWidth(),h=portrait?getWidth():getHeight();
        float scale=Math.min(w/1000f,h/440f);c.translate((w-1000*scale)/2,(h-440*scale)/2);c.scale(scale,scale);
        long minute=SystemClock.elapsedRealtime()/60000;
        c.translate((minute%5-2)*1.5f,((minute/5)%5-2)*1.5f);
        text(c,"DIANBAOBAO",43,53,15,muted,Typeface.NORMAL);
        text(c,L.t(R.string.standby_title),43,78,12,muted,Typeface.NORMAL);
        paint.setColor(night?0xFF251614:0xFF14251C);paint.setStrokeWidth(1);c.drawLine(493,98,493,362,paint);
        Calendar cal=Calendar.getInstance();cal.setTimeInMillis(time);
        if(analog)dial(c,cal);else{
            boolean hours24=DateFormat.is24HourFormat(getContext());
            String clock=new java.text.SimpleDateFormat(hours24?"HH:mm":"h:mm",L.locale()).format(new Date(time));
            if(!hours24)text(c,new java.text.SimpleDateFormat("a",L.locale()).format(new Date(time)),43,143,18,accent,Typeface.NORMAL);
            textFit(c,clock,41,273,420,142,ink,Typeface.NORMAL);
        }
        String date=DateFormat.getBestDateTimePattern(L.locale(),"MMMEd");
        centered(c,new java.text.SimpleDateFormat(date,L.locale()).format(new Date(time)),250,365,20,muted);
        textFit(c,snapshot.stateWithMode(),530,98,423,20,ink,Typeface.BOLD);
        float cx=611,cy=228,r=77;
        paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(8);paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setColor(night?0xFF321B17:0xFF152B20);c.drawCircle(cx,cy,r,paint);
        int ring=night?accent:snapshot.level<0?muted:snapshot.level<10?0xFFFF665F:snapshot.level<20?0xFFFFB357:accent;
        paint.setColor(ring);rect.set(cx-r,cy-r,cx+r,cy+r);
        if(snapshot.level>0)c.drawArc(rect,-90,Math.min(100,snapshot.level)*3.6f,false,paint);
        paint.setStyle(Paint.Style.FILL);paint.setStrokeCap(Paint.Cap.BUTT);
        bolt(c,cx,175,snapshot.isCharging()?accent:muted);
        centered(c,snapshot.level<0?"—":snapshot.level+"%",cx,247,48,ink);
        centered(c,L.t(R.string.app_name),cx,279,12,muted);
        metric(c,710,134,L.t(R.string.metric_voltage),BatteryWidget.display(snapshot.voltage,2,"V"),false);
        metric(c,842,134,L.t(R.string.metric_current),BatteryWidget.currentDisplay(snapshot.currentMa),false);
        metric(c,710,234,L.t(R.string.metric_power),BatteryWidget.display(snapshot.power,2,"W"),true);
        metric(c,842,234,L.t(R.string.metric_temp),BatteryWidget.display(snapshot.temperature,1,"°C"),false);
        textFit(c,snapshot.source()+"  ·  "+L.t(R.string.battery_net_note),530,356,425,13,muted,Typeface.NORMAL);
        String stamp=DateFormat.getTimeFormat(getContext()).format(new Date(snapshot.timestamp));
        textFit(c,L.t(R.string.standby_updated)+" "+stamp,530,380,425,11,muted,Typeface.NORMAL);
        centered(c,L.t(R.string.standby_touch_hint),500,424,11,muted);
        c.restoreToCount(save);
    }
    private void metric(Canvas c,float x,float y,String label,CharSequence value,boolean active){
        rect.set(x,y,x+120,y+87);paint.setColor(night?0xFF160D0B:0xFF0B1711);c.drawRoundRect(rect,19,19,paint);
        paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(1);paint.setColor(night?0xFF362019:0xFF21382A);c.drawRoundRect(rect,19,19,paint);paint.setStyle(Paint.Style.FILL);
        textFit(c,label,x+13,y+25,94,13,muted,Typeface.NORMAL);
        textFit(c,value.toString(),x+13,y+63,96,23,active?accent:ink,Typeface.NORMAL);
    }
    private void dial(Canvas c,Calendar cal){
        float x=250,y=216,r=127;paint.setStrokeCap(Paint.Cap.ROUND);
        for(int i=0;i<60;i++){
            double a=i*Math.PI/30;float inner=r-(i%5==0?13:5);
            paint.setColor(i%5==0?ink:muted);paint.setStrokeWidth(i%5==0?3:1);
            c.drawLine(x+(float)Math.sin(a)*inner,y-(float)Math.cos(a)*inner,x+(float)Math.sin(a)*r,y-(float)Math.cos(a)*r,paint);
        }
        centered(c,"12",x,y-85,22,ink);centered(c,"3",x+95,y+8,22,ink);centered(c,"6",x,y+103,22,ink);centered(c,"9",x-95,y+8,22,ink);
        hand(c,x,y,(cal.get(Calendar.HOUR)+cal.get(Calendar.MINUTE)/60f)*30,62,7,ink);
        hand(c,x,y,cal.get(Calendar.MINUTE)*6,94,5,accent);
        paint.setColor(accent);c.drawCircle(x,y,6,paint);paint.setStrokeCap(Paint.Cap.BUTT);
    }
    private void hand(Canvas c,float x,float y,float deg,float length,float width,int color){
        double a=deg*Math.PI/180;paint.setColor(color);paint.setStrokeWidth(width);
        c.drawLine(x,y,x+(float)Math.sin(a)*length,y-(float)Math.cos(a)*length,paint);
    }
    private void bolt(Canvas c,float x,float y,int color){
        paint.setColor(color);Path p=new Path();p.moveTo(x+3,y-14);p.lineTo(x-9,y+2);p.lineTo(x-1,y+2);p.lineTo(x-3,y+15);p.lineTo(x+10,y-3);p.lineTo(x+2,y-3);p.close();c.drawPath(p,paint);
    }
    private void text(Canvas c,String value,float x,float y,float size,int color,int style){
        paint.setColor(color);paint.setTextSize(size);paint.setTypeface(Typeface.create("sans-serif-light",style));paint.setStyle(Paint.Style.FILL);c.drawText(value,x,y,paint);
    }
    private void textFit(Canvas c,String value,float x,float y,float width,float size,int color,int style){
        paint.setTypeface(Typeface.create("sans-serif-light",style));paint.setTextSize(size);float measured=paint.measureText(value);
        text(c,value,x,y,measured>width?size*width/measured:size,color,style);
    }
    private void centered(Canvas c,String value,float x,float y,float size,int color){
        paint.setTypeface(Typeface.create("sans-serif-light",Typeface.NORMAL));paint.setTextSize(size);text(c,value,x-paint.measureText(value)/2,y,size,color,Typeface.NORMAL);
    }
}
