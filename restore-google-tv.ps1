param(
    [string]$TvIp = "10.0.0.97:5555"
)

$ErrorActionPreference = "Stop"
$Adb = "$env:LOCALAPPDATA\Android\Sdk\platform-tools\adb.exe"

Write-Host "=== Restaurando Google TV original em $TvIp ==="
& $Adb connect $TvIp | Out-Null
& $Adb -s $TvIp shell 'pm enable com.google.android.apps.tv.launcherx; pm enable com.google.android.tungsten.setupwraith; pm set-home-activity com.google.android.apps.tv.launcherx/.home.HomeActivity; settings put global window_animation_scale 1.0; settings put global transition_animation_scale 1.0; settings put global animator_duration_scale 1.0; settings delete global encoded_surround_output; am start -a android.intent.action.MAIN -c android.intent.category.HOME'
Write-Host "Google TV restaurado com sucesso!"
