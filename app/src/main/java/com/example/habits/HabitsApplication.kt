package com.example.habits

import android.app.Application

class HabitsApplication : Application() {
    val database by lazy { HabitDatabase.open(this) }
}
