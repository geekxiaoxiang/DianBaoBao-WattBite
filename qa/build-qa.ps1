$ErrorActionPreference='Stop'
Set-Location -LiteralPath (Split-Path -Parent $PSScriptRoot)
$jdk=Get-ChildItem -LiteralPath 'toolchain/jdk' -Directory | Select-Object -First 1
$tools=Get-ChildItem -LiteralPath 'toolchain/build-tools' -Directory | Select-Object -First 1
$appBuild=Get-ChildItem -LiteralPath 'build' -Directory -Filter 'run-*' | Sort-Object Name -Descending | Select-Object -First 1
$work='build/qa-'+(Get-Date -Format 'yyyyMMdd-HHmmss')
New-Item -ItemType Directory -Force -Path "$work/classes","$work/dex" | Out-Null
$java=Join-Path $jdk.FullName 'bin/java.exe'
$javac=Join-Path $jdk.FullName 'bin/javac.exe'
$jar=Join-Path $jdk.FullName 'bin/jar.exe'
$aapt=Join-Path $tools.FullName 'aapt2.exe'
$androidJar='toolchain/platform/android-35/android.jar'
$appClasses='build/'+$appBuild.Name+'/classes'
function Run([string]$Exe,[string[]]$Arguments){& $Exe @Arguments; if($LASTEXITCODE -ne 0){throw "Failed: $Exe"}}
Run $aapt @('link','-I',$androidJar,'--manifest','qa/AndroidManifest.xml','-o',"$work/resources.apk")
Run $javac @('-encoding','UTF-8','--release','17','-cp',($androidJar+';'+$appClasses),'-d',"$work/classes",'qa/VisualCheck.java')
Run $jar @('cf',"$work/qa.jar",'-C',"$work/classes",'.')
Run $java @('-cp',(Join-Path $tools.FullName 'lib/d8.jar'),'com.android.tools.r8.D8','--lib',$androidJar,'--classpath',("build/"+$appBuild.Name+'/classes.jar'),'--min-api','26','--output',"$work/dex","$work/qa.jar")
Copy-Item -LiteralPath "$work/resources.apk" -Destination "$work/unsigned.apk"
Run $jar @('uf',"$work/unsigned.apk",'-C',"$work/dex",'classes.dex')
Run (Join-Path $tools.FullName 'zipalign.exe') @('-f','4',"$work/unsigned.apk","$work/aligned.apk")
Run $java @('-jar',(Join-Path $tools.FullName 'lib/apksigner.jar'),'sign','--ks','signing/dianbaobao-trial.p12','--ks-key-alias','dianbaobao-trial','--ks-pass','file:signing/password.txt','--v4-signing-enabled','false','--out','build/DianBaoBao-QA.apk',"$work/aligned.apk")
'Separate instrumentation APK: build/DianBaoBao-QA.apk'
