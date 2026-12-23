# PreToolUse hook: denies common actions that would erase habit history.
# It is a safety net for mistakes, not a security boundary. Emulator-only commands are allowed.
$reader = New-Object IO.StreamReader([Console]::OpenStandardInput(), [Text.Encoding]::UTF8)
try { $call = $reader.ReadToEnd() | ConvertFrom-Json } catch { exit 0 }
$in = $call.tool_input

function Deny([string]$why) {
    $out = @{ hookSpecificOutput = @{
        hookEventName            = 'PreToolUse'
        permissionDecision       = 'deny'
        permissionDecisionReason = "$why Do not work around this. Explain it to the user, who can run the command themselves."
    } }
    $out | ConvertTo-Json -Compress -Depth 4
    exit 0
}

$migration = 'Destructive Room migration erases habit history. Write a real migration and a test instead.'

if ($in.command) {
    $emulatorEnv = $in.command -match 'ANDROID_SERIAL\s*=\s*["'']?emulator-\d+'
    foreach ($part in ($in.command -split '&&|\|\||[;|\r\n]')) {
        $p = $part.Trim()
        # Searching, or writing a commit message about, these words is harmless.
        if ($p -match '^(git|grep|rg|Select-String)\s') { continue }
        if ($p -match 'fallbackToDestructiveMigration') { Deny $migration }
        if ($emulatorEnv -or $p -match '\s-s\s+["'']?emulator-\d+') { continue }
        if ($p -match '\badb(\.exe)?\b.*\s(uninstall|install-multiple\s+.*--uninstall)\b' -or
            $p -match '\b(pm|package)\s+(clear|uninstall)\b' -or
            $p -match '\brun-as\s+\S+.*\brm\b') {
            Deny 'This would uninstall an app or clear its data on the phone.'
        }
        if ($p -match '\bgradlew?(\.bat)?\b.*\s:?(\w+:)*uninstall\w*') {
            Deny 'This Gradle task uninstalls the app and erases its data on the phone.'
        }
        if ($p -match '\bgradlew?(\.bat)?\b.*\s:?(\w+:)*(connected\w*|deviceAndroidTest)\b') {
            Deny 'Connected tests uninstall the app afterwards, which erases its data. Set ANDROID_SERIAL to an emulator in the same command.'
        }
    }
}

if ($in.file_path -match '\.(kt|kts|java)$') {
    $text = @($in.content, $in.new_string) + @($in.edits | ForEach-Object { $_.new_string }) -join "`n"
    if ($text -match 'fallbackToDestructiveMigration') { Deny $migration }
}
exit 0
