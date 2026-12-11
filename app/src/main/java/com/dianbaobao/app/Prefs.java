package com.dianbaobao.app;

import android.content.Context;
import android.content.SharedPreferences;

final class Prefs {
    static SharedPreferences get(Context context) { return context.getSharedPreferences("dianbaobao", Context.MODE_PRIVATE); }
}
