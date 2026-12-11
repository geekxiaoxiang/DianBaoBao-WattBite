$ErrorActionPreference='Stop'
$candidates=Get-CimInstance Win32_Process | Where-Object {
    $_.Name -match '^(emulator|qemu-system-x86_64-headless)\.exe$' -and
    $_.CommandLine -like '*DianBaoBaoTest*' -and
    ($_.ExecutablePath -like '*\DianBaoBaoSdk\emulator\*' -or $_.ExecutablePath -like '*\电饱饱\toolchain\emulator\*')
}
foreach($testProcess in $candidates){ Stop-Process -Id $testProcess.ProcessId -Force; 'Closed test emulator process '+$testProcess.ProcessId }
