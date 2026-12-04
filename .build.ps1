param(
    [ValidateSet("Release", "Debug")]
    [string]$Configuration = "Release",
    [switch]$Install,
    [switch]$Launch,
    [switch]$Run,
    [string]$Device
)

Clear-Host
$ErrorActionPreference = "Stop"

if ($Run) {
    $Install = $true
    $Launch = $true
}

$root = $PSScriptRoot
$gradlew = Join-Path $root "gradlew.bat"
$packageId = "com.xfalloutbunker.irondepth"
$mainActivity = "$packageId/.MainActivity"

if (-not (Test-Path $gradlew)) {
    Write-Error "Gradle wrapper not found at $gradlew"
    exit 1
}

$task = if ($Configuration -eq "Release") { ":app:assembleRelease" } else { ":app:assembleDebug" }
$apkDir = if ($Configuration -eq "Release") { "app\build\outputs\apk\release" } else { "app\build\outputs\apk\debug" }
$apkName = if ($Configuration -eq "Release") { "app-release.apk" } else { "app-debug.apk" }
$apkPath = Join-Path (Join-Path $root $apkDir) $apkName

Write-Host "========================================" -ForegroundColor DarkYellow
Write-Host "  IronDepth (xFalloutBunker) Build" -ForegroundColor Yellow
Write-Host "  Configuration : $Configuration" -ForegroundColor Gray
Write-Host "========================================" -ForegroundColor DarkYellow

Push-Location $root
try {
    & $gradlew $task --no-watch-fs
    if ($LASTEXITCODE -ne 0) {
        Write-Error "Gradle build failed with exit code $LASTEXITCODE."
        exit $LASTEXITCODE
    }
} finally {
    Pop-Location
}

if (-not (Test-Path $apkPath)) {
    Write-Error "Expected APK was not produced at: $apkPath"
    exit 1
}

$apkSizeMb = [Math]::Round((Get-Item $apkPath).Length / 1MB, 2)
Write-Host "Build succeeded! APK: $apkPath ($apkSizeMb MB)" -ForegroundColor Green

if ($Install -or $Launch) {
    $adb = Get-Command adb -ErrorAction SilentlyContinue | Select-Object -ExpandProperty Source
    if (-not $adb) {
        $fallbackAdb = Join-Path $env:LOCALAPPDATA "Android\Sdk\platform-tools\adb.exe"
        if (Test-Path $fallbackAdb) { $adb = $fallbackAdb }
    }
    if (-not $adb) {
        Write-Error "adb not found in PATH or Android SDK platform-tools."
        exit 1
    }

    $adbArgs = @()
    if ($Device) {
        $adbArgs += @("-s", $Device)
    }

    $devicesOut = & $adb devices | Select-String -Pattern "\tdevice$"
    if (-not $devicesOut) {
        Write-Warning "No connected Android device/emulator found via adb. Skipping install/launch."
        exit 0
    }

    if ($Install) {
        Write-Host "Installing APK on device..." -ForegroundColor Cyan
        & $adb @adbArgs install -r $apkPath
        if ($LASTEXITCODE -ne 0) {
            Write-Error "adb install failed with exit code $LASTEXITCODE."
            exit $LASTEXITCODE
        }
        Write-Host "Installed successfully." -ForegroundColor Green
    }

    if ($Launch) {
        Write-Host "Launching $mainActivity..." -ForegroundColor Cyan
        & $adb @adbArgs shell am start -n $mainActivity
        if ($LASTEXITCODE -ne 0) {
            Write-Error "adb launch failed with exit code $LASTEXITCODE."
            exit $LASTEXITCODE
        }
        Write-Host "Launched IronDepth!" -ForegroundColor Green
    }
}
