package com.example.habits

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp

/** Such as "14 of 20 days this month" or "3.5 of 10 hours this week". */
@Composable
fun goalText(progress: GoalProgress, type: HabitType, unit: String): String = stringResource(
    when (progress.period) {
        GoalPeriod.WEEK -> R.string.in_this_week
        GoalPeriod.MONTH -> R.string.in_this_month
        GoalPeriod.YEAR -> R.string.in_this_year
    },
    if (type == HabitType.COUNT || type == HabitType.AMOUNT) {
        progressText(HabitType.AMOUNT, progress.reached, progress.target, unit)
    } else {
        pluralStringResource(R.plurals.days_of, progress.target.toInt(), amountText(progress.reached), amountText(progress.target))
    },
)

/** @param period null for no goal */
@Composable
fun GoalPicker(
    text: String,
    onText: (String) -> Unit,
    period: GoalPeriod?,
    onPeriod: (GoalPeriod?) -> Unit,
    type: HabitType,
    unit: String,
    isError: Boolean,
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(stringResource(R.string.goal_optional), style = MaterialTheme.typography.titleSmall)
        FlowRow(Modifier.selectableGroup(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for (option in listOf(null) + GoalPeriod.entries) {
                val name = when (option) {
                    null -> R.string.no_goal
                    GoalPeriod.WEEK -> R.string.goal_per_week
                    GoalPeriod.MONTH -> R.string.goal_per_month
                    GoalPeriod.YEAR -> R.string.goal_per_year
                }
                HabitsChip(stringResource(name), option == period) { onPeriod(option) }
            }
        }
        if (period != null) {
            val adds = type == HabitType.COUNT || type == HabitType.AMOUNT
            FormTextField(
                text,
                onText,
                if (adds) R.string.goal_total else R.string.goal_days,
                Modifier.fillMaxWidth(),
                keyboardType = if (type == HabitType.AMOUNT) KeyboardType.Decimal else KeyboardType.Number,
                isError = isError && text.isNotEmpty(),
            )
            Help(if (adds && unit.isNotBlank()) stringResource(R.string.goal_help_unit, unit.trim()) else stringResource(R.string.goal_help))
        }
    }
}
