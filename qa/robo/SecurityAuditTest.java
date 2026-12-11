package com.dianbaobao.app;

import android.app.*;
import android.content.*;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.*;
import org.robolectric.shadows.ShadowDialog;
import java.io.*;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=34,qualifiers="zh-rCN-w411dp-h914dp-xhdpi")
@LooperMode(LooperMode.Mode.PAUSED)
public class SecurityAuditTest {
    private void evidence(String name,String value)throws Exception{
        File folder=new File(System.getProperty("dianbaobao.output"));folder.mkdirs();
        try(FileOutputStream out=new FileOutputStream(new File(folder,name))){out.write(value.getBytes(StandardCharsets.UTF_8));}
    }
    @Test public void exportedEntryAcceptsUntrustedAlertExtra()throws Exception {
        Application app=RuntimeEnvironment.getApplication();
        Prefs.get(app).edit().putBoolean("alert_enabled",false).commit();
        MonitorService.running=false;
        Intent externalStyle=new Intent(app,MainActivity.class).putExtra("start_alert",true);
        ActivityController<MainActivity> controller=Robolectric.buildActivity(MainActivity.class,externalStyle).create();
        Assert.assertTrue("Observed finding: the exported entry trusts an ordinary Intent extra",Prefs.get(app).getBoolean("alert_enabled",false));
        evidence("external-entry.txt","Observed: MainActivity.create with start_alert=true changed alert_enabled from false to true without a button confirmation.\nManifest declares MainActivity exported=true. This test demonstrates code-path behavior, not a real-device cross-app exploit. No data readout or arbitrary code execution is provided by this extra.\n");
        controller.destroy();
    }
    @Test public void diagnosticsRequireExplicitCopyAction()throws Exception {
        Application app=RuntimeEnvironment.getApplication();
        ClipboardManager clipboard=app.getSystemService(ClipboardManager.class);clipboard.clearPrimaryClip();
        ActivityController<MainActivity> controller=Robolectric.buildActivity(MainActivity.class).setup();
        Assert.assertNull(clipboard.getPrimaryClip());
        Method diagnostic=MainActivity.class.getDeclaredMethod("diagnostic");diagnostic.setAccessible(true);diagnostic.invoke(controller.get());
        Assert.assertNull("Showing diagnostics must not silently copy them",clipboard.getPrimaryClip());
        GlassSheet dialog=(GlassSheet)ShadowDialog.getLatestDialog();Assert.assertNotNull(dialog);
        dialog.actionButton(DialogInterface.BUTTON_POSITIVE).performClick();
        Shadows.shadowOf(android.os.Looper.getMainLooper()).idle();
        Assert.assertNotNull(clipboard.getPrimaryClip());
        String copied=clipboard.getPrimaryClip().getItemAt(0).getText().toString();
        Assert.assertTrue(copied.contains("CURRENT_NOW"));
        evidence("clipboard-flow.txt","PASS: opening the app and displaying diagnostics left the clipboard empty. Explicitly pressing Copy populated it with diagnostic text. No product code reads the clipboard. Device/model/OS and battery readings are included in this user-initiated copy.\n");
        controller.pause().stop().destroy();
    }
    @Test public void ordinaryLaunchDoesNotStartMonitoring()throws Exception {
        MonitorService.running=false;
        ActivityController<MainActivity> controller=Robolectric.buildActivity(MainActivity.class).setup();
        Assert.assertFalse(MonitorService.running);
        evidence("ordinary-launch.txt","PASS: an ordinary launch did not set the monitor running state. Actual Android foreground-service and background restrictions require real-device verification.\n");
        controller.pause().stop().destroy();
    }
}
