# Design

Mockup: [today-mockup.html](today-mockup.html), column 2 (Saffron). It is a picture for decisions; its code is not reused.

## Chosen by the user

- Colour style: Saffron, light and dark, instead of the phone's wallpaper colours.
- Today screen layout from the mockup: a simple list, with the past week as dots.
- Top of the Today screen: the last 7 days (ending today). First seven squares in shades of one colour, but the days looked alike, so the user asked for a redesign with clearly different colours (see "Week chart").
- A short options menu: Statistics, Sort and show, Settings.
- Habits to avoid look clearly different from the others, and one that happened looks negative (see "Habits to avoid").
- A stronger reaction when something is ticked: option B, medium, of three (see "Tick reaction").
- Shorter statistics with more charts and less text (see "Shorter statistics").
- Trends both on each habit's details and on a statistics page for all habits, opened from the heading above the week chart, or the options menu.
- Five habit types, with checklists added later, and categories with a colour each.
- Gamification: a mosaic, option C of three, with one piece per habit of the day, and an option to hide it on the Today screen (see "Mosaic").
- Settings: the first day of the week, with Saturday as a choice, and the Jalali calendar.

## Defaults the user has not objected to

Proposed in the mockup review and not discussed. Change them freely if asked.

- Finished habits stay in place, so the list does not jump.
- The add button is at the top, beside the title. At the bottom it covered check circles with large text.
- Types: once a day, a count, an amount with a unit, a checklist, and something to avoid. The type is fixed once anything is recorded, because the numbers would mean something else.
- A tap adds one to a count, and asks for the number of an amount. A long press always asks for the number; zero clears the day. Swiping towards the end fills a count or amount up to its target.
- Only reaching the target counts for streaks and "3 of 4 done". Percentages and squares also count the part that was reached.
- Each day keeps the target it had, so a new target applies from today.
- Habits to avoid are due every day and cannot be skipped. They are left out of all totals, squares and percentages: only occurrences and days without are shown. Today counts as a day without only once it is over.
- One optional category per habit, a name typed by the user. The filter on the home screen also applies to the header and the squares. A new habit gets the category being shown.
- English and Persian. The app follows the phone's language, unless one is chosen in Settings. From Android 13 on, this is the phone's own setting per app. Widgets are laid out in the direction of the phone, not of the app, so their texts are isolated to keep the numbers in place.
- A checklist is done when every step is checked, and each step counts as a part of the day. A tap opens the list. Swiping, and "Done" in a reminder, check everything. Changed steps apply from today; correcting an earlier day measures it by the steps of now.
- Notes belong to one habit and one day, whether it was done or not. They are written from the long-press menu, the details page, or by holding a day in the calendar, where a small dot marks them.
- A pause applies to all habits but those to avoid, which need no time. Its days count as not scheduled, a week or month with a paused day cannot be missed, and no reminders come. It can begin in the past. "End now" makes today count again.
- A goal is a number of days, or a total for counts and amounts, in every week, month or year. It only shows progress and changes no streak or percentage.
- There is one timer at a time. It is offered when the unit is seconds, minutes or hours, in English or Persian. It goes on while the app is closed, and adds its time to the day it was started for. A countdown adds the time by itself when it is over.
- The colour is chosen in the habit form, below the category, and applies to every habit in it. A new category is offered a colour that no other one has. Habits without a category have the app's own colour.
- The week starts on Saturday unless Sunday, Monday or the phone's region is chosen in Settings.
- The Jalali calendar is off at first. It changes how dates are shown and where months begin and end, also in statistics, but never what is stored. The app has its own date picker, because the one of the Material library is Gregorian only.
- Habits not scheduled today are folded below the others, without a check button, and do not count in "2 of 4 done".
- Each habit has a start date: today by default, never in the future, and editable. Days before it show as not scheduled and can still be marked done; unmarked days after it count as missed.
- How often: days of the week, every few days, days of the month, or a number of times a week or month. Habits to avoid only have an end date.
- An interval is counted from the last time the habit was done, early or late, and at first from the start date; a changed interval from the day of the change. After a miss it is due again one interval later, and until then it is late: listed with its button, but not counted, not skippable and without reminders. Every day it is done counts for the streak. A new start date moves its days only from today on. Days of the month keep the calendar they were chosen in, and in a shorter month later ones fall on its last day.
- With a number of times a week or month, no single day is missed: undone days are dashes, and cannot be skipped. The habit is always listed, counts in "2 of 4 done" only when done, and is finished for the day once done or once the number is reached.
- Its streak counts weeks or months that reached the number. The current one counts once it is reached and breaks nothing while open. One cut short by the start, the end, archiving or another schedule cannot be missed.
- In percentages, the times a finished week or month lacked are counted on its last day. Squares and weekdays leave them out, and one such habit shows counts per weekday.
- The end date is the last day, today or later. After it the habit is listed as not scheduled and keeps its streak.
- An import replaces everything, asks first, and can be undone. The export is one readable JSON file; CSV has one row per habit and day, with Gregorian dates.
- The weekly copy is off at first. It is made when the app is opened and the last one is at least 7 days old, because this needs no background work. Old copies are never deleted.
- Changing a habit's days applies from today on. Earlier days keep the old schedule, so an edit never breaks a past streak.
- A habit has no reminder at first. One is shown only when the habit is due and not finished, and disappears when it is finished elsewhere. "Done" fills a count or amount up to its target. Habits to avoid get neither button, those with a number of times a week or month no "Skip". "In 1 hour" shows any reminder again after an hour, unless the habit is finished by then.
- A reminder that comes late still counts on its own day, and up to an hour later past midnight. Several missed ones for a habit give one notification.
- The evening summary is off at first, and 21:00 when turned on. It lists the scheduled habits that are still open, and is not shown when there are none.
- From Android 12 on, reminders can be up to an hour late unless the user allows exact alarms. The app says so below the time, with a button for it, and never asks by itself.
- The list widget follows the sorting and "Hide finished" of the app. Its button does the same as in the app, except that amounts and habits to avoid open the app: an amount must be typed, and there is no undo in a widget.
- Archived habits are hidden behind "Show archived" at the end of the Today screen. Archived days count as not scheduled, so a streak continues after restoring.
- Statistics cover 3 months (13 weeks), 1 year (52 weeks) or everything, 3 months at first. The switch applies to the whole page, except the streak, the goal and the calendar. Changes are against the equal period before, in percentage points; "everything" has none.
- Trends have a point per week for 3 months, also when everything is not more than that, and otherwise per month of the chosen calendar. The first point is a whole week or month, also when the period begins within it.
- A percentage needs at least 7 scheduled days behind it. Below that only the counts are shown.
- The app checks for a new version by itself once a week, when it is opened. This is on from the start (the user's choice, since 1.3), can be turned off in Settings, and stays off for whoever had turned it off. It opens the release page in the browser, and neither downloads nor installs anything.
- In percentages, today counts only once it is done. Archived habits count for the days they were active.
- A skipped day neither breaks nor adds to a streak, and is left out of every count and percentage. A day is never both done and skipped, and only a day on which the habit is due can be skipped.
- Finished habits, also skipped ones, go below those that are still open, in either order. "Finished at the bottom" in "Sort and show" turns that off. Habits to avoid are never finished, so they stay. When the row at the top of the screen goes, the list stays where it is instead of following it.
- Time of day: a habit can be for the morning, afternoon or evening, or for any time, which it is at first. Once one of the habits on Today has a time, they stand under headings in that order, with "Any time" last. Finished habits of every time stand together at the very bottom, without the headings of their times, unless "Finished at the bottom" is off. A time with only habits to avoid left goes below the others. "Group by time of day" in Settings turns the headings off. The clock plays no part. The widget keeps the order, without headings.
- "Hide finished" also hides skipped habits: nothing is left to do for them.
- On an earlier day, dots and streaks are shown as they stood on that day. Archived habits stay hidden there.
- Choosing "Reorder", or dragging a habit on Today, switches the sorting to the user's own order. A habit is dragged only among those under the same heading, or among the finished ones, because it would go back at once. The habits elsewhere, or hidden by a filter, keep their places.
- Finished habits, and those not scheduled, are each folded into one line with their number, "Finished (3)". A tap opens it until the app is closed. The first of these lines is a stronger one with space above it, to be apart from what is left to do. With "Finished at the bottom" off, only those not scheduled are folded.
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
| error | #B3261E | #FF7566 |
| onError | #FFFFFF | #3A0703 |
| errorContainer | #FFDDD6 | #4A1711 |
| onErrorContainer | #5C100B | #FFDAD3 |

Each category has one of ten colours, listed in `HabitColor.kt`. It takes the place of primary in the rows, details pages and bars of its habits, and in its filter chip. A unit test keeps every one at a contrast of at least 4.5 with both backgrounds and with the tick.

The launcher icon is a white tick on #8F5200.

## Week chart

One column per day, filled from the bottom as far as the day went, with "8/11" above it and the weekday and date below. The day on screen has a filled date.
The colour comes in five steps, in `DayLevel`: red below a quarter, orange below half, yellow below three quarters, light green, and green with a tick only when everything was done. A hollow column had nothing scheduled.
Number, height and colour say the same, so the chart also works for colour-blind people. It is only on the Today screen; the grid of days in the statistics keeps the shades of one colour.

It scrolls sideways back to the first day of the oldest habit, and stops at whole days. It opens at the last seven days, and the edge of an eighth shows that there is more. The heading has the dates and the total of the seven days in view. Opening a day moves the chart only as far as needed. The widget keeps to the last seven days.

## Mosaic

In `Mosaic.kt`, `MosaicStar.kt` and `MosaicScreen.kt`. Mockup: [gamification-mockup.html](gamification-mockup.html), option C. There every star has eight points; in the app the number follows the habits of the day.

- A day is a star with one piece for each habit that counts that day, the same ones as in the week chart, in the colour of its category. From five habits on, the star has as many points. With fewer, each piece has several points: eight in all, or six for three habits.
- A piece fills from the middle as far as the target was reached. When everything is done, the corners and the middle fill too, so that whole days join.
- A day with nothing scheduled is only an outline. Days to come are dots, and days before the first habit are blank.
- The frame of a month has a piece for each day on which nothing to avoid happened, or only within its limit, once that day is over. Without such habits there is no frame.
- A month is drawn once, in the background, into a picture. Drawn as shapes in every frame, the page took 150 ms a frame on the S9; now 5.
- Nothing is stored. A corrected day also changes the picture, and nothing is taken away after a miss.
- On the Today screen it is only the star of the day on screen, after the title (mockup: [star-mockup.html](star-mockup.html)). It has no filled corners there, because a square does not fit the round shapes of the header. It turns once when the last habit of the day is done, and a tap opens the mosaic.
- "Mosaic" in "Sort and show" hides this star. The page can then still be opened at the end of the statistics.
- The page shows one month in large, with all other months below. The category chips filter it. Tapping a day offers "Open this day".

## Habits to avoid

They are no task to do, so they share no shape with the others: squares instead of circles.

- They follow the chosen sorting like any other habit (the user's choice). On the Today screen each has a red no-entry sign beside its name.
- Without: a quiet row, small pale squares for the days, and the days without in bold as the achievement. The button is an outlined square with a plus.
- Once it happened that day: the whole row turns red with a bar at its start, "Happened 2 times" replaces the days without, and the button is a filled red square with "2×". Past days on which it happened are red squares with a cross.
- A limit is optional: at most so many times a day, week or month. Up to it nothing turns red: the row stays plain with "2 of 3 this week", and the button and the past days are squares in the habit's own colour. The time that goes over it turns the row red, as without a limit. On later days of that week or month the row is plain again, with the count in red.
- The streak then counts the days, weeks or months that stayed within the limit. A week or month that was not whole, such as the first one, does not add to it. The limit of now also applies to the past.
- In a red or pink category they are grey, so that red only ever means that it happened.
- A tap shows "Undo", because a slip of the finger would look bad, and beside it "Add note", to see later what leads to it.
- Details: red days in the calendar and the grid, pale ones without, and red bars, since more is worse here.

## Tick reaction

In `TickReaction.kt`. Mockup: [tick-mockup.html](tick-mockup.html), option B.

- Done: the category's colour spreads from the button over the row in about 0.35 s, then fades to a pale tint (17%) that stays while the habit is done. The tick pops to 1.25 times its size, with one short vibration.
- A count below its target: a small pop and a very light vibration. The pale tint covers the row as far as the target was reached.
- A habit to avoid happened, or went over its limit: the row flashes in full red, shakes sideways three times (9 dp, 0.34 s) with two heavy vibrations, and settles to the pale red described above. Every further occurrence does the same. Within the limit it only pops, like a count. Only these habits shake, so that a shake always means that something went wrong.
- The last habit of the day: today's column in the week chart bounces once.
- Taking something back, also with "Undo", only fades.
- It plays only for what the user just did on this screen, not when scrolling or opening another day. After a swipe it starts once the row is back in place.
- With "Finished at the bottom" or "Hide finished", the row stays about 0.75 s before it goes.
- When animations are removed on the phone, only the final colours are shown.
- Text on the tint and on the spreading colour (33%) has a contrast of at least 4.5, light and dark, for all ten colours, which a unit test checks. Grey text is full strength while the colour spreads.

## Shorter statistics

Mockup: [statistics-mockup.html](statistics-mockup.html).

All habits, four sections:

1. Result and trend: the percentage in large type with its change in points, and one line chart with the average of the period before as a dashed line. Weeks for 3 months, months for longer periods.
2. Pattern: the grid of days, with a bar per weekday at the end of its row and the weakest one highlighted. Tapping a day offers "Open day".
3. Habits, the best first: name, small trend line, percentage and change on one line. A tap opens the habit.
4. To avoid: the same line with red bars and the number of times.

The category chips of the Today screen filter the whole page. They replace the category section.

One habit: the streak as a bar against the longest, and the goal if there is one; the calendar, which stays first because past days are corrected there; result and trend; pattern; the latest note with "Show all". Archive and delete move to a menu at the top.

- Amounts and counts: the trend is the average per day in their own unit, with the target as the dashed line, so that an unfinished week does not look like a drop. The total stands beside the percentage.
- Checklists: one more chart, a bar per step, the least checked first.
- To avoid: red bars per week or month, days without against the longest, no percentage. The weekday with the most is highlighted. With a limit, bars within it have the habit's own colour, and the limit is a dashed line when it is for as long as a bar.
- Periods: 3 months, 1 year or everything. "4 weeks" goes, since four points show no trend.
- A point with fewer than 7 scheduled days takes the week or month before along. A habit with fewer than 7 in the whole period shows "2 of 5" and no line.
- Exact numbers appear when a chart is tapped. Screen readers need the same numbers.
- Left out: the last 7 days (they are on the Today screen), a separate chart of months, "What changed", "After a miss", perfect days, the list of streaks, the best day, and most explanations.
- With large text, the small trend lines in the list make room for the names.

## Widgets

Today's habits (4 × 3 cells) and the last 7 days (4 × 2), both resizable, in the colours of the app, light and dark. A tap beside the buttons opens the app. The week widget keeps the counts, colours and tick of the week chart, but not its rounded corners before Android 12.

## Today screen

- Header: "Today", the date, and "2 of 4 done" ("all done" when finished).
- Row: habit name, its description on one line, seven dots, streak, goal, the note of the day, and a 52 dp button: a check, or a counter with a progress ring. Long names wrap; a long description is cut off here and shown in full on the habit's page. Compact rows leave it out.
- In a row, the name (16 sp, semi-bold), the dots, today's amount (14 sp) and the button come first. The description, streak, goals and note are details: 12 sp and grey. Without a streak, nothing is said about it.
- Dots, oldest first: filled = done, ring = missed, dash = not scheduled, or not done when any day will do, small dot = skipped, outlined = the day on screen.
- Streak counts scheduled days only, or weeks or months, with "2 of 3 this week" beside it. Today adds to it when done and does not break it while still open.
- Tapping the name opens the habit's details. The check button checks it off.
- Swiping a row towards the end toggles done, towards the start toggles skipped. Holding a row and letting go opens a menu with both, and edit, archive and reorder. Holding and dragging moves the habit.
- After two weeks without an export, an import or a weekly copy, one line says that the habits are only on this phone, and offers the weekly copy. It never comes back once closed or once there is a copy, and waits while there is news about a version.
- "Sort and show" opens a sheet from the bottom with the order and what to show.
- Tapping a day in the week chart, or swiping the header, opens an earlier day. "Back to today" and the back button return.
- Screen readers: the button announces the habit and its state; the dots are read as one short summary.

## Screens

Today (home), Habit details (streak, calendar for correcting past days, trend, pattern, notes), Statistics, Mosaic, Add/edit habit, Settings (first day of the week, calendar, grouping by time of day, language, pauses, evening summary, export, import, weekly copy and updates), opened from the options menu, Timer, opened from the number dialog or the menu of a habit measured in time. No bottom menu.

## What comes next

The order of work and the defaults for open questions are in [roadmap.md](roadmap.md).
