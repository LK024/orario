package io.github.lk024.orario.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.LocalCafe
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material3.Icon
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.pager.HorizontalPager
import io.github.lk024.orario.data.BreakKind
import io.github.lk024.orario.data.BreakSlot
import io.github.lk024.orario.data.Day
import io.github.lk024.orario.data.Lesson
import io.github.lk024.orario.data.LessonSlot
import io.github.lk024.orario.data.ManualReminder
import io.github.lk024.orario.data.Override
import io.github.lk024.orario.data.OverrideKey
import io.github.lk024.orario.data.forDate
import io.github.lk024.orario.data.timeline
import io.github.lk024.orario.data.dateIn
import java.time.LocalDate
import java.time.LocalDateTime

/**
 * Recap settimanale: una colonna per giorno, una riga per ora e, più bassa, per intervallo e pranzo. Tocca una casella per aprire il giorno,
 * scorri a destra o a sinistra per cambiare settimana.
 */
@Composable
fun WeeklyView(
    days: List<Day>,
    overrides: Map<OverrideKey, Override>,
    manualReminders: List<ManualReminder>,
    weekStart: LocalDate,
    weekOffset: Int,
    onWeekOffsetChange: (Int) -> Unit,
    now: LocalDateTime,
    isPaused: (LocalDate) -> Boolean,
    contentPadding: PaddingValues,
    refreshing: Boolean,
    onRefresh: () -> Unit,
    onDayClick: (Int) -> Unit,
) {
    val weekPager = rememberWeekPagerState(weekOffset, onWeekOffsetChange)
    HorizontalPager(state = weekPager, modifier = Modifier.fillMaxSize()) { page ->
        WeekGrid(
            days = days,
            overrides = overrides,
            manualReminders = manualReminders,
            weekStart = weekStart.plusWeeks((weekOffsetOf(page) - weekOffset).toLong()),
            now = now,
            isPaused = isPaused,
            contentPadding = contentPadding,
            refreshing = refreshing,
            onRefresh = onRefresh,
            onDayClick = onDayClick,
        )
    }
}

@Composable
private fun WeekGrid(
    days: List<Day>,
    overrides: Map<OverrideKey, Override>,
    manualReminders: List<ManualReminder>,
    weekStart: LocalDate,
    now: LocalDateTime,
    isPaused: (LocalDate) -> Boolean,
    contentPadding: PaddingValues,
    refreshing: Boolean,
    onRefresh: () -> Unit,
    onDayClick: (Int) -> Unit,
) {
    val today = now.toLocalDate()
    val minute = now.minuteOfDay
    // Le variazioni della settimana mostrata sono già applicate
    val effective = remember(days, overrides, weekStart) {
        days.mapIndexed { index, day -> day.forDate(day.dateIn(weekStart, index), overrides) }
    }
    val lessonSlots = remember(effective) { effective.map { day -> day.timeline().filterIsInstance<LessonSlot>() } }
    // Le pause di ogni giorno, per tipo e per l'ora che le precede
    val breaks = remember(effective) {
        effective.map { day ->
            day.timeline().zipWithNext().mapNotNull { (before, slot) ->
                // Se intervallo e pranzo sono di seguito, il secondo segue l'intervallo e non un'ora
                (slot as? BreakSlot)?.let { it to ((before as? LessonSlot)?.hour ?: (day.config.lunchAfter - 1)) }
            }
        }
    }
    val maxHours = days.maxOf { it.config.totalHours }.coerceAtLeast(1)

    PullToRefreshBox(
        isRefreshing = refreshing,
        onRefresh = onRefresh,
        modifier = Modifier.fillMaxSize().padding(top = contentPadding.calculateTopPadding()),
    ) {
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 12.dp)
                .padding(top = 8.dp, bottom = contentPadding.calculateBottomPadding() + 16.dp),
        ) {
            Row(Modifier.padding(bottom = 8.dp)) {
                Box(Modifier.width(HourLabelWidth))
                days.forEachIndexed { index, day ->
                    val isToday = day.dateIn(weekStart, index) == today
                    val alpha = if (isPaused(day.dateIn(weekStart, index))) PausedAlpha else 1f
                    Column(Modifier.weight(1f).alpha(alpha), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            day.name.take(3).replaceFirstChar(Char::uppercase),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = if (isToday) FontWeight.Bold else FontWeight.Normal,
                            color = if (isToday) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            "${day.dateIn(weekStart, index).dayOfMonth}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            for (hour in 0 until maxHours) {
                Row(Modifier.fillMaxWidth().height(64.dp).padding(vertical = 2.dp)) {
                    Box(Modifier.width(HourLabelWidth).fillMaxHeight(), contentAlignment = Alignment.Center) {
                        Text(
                            "${hour + 1}ª",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    effective.forEachIndexed { index, day ->
                        // Colonna attenuata nei giorni in pausa
                        val alpha = if (isPaused(day.dateIn(weekStart, index))) PausedAlpha else 1f
                        Box(Modifier.weight(1f).fillMaxHeight().padding(horizontal = 2.dp).alpha(alpha)) {
                            if (hour < day.config.totalHours) {
                                val date = day.dateIn(weekStart, index)
                                val slot = lessonSlots[index].getOrNull(hour)
                                val active = date == today && slot != null && minute in slot
                                val changed = OverrideKey(date, hour) in overrides
                                val lesson = day.lessons.getOrNull(hour)
                                // days è l'orario fisso: la lezione che la variazione ha sostituito
                                val original = if (changed) days[index].lessons.getOrNull(hour) else null
                                val reminder = lesson != null && manualReminders.reminderFor(days[index], date, hour) != null
                                LessonCell(lesson, original, active, changed) { onDayClick(index) }
                                if (reminder) {
                                    Icon(
                                        Icons.Rounded.NotificationsActive,
                                        contentDescription = "Promemoria impostato",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.align(Alignment.TopEnd).padding(4.dp).size(12.dp),
                                    )
                                }
                            }
                        }
                    }
                }
                for (kind in BreakKind.entries) {
                    val slots = breaks.map { day -> day.firstOrNull { (slot, after) -> slot.kind == kind && after == hour }?.first }
                    if (slots.all { it == null }) continue
                    // L'altezza segue la dimensione dei caratteri scelta sul telefono
                    val height = with(LocalDensity.current) { MaterialTheme.typography.labelSmall.lineHeight.toDp() } + 12.dp
                    Row(Modifier.fillMaxWidth().height(height).padding(vertical = 2.dp)) {
                        Box(Modifier.width(HourLabelWidth).fillMaxHeight(), contentAlignment = Alignment.Center) {
                            Icon(
                                if (kind == BreakKind.Lunch) Icons.Rounded.Restaurant else Icons.Rounded.LocalCafe,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(14.dp),
                            )
                        }
                        slots.forEachIndexed { index, slot ->
                            val date = effective[index].dateIn(weekStart, index)
                            val alpha = if (isPaused(date)) PausedAlpha else 1f
                            Box(Modifier.weight(1f).fillMaxHeight().padding(horizontal = 2.dp).alpha(alpha)) {
                                if (slot != null) BreakCell(kind, active = date == today && minute in slot) { onDayClick(index) }
                            }
                        }
                    }
                }
            }
        }
    }
}

private val HourLabelWidth = 28.dp

@Composable
private fun LessonCell(lesson: Lesson?, original: Lesson?, active: Boolean, changed: Boolean, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Surface(
        onClick = onClick,
        modifier = Modifier.fillMaxSize(),
        shape = RoundedCornerShape(12.dp),
        contentColor = if (active) colors.onPrimaryContainer else colors.onSurface,
        color = when {
            active -> colors.primaryContainer
            lesson == null -> Color.Transparent
            else -> colors.surfaceContainer
        },
        border = when {
            active -> BorderStroke(2.dp, colors.primary)
            changed -> BorderStroke(2.dp, colors.tertiary)
            lesson == null -> BorderStroke(1.dp, colors.outlineVariant)
            else -> null
        },
    ) {
        Column(
            modifier = Modifier.padding(4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            if (lesson == null) {
                if (original == null) Text("–", color = colors.outline)
            } else {
                Text(lesson.title, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, maxLines = 1)
                // Con una variazione la seconda riga è per la lezione sostituita: l'aula è nella vista del giorno
                if (original == null) lesson.room?.let {
                    Text(
                        it,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (active) colors.onPrimaryContainer.copy(alpha = 0.75f) else colors.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center,
                    )
                }
            }
            original?.let {
                Text(
                    it.title,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (active) colors.onPrimaryContainer.copy(alpha = 0.75f) else colors.onSurfaceVariant,
                    textDecoration = TextDecoration.LineThrough,
                    maxLines = 1,
                )
            }
        }
    }
}

/** Casella bassa dell'intervallo o del pranzo, evidenziata come le ore quando è in corso. */
@Composable
private fun BreakCell(kind: BreakKind, active: Boolean, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Surface(
        onClick = onClick,
        modifier = Modifier.fillMaxSize(),
        shape = RoundedCornerShape(8.dp),
        color = if (active) colors.primaryContainer else colors.surfaceContainerLow,
        contentColor = if (active) colors.onPrimaryContainer else colors.onSurfaceVariant,
        border = if (active) BorderStroke(2.dp, colors.primary) else null,
    ) {
        BoxWithConstraints(Modifier.padding(horizontal = 3.dp), contentAlignment = Alignment.Center) {
            val style = MaterialTheme.typography.labelSmall
            Text(
                fittingLabel(kind.label, style, constraints.maxWidth),
                style = style,
                maxLines = 1,
                softWrap = false,
            )
        }
    }
}

/** [text] intero se sta in [maxWidth] pixel, altrimenti la parte più lunga che ci sta, con il punto: "Interv." */
@Composable
private fun fittingLabel(text: String, style: TextStyle, maxWidth: Int): String {
    val measurer = rememberTextMeasurer()
    return remember(text, style, maxWidth, measurer) {
        fun fits(candidate: String) = measurer.measure(candidate, style, softWrap = false, maxLines = 1).size.width <= maxWidth
        if (fits(text)) text
        else (text.length - 2 downTo 1).map { text.take(it) + "." }.firstOrNull(::fits) ?: text.take(1)
    }
}
