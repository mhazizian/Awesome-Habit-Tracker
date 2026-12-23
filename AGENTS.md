# Habits

Native Android habit tracker. "Habits" is a working name.
This file is the single source of instructions for every coding agent; `CLAUDE.md` only imports it.

## Status

Done: the Today screen, adding, check-off, and habit details with a calendar, editing, archiving and deleting. Trends, a statistics page, swiping, skipped days, earlier days and home screen options are also built (batch 1), detailed statistics with a period switch (batch 2), habit types and categories with colours (batch 3), export, import and a weekly copy (batch 4), flexible schedules with an end date (batch 5), and reminders, an evening summary and two widgets (batch 6). A settings page has the first day of the week, the Jalali calendar, the evening summary and the backups. Storage is Room.
What comes next, in batches: `design/roadmap.md`. Update it when a batch is done.
The user's real habits are in Habits on the A54. The S9 used for tests has an empty Habits, and sample data in Habits Demo.
Update this section when that changes.

## Decisions

- Kotlin and Jetpack Compose (Material 3), one `app` module until there is a real reason to split.
- Data stays on the phone (Room 3, package `androidx.room3`, with KSP). Exported schemas in `app/schemas` are committed. No account, server, analytics or `INTERNET` permission in the first version.
- Minimum Android 10 (API 29), target API 37, compiled against 37.1 because current Compose needs it.
- Cloud backup is off, so losing the phone loses whatever was not exported. The weekly copy is optional and off at first. Direct phone-to-phone transfer is allowed.
- Design and colours: `design/design.md`. Read it before any UI work.
- Placeholder application ID `com.example.habits`. It must be replaced before any release, and is permanent after one.
- The main target is a Samsung Galaxy A54 (Android 16). Since 2026-12-23, tests run on a Galaxy S9 (Android 10). An emulator, `Medium_Phone`, runs Android 17 (API 37).
- Phones get the build type `daily`: the same app and data as `debug`, but not debuggable, because debuggable Compose is far slower. `demo` is based on it.
- Reminders use one alarm for the next moment (`ReminderScheduler.kt`), planned again after every change. Widgets are made with Glance. Both read `HabitsApplication.states`, so that nothing is calculated twice in different ways.

Not decided yet: feature list, final name. Ask the user; do not assume.

## Commands

Run from the repo root in PowerShell. First set `$env:JAVA_HOME = "$env:ProgramFiles\Android\Android Studio\jbr"`.
The SDK path is in `local.properties`, which is not committed.

- Build: `.\gradlew.bat assembleDebug`
- Unit tests: `.\gradlew.bat testDebugUnitTest`
- Lint: `.\gradlew.bat lintDebug`
- Install on the connected phone: `.\gradlew.bat installDaily`, not `installDebug`, which is slow to use
- Everything at once, plus opening the app, a crash check and a screenshot: `& .\.claude\skills\phone-check\phone-check.ps1` (Claude: the `phone-check` skill)
- Render the Compose previews in light and dark with sample data, without a device: Android CLI `preview render -o <folder> --fqn com.example.habits.TodayScreenKt.TodayScreenPreview :app`
- Android CLI (docs search, layout, emulators): `& "$env:USERPROFILE\.android\bin\android-cli.exe" --no-metrics <command>`. Always pass `--no-metrics`. Where the `android-cli` skill says `android`, use this path; do not reinstall it.

## Rules

- Look up current versions of Gradle, the Android Gradle Plugin, Kotlin and libraries in official docs. Do not rely on memory.
- Keep versions in `gradle/libs.versions.toml`. Commit the Gradle wrapper, including its jar.
- Store completions by the user's local calendar date, not a timestamp. Test streaks across midnight, time zone and daylight saving changes.
- Show dates only through `rememberFormatter`, and take months from `HabitCalendar` and the week start from `firstDayOfWeek()`, so that the settings apply everywhere.
- Every Room schema change needs a migration and a test. Never use destructive migration: it erases the user's history.
- Whatever is added to the database also belongs in the export (`Backup.kt`). When its format changes, raise `BACKUP_FORMAT`, keep reading the older ones, and never change the old files in `BackupTest`.
- Put user-visible text in string resources, and use start/end rather than left/right so right-to-left languages work.
- Before calling work done, run the build, unit tests and lint, and say what was not checked on the phone.
- Uninstalling the app or clearing its data erases habit history on the phone. Ask first. In Claude Code a hook (`.claude/hooks/protect-habit-data.ps1`) blocks the common commands; other agents have no such guard.
- Never use an emulator while the phone is available (the user's rule).
- Try features in Habits Demo (`com.example.habits.demo`, build type `demo`, code in `app/src/demo`), never in the real app. It is the same app with its own database, and refills itself with a year of sample data when it has no habits.
- The user wants faster progress: build a whole roadmap batch, use its defaults instead of asking, and run the full checks once per batch.
- Gradle's connected tests uninstall the app when they finish, so never run them on the phone. `phone-check` runs the same database tests there without uninstalling. Those tests must use their own database file, never `habits.db`.
- Without a phone, run them on an emulator: `$env:ANDROID_SERIAL = 'emulator-5554'; .\gradlew.bat connectedDebugAndroidTest`.
- Keep tests in proportion to this small app. Ask before following the `testing-setup` skill's defaults for Hilt, JaCoCo, Dropshots or multi-size screenshot tests.
- `.claude/skills/android-cli` and `testing-setup` come from Google and are overwritten by updates. Put project rules here, not there.
- Commit when a piece of work is finished or at a critical point, not after every prompt. Do not push.
- Never commit keystores, passwords or `local.properties`.
