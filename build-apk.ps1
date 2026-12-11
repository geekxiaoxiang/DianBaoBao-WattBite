param([switch]$TestsOnly)
$ErrorActionPreference = 'Stop'
Set-StrictMode -Version Latest
Set-Location -LiteralPath $PSScriptRoot

# Portable local toolchain. No changes to PATH or system-wide Java installation.
$jdk = Get-ChildItem -LiteralPath 'toolchain/jdk' -Directory | Select-Object -First 1
if (!$jdk) { throw 'Extract a JDK 17 into toolchain/jdk first.' }
$java = Join-Path $jdk.FullName 'bin/java.exe'
$javac = Join-Path $jdk.FullName 'bin/javac.exe'
$jar = Join-Path $jdk.FullName 'bin/jar.exe'
$keytool = Join-Path $jdk.FullName 'bin/keytool.exe'
$run = 'build/run-' + (Get-Date -Format 'yyyyMMdd-HHmmss-fff')
New-Item -ItemType Directory -Force -Path "$run/tests" | Out-Null
function Invoke-Checked([string]$Exe, [string[]]$Arguments) {
    & $Exe @Arguments
    if ($LASTEXITCODE -ne 0) { throw "Tool failed: $Exe (exit $LASTEXITCODE)" }
}
Invoke-Checked $javac @('-encoding','UTF-8','--release','17','-d',"$run/tests",'app/src/main/java/com/dianbaobao/app/BatteryMath.java','app/src/main/java/com/dianbaobao/app/ChargeMode.java','app/src/main/java/com/dianbaobao/app/ProtocolCache.java','tests/BatteryMathTest.java','tests/ChargeModeTest.java','tests/ProtocolCacheTest.java')
Invoke-Checked $java @('-cp',"$run/tests",'BatteryMathTest')
Invoke-Checked $java @('-cp',"$run/tests",'ChargeModeTest')
Invoke-Checked $java @('-cp',"$run/tests",'ProtocolCacheTest')
if ($TestsOnly) { exit 0 }

$tools = Get-ChildItem -LiteralPath 'toolchain/build-tools' -Directory | Select-Object -First 1
$platform = Get-ChildItem -LiteralPath 'toolchain/platform' -Directory | Select-Object -First 1
if (!$tools -or !$platform) { throw 'Extract Android SDK Platform 35 and Build Tools 35 first.' }
$aapt = Join-Path $tools.FullName 'aapt2.exe'
$align = Join-Path $tools.FullName 'zipalign.exe'
$androidJar = 'toolchain/platform/' + $platform.Name + '/android.jar'
$d8 = Join-Path $tools.FullName 'lib/d8.jar'
$signer = Join-Path $tools.FullName 'lib/apksigner.jar'
New-Item -ItemType Directory -Force -Path "$run/generated","$run/classes","$run/dex",'dist','signing' | Out-Null

Invoke-Checked $aapt @('compile','--dir','app/src/main/res','-o',"$run/resources.zip")
[xml]$manifest = Get-Content -LiteralPath 'app/src/main/AndroidManifest.xml' -Raw
$manifest.manifest.SetAttribute('package','com.dianbaobao.app')
$manifest.Save((Join-Path $PSScriptRoot "$run/AndroidManifest.xml"))
Invoke-Checked $aapt @('link','-I',$androidJar,'--manifest',"$run/AndroidManifest.xml",'--java',"$run/generated",'--min-sdk-version','26','--target-sdk-version','35','-o',"$run/resources.apk","$run/resources.zip")
$sources = @(Get-ChildItem -LiteralPath 'app/src/main/java',"$run/generated" -Recurse -Filter '*.java' | ForEach-Object { '"' + $_.FullName.Substring($PSScriptRoot.Length + 1).Replace('\','/') + '"' })
[System.IO.File]::WriteAllLines((Join-Path $PSScriptRoot "$run/sources.txt"), $sources, [System.Text.UTF8Encoding]::new($false))
Invoke-Checked $javac @('-encoding','UTF-8','--release','17','-classpath',$androidJar,'-d',"$run/classes",('@' + "$run/sources.txt"))
Invoke-Checked $jar @('cf',"$run/classes.jar",'-C',"$run/classes",'.')
Invoke-Checked $java @('-cp',$d8,'com.android.tools.r8.D8','--lib',$androidJar,'--min-api','26','--output',"$run/dex","$run/classes.jar")
Copy-Item -LiteralPath "$run/resources.apk" -Destination "$run/unsigned.apk"
Invoke-Checked $jar @('uf',"$run/unsigned.apk",'-C',"$run/dex",'classes.dex')
Invoke-Checked $align @('-p','-f','4',"$run/unsigned.apk","$run/aligned.apk")

$store = 'signing/dianbaobao-trial.p12'
$passFile = 'signing/password.txt'
if (!(Test-Path -LiteralPath $store)) {
    if (!(Test-Path -LiteralPath $passFile)) {
        $bytes = New-Object byte[] 32
        $rng = [System.Security.Cryptography.RandomNumberGenerator]::Create()
        $rng.GetBytes($bytes)
        $rng.Dispose()
        [System.IO.File]::WriteAllText((Join-Path $PSScriptRoot $passFile), [Convert]::ToBase64String($bytes), [System.Text.UTF8Encoding]::new($false))
    }
    Invoke-Checked $keytool @('-genkeypair','-keystore',$store,'-storetype','PKCS12','-alias','dianbaobao-trial','-keyalg','RSA','-keysize','2048','-validity','3650','-dname','CN=DianBaoBao Local Trial','-storepass:file',$passFile,'-keypass:file',$passFile)
}
if (!(Test-Path -LiteralPath $passFile)) { throw 'Signing password missing. Keep signing/ backed up for future updates.' }
$appVersion = $manifest.manifest.GetAttribute('versionName','http://schemas.android.com/apk/res/android')
$apk = "dist/DianBaoBao-$appVersion.apk"
Invoke-Checked $java @('-jar',$signer,'sign','--ks',$store,'--ks-key-alias','dianbaobao-trial','--ks-pass',('file:' + $passFile),'--v4-signing-enabled','false','--out',$apk,"$run/aligned.apk")
Invoke-Checked $java @('-jar',$signer,'verify','--verbose','--print-certs',$apk)
Invoke-Checked $align @('-c','-p','4',$apk)
Invoke-Checked $aapt @('dump','badging',$apk)
$hash = Get-FileHash -LiteralPath $apk -Algorithm SHA256
[System.IO.File]::WriteAllText((Join-Path $PSScriptRoot "dist/SHA256-$appVersion.txt"), $hash.Hash + "  DianBaoBao-$appVersion.apk" + [Environment]::NewLine)
Write-Output "APK ready: $PSScriptRoot/$apk"
