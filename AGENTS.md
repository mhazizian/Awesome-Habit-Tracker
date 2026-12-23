# Habits

Native Android habit tracker. "Habits" is a working name.
This file is the single source of instructions for every coding agent; `CLAUDE.md` only imports it.

## Status

The Android project builds and shows an empty home screen. No habit features, database or unit tests yet.
Update this section when that changes.

## Decisions

- Kotlin and Jetpack Compose (Material 3), one `app` module until there is a real reason to split.
- Data stays on the phone (Room). No account, server, analytics or `INTERNET` permission in the first version.
- Minimum Android 10 (API 29), target API 37, compiled against 37.1 because current Compose needs it.
- Cloud backup is off, so losing the phone loses the history until an export feature exists. Direct phone-to-phone transfer is allowed.
- Placeholder application ID `com.example.habits`. It must be replaced before any release, and is permanent after one.
- Tested on a physical Samsung Galaxy A54. The emulator is not set up on this laptop.

Not decided yet: feature list, final name. Ask the user; do not assume.

## Commands

Run from the repo root in PowerShell. First set `$env:JAVA_HOME = "$env:ProgramFiles\Android\Android Studio\jbr"`.
The SDK path is in `local.properties`, which is not committed.

- Build: `.\gradlew.bat assembleDebug`
- Unit tests: `.\gradlew.bat testDebugUnitTest`
- Lint: `.\gradlew.bat lintDebug`
- Install on the connected phone: `.\gradlew.bat installDebug`

## Rules

- Look up current versions of Gradle, the Android Gradle Plugin, Kotlin and libraries in official docs. Do not rely on memory.
- Keep versions in `gradle/libs.versions.toml`. Commit the Gradle wrapper, including its jar.
- Store completions by the user's local calendar date, not a timestamp. Test streaks across midnight, time zone and daylight saving changes.
- Every Room schema change needs a migration and a test. Never use destructive migration: it erases the user's history.
- Put user-visible text in string resources, and use start/end rather than left/right so right-to-left languages work.
- Before calling work done, run the build, unit tests and lint, and say what was not checked on the phone.
- Uninstalling the app or clearing its data erases habit history on the phone. Ask first.
- Commit when a piece of work is finished or at a critical point, not after every prompt. Do not push.
- Never commit keystores, passwords or `local.properties`.
