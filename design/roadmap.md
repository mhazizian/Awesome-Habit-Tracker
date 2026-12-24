# Roadmap

Written 2026-12-23. Work is done one batch at a time: build the whole batch, test it once in Habits Demo on the phone, commit, then report.
The marked defaults are used unless the user says otherwise, so a batch does not stop for questions.

Asked for by the user: **[asked]**. Everything else is a proposal.

## Done

Today screen, adding, check-off, streaks, details with calendar, start date, edit, archive, delete, last-7-days squares, weekly trends, statistics page, Habits Demo with a year of sample data.

Batch 1, home screen and swiping (2026-12-23): swipe a habit to finish or skip it, with undo; the same in a long-press menu; earlier days opened by swiping the header or tapping a square; own order, name or unfinished first; hide finished, only what is due, compact rows, squares on or off; swiping between habits on the details page. Database version 3 stores skipped days and the order.

Batch 2, detailed statistics (2026-12-23), for one habit and for all together: a period switch, one square per day with weeks as columns, weekday pattern, months, streak history (one habit) or perfect days (all), what changed (all), and how quickly a miss is followed by a done day.

Batch 3, habit types, colours and categories (2026-12-23): once a day, several times a day, an amount with a unit, and something to avoid; a counter button with a progress ring; ten colours; categories with a filter on the home screen and totals in statistics; totals and averages for amounts, and occurrences and days without for habits to avoid. Database version 4.

Settings and category colours (2026-12-23) **[asked]**: a colour belongs to a category instead of a habit; a settings page with the first day of the week (Saturday at first) and the Jalali calendar for every date, month and calendar page. Database version 5.

Speed (2026-12-23) **[asked]**: the phone gets compiled builds that are not debuggable, long pages are drawn piece by piece, and statistics are calculated in the background.

Batch 4, keeping the data safe (2026-12-23): export and import of everything in one file, with undo after an import; CSV for analysis; a weekly copy to a chosen folder.

Batch 5, flexible schedules (2026-12-23): every few days, days of the month, a number of times a week or month with streaks in weeks or months, and an optional end date. Database version 6, backup format 2.

Week chart and menu (2026-12-23) **[asked]**: the seven squares became columns with a count and five distinct colours, also on the statistics page; the options menu has three items, with sorting and display options in a sheet.

Batch 6, reminders and widgets (2026-12-23): reminder times per habit on chosen days, with "Done" and "Skip" in the notification; an optional evening summary; two widgets, today's habits with check buttons and the week chart. Database version 7, backup format 3.

Batch 7, comfort and checklists (2026-12-23): checklist habits with named steps **[asked]**; a note on a day; a pause for holidays; goals for a week, month or year; a stopwatch and a countdown for habits measured in time; Persian, with a language setting. Database version 8, backup format 4.

Batch 8, release (2026-12-23): the name Habits, the application ID `io.github.mhazizian.habits` and a signing key; version 1.0 as an APK on GitHub, not on Google Play (the user's choice).

## Next

Batch 9, reactions and shorter statistics (planned 2026-12-24, not started), for version 1.1. No database change:

- A stronger reaction when something is ticked **[asked]**: option B, medium, in "Tick reaction" of [design.md](design.md).
- Both statistics pages shorter and simpler, with more charts **[asked]**: "Shorter statistics" of [design.md](design.md).
- An update checker **[asked]**, with GitHub releases as its source. In this batch, because only versions that have it can tell about the next one. Defaults:
  - It reads `https://api.github.com/repos/mhazizian/Awesome-Habit-Tracker/releases/latest`, which needs no account, and compares its tag, such as `v1.1`, with the app's `versionName` number by number, so that 1.10 is newer than 1.9.
  - Settings show the installed version, "Check now", and a switch for checking by itself, off at first. When on, it checks when the app is opened, at most once a day.
  - A newer version is a quiet line on the Today screen that can be dismissed for that version, not a notification. "Download" opens the release page in the browser; the app neither downloads nor installs anything itself.
  - Being offline or refused by GitHub only matters after "Check now", which then says so.
  - It needs the `INTERNET` permission, the first use of the network. Nothing about the habits is sent, but GitHub sees the phone's IP address, and the switch says that. The README has to say it too.
  - Habits Demo and Habits Debug never check by themselves.

Batch 10, habits to avoid and reminders (proposed, not started):

- A limit for habits to avoid, such as at most 3 a week. The row stays calm up to the limit, and is red and shakes above it. Needs a database migration and a new backup format.
- "Add note" beside "Undo" after a habit to avoid happened, to see later what leads to it.
- "Snooze" in reminders, by one hour.

## Later, if wanted

- Time of day: habits in groups for morning, afternoon and evening.
- A weekly review: what went well, what slipped, and the notes of the week.
- Measurements without a target, such as weight, as a line chart.
- App lock.
- Google Play.

Left out on purpose: tasks and to-do lists, accounts and cloud backup, priorities, many themes, an interval timer.

## Defaults for open questions

| Question | Default |
|---|---|
| Is there a score for negative habits? | A count of occurrences, and a streak of days without one. No total score. |
| Does a partly finished day count? | The ring and statistics show the part done. Only reaching the target counts for the streak. |
| What does tapping do for a count? | Adds one. |
| Categories | The user's own names, one per habit, optional. |
| Colours | One per category (the user's choice), from a fixed set of about ten that stay readable in light and dark. |
| Language | English and Persian, following the phone unless chosen in Settings. |

## Working faster

- New features are tried in Habits Demo, not in the real app, so testing neither waits for the phone nor risks real data.
- Checks run once per batch, not after each small change.
- Reports are short: what changed, what was not checked.
