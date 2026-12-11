$ErrorActionPreference='Stop'
$project=Split-Path -Parent $PSScriptRoot
Set-Location -LiteralPath $project
$testSdk=Join-Path ([System.IO.Path]::GetTempPath()) 'DianBaoBaoSdk'
New-Item -ItemType Directory -Force -Path $testSdk | Out-Null
if(!(Test-Path -LiteralPath (Join-Path $testSdk 'emulator/emulator.exe'))){Copy-Item -LiteralPath 'toolchain/emulator' -Destination $testSdk -Recurse}
if(!(Test-Path -LiteralPath (Join-Path $testSdk 'system-images/android-35/default/x86_64/system.img'))){
    New-Item -ItemType Directory -Force -Path (Join-Path $testSdk 'system-images/android-35/default') | Out-Null
    Copy-Item -LiteralPath 'toolchain/system-images/android-35/default/x86_64' -Destination (Join-Path $testSdk 'system-images/android-35/default') -Recurse
}
if(!(Test-Path -LiteralPath (Join-Path $testSdk 'platform-tools/adb.exe'))){Copy-Item -LiteralPath 'toolchain/platform-tools' -Destination $testSdk -Recurse}
$env:ANDROID_SDK_ROOT=$testSdk
$env:ANDROID_AVD_HOME=Join-Path $testSdk 'avd'
$env:ANDROID_EMULATOR_HOME=Join-Path $testSdk 'user'
$env:ANDROID_I_WANT_MY_TCG='yes'
$avd=Join-Path $env:ANDROID_AVD_HOME 'DianBaoBaoTest.avd'
New-Item -ItemType Directory -Force -Path $avd,$env:ANDROID_EMULATOR_HOME | Out-Null
[System.IO.File]::WriteAllText((Join-Path $env:ANDROID_AVD_HOME 'DianBaoBaoTest.ini'),"avd.ini.encoding=UTF-8`npath=$avd`ntarget=android-35`n")
$config=@'
AvdId=DianBaoBaoTest
avd.ini.encoding=UTF-8
abi.type=x86_64
hw.cpu.arch=x86_64
hw.cpu.ncore=2
hw.ramSize=2048
hw.lcd.width=1080
hw.lcd.height=2400
hw.lcd.density=420
hw.gpu.enabled=yes
hw.gpu.mode=swiftshader_indirect
hw.keyboard=yes
hw.mainKeys=no
hw.battery=yes
hw.audioInput=no
hw.audioOutput=no
hw.camera.back=none
hw.camera.front=none
hw.bluetooth=no
disk.dataPartition.size=2G
image.sysdir.1=system-images/android-35/default/x86_64/
tag.id=default
tag.display=Default
skin.dynamic=yes
skin.name=1080x2400
showDeviceFrame=no
'@
[System.IO.File]::WriteAllText((Join-Path $avd 'config.ini'),$config)
'Starting isolated emulator from '+$testSdk
& (Join-Path $testSdk 'emulator/emulator.exe') -avd DianBaoBaoTest -no-window -no-audio -no-boot-anim -no-snapshot -gpu swiftshader_indirect -feature -Vulkan -accel off -port 5554 -timezone Asia/Shanghai -no-metrics -show-kernel -verbose 2>&1 | Out-File -LiteralPath 'toolchain/logs/emulator-ascii.log' -Encoding utf8
