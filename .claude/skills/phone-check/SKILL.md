---
name: phone-check
description: Build Habits, run unit tests and lint, update the app on the connected Android phone without erasing its data, run the database tests there, open it, and check for crashes with a screenshot. Use after a feature or fix, or when asked to run, install or check the app on the phone.
---

# Phone check

1. From the repo root, in PowerShell, run:

   `& .\.claude\skills\phone-check\phone-check.ps1`

   It uses the physical phone by default. Only when no phone is available, use an emulator with `-Serial emulator-5554` (serials come from `adb devices`).
2. If it fails, fix the cause and rerun. Special cases:
   - `unauthorized` or no device: ask the user to unlock the phone and approve USB debugging.
   - `INSTALL_FAILED_UPDATE_INCOMPATIBLE`: the signing key differs. Never uninstall to get past it, because that erases habit history. Tell the user.
3. Open the screenshot it names, `app/build/phone-check.png`, and look at it. Exit code 0 does not mean the screen is right.
4. Try the changed feature itself. Launching the app does not test it. Do this in Habits Demo (`io.github.mhazizian.habits.demo`), which the script also updates, never in the real app.
5. Report what passed, what the screen shows, and what was not checked. "No tests" is not the same as tests passing.

A screenshot can include notifications in the status bar, so do not commit or share it.
