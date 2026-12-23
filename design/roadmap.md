# Roadmap

Written 2026-12-23. Work is done one batch at a time: build the whole batch, test it once in Habits Demo on the phone, commit, then report.
The marked defaults are used unless the user says otherwise, so a batch does not stop for questions.

Asked for by the user: **[asked]**. Everything else is a proposal.

## Done

Today screen, adding, check-off, streaks, details with calendar, start date, edit, archive, delete, last-7-days squares, weekly trends, statistics page, Habits Demo with a year of sample data.

## Batch 1: home screen and swiping [asked]

No database change except the manual order and skipped days.

Swiping:

- Swipe a habit towards the end of the row: done, or not done if it already was.
- Swipe it towards the start: skip today. A skipped day does not break the streak and is left out of percentages.
- Every swipe shows "Undo" for a few seconds. Everything a swipe does is also in a menu, for screen readers.
- On the details page, swipe the name area to go to the next or previous habit.

Home screen options:

- Swipe the header, or tap one of the seven squares, to open an earlier day and check off habits for it.
- Long press a habit: skip, edit, archive, reorder.
- Sort by own order (drag), name, or unfinished first.
- Hide finished habits. Filter: all, or only what is due today.
- Compact rows, and show or hide the seven squares.
- The choices are remembered.

## Batch 2: detailed statistics [asked]

All of it for one habit and for all habits together where that makes sense. No database change.

- Period switch: 4 weeks, 3 months, 1 year, everything. It applies to the whole page.
- Year view like GitHub: one square per day, weeks as columns. Tapping a square shows that day.
- Weekday pattern: which days go well and which do not.
- Monthly bars, and this month against the last one.
- Streak history: the longest runs with their dates, and the average run.
- Perfect days: days on which everything scheduled was done, and the longest run of them.
- What changed: habits that improved and got worse the most.
- How quickly a missed day is followed by a done one.
- Numbers with too few days behind them say so instead of showing a misleading percentage.

## Batch 3: habit types, colours and categories [asked]

The largest batch, with a database migration.

- Types: once a day, many times a day (target count), an amount with a unit, and negative (each occurrence is a negative point).
- The check button becomes a counter with a progress ring for counts and amounts. A long press enters a number.
- A colour for each habit, used in its dots, calendar and charts.
- Categories, with a filter on the home screen and totals in statistics.
- Statistics learn the new types: average amount, total, and days since the last occurrence for negative habits.

## Batch 4: keeping the data safe

- Export everything to a file the user chooses, and import it again. The file has a version number, so later changes can still read old files.
- CSV export for analysis in Stata, R or Python.
- An automatic weekly copy to a folder the user chooses.

Until this exists, losing the phone loses the history. It can move ahead of batch 3 if that matters more.

## Batch 5: reminders and widgets

- One optional reminder time per habit, with "Done" and "Skip" in the notification. No reminder once it is done.
- An optional evening summary of what is left.
- A widget for the phone's home screen: today's habits with check buttons, and one with the seven squares.

## Batch 6: comfort

- A note on a day.
- Pause everything for a holiday without breaking streaks.
- Goals, such as 20 times this month, and habits due a number of times a week on any day.
- Persian translation, with a Persian calendar option.

## Batch 7: release

- Final name, application ID and signing key. A new ID is a new app to Android, so data moves through export and import: batch 4 comes first.
- Checks on Android 10, with TalkBack, with the largest text and right to left.
- Then choose: Google Play or a file to install.

## Defaults for open questions

| Question | Default |
|---|---|
| Is there a score for negative habits? | A count of occurrences, and a streak of days without one. No total score. |
| Does a partly finished day count? | The ring and statistics show the part done. Only reaching the target counts for the streak. |
| What does tapping do for a count? | Adds one. |
| Categories | The user's own names, one per habit, optional. |
| Colours | A fixed set of about ten that stay readable in light and dark. |
| Language | English first. Persian in batch 6. |

## Working faster

- New features are tried in Habits Demo, not in the real app, so testing neither waits for the phone nor risks real data.
- Checks run once per batch, not after each small change.
- Reports are short: what changed, what was not checked.
