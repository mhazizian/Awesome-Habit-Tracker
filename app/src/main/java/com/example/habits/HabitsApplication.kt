package com.example.habits

import android.app.Application

open class HabitsApplication : Application() {
    val database by lazy { HabitDatabase.open(this) }
}
