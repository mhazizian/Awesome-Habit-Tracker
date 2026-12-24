package com.example.habits

import android.content.ActivityNotFoundException
import android.net.Uri
import androidx.activity.compose.ManagedActivityResultLauncher
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import java.time.LocalDate

/** What the settings page can do with the data. */
class BackupActions(
    val export: (Uri) -> Unit,
    val exportCsv: (Uri) -> Unit,
    val openImport: (Uri) -> Unit,
    val openUndo: () -> Unit,
    val confirmImport: () -> Unit,
    val cancelImport: () -> Unit,
    val startWeekly: (Uri) -> Unit,
    val stopWeekly: () -> Unit,
    val messageShown: () -> Unit,
    /** No app on the phone can choose files. */
    val noPicker: () -> Unit,
)

private fun <I> ManagedActivityResultLauncher<I, *>.open(input: I, noPicker: () -> Unit) = try {
    launch(input)
} catch (_: ActivityNotFoundException) {
    noPicker()
}

/** What the line on the Today screen can do. */
class CopyActions(val startWeekly: (Uri) -> Unit, val close: () -> Unit, val messageShown: () -> Unit, val noPicker: () -> Unit)

/** A quiet line on the Today screen, when nothing was ever saved outside this phone. */
@Composable
fun CopyBanner(state: BackupState, actions: CopyActions) {
    val folder = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { it?.let(actions.startWeekly) }
    HorizontalDivider()
    Row(Modifier.fillMaxWidth().padding(start = 24.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f).padding(top = 12.dp)) {
            Text(stringResource(R.string.no_copy), style = MaterialTheme.typography.bodyLarge)
            TextButton(
                onClick = { folder.open(null, actions.noPicker) },
                enabled = !state.busy,
                contentPadding = PaddingValues(end = 12.dp),
            ) { Text(stringResource(R.string.copy_every_week)) }
        }
        IconButton(onClick = actions.close) {
            Icon(painterResource(R.drawable.ic_close), stringResource(R.string.dismiss), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** Export, import and the weekly copy, as rows of the settings page. */
@Composable
fun BackupSection(state: BackupState, today: LocalDate, actions: BackupActions) {
    val export = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(BackupViewModel.JSON_TYPE)) { it?.let(actions.export) }
    val exportCsv = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { it?.let(actions.exportCsv) }
    val import = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { it?.let(actions.openImport) }
    val folder = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { it?.let(actions.startWeekly) }

    fun <I> ManagedActivityResultLauncher<I, *>.open(input: I) = open(input, actions.noPicker)

    Column(Modifier.padding(top = 18.dp, bottom = 6.dp)) {
        Column(Modifier.padding(horizontal = 24.dp)) { SectionTitle(stringResource(R.string.your_data)) }
        ActionRow(R.string.export, stringResource(R.string.export_help), !state.busy) { export.open("habits-$today.json") }
        // Any type, because file apps do not agree on the one of these files.
        ActionRow(R.string.import_file, stringResource(R.string.import_help), !state.busy) { import.open(arrayOf("*/*")) }
        if (state.canUndoImport) {
            ActionRow(R.string.undo_import, stringResource(R.string.undo_import_help), !state.busy, actions.openUndo)
        }
        ActionRow(R.string.export_csv, stringResource(R.string.export_csv_help), !state.busy) { exportCsv.open("habits-$today.csv") }
        Row(
            Modifier
                .fillMaxWidth()
                .toggleable(state.weekly, enabled = !state.busy, role = Role.Switch) { if (it) folder.open(null) else actions.stopWeekly() }
                .padding(horizontal = 24.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.weekly_copy), style = MaterialTheme.typography.bodyLarge)
                Help(if (state.weekly) stringResource(R.string.weekly_folder, state.folderName) else stringResource(R.string.weekly_help))
                state.lastCopy?.let { Help(stringResource(R.string.weekly_last, rememberFormatter(MEDIUM_DATE).format(it))) }
                if (state.copyFailed) {
                    Text(
                        stringResource(R.string.weekly_problem),
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }
            Switch(checked = state.weekly, onCheckedChange = null)
        }
    }

    state.pending?.let { ImportDialog(it, actions) }
}

@Composable
private fun ActionRow(@StringRes title: Int, help: String, enabled: Boolean, onClick: () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .clickable(enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 24.dp, vertical = 12.dp),
    ) {
        Text(stringResource(title), style = MaterialTheme.typography.bodyLarge)
        Help(help)
    }
}

@Composable
private fun ImportDialog(pending: PendingImport, actions: BackupActions) {
    val habits = pending.backup.habits.size
    AlertDialog(
        onDismissRequest = actions.cancelImport,
        title = { Text(stringResource(if (pending.undo) R.string.undo_import_title else R.string.import_title)) },
        text = {
            Text(
                stringResource(
                    if (pending.undo) R.string.undo_import_text else R.string.import_text,
                    pluralStringResource(R.plurals.habits, pending.current, pending.current),
                    pluralStringResource(R.plurals.habits, habits, habits),
                    pluralStringResource(R.plurals.recorded_days, pending.backup.completions.size, pending.backup.completions.size),
                ),
            )
        },
        confirmButton = { TextButton(onClick = actions.confirmImport) { Text(stringResource(R.string.replace)) } },
        dismissButton = { TextButton(onClick = actions.cancelImport) { Text(stringResource(R.string.cancel)) } },
    )
}
