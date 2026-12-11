package com.dianbaobao.app;

import android.content.Context;
import java.util.Locale;

/** Resolve strings when used so widgets, services and Canvas labels share the app locale. */
final class L {
    private static Context app;
    static void init(Context context){app=context.getApplicationContext();}
    static String t(int id){return app.getString(id);}
    static Locale locale(){return app.getResources().getConfiguration().getLocales().get(0);}
    static String duration(long millis){
        long minutes=Math.max(1,(millis+59999)/60000);
        return minutes>=60 ? String.format(locale(),t(R.string.duration_hours_minutes),minutes/60,minutes%60)
            : String.format(locale(),t(R.string.duration_minutes),minutes);
    }
    static String mode(Double watts){
        switch(ChargeMode.band(watts)) {
            case ChargeMode.SLOW:return t(R.string.mode_slow);
            case ChargeMode.FAST:return t(R.string.mode_fast);
            case ChargeMode.SUPER:return t(R.string.mode_super);
            default:return t(R.string.mode_unknown);
        }
    }
}
