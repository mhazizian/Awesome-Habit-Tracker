# Design

Mockup: [today-mockup.html](today-mockup.html), column 2 (Saffron). It is a picture for decisions; its code is not reused.

## Chosen by the user

- Colour style: Saffron, light and dark, instead of the phone's wallpaper colours.
- Today screen layout from the mockup: a simple list, with the past week as dots.

## Defaults the user has not objected to

Proposed in the mockup review and not discussed. Change them freely if asked.

- Finished habits stay in place, so the list does not jump.
- The add button is at the top, beside the title. At the bottom it covered check circles with large text.
- Done / not done only, no amounts.
- English only. Layouts must still work right to left.
- Week starts on the day set by the phone's region.
- Habits not scheduled today are listed below the others, without a check button, and do not count in "2 of 4 done".
- Days before a habit was added show as not scheduled, not missed.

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
- Tapping the name opens the habit's details (from step 2; until then it does nothing). Only the check button checks it off.
- Screen readers: the button announces the habit and its state; the dots are read as one short summary.

## Screens

Today (home), Habit details (calendar, streaks, correcting past days), Add/edit habit, Settings (export and import). No bottom menu.

## Build order

Step 1 is built. Steps 2 to 4 are proposed, not approved yet.

1. Saffron theme and icon, and the Today screen with saved habits and check-off (Room). Includes adding a habit with a name and weekdays, and unit tests for streaks and dates.
2. Habit details: calendar, correcting past days, edit, archive, delete.
3. Export and import, before relying on the app for real history.
4. One optional reminder per habit.
