param([ValidateSet('status','install','capture','dump','home','tap','stop')][string]$Action='status',[int]$X=0,[int]$Y=0)
$ErrorActionPreference='Stop'
Set-Location -LiteralPath (Split-Path -Parent $PSScriptRoot)
$adb=Join-Path (Get-Location).Path 'toolchain/platform-tools/adb.exe'
function Device([string[]]$Arguments){ & $adb -s emulator-5554 @Arguments; if($LASTEXITCODE -ne 0){throw ('ADB failed: '+($Arguments -join ' '))} }
switch($Action) {
    'status' { Device @('get-state'); Device @('shell','getprop','sys.boot_completed') }
    'install' {
        Device @('install','-r','dist/DianBaoBao-0.3.0.apk')
        Device @('install','-r','build/DianBaoBao-QA.apk')
        Device @('shell','pm','grant','com.dianbaobao.app','android.permission.POST_NOTIFICATIONS')
        Device @('shell','settings','put','global','window_animation_scale','0')
        Device @('shell','settings','put','global','transition_animation_scale','0')
        Device @('shell','settings','put','global','animator_duration_scale','0')
        Device @('shell','dumpsys','battery','set','ac','0')
        Device @('shell','dumpsys','battery','set','usb','1')
        Device @('shell','dumpsys','battery','set','status','2')
        Device @('shell','dumpsys','battery','set','level','68')
        Device @('shell','dumpsys','battery','set','temp','335')
        Device @('shell','dumpsys','battery','help')
        Device @('shell','am','start','-n','com.dianbaobao.app/.MainActivity')
    }
    'capture' {
        Device @('shell','am','instrument','-w','com.dianbaobao.qa/com.dianbaobao.app.VisualCheck')
        foreach($name in @('app-main.png','widget-parameters.png','widget-temperature.png','widget-minimum.png')) {
            Device @('pull',('/sdcard/Android/data/com.dianbaobao.app/files/captures/'+$name),('screenshots/'+$name))
        }
    }
    'dump' {
        Device @('shell','uiautomator','dump','/sdcard/dbb-window.xml')
        Device @('pull','/sdcard/dbb-window.xml','screenshots/window.xml')
        Device @('shell','dumpsys','activity','services','com.dianbaobao.app')
        Device @('shell','screencap','-p','/sdcard/dbb-current.png')
        Device @('pull','/sdcard/dbb-current.png','screenshots/current-screen.png')
    }
    'home' { Device @('shell','input','keyevent','3') }
    'tap' { Device @('shell','input','tap',$X.ToString(),$Y.ToString()) }
    'stop' { Device @('emu','kill') }
}
