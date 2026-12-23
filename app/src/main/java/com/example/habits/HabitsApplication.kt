package com.example.habits

import android.app.Application

open class HabitsApplication : Application() {
    val database by lazy { HabitDatabase.open(this) }
    val settings by lazy { AppSettingsStore(this) }
    val homeOptions by lazy { HomeOptionsStore(this) }
}
