package com.dianbaobao.app;

import android.app.Activity;
import android.app.Dialog;
import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.content.Context;
import android.content.DialogInterface;
import android.content.res.ColorStateList;
import android.graphics.*;
import android.graphics.drawable.*;
import android.os.Build;
import android.os.Bundle;
import android.view.*;
import android.widget.*;
import java.util.function.Consumer;

/** App-owned floating sheets. System permission windows are left to Android. */
final class GlassSheet extends Dialog {
    static final int INK=0xFFF0FFF6,MUTED=0xFFADC2B2,GREEN=0xFF45FFA5;
    private final Builder config;
    private LinearLayout surface;
    private TextView message;
    private LimitedScroll body;
    private Button positive,negative,neutral;
    private WindowManager manager;
    private boolean blurRegistered;
    private int restingY;
    private SheetDrag drag;
    private final Consumer<Boolean> blurListener=this::applyBlur;

    private GlassSheet(Builder builder) {
        super(builder.owner,R.style.GlassSheetTheme);
        config=builder;setOwnerActivity(builder.owner);setCancelable(true);setCanceledOnTouchOutside(true);
    }
    @Override protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        Context c=getContext();
        surface=new LinearLayout(c);surface.setOrientation(LinearLayout.VERTICAL);
        surface.setClipChildren(true);surface.setClipToPadding(false);
        surface.setPadding(dp(c,18),dp(c,11),dp(c,18),dp(c,18));surface.setTag("glass-surface");
        FrameLayout grabArea=new FrameLayout(c);grabArea.setTag("glass-grabber");grabArea.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        View handle=new View(c);handle.setBackground(shape(c,0x557F9C88,3));
        FrameLayout.LayoutParams hp=new FrameLayout.LayoutParams(dp(c,32),dp(c,4),Gravity.TOP|Gravity.CENTER_HORIZONTAL);grabArea.addView(handle,hp);
        surface.addView(grabArea,new LinearLayout.LayoutParams(-1,dp(c,28)));
        drag=new SheetDrag();grabArea.setOnTouchListener(drag);
        LinearLayout toolbar=new LinearLayout(c);toolbar.setGravity(Gravity.CENTER_VERTICAL);toolbar.setMinimumHeight(dp(c,54));
        toolbar.setClipChildren(false);toolbar.setClipToPadding(false);
        toolbar.setTag("glass-toolbar");
        negative=action(c,config.negative==null?"×":config.negative,false);
        negative.setTag("glass-cancel");negative.setContentDescription(config.negative==null?L.t(R.string.off):config.negative);
        negative.setOnClickListener(v->perform(DialogInterface.BUTTON_NEGATIVE));toolbar.addView(negative);
        TextView title=label(c,config.title,18,INK);title.setGravity(Gravity.CENTER);title.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));title.setMaxLines(2);
        title.setAutoSizeTextTypeUniformWithConfiguration(13,18,1,android.util.TypedValue.COMPLEX_UNIT_SP);title.setTag("glass-title");
        toolbar.addView(title,new LinearLayout.LayoutParams(0,dp(c,54),1));
        positive=action(c,config.positive==null?"":config.positive,true);positive.setTag("glass-confirm");
        if(config.positive==null){positive.setVisibility(View.INVISIBLE);positive.setEnabled(false);}
        positive.setOnClickListener(v->perform(DialogInterface.BUTTON_POSITIVE));toolbar.addView(positive);
        surface.addView(toolbar,new LinearLayout.LayoutParams(-1,-2));
        body=new LimitedScroll(c);body.setFillViewport(false);body.setVerticalScrollBarEnabled(false);body.setTag("glass-scroll");
        LinearLayout content=new LinearLayout(c);content.setOrientation(LinearLayout.VERTICAL);content.setClipChildren(false);content.setClipToPadding(false);content.setPadding(dp(c,2),dp(c,9),dp(c,2),dp(c,7));
        message=label(c,config.message,14,MUTED);message.setTextIsSelectable(true);message.setLineSpacing(dp(c,4),1);message.setTag("glass-message");
        if(config.message==null||config.message.isEmpty())message.setVisibility(View.GONE);
        LinearLayout.LayoutParams mp=new LinearLayout.LayoutParams(-1,-2);mp.bottomMargin=dp(c,14);content.addView(message,mp);
        if(config.choices!=null)content.addView(choiceList(c),new LinearLayout.LayoutParams(-1,-2));
        if(config.custom!=null)content.addView(config.custom,new LinearLayout.LayoutParams(-1,-2));
        body.addView(content,new ScrollView.LayoutParams(-1,-2));
        BodyViewport viewport=new BodyViewport(c);viewport.setTag("glass-scroll-viewport");viewport.addView(body,new FrameLayout.LayoutParams(-1,-2));
        surface.addView(viewport,new LinearLayout.LayoutParams(-1,-2));
        if(config.neutral!=null){
            neutral=action(c,config.neutral,false);neutral.setBackground(capsule(c,0x9A344D3B,0xA3213828,24,0x246B9578));neutral.setTag("glass-secondary");
            neutral.setOnClickListener(v->perform(DialogInterface.BUTTON_NEUTRAL));
            LinearLayout.LayoutParams np=new LinearLayout.LayoutParams(-1,dp(c,48));np.topMargin=dp(c,12);surface.addView(neutral,np);
        }
        setContentView(surface);
        Window window=getWindow();window.getDecorView().setPadding(0,0,0,0);window.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
        window.setDimAmount(.34f);window.setGravity(Gravity.BOTTOM);window.setClipToOutline(true);
        window.setNavigationBarColor(0xFF090F0C);applyBlur(false);window.setElevation(dp(c,18));
    }
    @Override protected void onStart(){
        super.onStart();
        Context c=getContext();Window window=getWindow();
        int width=Math.min(c.getResources().getDisplayMetrics().widthPixels-dp(c,24),dp(c,560));
        body.maxHeight=Math.max(dp(c,100),Math.round(c.getResources().getDisplayMetrics().heightPixels*.82f)-dp(c,130+(neutral!=null?60:0)));
        body.requestLayout();
        window.setLayout(width,WindowManager.LayoutParams.WRAP_CONTENT);
        restingY=dp(c,16);WindowManager.LayoutParams placement=window.getAttributes();placement.y=restingY;window.setAttributes(placement);
        if(Build.VERSION.SDK_INT>=31){
            manager=config.owner.getSystemService(WindowManager.class);
            try{applyBlur(manager.isCrossWindowBlurEnabled());manager.addCrossWindowBlurEnabledListener(config.owner.getMainExecutor(),blurListener);blurRegistered=true;}
            catch(RuntimeException ignored){applyBlur(false);}
        }
    }
    @Override protected void onStop(){
        if(drag!=null)drag.dispose();
        if(Build.VERSION.SDK_INT>=31&&blurRegistered){try{manager.removeCrossWindowBlurEnabledListener(blurListener);}catch(RuntimeException ignored){}blurRegistered=false;}
        super.onStop();
    }
    private void applyBlur(boolean requested){
        Window window=getWindow();if(window==null)return;
        boolean enabled=requested&&Build.VERSION.SDK_INT>=31;
        if(Build.VERSION.SDK_INT>=31){
            try{
                window.setBackgroundBlurRadius(enabled?dp(getContext(),28):0);
                WindowManager.LayoutParams attrs=window.getAttributes();attrs.setBlurBehindRadius(enabled?dp(getContext(),14):0);
                if(enabled)attrs.flags|=WindowManager.LayoutParams.FLAG_BLUR_BEHIND;
                else attrs.flags&=~WindowManager.LayoutParams.FLAG_BLUR_BEHIND;
                window.setAttributes(attrs);
            }catch(RuntimeException ignored){enabled=false;window.clearFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND);}
        }
        GradientDrawable glass=new GradientDrawable(GradientDrawable.Orientation.TL_BR,enabled?new int[]{0xD535513F,0xDE182D20}:new int[]{0xFF2C4535,0xFF15291D});
        glass.setCornerRadius(dp(getContext(),32));glass.setStroke(dp(getContext(),1),0x3DACC9B4);
        window.setBackgroundDrawable(glass);window.setDimAmount(enabled?.22f:.36f);
    }
    private View choiceList(Context c){
        RadioGroup group=new RadioGroup(c);group.setOrientation(LinearLayout.VERTICAL);styleCard(group);
        RadioButton[] buttons=new RadioButton[config.choices.length];
        for(int index=0;index<buttons.length;index++){
            RadioButton button=new RadioButton(c);button.setId(View.generateViewId());button.setTag("glass-choice-"+index);
            button.setButtonDrawable((Drawable)null);button.setText(config.choices[index]);button.setTextColor(INK);button.setTextSize(16);button.setGravity(Gravity.CENTER_VERTICAL);
            button.setMinHeight(dp(c,58));button.setPadding(dp(c,16),dp(c,12),dp(c,14),dp(c,12));button.setCompoundDrawablePadding(dp(c,8));button.setBackground(pill(c,0x00000000));
            buttons[index]=button;group.addView(button,new RadioGroup.LayoutParams(-1,-2));
            if(index<buttons.length-1){View line=new View(c);line.setBackgroundColor(0x207C9B86);RadioGroup.LayoutParams lp=new RadioGroup.LayoutParams(-1,dp(c,1));lp.leftMargin=dp(c,16);lp.rightMargin=dp(c,16);group.addView(line,lp);}
        }
        group.setOnCheckedChangeListener((g,id)->{
            for(int i=0;i<buttons.length;i++){
                boolean checked=buttons[i].getId()==id;buttons[i].setCompoundDrawablesRelativeWithIntrinsicBounds(null,null,new Tick(c,checked),null);
                buttons[i].setBackground(checked?capsule(c,0x2345FFA5,0x0733D98A,22,0x00000000):pill(c,0x00000000));
                if(checked){config.selected=i;if(config.choiceListener!=null)config.choiceListener.onClick(this,i);}
            }
        });
        group.check(buttons[config.selected].getId());return group;
    }
    private void perform(int which){
        DialogInterface.OnClickListener listener=which==DialogInterface.BUTTON_POSITIVE?config.onPositive:which==DialogInterface.BUTTON_NEGATIVE?config.onNegative:config.onNeutral;
        dismiss();if(listener!=null)listener.onClick(this,which);
    }
    void setMessage(CharSequence value){if(message!=null){message.setVisibility(View.VISIBLE);message.setText(value);}}
    Button actionButton(int which){return which==DialogInterface.BUTTON_POSITIVE?positive:which==DialogInterface.BUTTON_NEGATIVE?negative:neutral;}
    LinearLayout surface(){return surface;}

    static TextView label(Context c,CharSequence text,int size,int color){TextView v=new TextView(c);v.setText(text);v.setTextSize(size);v.setTextColor(color);return v;}
    private static Button action(Context c,CharSequence text,boolean primary){
        boolean icon="×".contentEquals(text);
        CharSequence display=text.toString().equals(L.t(R.string.open_settings))?L.t(R.string.glass_settings_short):text;
        Button v=new Button(c);v.setText(display);v.setContentDescription(text);v.setAllCaps(false);v.setTextSize(icon?22:14);v.setTextColor(primary?GREEN:MUTED);v.setGravity(Gravity.CENTER);
        v.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));
        int height=dp(c,48),width=icon?height:Math.min(dp(c,104),Math.max(dp(c,72),Math.round(v.getPaint().measureText(display.toString()))+dp(c,28)));
        v.setMinWidth(icon?height:dp(c,72));v.setMinimumWidth(icon?height:dp(c,72));v.setMinHeight(height);v.setMinimumHeight(height);
        v.setLayoutParams(new LinearLayout.LayoutParams(width,height));v.setMaxLines(1);v.setHorizontallyScrolling(false);v.setEllipsize(android.text.TextUtils.TruncateAt.END);
        v.setPadding(icon?0:dp(c,14),0,icon?0:dp(c,14),0);
        if(!icon)v.setAutoSizeTextTypeUniformWithConfiguration(11,14,1,android.util.TypedValue.COMPLEX_UNIT_SP);
        v.setBackground(primary?capsule(c,0xB33E654B,0xC123402D,24,0x4A86C89C):capsule(c,0xAB334B3B,0xB0203627,24,0x286A9276));lift(v,24,2);return v;
    }
    static GradientDrawable shape(Context c,int color,int radius){GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(c,radius));return d;}
    private static Drawable pill(Context c,int color){return new RippleDrawable(ColorStateList.valueOf(0x2945FFA5),shape(c,color,24),shape(c,0xFFFFFFFF,24));}
    private static GradientDrawable gradient(Context c,int top,int bottom,int radius,int border){
        GradientDrawable d=new GradientDrawable(GradientDrawable.Orientation.TL_BR,new int[]{top,bottom});d.setCornerRadius(dp(c,radius));
        if(border!=0)d.setStroke(dp(c,1),border);return d;
    }
    private static Drawable capsule(Context c,int top,int bottom,int radius,int border){return new RippleDrawable(ColorStateList.valueOf(0x2945FFA5),gradient(c,top,bottom,radius,border),shape(c,0xFFFFFFFF,radius));}
    static void styleCard(View view){view.setBackground(gradient(view.getContext(),0xC13A5543,0xB1233C2C,22,0x246F9C7C));lift(view,22,2);}
    private static void lift(View view,int radius,int elevation){
        view.setElevation(dp(view.getContext(),elevation));
        view.setOutlineProvider(new ViewOutlineProvider(){@Override public void getOutline(View v,Outline outline){outline.setRoundRect(0,0,v.getWidth(),v.getHeight(),dp(v.getContext(),radius));outline.setAlpha(1);}});
        if(Build.VERSION.SDK_INT>=28){view.setOutlineAmbientShadowColor(0x38000000);view.setOutlineSpotShadowColor(0x50000000);}
    }
    static int dp(Context c,float n){return Math.round(n*c.getResources().getDisplayMetrics().density);}

    /** Move the actual dialog window so its material, outline and shadow follow together. */
    private final class SheetDrag implements View.OnTouchListener {
        private float offset,origin,startOffset;
        private boolean tracking,prepared,hadNoLimits;
        private int previousHeight,previousAnimations,frameHeight;
        private VelocityTracker speed;
        private ValueAnimator settling;
        @Override public boolean onTouch(View handle,MotionEvent event){
            int action=event.getActionMasked();
            if(action==MotionEvent.ACTION_DOWN){
                stopAnimation();prepare();tracking=true;origin=event.getRawY();startOffset=offset;
                recycleSpeed();speed=VelocityTracker.obtain();record(event);return true;
            }
            if(!tracking)return true;
            if(action==MotionEvent.ACTION_POINTER_DOWN||action==MotionEvent.ACTION_CANCEL){
                tracking=false;recycleSpeed();settle(0,false);return true;
            }
            record(event);
            if(action==MotionEvent.ACTION_MOVE){move(startOffset+event.getRawY()-origin);return true;}
            if(action==MotionEvent.ACTION_UP){
                tracking=false;move(startOffset+event.getRawY()-origin);
                speed.computeCurrentVelocity(1000);float velocity=speed.getYVelocity();recycleSpeed();
                float threshold=Math.max(dp(getContext(),72),Math.min(dp(getContext(),160),surface.getHeight()*.25f));
                boolean close=offset>=threshold||(offset>dp(getContext(),24)&&velocity>dp(getContext(),1000));
                settle(close?Math.max(frameHeight,dp(getContext(),160))+restingY+dp(getContext(),24):0,close);
                if(offset==0)handle.performClick();return true;
            }
            return true;
        }
        private void prepare(){
            if(prepared)return;
            WindowManager.LayoutParams attrs=getWindow().getAttributes();previousHeight=attrs.height;previousAnimations=attrs.windowAnimations;
            hadNoLimits=(attrs.flags&WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS)!=0;
            attrs.flags|=WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS;
            frameHeight=Math.max(surface.getHeight(),getWindow().getDecorView().getHeight());
            if(frameHeight>0)attrs.height=frameHeight;
            prepared=true;getWindow().setAttributes(attrs);
        }
        private void record(MotionEvent event){
            MotionEvent absolute=MotionEvent.obtain(event);absolute.offsetLocation(event.getRawX()-event.getX(),event.getRawY()-event.getY());
            speed.addMovement(absolute);absolute.recycle();
        }
        private void move(float value){
            offset=Math.max(0,value);WindowManager.LayoutParams attrs=getWindow().getAttributes();attrs.y=restingY-Math.round(offset);getWindow().setAttributes(attrs);
        }
        private void settle(float target,boolean close){
            stopAnimation();
            if(!ValueAnimator.areAnimatorsEnabled()||Math.abs(offset-target)<1){move(target);finish(close);return;}
            ValueAnimator animation=ValueAnimator.ofFloat(offset,target);settling=animation;
            animation.setDuration(close?200:240);animation.setInterpolator(new android.view.animation.DecelerateInterpolator(1.7f));
            animation.addUpdateListener(a->move((Float)a.getAnimatedValue()));
            animation.addListener(new AnimatorListenerAdapter(){
                private boolean aborted;
                @Override public void onAnimationCancel(Animator a){aborted=true;}
                @Override public void onAnimationEnd(Animator a){if(settling==animation)settling=null;if(!aborted)finish(close);}
            });
            animation.start();
        }
        private void finish(boolean close){
            if(close){getWindow().setWindowAnimations(0);GlassSheet.this.cancel();return;}
            offset=0;
            if(prepared&&isShowing()){
                WindowManager.LayoutParams attrs=getWindow().getAttributes();attrs.y=restingY;attrs.height=previousHeight;attrs.windowAnimations=previousAnimations;
                if(!hadNoLimits)attrs.flags&=~WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS;
                getWindow().setAttributes(attrs);
            }
            prepared=false;
        }
        private void stopAnimation(){ValueAnimator current=settling;settling=null;if(current!=null)current.cancel();}
        private void recycleSpeed(){if(speed!=null){speed.recycle();speed=null;}}
        private void dispose(){tracking=false;stopAnimation();recycleSpeed();prepared=false;offset=0;}
    }

    static final class Segments extends RadioGroup {
        private final RadioButton[] items;
        Segments(Context c,String[] labels,int selected){
            super(c);setOrientation(HORIZONTAL);setClipChildren(false);setClipToPadding(false);setPadding(dp(c,4),dp(c,4),dp(c,4),dp(c,4));setBackground(gradient(c,0xFF0D2015,0xFF1A3022,24,0x203C684A));
            items=new RadioButton[labels.length];
            for(int i=0;i<labels.length;i++){
                RadioButton item=new RadioButton(c);items[i]=item;item.setId(View.generateViewId());item.setTag("glass-unit-"+i);
                item.setButtonDrawable((Drawable)null);item.setText(labels[i]);item.setTextColor(INK);item.setTextSize(14);item.setGravity(Gravity.CENTER);item.setPadding(dp(c,6),dp(c,8),dp(c,6),dp(c,8));
                item.setMinHeight(dp(c,44));item.setChecked(i==selected);addView(item,new RadioGroup.LayoutParams(0,-2,1));
            }
            check(items[selected].getId());setOnCheckedChangeListener((g,id)->redraw());redraw();
        }
        private void redraw(){for(RadioButton item:items){boolean checked=item.isChecked();item.setBackground(checked?capsule(getContext(),0xFF4B795B,0xFF2D513B,22,0x397DBB91):pill(getContext(),0x00000000));lift(item,22,checked?2:0);}}
        int selected(){for(int i=0;i<items.length;i++)if(items[i].isChecked())return i;return 0;}
    }
    static final class ToggleRow extends LinearLayout {
        final Switch toggle;
        ToggleRow(Context c,String title,String hint,boolean checked){
            super(c);setOrientation(HORIZONTAL);setGravity(Gravity.CENTER_VERTICAL);setPadding(dp(c,16),dp(c,13),dp(c,12),dp(c,13));styleCard(this);
            LinearLayout copy=new LinearLayout(c);copy.setOrientation(VERTICAL);copy.addView(label(c,title,15,INK));TextView note=label(c,hint,12,MUTED);note.setPadding(0,dp(c,5),dp(c,6),0);copy.addView(note);addView(copy,new LayoutParams(0,-2,1));
            toggle=new Switch(c);toggle.setTag("glass-reverse");toggle.setContentDescription(title);toggle.setShowText(false);toggle.setSplitTrack(false);toggle.setSwitchMinWidth(dp(c,48));
            GradientDrawable thumb=gradient(c,0xFFFFFFFF,0xFFD7F0DF,30,0x30FFFFFF);thumb.setSize(dp(c,24),dp(c,24));toggle.setThumbDrawable(thumb);
            StateListDrawable track=new StateListDrawable();GradientDrawable on=gradient(c,0xFF6AFFBB,0xFF28D886,30,0x45B1FFD1);on.setSize(dp(c,48),dp(c,28));GradientDrawable off=gradient(c,0xFF5E7966,0xFF384E40,30,0x305E826A);off.setSize(dp(c,48),dp(c,28));track.addState(new int[]{android.R.attr.state_checked},on);track.addState(new int[]{},off);toggle.setTrackDrawable(track);
            toggle.setThumbTintList(null);toggle.setTrackTintList(null);toggle.setChecked(checked);toggle.setMinHeight(dp(c,48));addView(toggle,new LayoutParams(dp(c,54),dp(c,48)));
            setOnClickListener(v->toggle.setChecked(!toggle.isChecked()));
        }
    }
    private static final class LimitedScroll extends ScrollView {
        int maxHeight=Integer.MAX_VALUE;
        LimitedScroll(Context c){super(c);setClipChildren(true);setClipToPadding(true);setOverScrollMode(View.OVER_SCROLL_NEVER);}
        @Override protected void onMeasure(int width,int height){super.onMeasure(width,View.MeasureSpec.makeMeasureSpec(Math.min(maxHeight,View.MeasureSpec.getMode(height)==View.MeasureSpec.UNSPECIFIED?maxHeight:View.MeasureSpec.getSize(height)),View.MeasureSpec.AT_MOST));}
    }
    private static final class BodyViewport extends FrameLayout {
        BodyViewport(Context c){super(c);setClipChildren(true);setClipToPadding(true);}
        @Override protected void onSizeChanged(int w,int h,int oldW,int oldH){super.onSizeChanged(w,h,oldW,oldH);setClipBounds(new Rect(0,0,w,h));}
        @Override protected void dispatchDraw(Canvas canvas){int save=canvas.save();canvas.clipRect(0,0,getWidth(),getHeight());super.dispatchDraw(canvas);canvas.restoreToCount(save);}
    }
    private static final class Tick extends Drawable {
        final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);final int size;final boolean checked;
        Tick(Context c,boolean selected){size=dp(c,19);checked=selected;paint.setColor(GREEN);paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(dp(c,2));paint.setStrokeCap(Paint.Cap.ROUND);paint.setStrokeJoin(Paint.Join.ROUND);}
        @Override public void draw(Canvas canvas){if(!checked)return;Rect b=getBounds();Path p=new Path();p.moveTo(b.left+size*.18f,b.top+size*.52f);p.lineTo(b.left+size*.43f,b.top+size*.76f);p.lineTo(b.left+size*.85f,b.top+size*.22f);canvas.drawPath(p,paint);}
        @Override public int getIntrinsicWidth(){return size;}@Override public int getIntrinsicHeight(){return size;}
        @Override public void setAlpha(int alpha){paint.setAlpha(alpha);}@Override public void setColorFilter(ColorFilter filter){paint.setColorFilter(filter);}@Override public int getOpacity(){return PixelFormat.TRANSLUCENT;}
    }
    static final class Builder {
        final Activity owner;String title="",message,positive,negative,neutral;View custom;String[] choices;int selected;
        DialogInterface.OnClickListener onPositive,onNegative,onNeutral,choiceListener;Consumer<GlassSheet> shown;
        Builder(Activity activity){owner=activity;}
        Builder setTitle(String value){title=value;return this;}Builder setMessage(String value){message=value;return this;}Builder setView(View value){custom=value;return this;}
        Builder setPositiveButton(String value,DialogInterface.OnClickListener listener){positive=value;onPositive=listener;return this;}
        Builder setNegativeButton(String value,DialogInterface.OnClickListener listener){negative=value;onNegative=listener;return this;}
        Builder setNeutralButton(String value,DialogInterface.OnClickListener listener){neutral=value;onNeutral=listener;return this;}
        Builder setSingleChoiceItems(String[] values,int checked,DialogInterface.OnClickListener listener){choices=values;selected=checked;choiceListener=listener;return this;}
        Builder onShown(Consumer<GlassSheet> listener){shown=listener;return this;}
        GlassSheet show(){GlassSheet dialog=new GlassSheet(this);dialog.show();if(shown!=null)shown.accept(dialog);return dialog;}
    }
}
