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

Batch 9, reactions and shorter statistics (2026-12-24), version 1.1: a stronger reaction when something is ticked **[asked]**; both statistics pages shorter, with more charts **[asked]**; an update checker that reads the GitHub releases **[asked]**, off until turned on in Settings, and the first use of the network. No database change. The checker was tried on the A54 against the real GitHub.

Batch 10, habits to avoid and reminders (2026-12-24), also in version 1.1: a limit for habits to avoid, such as at most 3 a week; "Add note" beside "Undo" after one happened; "In 1 hour" in reminders. Database version 9, backup format 5.

Version 1.1 (2026-12-24): released on GitHub with batches 9 and 10, after a check on the S9 (Android 10) and the emulator (Android 17), including an update from 1.0 that kept its habits.

Order and descriptions (2026-12-24) **[asked]**, for version 1.2: finished habits go to the bottom of Today, unless that is turned off; an optional line that describes a habit. Also for 1.2: habits in groups for morning, afternoon and evening, with a switch in Settings **[asked]**, and a line on Today when nothing was ever saved outside the phone. Database version 11, backup format 6.

Version 1.2 (2026-12-24): released on GitHub, after a check on the S9 (Android 10) and the emulator (Android 17), including an update from 1.1 that kept its habits. Both widgets were also seen with a limit and in Persian, where the order of their texts was fixed. The widget fix itself was seen only on the emulator. The MIT license was added just after the tag.

Batch 12, mosaic (2026-12-26) **[asked]**, built before batch 11: each day is a star with one piece per habit, and each month a picture, on a page of its own and as a strip on Today that can be hidden. The user chose it from three options; badges for milestones could be added beside it later. Backup format 7, no database change. On the S9 its page was far too slow at first; months are now drawn once into a picture.

Batch 11, week chart and updates (2026-12-26) **[asked]**: the week chart on Today scrolls back to the first habit, and the app checks for a new version once a week, on from the start. Tried on the S9 and the emulator. Batches 11 and 12 were released as version 1.3 on GitHub on 2026-12-26, and installed on the A54 over 1.2 the same day.

Version 1.4 (prepared 2026-12-28) **[asked]**, outside the batches: intervals count from the last tick, and changing the start of a habit no longer changes past days. On Today, habits are dragged into order, finished and not scheduled ones are folded at the bottom, the star of the day moved into the header, and the details in a row are smaller. No database or backup change.

## Next

These parts were built but not seen working on a phone:

- A reminder that comes back an hour after "In 1 hour", and that button in Persian. The alarm was planned for the right time, but nobody waited for it.
- The automatic update check a week later, and the line on Today about a new version. A phone that still has 1.3 can show the line once 1.4 is out.
- How the vibration feels, which only the user can judge.

## Batch 13, steps **[asked]**

Planned 2026-12-27, not built. An amount habit can fill itself from the phone's step count. Low battery use comes before fresh numbers **[asked]**.

First, a trial in Habits Demo on the A54, for a few days:

- Check that Health Connect counts steps there by itself (Android 14 or later with SDK extension 20 or later), and compare its totals with Samsung Health.
- Compare the battery use that Android shows for Habits Demo and Health Connect with and without a linked habit.
- Stop and report if the totals are unreliable or the battery use is noticeable.

Then the batch:

- "Fill from: by hand or steps" for an amount habit. Reaching the target completes the day.
- Steps are read from Health Connect as daily totals (`aggregate`, so that two sources are not counted twice). Habits never counts steps itself: no sensor, no service that keeps running, no permanent notification.
- Steps are read only when Habits opens, and just before a reminder or the evening summary of a linked habit. There is no repeating background job. Without a linked habit nothing is read.
- Widgets show the last total that was read, with its time, and a tap reads it again.
- Each reading also covers the days since the last one, so that late steps can complete an earlier day. A day corrected by hand is not overwritten.
- Daily totals are saved in Habits, because Health Connect gives only the 30 days before permission was granted. This needs a new database version with a migration and a test, and a new backup format.
- Permission to read steps is asked only when a habit is linked, and permission to read in the background only if that habit has a reminder or the evening summary is on. If it is refused, the habit can still be filled by hand. The text says that steps stay on the phone.
- The choice is hidden where Health Connect cannot count steps, such as on the S9. That leaves the emulator and Habits Demo on the A54 for testing.

Left out: exercise minutes, workouts, GPS, distance and calories.

## Later, if wanted

- A weekly review: what went well, what slipped, and the notes of the week.
- Measurements without a target, such as weight, as a line chart.

Set aside for now (the user's choice, 2026-12-24): an app lock and Google Play.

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
