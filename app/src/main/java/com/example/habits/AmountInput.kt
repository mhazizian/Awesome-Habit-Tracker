package com.example.habits

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import java.text.NumberFormat
import java.util.Locale

/** At most two decimals, and none when they are zero. */
fun formatAmount(amount: Double, locale: Locale): String =
    NumberFormat.getNumberInstance(locale).apply { maximumFractionDigits = 2 }.format(amount)

/** What [formatAmount] writes, without separators between thousands, so that it can be read back. */
fun editableAmount(amount: Double, locale: Locale): String =
    NumberFormat.getNumberInstance(locale).apply { maximumFractionDigits = 2; isGroupingUsed = false }.format(amount)

/** Reads digits of any script, with a point or a comma before the decimals. Null when it is not a number from 0 up. */
fun parseAmount(text: String, wholeOnly: Boolean): Double? {
    val plain = text.trim().map { char ->
        when {
            Character.isDigit(char) -> '0' + Character.digit(char, 10)
            char == '.' || char == ',' || char == '\u066B' -> '.'
            else -> return null
        }
    }.joinToString("")
    if (wholeOnly && '.' in plain) return null
    return plain.toDoubleOrNull()?.takeIf { it < 1_000_000 }
}

@Composable
fun amountText(amount: Double): String = formatAmount(amount, LocalConfiguration.current.locales[0])

/** Such as "3 of 8 glasses", "2 of 5 steps", or "Happened 2 times" for a habit to avoid. */
@Composable
fun progressText(type: HabitType, amount: Double, target: Double, unit: String): String = when {
    type == HabitType.AVOID ->
        if (amount > 0) pluralStringResource(R.plurals.happened, amount.toInt(), amount.toInt()) else stringResource(R.string.state_clean)
    type == HabitType.CHECKLIST -> pluralStringResource(R.plurals.steps_of, target.toInt(), amountText(amount), amountText(target))
    unit.isEmpty() -> stringResource(R.string.amount_of, amountText(amount), amountText(target))
    else -> stringResource(R.string.amount_of_unit, amountText(amount), amountText(target), unit)
}

@Composable
fun timesText(count: Int): String = pluralStringResource(R.plurals.times, count, count)

/** Asks for the whole amount of one day. Zero clears the day. With [onTimer], the time can be measured instead. */
@Composable
fun AmountDialog(
    title: String,
    type: HabitType,
    unit: String,
    amount: Double,
    onSave: (Double) -> Unit,
    onDismiss: () -> Unit,
    onTimer: (() -> Unit)? = null,
) {
    val locale = LocalConfiguration.current.locales[0]
    // Selected, so that typing replaces it.
    var text by rememberSaveable(stateSaver = TextFieldValue.Saver) {
        val start = if (amount == 0.0) "" else editableAmount(amount, locale)
        mutableStateOf(TextFieldValue(start, TextRange(0, start.length)))
    }
    val wholeOnly = type != HabitType.AMOUNT
    val value = if (text.text.isBlank()) 0.0 else parseAmount(text.text, wholeOnly)
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title.isolated()) },
        text = { Column {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                modifier = Modifier.focusRequester(focus),
                label = { Text(unit.ifEmpty { stringResource(if (wholeOnly) R.string.how_many_times else R.string.amount) }) },
                isError = value == null,
                supportingText = { if (value == null) Text(stringResource(R.string.not_a_number)) },
                keyboardOptions = KeyboardOptions(
                    keyboardType = if (wholeOnly) KeyboardType.Number else KeyboardType.Decimal,
                    imeAction = ImeAction.Done,
                ),
                keyboardActions = KeyboardActions(onDone = { value?.let(onSave) }),
                singleLine = true,
            )
            if (onTimer != null) TextButton(onClick = onTimer) { Text(stringResource(R.string.use_timer)) }
        } },
        confirmButton = {
            TextButton(onClick = { value?.let(onSave) }, enabled = value != null) { Text(stringResource(R.string.save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}
