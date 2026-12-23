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

## Batch 4: keeping the data safe (next)

- Export everything to a file the user chooses, with category colours and settings, and import it again. The file has a version number, so later changes can still read old files.
- CSV export for analysis in Stata, R or Python. Dates stay Gregorian (ISO) there.
- An automatic weekly copy to a folder the user chooses.

Until this exists, losing the phone loses the history.

## Batch 5: flexible schedules

The largest gap found when comparing with HabitNow. Needs a database migration, so it comes after the export.

- Every N days, and days of the month (in the chosen calendar).
- A number of times a week or month, on any day. Streaks then count weeks or months that reached the number.
- An optional end date, such as for a 30-day challenge.

## Batch 6: reminders and widgets

- One or more optional reminder times per habit, on chosen days, with "Done" and "Skip" in the notification. No reminder once it is done.
- An optional evening summary of what is left.
- A widget for the phone's home screen: today's habits with check buttons, and one with the seven squares.

## Batch 7: comfort

- A note on a day.
- Pause everything for a holiday without breaking streaks.
- Goals, such as 20 times this month.
- A stopwatch and a countdown that fill in the amount of a habit measured in time.
- Persian translation.

## Batch 8: release

- Final name, application ID and signing key. A new ID is a new app to Android, so data moves through export and import: batch 4 comes first.
- Checks on Android 10, with TalkBack, with the largest text and right to left.
- Then choose: Google Play or a file to install.

## Later, if wanted

- Checklist habits, with a name for every step. A count covers most of this.
- App lock.

Left out on purpose: tasks and to-do lists, accounts and cloud backup, priorities, many themes, an interval timer.

## Defaults for open questions

| Question | Default |
|---|---|
| Is there a score for negative habits? | A count of occurrences, and a streak of days without one. No total score. |
| Does a partly finished day count? | The ring and statistics show the part done. Only reaching the target counts for the streak. |
| What does tapping do for a count? | Adds one. |
| Categories | The user's own names, one per habit, optional. |
| Colours | One per category (the user's choice), from a fixed set of about ten that stay readable in light and dark. |
| Language | English first. Persian in batch 7. |

## Working faster

- New features are tried in Habits Demo, not in the real app, so testing neither waits for the phone nor risks real data.
- Checks run once per batch, not after each small change.
- Reports are short: what changed, what was not checked.
