package com.example.habits

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.TextStyle

/** Every change applies at once. */
@Composable
fun SettingsScreen(
    settings: AppSettings,
    today: LocalDate,
    onChange: (AppSettings) -> Unit,
    options: HomeOptions,
    onOptions: (HomeOptions) -> Unit,
    backup: BackupState,
    backupActions: BackupActions,
    pauses: List<Pause>,
    pauseActions: PauseActions,
    updates: UpdateState,
    updateActions: UpdateActions,
    onLanguage: (AppLanguage) -> Unit,
    onBack: () -> Unit,
) {
    val locale = LocalConfiguration.current.locales[0]
    fun nameOf(day: DayOfWeek) = day.getDisplayName(TextStyle.FULL_STANDALONE, locale)

    val snackbar = remember { SnackbarHostState() }
    val message = backup.message?.let { stringResource(it) }
    LaunchedEffect(message) {
        if (message != null) {
            snackbar.showSnackbar(message)
            backupActions.messageShown()
        }
    }

    Scaffold(contentWindowInsets = WindowInsets.safeDrawing, snackbarHost = { SnackbarHost(snackbar) }) { innerPadding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(bottom = 24.dp),
        ) {
            IconButton(onClick = onBack, modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)) {
                Icon(painterResource(R.drawable.ic_back), contentDescription = stringResource(R.string.back))
            }
            Text(
                stringResource(R.string.settings),
                modifier = Modifier.padding(start = 24.dp, end = 24.dp, bottom = 18.dp).semantics { heading() },
                style = MaterialTheme.typography.headlineMedium,
            )
            HorizontalDivider()
            Column(Modifier.selectableGroup().padding(vertical = 18.dp)) {
                Column(Modifier.padding(horizontal = 24.dp)) { SectionTitle(stringResource(R.string.week_start)) }
                for (day in listOf(DayOfWeek.SATURDAY, DayOfWeek.SUNDAY, DayOfWeek.MONDAY, null)) {
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .selectable(day == settings.weekStart, role = Role.RadioButton) { onChange(settings.copy(weekStart = day)) }
                            .padding(horizontal = 24.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(selected = day == settings.weekStart, onClick = null)
                        Text(
                            day?.let(::nameOf) ?: stringResource(R.string.week_start_phone, nameOf(phoneFirstDayOfWeek(LocalContext.current.phoneLocale()))),
                            style = MaterialTheme.typography.bodyLarge,
                        )
                    }
                }
            }
            HorizontalDivider()
            val jalali = settings.calendar == HabitCalendar.JALALI
            Row(
                Modifier
                    .fillMaxWidth()
                    .toggleable(jalali, role = Role.Switch) {
                        onChange(settings.copy(calendar = if (it) HabitCalendar.JALALI else HabitCalendar.GREGORIAN))
                    }
                    .padding(horizontal = 24.dp, vertical = 18.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.use_jalali), style = MaterialTheme.typography.bodyLarge)
                    Text(
                        stringResource(R.string.use_jalali_help, rememberFormatter(MEDIUM_DATE).format(today)),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
                Switch(checked = jalali, onCheckedChange = null)
            }
            HorizontalDivider()
            Row(
                Modifier
                    .fillMaxWidth()
                    .toggleable(options.byTime, role = Role.Switch) { onOptions(options.copy(byTime = it)) }
                    .padding(horizontal = 24.dp, vertical = 18.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.group_by_time), style = MaterialTheme.typography.bodyLarge)
                    Help(stringResource(R.string.group_by_time_help))
                }
                Switch(checked = options.byTime, onCheckedChange = null)
            }
            HorizontalDivider()
            LanguagePicker(onLanguage)
            HorizontalDivider()
            PauseSection(pauses, today, pauseActions)
            HorizontalDivider()
            SummaryPicker(settings.summaryAt, onChange = { onChange(settings.copy(summaryAt = it)) })
            HorizontalDivider()
            BackupSection(backup, today, backupActions)
            HorizontalDivider()
            UpdateSection(updates, updateActions)
            HorizontalDivider()
        }
    }
}

/** Each language is named in itself, so that a wrong choice can be undone by anyone who reads it. */
@Composable
private fun LanguagePicker(onChange: (AppLanguage) -> Unit) {
    val context = LocalContext.current
    val selected = remember(context, LocalConfiguration.current) { context.appLanguage }
    Column(Modifier.selectableGroup().padding(vertical = 18.dp)) {
        Column(Modifier.padding(horizontal = 24.dp)) { SectionTitle(stringResource(R.string.language)) }
        for (language in AppLanguage.entries) {
            val name = when (language) {
                AppLanguage.PHONE -> R.string.language_phone
                AppLanguage.ENGLISH -> R.string.language_english
                AppLanguage.PERSIAN -> R.string.language_persian
            }
            Row(
                Modifier
                    .fillMaxWidth()
                    .selectable(language == selected, role = Role.RadioButton) { if (language != selected) onChange(language) }
                    .padding(horizontal = 24.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                RadioButton(selected = language == selected, onClick = null)
                Text(stringResource(name), style = MaterialTheme.typography.bodyLarge)
            }
        }
    }
}

@PreviewLightDark
@Composable
private fun SettingsScreenPreview() {
    val today = LocalDate.of(2026, 12, 23)
    HabitsTheme {
        SettingsScreen(
            AppSettings(),
            today,
            onChange = {},
            options = HomeOptions(),
            onOptions = {},
            backup = BackupState(weekly = true, folderName = "Documents/Habits", lastCopy = today.minusDays(3)),
            backupActions = BackupActions({}, {}, {}, {}, {}, {}, {}, {}, {}, {}),
            pauses = listOf(Pause(today.minusDays(2), today.plusDays(5))),
            pauseActions = PauseActions({}, {}, {}),
            updates = UpdateState("1.1"),
            updateActions = UpdateActions({}, {}),
            onLanguage = {},
            onBack = {},
        )
    }
}
