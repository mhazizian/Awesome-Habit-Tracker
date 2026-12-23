package com.example.habits

import android.annotation.SuppressLint
import android.content.Context
import android.icu.text.SimpleDateFormat
import android.icu.util.TimeZone
import android.icu.util.ULocale
import android.text.format.DateFormat
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.edit
import androidx.core.text.util.LocalePreferences
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.DecimalStyle
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class AppSettings(
    /** Null follows the phone's regional setting. */
    val weekStart: DayOfWeek? = DayOfWeek.SATURDAY,
    val calendar: HabitCalendar = HabitCalendar.GREGORIAN,
    /** When to tell what is left of the day, or null for never. */
    val summaryAt: LocalTime? = null,
)

val LocalAppSettings = staticCompositionLocalOf { AppSettings() }

/** Remembers the settings on this phone. There must be only one, so that everything sees a change. */
class AppSettingsStore(context: Context) {
    private val preferences = context.getSharedPreferences("settings", Context.MODE_PRIVATE)

    private val current = MutableStateFlow(load())
    val state: StateFlow<AppSettings> = current.asStateFlow()

    private fun load(): AppSettings {
        val default = AppSettings()
        val weekStart = preferences.getString("weekStart", null)
        return AppSettings(
            weekStart = if (weekStart == PHONE) null else DayOfWeek.entries.find { it.name == weekStart } ?: default.weekStart,
            calendar = HabitCalendar.entries.find { it.name == preferences.getString("calendar", null) } ?: default.calendar,
            summaryAt = preferences.getString("summaryAt", null)?.let(LocalTime::parse),
        )
    }

    fun save(settings: AppSettings) {
        current.value = settings
        preferences.edit {
            putString("weekStart", settings.weekStart?.name ?: PHONE)
            putString("calendar", settings.calendar.name)
            putString("summaryAt", settings.summaryAt?.toString())
        }
    }

    private companion object {
        const val PHONE = "PHONE"
    }
}

@Composable
fun firstDayOfWeek(): DayOfWeek =
    LocalAppSettings.current.weekStart ?: phoneFirstDayOfWeek(LocalContext.current.phoneLocale())

/** The library names days "mon", "tue" and so on. */
fun phoneFirstDayOfWeek(locale: Locale): DayOfWeek {
    val name = LocalePreferences.getFirstDayOfWeek(locale)
    return DayOfWeek.entries.firstOrNull { name.isNotEmpty() && it.name.startsWith(name, ignoreCase = true) }
        ?: DayOfWeek.MONDAY
}

fun interface DateText {
    fun format(date: LocalDate): String
}

/** Such as "Wednesday, December 23, 2026". */
const val FULL_DATE = "EEEEdMMMMyyyy"

/** Such as "Dec 23, 2026". */
const val MEDIUM_DATE = "dMMMyyyy"

/** Making one is slow, and a calendar page needs the same one for every day. Only used on the main thread. */
private val dateTexts = mutableMapOf<Triple<Locale, HabitCalendar, String>, DateText>()

/** Writes dates in the chosen calendar, with the parts in [skeleton] in the order of the phone's language. */
@Composable
fun rememberFormatter(skeleton: String): DateText {
    val locale = LocalConfiguration.current.locales[0]
    val calendar = LocalAppSettings.current.calendar
    return remember(locale, calendar, skeleton) {
        dateTexts.getOrPut(Triple(locale, calendar, skeleton)) { dateText(locale, calendar, skeleton) }
    }
}

@SuppressLint("SimpleDateFormat") // Lint does not notice that the constructor is given a locale.
private fun dateText(locale: Locale, calendar: HabitCalendar, skeleton: String): DateText {
    val pattern = DateFormat.getBestDateTimePattern(locale, skeleton)
    return when (calendar) {
        HabitCalendar.GREGORIAN -> DateTimeFormatter.ofPattern(pattern, locale).withDecimalStyle(DecimalStyle.of(locale)).let { DateText(it::format) }
        HabitCalendar.JALALI -> {
            val format = SimpleDateFormat(pattern, ULocale.forLocale(locale).setKeywordValue("calendar", "persian"))
            // Midnight UTC stands for the date, whatever the phone's time zone.
            format.timeZone = TimeZone.GMT_ZONE
            DateText { format.format(Date(it.toEpochDay() * 86_400_000)) }
        }
    }
}
