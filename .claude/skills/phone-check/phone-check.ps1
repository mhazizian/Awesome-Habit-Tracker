# Builds, tests and lints the app, then updates and opens it on a device. App data is kept.
param([string]$Serial)

$root = (Resolve-Path "$PSScriptRoot\..\..\..").Path
$app = 'io.github.mhazizian.habits'
$activity = 'com.example.habits.MainActivity'
$adb = "$env:LOCALAPPDATA\Android\Sdk\platform-tools\adb.exe"
$shot = "$root\app\build\phone-check.png"
if (-not $env:JAVA_HOME) { $env:JAVA_HOME = "$env:ProgramFiles\Android\Android Studio\jbr" }

function Fail([string]$message) { Write-Output "FAILED: $message"; exit 1 }

Write-Output '== Build, unit tests, lint'
$log = "$root\app\build\phone-check.log"
New-Item -ItemType Directory -Force (Split-Path $log) | Out-Null
Push-Location $root
cmd /c ".\gradlew.bat assembleRelease assembleDemo assembleDebug assembleDebugAndroidTest testDebugUnitTest lintDebug --parallel --continue --console=plain > `"$log`" 2>&1"
$code = $LASTEXITCODE
Pop-Location
if ($code -ne 0) { Get-Content $log -Tail 40; Fail "Gradle (full log: $log)" }
if (Select-String -Path $log -Pattern ':testDebugUnitTest NO-SOURCE' -Quiet) { Write-Output 'Unit tests: none exist yet' } else { Write-Output 'Unit tests: passed' }
Write-Output "Lint: $(Get-Content "$root\app\build\reports\lint-results-debug.txt" -Tail 1)"

Write-Output '== Device'
$devices = @(& $adb devices | Select-Object -Skip 1 | Where-Object { $_ -match '\S' })
if (-not $Serial) {
    $ready = @($devices | Where-Object { $_ -match '\sdevice$' -and $_ -notmatch '^emulator-' } | ForEach-Object { ($_ -split '\s+')[0] })
    if ($ready.Count -ne 1) { $devices; Fail "expected one approved phone, found $($ready.Count)" }
    $Serial = $ready[0]
}
Write-Output "$(& $adb -s $Serial shell getprop ro.product.model), Android $(& $adb -s $Serial shell getprop ro.build.version.release)"

Write-Output '== Update the app and run the database tests'
if (-not (Test-Path "$root\app\build\outputs\apk\release\app-release.apk")) { Fail 'the release build is not signed: the key is missing, see AGENTS.md' }
foreach ($apk in 'release\app-release.apk', 'demo\app-demo.apk', 'debug\app-debug.apk', 'androidTest\debug\app-debug-androidTest.apk') {
    $install = cmd /c "`"$adb`" -s $Serial install -r `"$root\app\build\outputs\apk\$apk`" 2>&1"
    if ($LASTEXITCODE -ne 0) { $install; Fail "install $apk" }
}
# Otherwise Android compiles the code only later, while charging, and the app is slow until then.
foreach ($name in $app, "$app.demo") {
    $compiled = "$(& $adb -s $Serial shell cmd package compile -m speed -f $name)"
    if ($compiled -notmatch 'Success') { Fail "compile $name on the phone: $compiled" }
}
# Run directly instead of through Gradle, which would remove the app and its data afterwards.
# They run in "Habits Debug", which has nothing to lose, and before the real app is opened.
$tests = @(& $adb -s $Serial shell am instrument -w "$app.debug.test/androidx.test.runner.AndroidJUnitRunner")
$passed = $tests | Select-String '^OK \(\d+ tests?\)'
if (-not $passed) { $tests; Fail 'database tests' }
Write-Output "Database tests: $($passed.Line)"

Write-Output '== Open the app'
$since = (& $adb -s $Serial shell "date '+%m-%d %H:%M:%S.000'").Trim()
$start = cmd /c "`"$adb`" -s $Serial shell am start -S -W -n $app/$activity 2>&1"
if ("$start" -notmatch 'Status: ok') { $start; Fail 'the app did not open' }
Start-Sleep 2

$crash = @(& $adb -s $Serial logcat -d -b crash -T $since | Select-String -SimpleMatch $app -Context 0, 15)
if ($crash) { $crash | Select-Object -First 1; Fail 'the app crashed' }
if (-not (& $adb -s $Serial shell pidof $app)) { Fail 'the app is no longer running' }

# Only capture the screen when Habits is in front, so nothing else on the phone is recorded.
$front = "$(& $adb -s $Serial shell dumpsys activity activities | Select-String 'topResumedActivity|mResumedActivity' | Select-Object -First 1)"
if ($front -notmatch [regex]::Escape($app)) { Fail 'Habits is not in front; is the phone locked?' }
cmd /c "`"$adb`" -s $Serial exec-out screencap -p > `"$shot`""
Write-Output "No crash. Screenshot: $shot"
