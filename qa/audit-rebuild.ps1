param([string]$OutputRoot='audit/0.5.0-20261123')
$ErrorActionPreference='Stop'
Set-StrictMode -Version Latest
$project=Split-Path -Parent $PSScriptRoot
Set-Location -LiteralPath $project
$work=Join-Path $OutputRoot ('rebuild-'+(Get-Date -Format 'yyyyMMdd-HHmmss-fff'))
New-Item -ItemType Directory -Force -Path "$work/generated","$work/classes","$work/dex","$work/tests",$OutputRoot | Out-Null
$jdk=Get-ChildItem -LiteralPath 'toolchain/jdk' -Directory | Select-Object -First 1
$tools=Get-ChildItem -LiteralPath 'toolchain/build-tools' -Directory | Select-Object -First 1
$java=Join-Path $jdk.FullName 'bin/java.exe'
$javac=Join-Path $jdk.FullName 'bin/javac.exe'
$jar=Join-Path $jdk.FullName 'bin/jar.exe'
$aapt=Join-Path $tools.FullName 'aapt2.exe'
$androidJar='toolchain/platform/android-35/android.jar'
function Run([string]$Exe,[string[]]$Arguments){& $Exe @Arguments;if($LASTEXITCODE -ne 0){throw "Failed: $Exe"}}
# Reproduce the product payload without reading signing secrets, installing anything,
# downloading dependencies, or overwriting the distributed APK.
Run $aapt @('compile','--dir','app/src/main/res','-o',"$work/resources.zip")
[xml]$manifest=Get-Content -LiteralPath 'app/src/main/AndroidManifest.xml' -Raw
$manifest.manifest.SetAttribute('package','com.dianbaobao.app')
$manifest.Save((Join-Path $project "$work/AndroidManifest.xml"))
Run $aapt @('link','-I',$androidJar,'--manifest',"$work/AndroidManifest.xml",'--java',"$work/generated",'--min-sdk-version','26','--target-sdk-version','35','-o',"$work/resources.apk","$work/resources.zip")
$sources=@(Get-ChildItem -LiteralPath 'app/src/main/java',"$work/generated" -Recurse -Filter '*.java' | ForEach-Object {'"'+$_.FullName.Substring($project.Length+1).Replace('\','/')+'"'})
[System.IO.File]::WriteAllLines((Join-Path $project "$work/sources.txt"),$sources,[System.Text.UTF8Encoding]::new($false))
Run $javac @('-encoding','UTF-8','--release','17','-classpath',$androidJar,'-d',"$work/classes",('@'+"$work/sources.txt"))
Run $jar @('cf',"$work/classes.jar",'-C',"$work/classes",'.')
Run $java @('-cp',(Join-Path $tools.FullName 'lib/d8.jar'),'com.android.tools.r8.D8','--lib',$androidJar,'--min-api','26','--output',"$work/dex","$work/classes.jar")
Run $javac @('-encoding','UTF-8','--release','17','-d',"$work/tests",'app/src/main/java/com/dianbaobao/app/BatteryMath.java','app/src/main/java/com/dianbaobao/app/ChargeMode.java','tests/BatteryMathTest.java','tests/ChargeModeTest.java','qa/AuditMathProbe.java')
Run $java @('-cp',"$work/tests",'BatteryMathTest')
Run $java @('-cp',"$work/tests",'ChargeModeTest')
Run $java @('-cp',"$work/tests",'AuditMathProbe')
$apk='dist/DianBaoBao-0.5.0.apk'
$manifestDump=& $aapt dump xmltree $apk --file AndroidManifest.xml
if($LASTEXITCODE -ne 0){throw 'Manifest dump failed'}
[System.IO.File]::WriteAllLines((Join-Path $project "$OutputRoot/apk-manifest.txt"),$manifestDump,[System.Text.UTF8Encoding]::new($false))
$permissions=& $aapt dump permissions $apk
[System.IO.File]::WriteAllLines((Join-Path $project "$OutputRoot/apk-permissions.txt"),$permissions,[System.Text.UTF8Encoding]::new($false))
$signature=& $java -jar (Join-Path $tools.FullName 'lib/apksigner.jar') verify --verbose --print-certs $apk
if($LASTEXITCODE -ne 0){throw 'Signature verification failed'}
[System.IO.File]::WriteAllLines((Join-Path $project "$OutputRoot/apk-signature.txt"),$signature,[System.Text.UTF8Encoding]::new($false))
$context=[ordered]@{apk=$apk;apkSha256=(Get-FileHash -LiteralPath $apk -Algorithm SHA256).Hash;rebuild=$work;date='2026-11-23';productSourceModified=$false}
[System.IO.File]::WriteAllText((Join-Path $project "$OutputRoot/context.json"),($context|ConvertTo-Json),[System.Text.UTF8Encoding]::new($false))
Write-Output ('Audit rebuild: '+$work)
