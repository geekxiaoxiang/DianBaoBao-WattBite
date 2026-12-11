param([switch]$Initial,[switch]$SecurityAudit,[switch]$PowerRefresh,[switch]$ProtocolPriority,[switch]$GlassSheets,[switch]$Standby)
$ErrorActionPreference='Stop'
$project=Split-Path -Parent (Split-Path -Parent $PSScriptRoot)
Set-Location -LiteralPath $project
$jdk=Get-ChildItem -LiteralPath 'toolchain/jdk' -Directory | Select-Object -First 1
$java=Join-Path $jdk.FullName 'bin/java.exe'; $javac=Join-Path $jdk.FullName 'bin/javac.exe'
$sharedRoot=Join-Path ([System.IO.Path]::GetTempPath()) 'DianBaoBaoRender'
$previewRoot=if($Initial){Join-Path ([System.IO.Path]::GetTempPath()) 'DianBaoBaoInitialRender'}else{$sharedRoot}
New-Item -ItemType Directory -Force -Path $previewRoot,"$previewRoot/classes","$previewRoot/resources/com/android/tools","$previewRoot/assets",'screenshots' | Out-Null
$appBuild=if($Initial){Get-Item -LiteralPath 'build/run-20261118-233522-206'}else{Get-ChildItem -LiteralPath 'build' -Directory -Filter 'run-*' | Sort-Object Name -Descending | Select-Object -First 1}
Copy-Item -LiteralPath ('build/'+$appBuild.Name+'/classes.jar') -Destination "$previewRoot/app.jar" -Force
Copy-Item -LiteralPath ('build/'+$appBuild.Name+'/AndroidManifest.xml') -Destination "$previewRoot/AndroidManifest.xml" -Force
[xml]$appManifest=Get-Content -LiteralPath ('build/'+$appBuild.Name+'/AndroidManifest.xml') -Raw
$version=$appManifest.manifest.GetAttribute('versionName','http://schemas.android.com/apk/res/android')
$apk=if($Initial){'dist/DianBaoBao-0.1.0.apk'}else{"dist/DianBaoBao-$version.apk"}
Copy-Item -LiteralPath $apk -Destination "$previewRoot/app.apk" -Force
$deps=Join-Path $PSScriptRoot 'deps'
foreach($aar in (Get-ChildItem -LiteralPath $deps -Filter '*.aar')) {
    $unpacked=Join-Path $previewRoot ('aar-'+$aar.BaseName)
    New-Item -ItemType Directory -Force -Path $unpacked | Out-Null
    [System.IO.Compression.ZipFile]::ExtractToDirectory($aar.FullName,$unpacked,$true)
    Copy-Item -LiteralPath (Join-Path $unpacked 'classes.jar') -Destination (Join-Path $deps ($aar.BaseName+'-classes.jar')) -Force
}
$properties=@"
android_merged_manifest=$previewRoot/AndroidManifest.xml
android_merged_resources=$project/app/src/main/res
android_merged_assets=$previewRoot/assets
android_custom_package=com.dianbaobao.app
android_resource_apk=$previewRoot/app.apk
"@.Replace('\','/')
[System.IO.File]::WriteAllText("$previewRoot/resources/com/android/tools/test_config.properties",$properties,[System.Text.UTF8Encoding]::new($false))
$jars=@(Get-ChildItem -LiteralPath $deps -Filter '*.jar' | ForEach-Object {$_.FullName})
$compileClasspath=(@('toolchain/platform/android-35/android.jar',"$previewRoot/app.jar")+$jars)-join ';'
$source=if($Standby){'qa/robo/StandbyTest.java'}elseif($GlassSheets){'qa/robo/GlassSheetTest.java'}elseif($ProtocolPriority){'qa/robo/ProtocolPriorityTest.java'}elseif($PowerRefresh){'qa/robo/PowerRefreshTest.java'}elseif($SecurityAudit){'qa/robo/SecurityAuditTest.java'}elseif($Initial){'qa/robo/InitialRenderTest.java'}else{'qa/robo/NativeRenderTest.java'}
$testClass=if($Standby){'com.dianbaobao.app.StandbyTest'}elseif($GlassSheets){'com.dianbaobao.app.GlassSheetTest'}elseif($ProtocolPriority){'com.dianbaobao.app.ProtocolPriorityTest'}elseif($PowerRefresh){'com.dianbaobao.app.PowerRefreshTest'}elseif($SecurityAudit){'com.dianbaobao.app.SecurityAuditTest'}elseif($Initial){'com.dianbaobao.app.InitialRenderTest'}else{'com.dianbaobao.app.NativeRenderTest'}
$output=if($PowerRefresh){$project+'/qa-results/v'+$version}elseif($SecurityAudit){$project+'/qa-results/v'+$version+'/security-regression'}elseif($Initial){$project+'/screenshots/initial-v0.1.0'}else{$project+'/screenshots/v'+$version}
New-Item -ItemType Directory -Force -Path $output | Out-Null
& $javac -encoding UTF-8 --release 17 -cp $compileClasspath -d "$previewRoot/classes" $source
if($LASTEXITCODE -ne 0){throw 'Native preview test compilation failed'}
$runtimeClasspath=(@("$previewRoot/classes","$previewRoot/resources","$previewRoot/app.jar",'toolchain/platform/android-35/android.jar')+$jars)-join ';'
$arguments=@('-Xmx3g','-Dfile.encoding=UTF-8',('-Dmaven.repo.local='+$sharedRoot+'/sdk-cache'),'-Drobolectric.dependency.repo.url=https://repo.maven.apache.org/maven2',('-Ddianbaobao.output='+$output),
    '--add-opens=java.base/java.lang=ALL-UNNAMED','--add-opens=java.base/java.lang.reflect=ALL-UNNAMED','--add-opens=java.base/java.io=ALL-UNNAMED','--add-opens=java.base/java.net=ALL-UNNAMED','--add-opens=java.base/java.security=ALL-UNNAMED','--add-opens=java.base/java.text=ALL-UNNAMED','--add-opens=java.base/jdk.internal.access=ALL-UNNAMED','--add-opens=java.desktop/java.awt.font=ALL-UNNAMED',
    '-cp',$runtimeClasspath,'org.junit.runner.JUnitCore',$testClass)
& $java @arguments
if($LASTEXITCODE -ne 0){throw 'Native preview rendering/checks failed'}
