package com.dianbaobao.app;

import android.Manifest;
import android.app.*;
import android.appwidget.AppWidgetManager;
import android.content.*;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.*;
import android.provider.Settings;
import android.view.*;
import android.widget.*;
import java.text.SimpleDateFormat;
import java.util.*;

public final class MainActivity extends Activity {
    private static final int BG = 0xFF090F0C, CARD = 0xFF132019, TEXT = 0xFFF0FFF6, MUTED = 0xFF91AA9A, ACCENT = 0xFF45FFA5;
    private LinearLayout root;
    private GaugeView gauge;
    private ImageView headerBolt;
    private TextView state, eta, voltage, current, power, temperature, monitor, updated, session, alertButton;
    private BatterySnapshot snapshot;
    private GlassSheet activeSheet;
    private boolean resumed,standbyOpening;
    private long landscapeSince;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable tick = new Runnable() { @Override public void run() { refresh(false); handler.postDelayed(this, 2000); } };

    @Override public void onCreate(Bundle bundle) {
        super.onCreate(bundle);
        getWindow().setStatusBarColor(BG); getWindow().setNavigationBarColor(BG);
        ScrollView scroll = new ScrollView(this); scroll.setBackgroundColor(BG); scroll.setFillViewport(true); scroll.setClipToPadding(false); scroll.setVerticalScrollBarEnabled(false);
        root = new LinearLayout(this); root.setOrientation(LinearLayout.VERTICAL); root.setPadding(dp(20), dp(18), dp(20), dp(24));
        scroll.addView(root, new ScrollView.LayoutParams(-1, -2));
        setContentView(scroll);
        scroll.setOnApplyWindowInsetsListener((v, insets) -> {
            v.setPadding(0, insets.getSystemWindowInsetTop(), 0, insets.getSystemWindowInsetBottom());
            return insets;
        });
        TextView eyebrow = text("B A T T E R Y   S T U D I O", 10, ACCENT); root.addView(eyebrow);
        LinearLayout titleRow = row(); titleRow.setGravity(Gravity.CENTER_VERTICAL);
        TextView title = text(L.t(R.string.app_name), 34, TEXT); title.setTypeface(null, Typeface.BOLD); title.setMaxLines(1); title.setAutoSizeTextTypeUniformWithConfiguration(22,34,1,android.util.TypedValue.COMPLEX_UNIT_SP);
        titleRow.addView(title, new LinearLayout.LayoutParams(0, dp(62), 1));
        TextView tag = text(L.t(R.string.tagline), 11, ACCENT); tag.setPadding(dp(13), dp(8), dp(13), dp(8)); tag.setBackground(bg(0xFF172F23, 20)); titleRow.addView(tag);
        root.addView(titleRow);
        root.addView(text(L.t(R.string.intro), 14, MUTED));

        LinearLayout hero = panel(16); hero.setBackground(getDrawable(R.drawable.widget_bg));
        LinearLayout heroHeader=row(); heroHeader.setGravity(Gravity.CENTER_VERTICAL);
        headerBolt=new ImageView(this); headerBolt.setImageResource(R.drawable.ic_bolt); heroHeader.addView(headerBolt,new LinearLayout.LayoutParams(dp(20),dp(25)));
        state = text(L.t(R.string.reading), 14, TEXT); state.setMaxLines(1); state.setAutoSizeTextTypeUniformWithConfiguration(10,14,1,android.util.TypedValue.COMPLEX_UNIT_SP); state.setTypeface(null,Typeface.BOLD); state.setPadding(dp(7),0,0,0); heroHeader.addView(state,new LinearLayout.LayoutParams(-1,dp(32))); state.setGravity(Gravity.CENTER_VERTICAL); hero.addView(heroHeader);
        LinearLayout heroData=row(); heroData.setGravity(Gravity.CENTER_VERTICAL);
        gauge = new GaugeView(this); heroData.addView(gauge, new LinearLayout.LayoutParams(0, dp(200),1.25f));
        LinearLayout heroMetrics=new LinearLayout(this); heroMetrics.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams metricParams=new LinearLayout.LayoutParams(0,dp(194),1); metricParams.leftMargin=dp(8); heroData.addView(heroMetrics,metricParams);
        voltage=heroMetric(heroMetrics,L.t(R.string.voltage)); current=heroMetric(heroMetrics,L.t(R.string.current)); power=heroMetric(heroMetrics,L.t(R.string.power)); temperature=heroMetric(heroMetrics,L.t(R.string.temperature));
        hero.addView(heroData,gap(8));
        eta = text("", 11, MUTED); eta.setGravity(Gravity.CENTER); hero.addView(eta, new LinearLayout.LayoutParams(-1, dp(26)));
        root.addView(hero, gap(16));
        TextView note = text(L.t(R.string.power_note), 11, MUTED); note.setLineSpacing(dp(3), 1); root.addView(note, gap(10));

        LinearLayout actions = row();
        monitor = button(L.t(R.string.start_monitor), true, v -> toggleMonitor()); actions.addView(monitor, weighted(1, 0));
        TextView refresh = button(L.t(R.string.refresh_action), false, v -> { refresh(true); Toast.makeText(this, L.t(R.string.refresh_done), Toast.LENGTH_SHORT).show(); }); actions.addView(refresh, weighted(.65f, 8)); root.addView(actions, gap(18));
        updated = text("", 11, MUTED); updated.setGravity(Gravity.CENTER); root.addView(updated, gap(8));

        LinearLayout desktop = panel(16); desktop.addView(text(L.t(R.string.desktop_title), 18, TEXT));
        TextView intro = text(L.t(R.string.desktop_intro), 13, MUTED); intro.setLineSpacing(dp(4), 1); desktop.addView(intro, gap(8));
        desktop.addView(button(L.t(R.string.add_widget), false, v -> pinWidget()), gap(12)); root.addView(desktop, gap(20));

        LinearLayout sampled = panel(16); sampled.addView(text(L.t(R.string.energy_title), 18, TEXT));
        session = text("", 13, MUTED); session.setLineSpacing(dp(4), 1); sampled.addView(session, gap(10));
        sampled.addView(text(L.t(R.string.energy_note), 11, MUTED), gap(10)); root.addView(sampled, gap(12));

        LinearLayout settings = panel(16); settings.addView(text(L.t(R.string.settings_title), 18, TEXT));
        alertButton = button("", false, v -> alertSettings()); settings.addView(alertButton, gap(12));
        settings.addView(button(L.t(R.string.current_settings), false, v -> currentSettings()), gap(8));
        settings.addView(button(L.t(R.string.standby_title), false, v -> standbySettings()), gap(8));
        settings.addView(button(L.t(R.string.charging_details_action), false, v -> chargingDetails()), gap(8));
        settings.addView(button(L.t(R.string.diagnostic_action), false, v -> diagnostic()), gap(8));
        settings.addView(button(L.t(R.string.help_action), false, v -> showHelp()), gap(8));
        root.addView(settings, gap(12));
        TextView footer = text(L.t(R.string.footer), 11, MUTED); footer.setGravity(Gravity.CENTER); footer.setLineSpacing(dp(5), 1); root.addView(footer, gap(22));
        refresh(true);
        handleIntent(getIntent());
    }
    @Override protected void onNewIntent(Intent i) { super.onNewIntent(i); setIntent(i); handleIntent(i); }
    private void handleIntent(Intent i) {
        if(i!=null&&i.getBooleanExtra("start_alert",false)) {
            i.removeExtra("start_alert");
            Prefs.get(this).edit().putBoolean("alert_enabled",true).apply();
            handler.post(this::startMonitor);
        }
        if (i != null && i.getBooleanExtra("start_monitor", false)) {
            i.removeExtra("start_monitor"); handler.post(this::startMonitor);
        }
    }
    @Override protected void onResume() { super.onResume(); resumed=true;standbyOpening=false;landscapeSince=0;handler.removeCallbacks(tick); handler.post(tick); }
    @Override protected void onPause() { resumed=false;landscapeSince=0;handler.removeCallbacks(tick); super.onPause(); }
    @Override protected void onDestroy() { handler.removeCallbacksAndMessages(null); if(activeSheet!=null)activeSheet.dismiss(); super.onDestroy(); }
    private void refresh(boolean widget) {
        snapshot = BatterySnapshot.read(this);
        gauge.setSnapshot(snapshot); state.setText(snapshot.stateWithMode()); eta.setText(snapshot.source()+"  ·  "+snapshot.healthText());
        headerBolt.setColorFilter(snapshot.isCharging()?GaugeView.ACCENT:GaugeView.IDLE);
        headerBolt.setContentDescription(snapshot.isCharging()?L.t(R.string.state_charging):L.t(R.string.not_charging));
        voltage.setText(BatteryWidget.display(snapshot.voltage, 2, "V"));
        current.setText(BatteryWidget.currentDisplay(snapshot.currentMa));
        power.setText(BatteryWidget.display(snapshot.power, 2, "W")); power.setTextColor(ACCENT);
        temperature.setText(BatteryWidget.display(snapshot.temperature, 1, "°C"));
        monitor.setText(MonitorService.running ? L.t(R.string.pause_monitor) : L.t(R.string.start_monitor));
        String time = new SimpleDateFormat("HH:mm:ss", L.locale()).format(new Date(snapshot.timestamp));
        String error = Prefs.get(this).getString("monitor_error", "");
        updated.setText(time + L.t(R.string.update_separator) + (MonitorService.running ? L.t(R.string.widget_monitor_active) : error.isEmpty() ? L.t(R.string.widget_manual) : L.t(R.string.monitor_retry)));
        int samples = Prefs.get(this).getInt("samples", 0);
        int valid = Prefs.get(this).getInt("valid_charge_samples", 0);
        float wh = Prefs.get(this).getFloat("sample_wh", 0);
        long start = Prefs.get(this).getLong("sample_start", 0);
        String startText = new SimpleDateFormat("MM-dd HH:mm", L.locale()).format(new Date(start));
        session.setText(samples == 0 ? L.t(R.string.samples_empty) : (valid == 0 ? L.t(R.string.samples_no_power) : String.format(L.locale(), L.t(R.string.sample_energy_format), wh)) + String.format(L.locale(), L.t(R.string.samples_format), samples, startText, MonitorService.running ? "" : L.t(R.string.paused_suffix)));
        alertButton.setText(L.t(R.string.alert_prefix)+(Prefs.get(this).getBoolean("alert_enabled",true)?Prefs.get(this).getInt("alert_level",80)+"% · "+(BatteryWidget.alertActive(this)?L.t(R.string.enabled):L.t(R.string.not_running)):L.t(R.string.off)));
        if (widget) BatteryWidget.updateAll(this, snapshot);
        maybeEnterStandby();
    }
    private void maybeEnterStandby(){
        boolean sideways=getResources().getConfiguration().orientation==android.content.res.Configuration.ORIENTATION_LANDSCAPE;
        if(snapshot==null||snapshot.plugged==0||!sideways)StandbyActivity.autoSuppressed=false;
        boolean eligible=resumed&&!standbyOpening&&snapshot!=null&&snapshot.plugged!=0
            &&Prefs.get(this).getBoolean("standby_auto",false)
            &&sideways&&!StandbyActivity.autoSuppressed
            &&(activeSheet==null||!activeSheet.isShowing());
        android.app.KeyguardManager keyguard=getSystemService(android.app.KeyguardManager.class);
        if(!eligible||(keyguard!=null&&keyguard.isKeyguardLocked())||SystemClock.elapsedRealtime()<StandbyActivity.autoBlockedUntil){landscapeSince=0;return;}
        long now=SystemClock.elapsedRealtime();if(landscapeSince==0){landscapeSince=now;return;}
        if(now-landscapeSince>=1500){standbyOpening=true;startActivity(new Intent(this,StandbyActivity.class));}
    }
    private void standbySettings(){
        LinearLayout content=new LinearLayout(this);content.setOrientation(LinearLayout.VERTICAL);
        GlassSheet.ToggleRow auto=new GlassSheet.ToggleRow(this,L.t(R.string.standby_auto),L.t(R.string.standby_auto_hint),Prefs.get(this).getBoolean("standby_auto",false));
        content.addView(auto);
        auto.toggle.setOnCheckedChangeListener((b,checked)->{Prefs.get(this).edit().putBoolean("standby_auto",checked).apply();StandbyActivity.autoSuppressed=false;});
        content.addView(button(L.t(R.string.standby_system),false,v->openScreensaverSettings()),gap(12));
        sheet().setTitle(L.t(R.string.standby_title)).setMessage(L.t(R.string.standby_intro)).setView(content)
            .setPositiveButton(L.t(R.string.standby_enter),(d,w)->{standbyOpening=true;startActivity(new Intent(this,StandbyActivity.class));})
            .setNegativeButton(L.t(R.string.off),null).show();
    }
    private void openScreensaverSettings(){
        try{startActivity(new Intent(Settings.ACTION_DREAM_SETTINGS));}
        catch(ActivityNotFoundException|SecurityException e){Toast.makeText(this,L.t(R.string.standby_no_settings),Toast.LENGTH_LONG).show();}
    }
    private void toggleMonitor() {
        if (MonitorService.running) { stopService(new Intent(this, MonitorService.class)); handler.postDelayed(() -> refresh(true), 250); }
        else startMonitor();
    }
    private void startMonitor() {
        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            sheet().setTitle(L.t(R.string.notification_permission_title))
                    .setMessage(L.t(R.string.notification_permission_body))
                    .setPositiveButton(L.t(R.string.continue_action), (d, w) -> requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 10))
                    .setNegativeButton(L.t(R.string.manual_action), null).show(); return;
        }
        if(Prefs.get(this).getBoolean("alert_enabled",true)&&!BatteryWidget.alertNotificationsAllowed(this)) {
            sheet().setTitle(L.t(R.string.enable_alert_title)).setMessage(L.t(R.string.enable_alert_body))
                .setPositiveButton(L.t(R.string.open_settings),(d,w)->appSettings())
                .setNeutralButton(L.t(R.string.monitor_only),(d,w)->{Prefs.get(this).edit().putBoolean("alert_enabled",false).apply();startMonitor();})
                .setNegativeButton(L.t(R.string.cancel),null).show();return;
        }
        try { if(Prefs.get(this).getBoolean("alert_enabled",true))MonitorService.startForAlert(this);else MonitorService.start(this); handler.postDelayed(() -> refresh(true), 400); }
        catch (RuntimeException e) { sheet().setTitle(L.t(R.string.monitor_failed_title)).setMessage(e.getClass().getSimpleName() + L.t(R.string.monitor_failed_body)).setPositiveButton(L.t(R.string.okay), null).show(); }
    }
    @Override public void onRequestPermissionsResult(int request, String[] permissions, int[] results) {
        super.onRequestPermissionsResult(request, permissions, results);
        if (request == 10 && results.length > 0) {
            if (results[0] == PackageManager.PERMISSION_GRANTED) startMonitor();
            else sheet().setTitle(L.t(R.string.manual_allowed_title))
                    .setMessage(L.t(R.string.manual_allowed_body))
                    .setPositiveButton(L.t(R.string.open_settings), (d, w) -> appSettings()).setNegativeButton(L.t(R.string.okay), null).show();
            refresh(true);
        }
    }
    private void pinWidget() {
        AppWidgetManager m = getSystemService(AppWidgetManager.class);
        if (m.isRequestPinAppWidgetSupported()) {
            boolean requested = m.requestPinAppWidget(new ComponentName(this, BatteryWidget.class), null, null);
            if (requested) return;
        }
        sheet().setTitle(L.t(R.string.pin_manual_title)).setMessage(L.t(R.string.pin_manual_body))
                .setPositiveButton(L.t(R.string.okay), null).show();
    }
    private void alertSettings() {
        String[] options = {L.t(R.string.alert_80), L.t(R.string.alert_90), L.t(R.string.alert_100), L.t(R.string.disable_alert)};
        int threshold=Prefs.get(this).getInt("alert_level",80);
        int[] selected={!Prefs.get(this).getBoolean("alert_enabled",true)?3:threshold==100?2:threshold==90?1:0};
        sheet().setTitle(L.t(R.string.charge_alert)).setMessage(L.t(R.string.glass_alert_hint))
            .setSingleChoiceItems(options,selected[0],(d,which)->selected[0]=which)
            .setPositiveButton(L.t(R.string.done),(d,which)->{
                int value=selected[0];
                Prefs.get(this).edit().putBoolean("alert_enabled",value!=3).putInt("alert_level",value==2?100:value==1?90:80).apply();
                refresh(true);
            }).setNegativeButton(L.t(R.string.cancel),null).show();
    }
    private void currentSettings() {
        LinearLayout options=new LinearLayout(this);options.setOrientation(LinearLayout.VERTICAL);
        LinearLayout unitCard=new LinearLayout(this);unitCard.setOrientation(LinearLayout.VERTICAL);unitCard.setPadding(dp(16),dp(14),dp(16),dp(14));
        GlassSheet.styleCard(unitCard);
        unitCard.addView(GlassSheet.label(this,L.t(R.string.glass_unit_title),15,GlassSheet.INK));
        GlassSheet.Segments units=new GlassSheet.Segments(this,new String[]{L.t(R.string.glass_unit_ua),L.t(R.string.glass_unit_ma)},Prefs.get(this).getBoolean("current_is_ma",false)?1:0);
        unitCard.addView(units,gap(12));options.addView(unitCard);
        GlassSheet.ToggleRow reverse=new GlassSheet.ToggleRow(this,L.t(R.string.calibration_reverse),L.t(R.string.glass_reverse_hint),Prefs.get(this).getBoolean("current_reverse",false));
        options.addView(reverse,gap(12));
        sheet().setTitle(L.t(R.string.current_settings)).setMessage(L.t(R.string.calibration_intro)).setView(options)
            .setPositiveButton(L.t(R.string.save),(d,w)->{
                if(MonitorService.running)stopService(new Intent(this,MonitorService.class));
                Prefs.get(this).edit().putBoolean("current_is_ma",units.selected()==1).putBoolean("current_reverse",reverse.toggle.isChecked()).apply();
                handler.postDelayed(()->refresh(true),250);
                Toast.makeText(this,L.t(R.string.calibration_saved),Toast.LENGTH_LONG).show();
            }).setNeutralButton(L.t(R.string.calibration_reset),(d,w)->{
                if(MonitorService.running)stopService(new Intent(this,MonitorService.class));
                Prefs.get(this).edit().remove("current_is_ma").remove("current_reverse").apply();handler.postDelayed(()->refresh(true),250);
            }).setNegativeButton(L.t(R.string.cancel),null).show();
    }
    private void diagnostic() {
        BatterySnapshot s = BatterySnapshot.read(this);
        String info = L.t(R.string.diagnostic_header) + Build.MANUFACTURER + " / " + Build.MODEL + "\nAndroid " + Build.VERSION.RELEASE + " / API " + Build.VERSION.SDK_INT
                + L.t(R.string.diag_status) + s.state() + L.t(R.string.diag_source) + s.source() + L.t(R.string.diag_level) + s.level + L.t(R.string.diag_voltage) + BatterySnapshot.value(s.voltage, 3, "V")
                + L.t(R.string.diag_raw_current) + (s.rawCurrent == Integer.MIN_VALUE ? L.t(R.string.unsupported) : s.rawCurrent)
                + L.t(R.string.diag_current) + BatterySnapshot.value(s.currentMa, 1, "mA") + L.t(R.string.diag_average) + BatterySnapshot.value(s.averageMa, 1, "mA")
                + L.t(R.string.diag_power) + BatterySnapshot.value(s.power, 3, "W") + L.t(R.string.diag_temp) + BatterySnapshot.value(s.temperature, 1, "°C")
                + L.t(R.string.diag_counter) + BatterySnapshot.value(s.counterMah, 0, "mAh") + L.t(R.string.diag_capacity_note) + s.healthText()
                + L.t(R.string.diag_ma) + Prefs.get(this).getBoolean("current_is_ma", false) + L.t(R.string.diag_reverse) + Prefs.get(this).getBoolean("current_reverse", false)
                + L.t(R.string.diag_monitor) + MonitorService.running + L.t(R.string.diag_eta) + s.remainingMs
                + "\n"+capabilityDetails(s);
        sheet().setTitle(L.t(R.string.diagnostic_title)).setMessage(info).setPositiveButton(L.t(R.string.copy), (d, w) -> {
            ((ClipboardManager) getSystemService(CLIPBOARD_SERVICE)).setPrimaryClip(ClipData.newPlainText(L.t(R.string.diagnostic_clip), info));
            Toast.makeText(this, L.t(R.string.copied), Toast.LENGTH_SHORT).show();
        }).setNegativeButton(L.t(R.string.off), null).show();
    }
    private String capabilityDetails(BatterySnapshot s) {
        return L.t(R.string.cap_mode)+(s.isCharging()?s.chargingLabel():L.t(R.string.cap_not_charging))
            +L.t(R.string.cap_display_source)+L.t(!s.isCharging()?R.string.cap_not_charging:s.protocolLabel!=null?R.string.cap_source_protocol:R.string.cap_source_power)
            +L.t(R.string.cap_current)+s.maxChargingMicroAmps+" μA"
            +L.t(R.string.cap_voltage)+s.maxChargingMicroVolts+" μV"
            +L.t(R.string.cap_reported)+BatterySnapshot.value(s.reportedCapabilityWatts,1,"W")
            +L.t(R.string.cap_peak)+BatterySnapshot.value(s.sessionCapabilityWatts,1,"W")
            +L.t(R.string.cap_note);
    }
    private void chargingDetails() {
        BatterySnapshot s=BatterySnapshot.read(this);
        String intro=capabilityDetails(s)+L.t(R.string.cap_explanation);
        GlassSheet dialog=sheet().setTitle(L.t(R.string.charging_details_title))
            .setMessage(intro+L.t(R.string.protocol_reading)).setPositiveButton(L.t(R.string.okay),null).show();
        Thread worker=new Thread(()->{
            String protocol=s.plugged==0?L.t(R.string.protocol_unplugged):ChargeProtocol.read();
            runOnUiThread(()->{if(!isFinishing()&&!isDestroyed()&&dialog.isShowing()) {
                BatterySnapshot latest=BatterySnapshot.read(this);
                dialog.setMessage(intro+(latest.plugged!=s.plugged?L.t(R.string.protocol_source_changed):protocol));
            }});
        },"charge-protocol-read"); worker.setDaemon(true); worker.start();
    }
    private GlassSheet.Builder sheet() {
        if(activeSheet!=null&&activeSheet.isShowing())activeSheet.dismiss();
        return new GlassSheet.Builder(this).onShown(dialog->activeSheet=dialog);
    }
    private void appSettings() { startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, android.net.Uri.parse("package:" + getPackageName()))); }
    private void showHelp() {
        sheet().setTitle(L.t(R.string.help_title))
                .setMessage(L.t(R.string.help_body))
                .setPositiveButton(L.t(R.string.open_settings), (d, w) -> appSettings()).setNegativeButton(L.t(R.string.okay), null).show();
    }
    private int dp(float n) { return Math.round(n * getResources().getDisplayMetrics().density); }
    private TextView text(String value, int sp, int color) {
        TextView t = new TextView(this); t.setText(value); t.setTextSize(sp); t.setTextColor(color); t.setFontFeatureSettings("tnum"); return t;
    }
    private LinearLayout row() { LinearLayout l = new LinearLayout(this); l.setOrientation(LinearLayout.HORIZONTAL); return l; }
    private GradientDrawable bg(int color, int radius) { GradientDrawable d = new GradientDrawable(); d.setColor(color); d.setCornerRadius(dp(radius)); return d; }
    private LinearLayout panel(int padding) { LinearLayout l = new LinearLayout(this); l.setOrientation(LinearLayout.VERTICAL); l.setPadding(dp(padding), dp(padding), dp(padding), dp(padding)); l.setBackground(bg(CARD, 22)); return l; }
    private LinearLayout.LayoutParams gap(int top) { LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2); p.topMargin = dp(top); return p; }
    private LinearLayout.LayoutParams weighted(float weight, int left) { LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, dp(52), weight); p.leftMargin = dp(left); return p; }
    private TextView metric(LinearLayout row, String title, String caption, boolean right) {
        LinearLayout card = panel(14); card.addView(text(title, 12, MUTED));
        TextView value = text("—", 24, TEXT); value.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL)); value.setMaxLines(1); value.setAutoSizeTextTypeUniformWithConfiguration(12, 25, 1, android.util.TypedValue.COMPLEX_UNIT_SP); card.addView(value, new LinearLayout.LayoutParams(-1, dp(48)));
        card.addView(text(caption, 9, ACCENT));
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, -2, 1); p.leftMargin = right ? dp(5) : 0; p.rightMargin = right ? 0 : dp(5); row.addView(card, p); return value;
    }
    private TextView heroMetric(LinearLayout parent,String label) {
        LinearLayout card=row(); card.setGravity(Gravity.CENTER_VERTICAL); card.setPadding(dp(10),0,dp(9),0); card.setBackground(getDrawable(R.drawable.widget_metric));
        TextView title=text(label,11,0xFFB1C6B8); title.setSingleLine(true); card.addView(title);
        TextView value=text("—",18,TEXT); value.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL)); value.setGravity(Gravity.RIGHT|Gravity.CENTER_VERTICAL); value.setMaxLines(1); value.setAutoSizeTextTypeUniformWithConfiguration(9,19,1,android.util.TypedValue.COMPLEX_UNIT_SP);
        LinearLayout.LayoutParams vp=new LinearLayout.LayoutParams(0,-1,1); vp.leftMargin=dp(5); card.addView(value,vp);
        LinearLayout.LayoutParams cp=new LinearLayout.LayoutParams(-1,0,1); if(parent.getChildCount()>0) cp.topMargin=dp(5); parent.addView(card,cp); return value;
    }
    private TextView button(String label, boolean primary, View.OnClickListener listener) {
        TextView t = text(label, 14, primary ? BG : TEXT); t.setTypeface(null, Typeface.BOLD); t.setGravity(Gravity.CENTER);
        t.setPadding(dp(10), dp(14), dp(10), dp(14)); t.setMinHeight(dp(50));
        t.setBackground(new android.graphics.drawable.RippleDrawable(android.content.res.ColorStateList.valueOf(0x334D6C3E), bg(primary ? ACCENT : 0xFF2A3E2E, 14), null));
        t.setOnClickListener(listener); t.setFocusable(true); return t;
    }
}
