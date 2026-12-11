package com.dianbaobao.app;

import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.*;
import android.view.*;
import android.widget.*;

/** Native, accessible controls shared by the activity and system screensaver. */
final class StandbyPanel extends FrameLayout {
    final StandbyView instrument;
    private final LinearLayout controls;
    private final Handler handler=new Handler(Looper.getMainLooper());
    private final Runnable hide=this::hideControls;
    private final TextView nightButton;
    private final Runnable brightnessChanged;
    boolean night,analog;
    StandbyPanel(Context context,Runnable exit,Runnable brightness){
        super(context);brightnessChanged=brightness;setBackgroundColor(Color.BLACK);
        night=Prefs.get(context).getBoolean("standby_night",false);analog=Prefs.get(context).getBoolean("standby_analog",false);
        instrument=new StandbyView(context);addView(instrument,new LayoutParams(-1,-1));
        instrument.appearance(night,analog);instrument.setOnClickListener(v->showControls());
        controls=new LinearLayout(context);controls.setGravity(Gravity.CENTER_VERTICAL);
        nightButton=action(L.t(R.string.standby_night),v->{night=!night;Prefs.get(context).edit().putBoolean("standby_night",night).apply();applyAppearance();brightnessChanged.run();showControls();});
        action(L.t(R.string.standby_clock),v->{analog=!analog;Prefs.get(context).edit().putBoolean("standby_analog",analog).apply();applyAppearance();showControls();});
        action("×",v->exit.run()).setContentDescription(L.t(R.string.standby_exit));
        LayoutParams p=new LayoutParams(-2,dp(48),Gravity.TOP|Gravity.RIGHT);p.topMargin=dp(8);p.rightMargin=dp(14);addView(controls,p);
        setOnApplyWindowInsetsListener((v,i)->{v.setPadding(i.getSystemWindowInsetLeft(),i.getSystemWindowInsetTop(),i.getSystemWindowInsetRight(),i.getSystemWindowInsetBottom());return i;});
        applyAppearance();
    }
    private TextView action(String title,View.OnClickListener listener){
        TextView b=new TextView(getContext());b.setText(title);b.setTextSize(13);b.setGravity(Gravity.CENTER);b.setTextColor(0xFFD0E8D9);b.setSingleLine(true);b.setPadding(dp(16),0,dp(16),0);b.setMinWidth(dp(title.equals("×")?48:72));b.setFocusable(true);
        GradientDrawable d=new GradientDrawable();d.setColor(0xEE13251B);d.setCornerRadius(dp(24));d.setStroke(dp(1),0xFF2B4535);b.setBackground(d);b.setOnClickListener(listener);
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-2,dp(48));p.leftMargin=dp(8);controls.addView(b,p);return b;
    }
    private void applyAppearance(){
        instrument.appearance(night,analog);nightButton.setSelected(night);nightButton.setText(L.t(night?R.string.standby_day:R.string.standby_night));
        for(int n=0;n<controls.getChildCount();n++){
            TextView b=(TextView)controls.getChildAt(n);b.setTextColor(night?0xFFEBA294:0xFFD0E8D9);
            GradientDrawable d=(GradientDrawable)b.getBackground();d.setColor(night?0xEE241411:0xEE13251B);d.setStroke(dp(1),night?0xFF513027:0xFF2B4535);
        }
    }
    void showControls(){controls.setVisibility(View.VISIBLE);handler.removeCallbacks(hide);handler.postDelayed(hide,8000);}
    void hideControls(){controls.setVisibility(View.INVISIBLE);handler.removeCallbacks(hide);}
    void dispose(){handler.removeCallbacksAndMessages(null);}
    @Override protected void onDetachedFromWindow(){dispose();super.onDetachedFromWindow();}
    private int dp(float n){return Math.round(n*getResources().getDisplayMetrics().density);}
}
