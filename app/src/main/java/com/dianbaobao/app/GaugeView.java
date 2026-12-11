package com.dianbaobao.app;

import android.content.Context;
import android.graphics.*;
import android.view.View;

public final class GaugeView extends View {
    public static final int ACCENT = Color.rgb(53, 255, 146);
    public static final int LOW=0xFFFFA43B,CRITICAL=0xFFFF555B,IDLE=0xFF52685C;
    public static int ringColor(int level){return level>=0&&level<10?CRITICAL:level>=0&&level<20?LOW:ACCENT;}
    private BatterySnapshot snapshot;
    public GaugeView(Context c) { super(c); setLayerType(View.LAYER_TYPE_SOFTWARE, null); }
    public void setSnapshot(BatterySnapshot s) { snapshot = s; setContentDescription(L.t(R.string.battery_prefix) + (s.level < 0 ? L.t(R.string.unknown) : s.level + "%") + "，" + s.state()); invalidate(); }
    @Override protected void onDraw(Canvas canvas) { super.onDraw(canvas); drawGauge(canvas, getWidth(), getHeight(), snapshot); }
    public static Bitmap bitmap(BatterySnapshot s) {
        Bitmap b = Bitmap.createBitmap(480, 480, Bitmap.Config.ARGB_8888);
        drawGauge(new Canvas(b), 480, 480, s);
        return b;
    }
    public static Bitmap compactBitmap(BatterySnapshot s) {
        Bitmap b = Bitmap.createBitmap(480,480,Bitmap.Config.ARGB_8888);
        drawGauge(new Canvas(b),480,480,s,true);
        return b;
    }
    private static void drawGauge(Canvas c, int width, int height, BatterySnapshot s) {
        drawGauge(c,width,height,s,false);
    }
    private static void drawGauge(Canvas c,int width,int height,BatterySnapshot s,boolean compact) {
        c.save();
        float size = Math.min(width, height);
        c.translate((width - size) / 2f, (height - size) / 2f);
        c.scale(size / 320f, size / 320f);
        Paint p = new Paint(3);
        int color=ringColor(s==null?-1:s.level),rgb=color&0xFFFFFF;
        p.setShader(new RadialGradient(160, 160, 151, new int[]{0x06000000|rgb,0x16000000|rgb,rgb}, new float[]{0,.72f,1}, Shader.TileMode.CLAMP));
        c.drawCircle(160, 160, 152, p); p.setShader(null);
        p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(1.2f); p.setColor(0xFF264A37);
        c.drawCircle(160, 160, 142, p);
        p.setColor(0xFF20392C); c.drawCircle(160,160,112,p);
        p.setStrokeWidth(11); p.setStrokeCap(Paint.Cap.ROUND); p.setColor(color==LOW?0xFF4A3622:color==CRITICAL?0xFF4A2529:0xFF1D402C);
        RectF ring = new RectF(31, 31, 289, 289);
        c.drawArc(ring, -90, 360, false, p);
        if (s != null && s.level >= 0) {
            int light=color==ACCENT?0xFF73FFC3:color==LOW?0xFFFFCF88:0xFFFFA2A5;
            SweepGradient gradient = new SweepGradient(160,160,new int[]{light,color,color,light},null);
            Matrix matrix = new Matrix(); matrix.setRotate(-90,160,160); gradient.setLocalMatrix(matrix);
            p.setShader(gradient); p.setShadowLayer(14,0,0,0xA0000000|rgb);
            if (s.level > 0) c.drawArc(ring, -90, 360 * s.level / 100f, false, p);
            p.clearShadowLayer(); p.setShader(null);
            p.setColor(light); p.setStrokeWidth(2.2f);
            if (s.level > 0) c.drawArc(ring,-90,360*s.level/100f,false,p);
        }
        boolean charging=s!=null&&s.isCharging();
        p.setStyle(Paint.Style.FILL); p.setColor(charging?ACCENT:IDLE);
        Path bolt = new Path(); bolt.moveTo(165, 59); bolt.lineTo(146, 91); bolt.lineTo(159, 91); bolt.lineTo(154, 110); bolt.lineTo(177, 78); bolt.lineTo(164, 78); bolt.lineTo(170,59); bolt.close();
        if(charging)p.setShadowLayer(10,0,0,0x7535FF92);
        c.drawPath(bolt, p);
        p.clearShadowLayer();
        p.setTextAlign(Paint.Align.LEFT); p.setTypeface(Typeface.create("sans-serif-light", Typeface.NORMAL)); p.setColor(0xFFF1FFF6); p.setTextSize(compact?100:86);
        String value = s == null || s.level < 0 ? "—" : String.valueOf(s.level);
        float valueWidth = p.measureText(value);
        p.setTextSize(29); float percentWidth = p.measureText("%");
        float x = (320 - valueWidth - percentWidth - 4)/2f;
        p.setTextSize(compact?100:86); c.drawText(value,x,compact?198:190,p);
        p.setTextSize(29); p.setColor(0xFFCEE8D7); c.drawText("%",x+valueWidth+4,compact?194:186,p);
        p.setTextAlign(Paint.Align.CENTER); p.setTypeface(Typeface.create("sans-serif", Typeface.NORMAL)); p.setTextSize(15); p.setColor(0xFF96B39F);
        if(compact){p.setTextSize(22);c.drawText(L.t(R.string.app_name),160,242,p);c.restore();return;}
        String line1 = L.t(R.string.state_battery), line2 = L.t(R.string.feed_message);
        if (s != null && s.status == android.os.BatteryManager.BATTERY_STATUS_FULL) { line1=L.t(R.string.gauge_full); line2=L.t(R.string.gauge_fed); }
        else if (s != null && s.plugged != 0) {
            line1 = L.t(R.string.gauge_eta);
            if (s.remainingMs > 0) { line2=L.duration(s.remainingMs); }
            else line2 = L.t(R.string.system_unavailable);
        }
        c.drawText(line1,160,224,p); p.setTextSize(17); p.setColor(0xFFD1E6D7); c.drawText(line2,160,248,p);
        c.restore();
    }
}
