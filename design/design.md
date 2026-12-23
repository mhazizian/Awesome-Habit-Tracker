# Design

Mockup: [today-mockup.html](today-mockup.html), column 2 (Saffron). It is a picture for decisions; its code is not reused.

## Chosen by the user

- Colour style: Saffron, light and dark, instead of the phone's wallpaper colours.
- Today screen layout from the mockup: a simple list, with the past week as dots.
- Top of the Today screen: seven squares for the last 7 days (ending today), like GitHub's chart. Stronger colour = larger share of the scheduled habits done, grey = none done, hollow = nothing scheduled.
- Trends both on each habit's details and on a statistics page for all habits, opened by tapping the seven squares.
- Later, not built yet: four habit types, a colour per habit, and categories. See "Planned".

## Defaults the user has not objected to

Proposed in the mockup review and not discussed. Change them freely if asked.

- Finished habits stay in place, so the list does not jump.
- The add button is at the top, beside the title. At the bottom it covered check circles with large text.
- Done / not done only, until the planned habit types are built.
- English only. Layouts must still work right to left.
- Week starts on the day set by the phone's region.
- Habits not scheduled today are listed below the others, without a check button, and do not count in "2 of 4 done".
- Each habit has a start date: today by default, never in the future, and editable. Days before it show as not scheduled and can still be marked done; unmarked days after it count as missed.
- Changing a habit's days applies from today on. Earlier days keep the old schedule, so an edit never breaks a past streak.
- Archived habits are hidden behind "Show archived" at the end of the Today screen. Archived days count as not scheduled, so a streak continues after restoring.
- Trends show 12 calendar weeks as bars, and compare the last 28 days with the 28 before, in percentage points.
- In trends, today counts only once it is done. Archived habits count for the days they were active.
- Deleting asks first and erases the habit's history.

## Colours

| Role (Material 3) | Light | Dark |
|---|---|---|
| background, surface | #FFF9F1 | #17130D |
| onBackground, onSurface | #231A10 | #EDE1D4 |
| onSurfaceVariant, outline | #6B5D4D | #B3A491 |
| outlineVariant (dividers) | #EEE1D1 | #342C22 |
| primary | #8F5200 | #FFB95F |
| onPrimary | #FFFFFF | #452B00 |
| primaryContainer (add button) | #FFDDB5 | #5C3C08 |
| onPrimaryContainer | #432500 | #FFDDB5 |

The launcher icon is a white tick on #8F5200.

## Today screen

- Header: "Today", the date, and "2 of 4 done" ("all done" when finished).
- Row: habit name, seven dots, streak, and a 52 dp check button. Long names wrap.
- Dots, oldest first: filled = done, ring = missed, dash = not scheduled, outlined = today.
- Streak counts scheduled days only. Today adds to it when done and does not break it while still open.
- Tapping the name opens the habit's details. Only the check button checks it off.
- Screen readers: the button announces the habit and its state; the dots are read as one short summary.

## Screens

Today (home), Habit details (streaks, trend, calendar, correcting past days), Statistics, Add/edit habit, Settings (export and import). No bottom menu.

## Build order

Steps 1 and 2 are built, and so are trends and statistics, added at the user's request. Steps 3 and 4 are proposed, not approved yet.

1. Saffron theme and icon, and the Today screen with saved habits and check-off (Room). Includes adding a habit with a name and weekdays, and unit tests for streaks and dates.
2. Habit details: calendar, correcting past days, edit, archive, delete.
3. Export and import, before relying on the app for real history.
4. One optional reminder per habit.

## Planned (asked for by the user on 2026-12-23)

Not built, and its place in the build order is not decided. Doing it before export (step 3) would avoid changing the export format later.

Habit types:

- Once a day: what exists now.
- Many times a day: a target count, such as 8 glasses of water.
- A specific amount a day: a number with a unit, such as 20 pages or 30 minutes.
- Negative: something that should not happen. Each occurrence is a negative point.

Each habit also gets a colour chosen by the user, and a category. The user called both important.

To ask before building:

- Negative habits: is there a total score, or only a count of occurrences? Is the streak the days without one?
- Many times and amounts: does a partly finished day count for anything, and what does the check button do?
- Categories: free names or a fixed list, and do they group or filter the Today screen?
- Colours: a fixed palette that stays readable in light and dark, or any colour?
