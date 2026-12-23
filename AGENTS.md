# Habits

Native Android habit tracker. "Habits" is a working name.
This file is the single source of instructions for every coding agent; `CLAUDE.md` only imports it.

## Status

Repo and agent setup only. There is no Android project yet: it gets created once Android Studio is installed.
Update this section when that changes.

## Decisions

- Kotlin and Jetpack Compose (Material 3), one `app` module until there is a real reason to split.
- Data stays on the phone (Room). No account, server, analytics or `INTERNET` permission in the first version.
- Placeholder application ID `com.example.habits`. It must be replaced before any release, and is permanent after one.
- Tested on a physical Android phone. The emulator is not set up on this laptop.

Not decided yet: minimum Android version, feature list, final name. Ask the user; do not assume.

## Commands (once the project exists)

Run from the repo root in PowerShell. Gradle needs `JAVA_HOME` set to Android Studio's bundled JDK (its `jbr` folder).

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
