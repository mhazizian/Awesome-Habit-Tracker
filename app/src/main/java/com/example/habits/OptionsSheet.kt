package com.example.habits

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp

/** How the Today screen lists the habits. Every change applies at once, and it stays open for more. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OptionsSheet(options: HomeOptions, onOptions: (HomeOptions) -> Unit, onReorder: () -> Unit, onClose: () -> Unit) {
    ModalBottomSheet(onDismissRequest = onClose, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(bottom = 16.dp)) {
            Column(Modifier.padding(horizontal = 24.dp)) {
                SectionTitle(stringResource(R.string.sort_by))
                FlowRow(Modifier.selectableGroup(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (order in HabitOrder.entries) {
                        val label = when (order) {
                            HabitOrder.OWN -> R.string.order_own
                            HabitOrder.NAME -> R.string.order_name
                        }
                        HabitsChip(stringResource(label), order == options.order) { onOptions(options.copy(order = order)) }
                    }
                }
            }
            TextButton(onClick = onReorder, modifier = Modifier.padding(start = 12.dp, bottom = 12.dp)) {
                Text(stringResource(R.string.change_order))
            }
            Option(R.string.finished_last, options.finishedLast) { onOptions(options.copy(finishedLast = it)) }
            Column(Modifier.padding(start = 24.dp, end = 24.dp, top = 12.dp)) { SectionTitle(stringResource(R.string.show)) }
            Option(R.string.hide_finished, options.hideFinished) { onOptions(options.copy(hideFinished = it)) }
            Option(R.string.only_due, options.onlyDue) { onOptions(options.copy(onlyDue = it)) }
            Option(R.string.compact_rows, options.compact) { onOptions(options.copy(compact = it)) }
            Option(R.string.show_week, options.showSquares) { onOptions(options.copy(showSquares = it)) }
            Option(R.string.mosaic, options.showMosaic) { onOptions(options.copy(showMosaic = it)) }
        }
    }
}

@Composable
private fun Option(@StringRes text: Int, on: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .toggleable(on, role = Role.Switch, onValueChange = onChange)
            .padding(horizontal = 24.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(stringResource(text), modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
        Switch(checked = on, onCheckedChange = null)
    }
}
