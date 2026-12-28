# Habits

A habit tracker for Android that works offline, keeps your data on your phone, and has no account, ads or tracking.

**[Download the latest version](https://github.com/mhazizian/Awesome-Habit-Tracker/releases/latest)** · Android 10 or later · English and Persian

<table>
  <tr>
    <td width="33%"><img src="docs/images/today.png" alt="The Today screen: the last seven days as columns, the star of the day, and habits grouped by time of day with their streaks and check buttons"></td>
    <td width="33%"><img src="docs/images/habit.png" alt="A habit's page with its streak, a calendar of the month and a trend"></td>
    <td width="33%"><img src="docs/images/statistics.png" alt="Statistics of all habits: a result of 89%, a trend, a pattern of days and a line per habit"></td>
  </tr>
  <tr>
    <td align="center"><b>Today</b><br>Tick a habit and its row fills with colour</td>
    <td align="center"><b>Each habit</b><br>Streak, calendar and trend</td>
    <td align="center"><b>Statistics</b><br>How it is going, and on which days</td>
  </tr>
  <tr>
    <td><img src="docs/images/limit.png" alt="A habit to avoid with a limit of three a week: weeks above the limit are red in the chart"></td>
    <td><img src="docs/images/mosaic.png" alt="The mosaic: a month of stars, one per day, with a coloured piece for each habit that was done"></td>
    <td><img src="docs/images/persian.png" alt="The Today screen in Persian and in dark mode, from right to left, with dates in the Jalali calendar"></td>
  </tr>
  <tr>
    <td align="center"><b>Things to avoid</b><br>With a limit, such as 3 a week</td>
    <td align="center"><b>Mosaic</b><br>A star a day, a piece for each habit</td>
    <td align="center"><b>Persian and dark mode</b><br>Right to left, with the Jalali calendar</td>
  </tr>
</table>

## What it does

**Track any kind of habit**
- Once a day, several times a day, an amount such as 500 words, or a checklist with steps.
- Things to avoid: count the days without, or set a limit per day, week or month.
- Schedules on chosen weekdays, every few days, on days of the month, or a number of times a week or month.
- A stopwatch and a countdown for habits measured in time.
- Morning, afternoon and evening habits in their own groups, with finished ones folded away at the bottom. Hold and drag a habit to move it.

**Stay on track**
- Reminders with "Done", "Skip" and "In 1 hour", and an optional evening summary.
- Two home screen widgets: today's habits, and the last seven days.
- Goals for a week, month or year.
- Skip a day, or pause everything for a holiday, without losing your streaks.

**See how it is going**
- Streaks, trends and weekday patterns, for one habit or all of them.
- A mosaic that grows with your habits: each day is a star with one piece per habit, and each month a picture.
- Every past day, by scrolling back in the week chart.
- A calendar for every habit, where you can correct past days and write notes.
- Categories with their own colours.

## Your data stays yours

Everything is stored on your phone. There is no account and no server.

- **Keep a copy.** Export everything to one file in Settings and import it on another phone, or turn on a weekly copy to a folder you choose. If you lose the phone, those files are the only copy.
- **Analyse it yourself.** Export a CSV file for Excel, R, Python or Stata.
- **One use of the internet.** The app asks GitHub once a week whether there is a new version, when you open it. You can turn this off in Settings. GitHub then sees your IP address, as with any website. Nothing about you or your habits is sent.

## Install

1. On your phone, open the [latest release](https://github.com/mhazizian/Awesome-Habit-Tracker/releases/latest) and download the `.apk` file.
2. Open it. Android asks once whether to allow installing from there.

To update, install the new version over the old one, and your habits stay. Do not uninstall the app first, because that erases them.

## Build it yourself

Habits is written in Kotlin with Jetpack Compose, Room and Glance. You need [Android Studio](https://developer.android.com/studio), which includes the JDK and installs the Android SDK. Open the project there and run it, or build it in PowerShell:

```powershell
$env:JAVA_HOME = "$env:ProgramFiles\Android\Android Studio\jbr"
.\gradlew.bat assembleDebug
```

Decisions and conventions are in [AGENTS.md](AGENTS.md), the design in [design/design.md](design/design.md), and plans in [design/roadmap.md](design/roadmap.md).

## License

[MIT](LICENSE)

The folders `android-cli` and `testing-setup` in `.claude/skills` come from Google and keep their own license.
