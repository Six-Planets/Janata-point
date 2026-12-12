# Builds the native Jetpack Compose Android app (JanataServicePoint.apk) with Android Studio's Java + SDK and Gradle.
#
#   powershell -ExecutionPolicy Bypass -File android\build-apk.ps1                      # server = this PC's Wi-Fi/LAN IP
#   powershell -ExecutionPolicy Bypass -File android\build-apk.ps1 -Server https://app.example.com
#
# The server address is only the default; users can change it on the app's login screen (and emulators auto-try 10.0.2.2).
param(
    [string]$Server = "",
    [int]$WebPort = 3000,
    # Test builds show the Developer login buttons. Use -NoDevLogin for a build you give to real users.
    [switch]$NoDevLogin
)
$ErrorActionPreference = "Stop"
$root = Split-Path -Parent $PSScriptRoot
$android = Join-Path $root "android"

# --- Tools from Android Studio ---
$studio = @("$env:ProgramFiles\Android\Android Studio", "$env:LOCALAPPDATA\Programs\Android Studio") |
    Where-Object { Test-Path "$_\jbr\bin\java.exe" } | Select-Object -First 1
if (-not $studio) { throw "Android Studio not found (looked for its jbr\bin\java.exe)." }
$env:JAVA_HOME = "$studio\jbr"
$sdk = @($env:ANDROID_HOME, "$env:LOCALAPPDATA\Android\Sdk") | Where-Object { $_ -and (Test-Path "$_\platforms") } | Select-Object -First 1
if (-not $sdk) { throw "Android SDK not found. Open Android Studio once to install it." }
$env:ANDROID_HOME = $sdk
$gradle = Get-ChildItem "$env:USERPROFILE\.gradle\wrapper\dists\gradle-9.*-bin" -Recurse -Filter gradle.bat -ErrorAction SilentlyContinue |
    Sort-Object FullName -Descending | Select-Object -First 1 -ExpandProperty FullName
if (-not $gradle) { throw "Gradle 9 not found in ~/.gradle/wrapper/dists. Build any project once in Android Studio." }

# Keep Gradle's writes on this drive; reuse Android Studio's download cache read-only.
$env:GRADLE_USER_HOME = Join-Path $android ".gradle-home"
$env:GRADLE_RO_DEP_CACHE = "$env:USERPROFILE\.gradle\caches"
$tmp = Join-Path $env:GRADLE_USER_HOME "tmp"
New-Item -ItemType Directory -Force $tmp | Out-Null
$env:TEMP = $tmp; $env:TMP = $tmp

if (-not $Server) {
    $ip = (Get-NetIPConfiguration | Where-Object { $_.IPv4DefaultGateway -ne $null -and $_.NetAdapter.Status -eq "Up" } |
        Select-Object -First 1).IPv4Address.IPAddress
    if (-not $ip) { $ip = "10.0.2.2" }
    $Server = "http://${ip}:$WebPort"
}
$devLoginVal = if ($NoDevLogin) { "false" } else { "true" }
Write-Host "Default server for the app: $Server (devLogin=$devLoginVal)"

Push-Location $android
try {
    & $gradle assembleDebug "-PdefaultApiBase=$Server" "-PdevLogin=$devLoginVal" --no-daemon --console=plain --warning-mode=summary
    if ($LASTEXITCODE -ne 0) { throw "APK build failed" }
} finally {
    Pop-Location
}

$apk = Join-Path $android "app\build\outputs\apk\debug\app-debug.apk"
$out = Join-Path $root "JanataServicePoint.apk"
Copy-Item $apk $out -Force
Write-Host "APK ready: $out ($([math]::Round((Get-Item $out).Length / 1MB, 1)) MB)"
