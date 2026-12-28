# Habits

Native Android habit tracker, named Habits.
This file is the single source of instructions for every coding agent; `CLAUDE.md` only imports it.

## Status

Done: the Today screen, adding, check-off, and habit details with a calendar, editing, archiving and deleting. Trends, a statistics page, swiping, skipped days, earlier days and home screen options are also built (batch 1), detailed statistics with a period switch (batch 2), habit types and categories with colours (batch 3), export, import and a weekly copy (batch 4), flexible schedules with an end date (batch 5), reminders, an evening summary and two widgets (batch 6), checklists, notes, pauses, goals, a timer and Persian (batch 7), the release as an APK (batch 8), a reaction to ticking, shorter statistics and an update checker (batch 9), limits for habits to avoid and snoozing reminders (batch 10), and finished habits at the bottom, a description and a time of day for each habit, and a line about a missing copy (1.2), a mosaic with a star per day (batch 12), and a week chart that scrolls and a weekly update check (batch 11). Version 1.4, prepared on 2026-12-28 and not released yet: intervals counted from the last tick, and a calmer Today screen, with dragging, finished habits folded, the star in the header and smaller details. A settings page has the first day of the week, the Jalali calendar, the language, pauses, the evening summary and the backups. Storage is Room.
Batches 1 to 12 of `design/roadmap.md` are done. What is left to check or build is under "Next" and "Later" there. Versions 1.1 and 1.2 were released on GitHub on 2026-12-24, and 1.3 on 2026-12-26. Database version 11 and backup format 7 are therefore in use, and any change needs a new number. Update this when something is added.
The user removed the old Habits (`com.example.habits`) from the A54 on 2026-12-24 and starts anew with version 1.1, so nothing needs to be moved. The real habits are now in Habits on the A54 (`io.github.mhazizian.habits`), beside Habits Demo.
The S9 used for tests has an empty Habits, and sample data in Habits Demo.
Update this section when that changes.

## Decisions

- Kotlin and Jetpack Compose (Material 3), one `app` module until there is a real reason to split.
- Data stays on the phone (Room 3, package `androidx.room3`, with KSP). Exported schemas in `app/schemas` are committed. No account, server, analytics or `INTERNET` permission in the first version. From 1.1 on, `INTERNET` is allowed only for the update checker (`Updates.kt`), which reads GitHub releases and sends no user data.
- Minimum Android 10 (API 29), target API 37, compiled against 37.1 because current Compose needs it.
- Cloud backup is off, so losing the phone loses whatever was not exported. The weekly copy is optional and off at first. Direct phone-to-phone transfer is allowed.
- Design and colours: `design/design.md`. Read it before any UI work.
- Application ID `io.github.mhazizian.habits`, permanent since 1.0. The code keeps the package `com.example.habits`.
- Released as an APK on GitHub, not on Google Play. For a new version, raise `versionCode` and `versionName`, and tag it like `v1.1`: the update checker reads the version from the tag of the newest release that is not a pre-release.
- The signing key is in `%USERPROFILE%\Habits signing`, outside the repository. Never read, print, copy or replace it: without it, installed apps cannot be updated.
- The main target is a Samsung Galaxy A54 (Android 16). Since 2026-12-23, tests run on a Galaxy S9 (Android 10). An emulator, `Medium_Phone`, runs Android 17 (API 37).
- Phones get the build type `release`. `debug` is another app, Habits Debug, only for the database tests, and `demo` is Habits Demo. Neither shares data with the real one. `demo` is not debuggable, because debuggable Compose is far slower.
- Reminders use one alarm for the next moment (`ReminderScheduler.kt`), planned again after every change. Widgets are made with Glance. Both read `HabitsApplication.states`, so that nothing is calculated twice in different ways.

## Commands

Run from the repo root in PowerShell. First set `$env:JAVA_HOME = "$env:ProgramFiles\Android\Android Studio\jbr"`.
The SDK path is in `local.properties`, which is not committed.

- Build: `.\gradlew.bat assembleDebug`
- Unit tests: `.\gradlew.bat testDebugUnitTest`
- Lint: `.\gradlew.bat lintDebug`
- Release APK: `.\gradlew.bat assembleRelease`, written to `app/build/outputs/apk/release/app-release.apk`
- Everything at once, plus opening the app, a crash check and a screenshot: `& .\.claude\skills\phone-check\phone-check.ps1` (Claude: the `phone-check` skill)
- Render the Compose previews in light and dark with sample data, without a device: Android CLI `preview render -o <folder> --fqn com.example.habits.TodayScreenKt.TodayScreenPreview :app`
- Android CLI (docs search, layout, emulators): `& "$env:USERPROFILE\.android\bin\android-cli.exe" --no-metrics <command>`. Always pass `--no-metrics`. Where the `android-cli` skill says `android`, use this path; do not reinstall it.

## Rules

- Look up current versions of Gradle, the Android Gradle Plugin, Kotlin and libraries in official docs. Do not rely on memory.
- Keep versions in `gradle/libs.versions.toml`. Commit the Gradle wrapper, including its jar.
- Store completions by the user's local calendar date, not a timestamp. Test streaks across midnight, time zone and daylight saving changes.
- Show dates only through `rememberFormatter`, and take months from `HabitCalendar` and the week start from `firstDayOfWeek()`, so that the settings apply everywhere.
- Show names, notes and categories that the user wrote with `isolated()`, so that they keep their order in the other writing direction.
- Every Room schema change needs a migration and a test. Never use destructive migration: it erases the user's history.
- Whatever is added to the database also belongs in the export (`Backup.kt`). When its format changes, raise `BACKUP_FORMAT`, keep reading the older ones, and never change the old files in `BackupTest`.
- Put user-visible text in string resources, in English and Persian (`values-fa`), and numbers through `amountText` so that they get Persian digits, and use start/end rather than left/right so right-to-left languages work.
- Before calling work done, run the build, unit tests and lint, and say what was not checked on the phone.
- Uninstalling the app or clearing its data erases habit history on the phone. Ask first. In Claude Code a hook (`.claude/hooks/protect-habit-data.ps1`) blocks the common commands; other agents have no such guard.
- Never use an emulator while the phone is available, except before a release, which is checked on both (the user's rule).
- Try features in Habits Demo (`io.github.mhazizian.habits.demo`, build type `demo`, code in `app/src/demo`), never in the real app. It is the same app with its own database, and refills itself with a year of sample data when it has no habits.
- The user wants faster progress: build a whole roadmap batch, use its defaults instead of asking, and run the full checks once per batch.
- Gradle's connected tests uninstall the app when they finish, so never run them on the phone. `phone-check` runs the same database tests there, in Habits Debug, without uninstalling. Those tests must use their own database file, never `habits.db`.
- Without a phone, run them on an emulator: `$env:ANDROID_SERIAL = 'emulator-5554'; .\gradlew.bat connectedDebugAndroidTest`.
- Keep tests in proportion to this small app. Ask before following the `testing-setup` skill's defaults for Hilt, JaCoCo, Dropshots or multi-size screenshot tests.
- `.claude/skills/android-cli` and `testing-setup` come from Google and are overwritten by updates. Put project rules here, not there.
- Commit when a piece of work is finished or at a critical point, not after every prompt. Do not push.
- The README is for visitors of the GitHub page. Its pictures in `docs/images` show made-up habits in Habits Demo, without the status bar. Renew them when those screens change much.
- Never commit keystores, passwords or `local.properties`.
