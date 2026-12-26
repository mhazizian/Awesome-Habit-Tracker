package com.example.habits

import android.content.Context
import android.net.ConnectivityManager
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import androidx.core.content.edit
import java.io.IOException
import java.net.URL
import java.time.LocalDate
import java.util.concurrent.atomic.AtomicBoolean
import javax.net.ssl.HttpsURLConnection
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.json.JSONException
import org.json.JSONObject

private const val LATEST = "https://api.github.com/repos/mhazizian/Awesome-Habit-Tracker/releases/latest"

/** Opened in the browser. The app itself downloads and installs nothing. */
private const val RELEASES = "https://github.com/mhazizian/Awesome-Habit-Tracker/releases/latest"

/** How a check that the user asked for went. */
enum class CheckResult { CHECKING, NEWEST, NEWER, OFFLINE, REFUSED }

/**
 * @param installed the version of this app
 * @param automatic whether to check by itself when the app is opened, which is on until the user turns it off
 * @param found the newest version that a check has seen
 * @param dismissed the version whose line on the Today screen was closed
 * @param result null until the user asks for a check
 */
data class UpdateState(
    val installed: String,
    val automatic: Boolean = true,
    val found: String? = null,
    val dismissed: String? = null,
    val result: CheckResult? = null,
) {
    /** Null when the installed version is the newest one known. */
    val newer: String? get() = found?.takeIf { isNewer(it, installed) }

    /** What the Today screen tells about. */
    val announced: String? get() = newer?.takeIf { it != dismissed }
}

/** The numbers in a version or in a tag such as "v1.10", or null when it is written in any other way. */
private fun versionNumbers(version: String): List<Int>? =
    if (Regex("""v?\d{1,6}(\.\d{1,6})*""").matches(version)) version.removePrefix("v").split('.').map(String::toInt) else null

/** Number by number, so that 1.10 comes after 1.9. */
fun isNewer(version: String, installed: String): Boolean {
    val new = versionNumbers(version) ?: return false
    val old = versionNumbers(installed) ?: return false
    for (place in 0 until maxOf(new.size, old.size)) {
        val difference = new.getOrElse(place) { 0 } - old.getOrElse(place) { 0 }
        if (difference != 0) return difference > 0
    }
    return false
}

/** The version in GitHub's answer, or null when there is none that can be compared. */
fun releaseVersion(json: String): String? = try {
    JSONObject(json).optString("tag_name").takeIf { versionNumbers(it) != null }?.removePrefix("v")
} catch (_: JSONException) {
    null
}

/** Asks GitHub for the newest release. There must be only one, so that every screen sees the same. */
class UpdateStore(private val context: Context, private val scope: CoroutineScope) {
    private val preferences = context.getSharedPreferences("updates", Context.MODE_PRIVATE)
    private val checking = AtomicBoolean()

    /** Habits Demo and Habits Debug are not released, so they only check when asked to. */
    val checksByItself = !context.packageName.endsWith(".demo") && !context.packageName.endsWith(".debug")

    private val current = MutableStateFlow(
        UpdateState(
            installed = context.packageManager.getPackageInfo(context.packageName, 0).versionName.orEmpty(),
            automatic = preferences.getBoolean("automatic", true),
            found = preferences.getString("found", null),
            dismissed = preferences.getString("dismissed", null),
        ),
    )
    val state: StateFlow<UpdateState> = current.asStateFlow()

    fun setAutomatic(automatic: Boolean) {
        preferences.edit { putBoolean("automatic", automatic) }
        current.update { it.copy(automatic = automatic) }
        if (automatic) checkIfDue()
    }

    fun dismiss(version: String) {
        preferences.edit { putString("dismissed", version) }
        current.update { it.copy(dismissed = version) }
    }

    /** Once a week. Says nothing when it fails, and tries again the next time the app is opened. */
    fun checkIfDue() {
        if (!checksByItself || !state.value.automatic) return
        val last = if (preferences.contains("checkedOn")) LocalDate.ofEpochDay(preferences.getLong("checkedOn", 0)) else null
        if (!isWeekOver(last, LocalDate.now())) return
        check(asked = false)
    }

    fun checkNow() = check(asked = true)

    /** The next visit to the settings begins without the answer of the last one. */
    fun forgetResult() = current.update { it.copy(result = null) }

    private fun check(asked: Boolean) {
        if (asked) current.update { it.copy(result = CheckResult.CHECKING) }
        if (checking.getAndSet(true)) return
        scope.launch(Dispatchers.IO) {
            val result = try {
                ask()
            } catch (_: IOException) {
                CheckResult.OFFLINE
            } finally {
                checking.set(false)
            }
            // Also answers someone who asked while an automatic check was already running.
            current.update { if (it.result == CheckResult.CHECKING) it.copy(result = result) else it }
        }
    }

    private fun ask(): CheckResult {
        if (context.getSystemService(ConnectivityManager::class.java).activeNetwork == null) return CheckResult.OFFLINE
        val connection = URL(LATEST).openConnection() as HttpsURLConnection
        try {
            connection.connectTimeout = 10_000
            connection.readTimeout = 10_000
            connection.setRequestProperty("Accept", "application/vnd.github+json")
            // Otherwise Android names the phone's model and version.
            connection.setRequestProperty("User-Agent", "Habits")
            val answered = connection.responseCode
            preferences.edit { putLong("checkedOn", LocalDate.now().toEpochDay()) }
            if (answered != 200) return CheckResult.REFUSED
            val version = releaseVersion(connection.inputStream.bufferedReader().use { it.readText() }) ?: return CheckResult.REFUSED
            preferences.edit { putString("found", version) }
            current.update { it.copy(found = version) }
            return if (isNewer(version, state.value.installed)) CheckResult.NEWER else CheckResult.NEWEST
        } finally {
            connection.disconnect()
        }
    }
}

class UpdateActions(val setAutomatic: (Boolean) -> Unit, val checkNow: () -> Unit)

@Composable
private fun DownloadButton() {
    val browser = LocalUriHandler.current
    TextButton(
        onClick = {
            try {
                browser.openUri(RELEASES)
            } catch (_: IllegalArgumentException) {
                // There is no browser on this phone.
            }
        },
    ) { Text(stringResource(R.string.download)) }
}

/** A quiet line on the Today screen. */
@Composable
fun UpdateBanner(version: String, onDismiss: () -> Unit) {
    HorizontalDivider()
    Row(Modifier.fillMaxWidth().padding(start = 24.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        FlowRow(Modifier.weight(1f), horizontalArrangement = Arrangement.SpaceBetween, itemVerticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.update_available, version), style = MaterialTheme.typography.bodyLarge)
            DownloadButton()
        }
        IconButton(onClick = onDismiss) {
            Icon(painterResource(R.drawable.ic_close), stringResource(R.string.dismiss), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** A part of the settings page. */
@Composable
fun UpdateSection(state: UpdateState, actions: UpdateActions) {
    Column(Modifier.padding(top = 18.dp, bottom = 12.dp)) {
        Column(Modifier.padding(horizontal = 24.dp)) {
            SectionTitle(stringResource(R.string.updates))
            Help(stringResource(R.string.installed_version, state.installed))
        }
        Row(
            Modifier
                .fillMaxWidth()
                .toggleable(state.automatic, role = Role.Switch, onValueChange = actions.setAutomatic)
                .padding(horizontal = 24.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.check_automatically), style = MaterialTheme.typography.bodyLarge)
                Help(stringResource(R.string.check_automatically_help))
            }
            Switch(checked = state.automatic, onCheckedChange = null)
        }
        val newer = state.newer
        val text = when {
            state.result == CheckResult.CHECKING -> stringResource(R.string.checking)
            state.result == CheckResult.OFFLINE -> stringResource(R.string.check_offline)
            state.result == CheckResult.REFUSED -> stringResource(R.string.check_refused)
            newer != null -> stringResource(R.string.update_available, newer)
            state.result == CheckResult.NEWEST -> stringResource(R.string.is_newest)
            else -> null
        }
        if (text != null) {
            Text(
                text,
                Modifier.padding(horizontal = 24.dp, vertical = 4.dp).semantics { liveRegion = LiveRegionMode.Polite },
                style = MaterialTheme.typography.bodyLarge,
            )
        }
        FlowRow(Modifier.padding(horizontal = 12.dp)) {
            TextButton(onClick = actions.checkNow, enabled = state.result != CheckResult.CHECKING) { Text(stringResource(R.string.check_now)) }
            if (newer != null) DownloadButton()
        }
    }
}

@PreviewLightDark
@Composable
private fun UpdatesPreview() {
    HabitsTheme {
        Surface { Column {
            UpdateBanner("1.2", onDismiss = {})
            UpdateSection(UpdateState("1.1", found = "1.2"), UpdateActions({}, {}))
        } }
    }
}
