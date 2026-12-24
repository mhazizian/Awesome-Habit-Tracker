# Habits

A native Android habit tracker that works offline and keeps its data on the phone.

Status: you can add, edit, archive and delete habits, check them off, see streaks and trends, and correct past days in a calendar. Habits can have several times a day, amounts, checklists, flexible schedules, goals, categories, notes and reminders, and there are two home screen widgets. Something to avoid can have a limit, such as three times a week. A timer fills in habits measured in time, and a pause protects streaks during a holiday. The app is in English and Persian, with the Gregorian or the Jalali calendar. Everything can be exported to a file and imported again.

## Install

Download the APK from the [releases](https://github.com/mhazizian/Awesome-Habit-Tracker/releases) on a phone with Android 10 or later, and open it. Android asks once whether to allow installing from there.

There is no account and no server, so the data is only on the phone. Export it now and then in Settings, or turn on the weekly copy.

The app uses the internet for one thing only: asking GitHub whether there is a new version. It does so when you tap "Check now" in Settings, or at most once a day if you turn that on there. GitHub then sees the phone's IP address, as with any website; nothing about you or your habits is sent. New versions are downloaded and installed by you, from the releases page.

## Requirements for building

- Android Studio (includes the JDK and installs the Android SDK)
- An Android phone with USB debugging turned on

Project decisions and conventions are in [AGENTS.md](AGENTS.md).
