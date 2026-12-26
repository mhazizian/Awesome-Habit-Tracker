package com.example.habits

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.ColorFilter
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.LocalSize
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionParametersOf
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.appWidgetBackground
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.lazy.LazyColumn
import androidx.glance.appwidget.lazy.items
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.color.ColorProvider
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.semantics.contentDescription
import androidx.glance.semantics.semantics
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import java.time.LocalDate
import java.time.format.TextStyle as DayStyle

private fun color(role: (androidx.compose.material3.ColorScheme) -> Color) = ColorProvider(role(LightColors), role(DarkColors))
private val text = color { it.onSurface }
private val muted = color { it.onSurfaceVariant }
private val track = color { it.outlineVariant }
private val HabitColor.provider get() = ColorProvider(light, dark)

/** The habits of today, with check buttons. */
class TodayWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val app = context.applicationContext as HabitsApplication
        app.watch()
        val first = app.currentState()
        provideContent {
            val state by app.states.collectAsState(first)
            val options by app.homeOptions.state.collectAsState()
            TodayList(state.today, options)
        }
    }
}

class TodayWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget = TodayWidget()
}

/** The last seven days, as on the home screen of the app. */
class WeekWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val app = context.applicationContext as HabitsApplication
        app.watch()
        val first = app.currentState()
        provideContent {
            val state by app.states.collectAsState(first)
            val settings by app.settings.state.collectAsState()
            Week(state.today, settings.calendar)
        }
    }
}

class WeekWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget = WeekWidget()
}

@Composable
private fun Frame(title: String, detail: String, content: @Composable () -> Unit) {
    val open = actionStartActivity(openApp(LocalContext.current))
    Column(
        GlanceModifier
            .fillMaxSize()
            .appWidgetBackground()
            .background(ImageProvider(R.drawable.widget_background))
            .clickable(open)
            .padding(horizontal = 14.dp, vertical = 10.dp),
    ) {
        Row(GlanceModifier.fillMaxWidth().padding(bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            // The app can be in Persian while the widget is laid out for an English phone.
            Text(title.isolated(), GlanceModifier.defaultWeight(), TextStyle(text, 16.sp, FontWeight.Medium), maxLines = 1)
            Text(detail.isolated(), style = TextStyle(muted, 13.sp), maxLines = 1)
        }
        content()
    }
}

@Composable
private fun TodayList(day: DayState, options: HomeOptions) {
    val context = LocalContext.current.inAppLanguage()
    val rows = options.sort(day.scheduled).filter(options::shows)
    val progress = when {
        day.dueCount == 0 -> if (day.pause == null) "" else context.getString(R.string.paused)
        day.doneCount == day.dueCount -> context.getString(R.string.today_all_done)
        else -> context.getString(R.string.done_of, day.doneCount, day.dueCount)
    }
    Frame(context.getString(R.string.today_title), progress) {
        if (rows.isEmpty()) {
            Text(
                context.getString(if (day.scheduled.isEmpty()) R.string.widget_nothing else R.string.widget_all_done),
                style = TextStyle(muted, 14.sp),
            )
        } else {
            LazyColumn(GlanceModifier.fillMaxSize()) {
                items(rows, itemId = { it.id }) { HabitItem(it, day.date) }
            }
        }
    }
}

@Composable
private fun HabitItem(row: HabitRow, date: LocalDate) {
    val context = LocalContext.current.inAppLanguage()
    val avoid = row.type == HabitType.AVOID
    val happened = row.mark == DayMark.OCCURRED
    Row(GlanceModifier.fillMaxWidth().padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(GlanceModifier.defaultWeight().clickable(actionStartActivity(openApp(context)))) {
            Text(row.name.isolated(), style = TextStyle(if (happened) error else text, 15.sp), maxLines = 1)
            Text(context.statusText(row).isolated(), style = TextStyle(if (happened) error else muted, 12.sp, if (happened) FontWeight.Bold else null), maxLines = 1)
        }
        Spacer(GlanceModifier.width(8.dp))
        // An amount must be typed, steps must be seen, and there is no way to undo a slip here, so these open the app.
        val opens = row.type == HabitType.AMOUNT || row.type == HabitType.AVOID || row.type == HabitType.CHECKLIST
        val action = if (opens) actionStartActivity(openApp(context))
        else actionRunCallback<CheckAction>(actionParametersOf(CheckAction.habit to row.id, CheckAction.day to date.toEpochDay()))
        val state = when {
            avoid -> context.statusText(row)
            row.done -> context.getString(R.string.state_done)
            row.skipped -> context.getString(R.string.state_skipped)
            else -> context.getString(R.string.state_not_done)
        }
        Box(
            GlanceModifier.size(48.dp).clickable(action).semantics {
                contentDescription = context.getString(R.string.widget_check, row.name, state)
            },
            contentAlignment = Alignment.Center,
        ) {
            val shape = when {
                happened -> R.drawable.widget_square
                avoid -> R.drawable.widget_square_outline
                row.done -> R.drawable.widget_circle
                else -> R.drawable.widget_ring
            }
            Symbol(shape, if (happened) error else if (row.done) row.color.provider else if (row.skipped) track else muted, 38)
            when {
                row.skipped -> Symbol(R.drawable.ic_skip, muted, 20)
                row.type == HabitType.ONCE -> if (row.done) Symbol(R.drawable.ic_check, onColor, 22)
                row.amount == 0.0 -> Symbol(R.drawable.ic_add, muted, 18)
                else -> Text(
                    formatAmount(row.amount, context.resources.configuration.locales[0])
                        .let { if (avoid) context.getString(R.string.times_short, it) else it },
                    style = TextStyle(if (happened) onError else if (row.done) onColor else text, 13.sp, FontWeight.Medium),
                    maxLines = 1,
                )
            }
        }
    }
}

/** Something to avoid happened. */
private val error = ColorProvider(LightColors.error, DarkColors.error)
private val onError = ColorProvider(LightColors.onError, DarkColors.onError)

/** On a filled circle. */
private val onColor = ColorProvider(Color.White, DarkColors.background)

@Composable
private fun Symbol(image: Int, tint: ColorProvider, size: Int) =
    Image(ImageProvider(image), null, GlanceModifier.size(size.dp), colorFilter = ColorFilter.tint(tint))

@Composable
private fun Week(day: DayState, calendar: HabitCalendar) {
    val context = LocalContext.current.inAppLanguage()
    val locale = context.resources.configuration.locales[0]
    val days = day.shares.week(day.today)
    val done = days.sumOf { it.share.done }
    val due = days.sumOf { it.share.due }
    // What the title, the texts and the padding leave. Persian letters are taller.
    val barHeight = (LocalSize.current.height - if (locale.language == "fa") 104.dp else 88.dp).coerceIn(16.dp, 160.dp)
    Frame(context.getString(R.string.last_7_days), if (due == 0) "" else context.getString(R.string.done_of, done, due)) {
        Row(GlanceModifier.fillMaxWidth()) {
            for ((date, share) in days) {
                val number = formatAmount(calendar.dayOfMonth(date).toDouble(), locale)
                Column(GlanceModifier.defaultWeight().padding(horizontal = 2.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        if (share.due == 0) "–" else context.getString(R.string.share_short, share.done, share.due),
                        style = TextStyle(if (share.due == 0) muted else text, 11.sp),
                        maxLines = 1,
                    )
                    Bar(share, barHeight)
                    Text(
                        (date.dayOfWeek.getDisplayName(DayStyle.NARROW_STANDALONE, locale) + " " + number).isolated(),
                        style = TextStyle(if (date == day.today) text else muted, 11.sp, if (date == day.today) FontWeight.Bold else null),
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

@Composable
private fun Bar(share: Share, height: androidx.compose.ui.unit.Dp) {
    val level = dayLevel(share)
    // Before Android 12 the corners stay square.
    Box(
        GlanceModifier.fillMaxWidth().padding(vertical = 3.dp),
        contentAlignment = Alignment.BottomCenter,
    ) {
        Box(
            GlanceModifier.fillMaxWidth().height(height).background(track).cornerRadius(6.dp),
            contentAlignment = Alignment.BottomCenter,
        ) {
            if (share.due > 0) {
                val filled = height * share.fraction.toFloat().coerceIn(0.08f, 1f)
                Box(
                    GlanceModifier.fillMaxWidth().height(filled).background(ColorProvider(level.light, level.dark)),
                    contentAlignment = Alignment.Center,
                ) {
                    if (level == DayLevel.ALL) Symbol(R.drawable.ic_check, onColor, 16)
                }
            }
        }
    }
}

/** What the check button does: the same as in the app. */
class CheckAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val app = context.applicationContext as HabitsApplication
        val id = parameters[habit] ?: return
        // The day that the widget showed, also when the tap comes just after midnight.
        val date = parameters[day]?.let(LocalDate::ofEpochDay) ?: return
        val row = app.currentState().on(date).scheduled.find { it.id == id } ?: return
        val dao = app.database.habitDao()
        if (row.type == HabitType.COUNT) dao.addOne(id, date, row.target)
        else dao.setEntry(id, date, if (row.done) null else DayEntry.Amount(row.target, row.target))
        app.refresh(app.currentState())
    }

    companion object {
        val habit = ActionParameters.Key<Long>("habit")
        val day = ActionParameters.Key<Long>("day")
    }
}
