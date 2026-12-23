package com.example.habits

import android.app.LocaleManager
import android.content.Context
import android.content.res.Configuration
import android.content.res.Resources
import android.os.Build
import android.os.LocaleList
import androidx.core.content.edit
import java.util.Locale

/** The languages that the app is written in. */
enum class AppLanguage(val tag: String?) { PHONE(null), ENGLISH("en"), PERSIAN("fa") }

private const val PREFERENCES = "language"
private const val TAG = "tag"

/** Android 13 and later have such a setting of their own, which is used there. */
private val systemKeepsIt = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU

val Context.appLanguage: AppLanguage
    get() {
        val tag = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            getSystemService(LocaleManager::class.java).applicationLocales.let { if (it.isEmpty) null else it[0].language }
        } else {
            getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE).getString(TAG, null)
        }
        return AppLanguage.entries.find { it.tag == tag } ?: AppLanguage.PHONE
    }

/** On Android 12 and earlier, open screens must be created again afterwards. */
fun Context.saveAppLanguage(language: AppLanguage) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        getSystemService(LocaleManager::class.java).applicationLocales =
            language.tag?.let(LocaleList::forLanguageTags) ?: LocaleList.getEmptyLocaleList()
    } else {
        getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE).edit { putString(TAG, language.tag) }
    }
}

/** For texts outside a screen too, such as notifications and widgets. */
fun Context.inAppLanguage(): Context {
    val tag = if (systemKeepsIt) null else appLanguage.tag
    return if (tag == null) this else createConfigurationContext(Configuration().apply { setLocale(Locale.forLanguageTag(tag)) })
}

/** Of the phone, whatever language the app has. */
fun Context.phoneLocale(): Locale =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) getSystemService(LocaleManager::class.java).systemLocales[0]
    else Resources.getSystem().configuration.locales[0]

/** What the user wrote, kept in its own order: otherwise "30 days" is shown as "days 30" between right-to-left texts. */
fun String.isolated() = "\u2068$this\u2069"
