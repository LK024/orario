package io.github.lk024.orario.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.MeetingRoom
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.rounded.EventBusy
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsPaused
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.lk024.orario.data.BreakSlot
import io.github.lk024.orario.data.Day
import io.github.lk024.orario.data.Lesson
import io.github.lk024.orario.data.LessonSlot
import io.github.lk024.orario.data.ManualReminder
import io.github.lk024.orario.data.Override
import io.github.lk024.orario.data.OverrideKey
import io.github.lk024.orario.data.Slot
import io.github.lk024.orario.data.forDate
import io.github.lk024.orario.data.formatMinutes
import io.github.lk024.orario.data.timeline
import io.github.lk024.orario.data.dateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalDateTime

@Composable
fun DailyView(
    days: List<Day>,
    overrides: Map<OverrideKey, Override>,
    manualReminders: List<ManualReminder>,
    weekStart: LocalDate,
    weekOffset: Int,
    onWeekOffsetChange: (Int) -> Unit,
    now: LocalDateTime,
    pauseLabel: (LocalDate) -> String?,
    pagerState: PagerState,
    contentPadding: PaddingValues,
    refreshing: Boolean,
    onRefresh: () -> Unit,
    onLessonLongPress: (LessonMenuTarget) -> Unit,
) {
    val scope = rememberCoroutineScope()
    val today = now.toLocalDate()
    Column(Modifier.fillMaxSize().padding(top = contentPadding.calculateTopPadding())) {
        // La riga dei giorni scorre fra le settimane, come in Google Calendar; toccando un giorno lo si apre
        val weekPager = rememberWeekPagerState(weekOffset, onWeekOffsetChange)
        HorizontalPager(state = weekPager) { page ->
            val pageWeekStart = weekStart.plusWeeks((weekOffsetOf(page) - weekOffset).toLong())
            PrimaryTabRow(selectedTabIndex = pagerState.currentPage.coerceAtMost(days.lastIndex), divider = {}) {
                days.forEachIndexed { index, day ->
                    val date = day.dateIn(pageWeekStart, index)
                    Tab(
                        selected = pagerState.currentPage == index,
                        onClick = { scope.launch { pagerState.animateScrollToPage(index) } },
                        modifier = Modifier.height(64.dp),
                    ) {
                        DayTabLabel(day.name.take(3), date.dayOfMonth, isToday = date == today, paused = pauseLabel(date) != null)
                    }
                }
            }
        }
        // Fuori dal pager, così la linea resta ferma mentre i giorni scorrono
        HorizontalDivider()
        PullToRefreshBox(isRefreshing = refreshing, onRefresh = onRefresh, modifier = Modifier.weight(1f)) {
            HorizontalPager(state = pagerState, modifier = Modifier.fillMaxSize(), beyondViewportPageCount = 1) { page ->
                val date = days[page].dateIn(weekStart, page)
                DayPage(
                    day = days[page],
                    date = date,
                    pauseLabel = pauseLabel(date),
                    overrides = overrides,
                    manualReminders = manualReminders,
                    now = now,
                    bottomPadding = contentPadding.calculateBottomPadding(),
                    onLessonLongPress = onLessonLongPress,
                )
            }
        }
    }
}

@Composable
private fun DayTabLabel(name: String, dayOfMonth: Int, isToday: Boolean, paused: Boolean) {
    Column(Modifier.alpha(if (paused) PausedAlpha else 1f), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(name.replaceFirstChar(Char::uppercase), style = MaterialTheme.typography.labelMedium)
        Box(
            modifier = Modifier
                .padding(top = 2.dp)
                .size(28.dp)
                .background(if (isToday) MaterialTheme.colorScheme.primary else Color.Transparent, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = "$dayOfMonth",
                style = MaterialTheme.typography.titleSmall,
                color = if (isToday) MaterialTheme.colorScheme.onPrimary else Color.Unspecified,
            )
        }
    }
}

@Composable
private fun DayPage(
    day: Day,
    date: LocalDate,
    pauseLabel: String?,
    overrides: Map<OverrideKey, Override>,
    manualReminders: List<ManualReminder>,
    now: LocalDateTime,
    bottomPadding: Dp,
    onLessonLongPress: (LessonMenuTarget) -> Unit,
) {
    val effective = remember(day, date, overrides) { day.forDate(date, overrides) }
    val slots = remember(effective) { effective.timeline() }
    val isToday = date == now.toLocalDate()
    val minute = now.minuteOfDay

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        // Spazio sotto per la barra di navigazione trasparente e il FAB
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = bottomPadding + 96.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item(key = "header") { DayHeader(day, date, isToday, slots) }
        if (pauseLabel != null) item(key = "paused") { PausedBanner(pauseLabel) }
        // In pausa l'orario resta leggibile ma attenuato, come una giornata senza impegni
        val slotAlpha = if (pauseLabel != null) PausedAlpha else 1f
        items(slots, key = { it.key }) { slot ->
            val active = isToday && minute in slot
            when (slot) {
                is LessonSlot -> {
                    val original = day.lessons.getOrNull(slot.hour)
                    val override = overrides[OverrideKey(date, slot.hour)]
                    val reminder = manualReminders.reminderFor(day, date, slot.hour)
                    LessonCard(
                        slot = slot,
                        active = active,
                        minute = minute,
                        override = override,
                        original = original,
                        hasReminder = reminder != null && slot.lesson != null,
                        modifier = Modifier.alpha(slotAlpha),
                        onLongPress = { bounds ->
                            onLessonLongPress(
                                LessonMenuTarget(date, day.name, slot, original, override, reminder, active, minute, bounds)
                            )
                        },
                    )
                }
                is BreakSlot -> Box(Modifier.alpha(slotAlpha)) { BreakRow(slot, active) }
            }
        }
    }
}

/** Trasparenza di ore e giorni in pausa, su tutte le viste. */
const val PausedAlpha = 0.38f

/** In cima a un giorno in pausa, sopra l'orario attenuato. */
@Composable
private fun PausedBanner(label: String) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.secondaryContainer,
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
    ) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.NotificationsPaused, contentDescription = null, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(12.dp))
            Text(label, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

/** Il promemoria di quell'ora: prima quello solo per la data, poi quello settimanale. */
fun List<ManualReminder>.reminderFor(day: Day, date: LocalDate, hour: Int): ManualReminder? =
    firstOrNull { it.date != null && it.matches(day, date, hour) } ?: firstOrNull { it.matches(day, date, hour) }

private val Slot.key: String
    get() = when (this) {
        is LessonSlot -> "lesson-$hour"
        is BreakSlot -> "break-$kind"
    }

@Composable
private fun DayHeader(day: Day, date: LocalDate, isToday: Boolean, slots: List<Slot>) {
    val lessons = slots.filterIsInstance<LessonSlot>().filter { it.lesson != null }
    Column(Modifier.padding(start = 4.dp, bottom = 8.dp)) {
        Text(
            text = "${day.name} ${date.format(DayMonthFormatter)}",
            style = MaterialTheme.typography.headlineSmall,
            color = if (isToday) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
        )
        Text(
            text = when (lessons.size) {
                0 -> "Nessuna lezione"
                1 -> "1 lezione · ${formatMinutes(lessons.first().start)}–${formatMinutes(lessons.last().end)}"
                else -> "${lessons.size} lezioni · ${formatMinutes(lessons.first().start)}–${formatMinutes(lessons.last().end)}"
            },
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/**
 * Card di un'ora. [slot] contiene la lezione effettiva di quel giorno, [original] quella
 * dell'orario fisso: se c'è una variazione ([override]) la card lo segnala.
 */
@Composable
fun LessonCard(
    slot: LessonSlot,
    active: Boolean,
    minute: Int,
    override: Override?,
    original: Lesson?,
    modifier: Modifier = Modifier,
    hasReminder: Boolean = false,
    elevation: Dp = 0.dp,
    onLongPress: ((Rect) -> Unit)? = null,
) {
    val colors = MaterialTheme.colorScheme
    val lesson = slot.lesson
    val haptics = LocalHapticFeedback.current
    var bounds by remember { mutableStateOf(Rect.Zero) }
    // Il gesto non deve ripartire a ogni ricomposizione (es. lo scatto del minuto)
    val currentOnLongPress by rememberUpdatedState(onLongPress)
    val container by animateColorAsState(
        when {
            active -> colors.primaryContainer
            lesson == null -> if (elevation > 0.dp) colors.surface else Color.Transparent
            else -> colors.surfaceContainer
        },
        label = "container",
    )
    val borderWidth by animateDpAsState(if (active) 2.dp else if (lesson == null) 1.dp else 0.dp, label = "border")
    val borderColor = if (active) colors.primary else colors.outlineVariant
    // Sulla lezione in corso tutto il testo usa il colore pensato per primaryContainer:
    // con le palette monocromatiche i grigi "variant" non si leggerebbero
    val content = if (active) colors.onPrimaryContainer else colors.onSurface
    val secondary = if (active) colors.onPrimaryContainer.copy(alpha = 0.75f) else colors.onSurfaceVariant

    val pressModifier = if (onLongPress == null) Modifier else Modifier
        .onGloballyPositioned { bounds = it.boundsInRoot() }
        .pointerInput(Unit) {
            detectTapGestures(onLongPress = {
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                currentOnLongPress?.invoke(bounds)
            })
        }
        .semantics { onLongClick(label = "Opzioni") { currentOnLongPress?.invoke(bounds); true } }

    Surface(
        modifier = modifier.then(pressModifier),
        shape = RoundedCornerShape(20.dp),
        color = container,
        contentColor = content,
        border = if (borderWidth > 0.dp) BorderStroke(borderWidth, borderColor) else null,
        shadowElevation = elevation,
    ) {
        Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
            Column(
                modifier = Modifier.width(64.dp).fillMaxHeight().padding(vertical = 14.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Text(formatMinutes(slot.start), style = MaterialTheme.typography.labelLarge)
                Text(
                    formatMinutes(slot.end),
                    style = MaterialTheme.typography.labelMedium,
                    color = secondary,
                )
            }
            VerticalDivider(color = if (active) colors.onPrimaryContainer.copy(alpha = 0.3f) else colors.outlineVariant)
            Column(Modifier.weight(1f).padding(horizontal = 16.dp, vertical = 12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "${slot.hour + 1}ª ora",
                        style = MaterialTheme.typography.labelSmall,
                        color = secondary,
                        modifier = Modifier.weight(1f),
                    )
                    if (hasReminder) {
                        Icon(
                            Icons.Rounded.NotificationsActive,
                            contentDescription = "Promemoria impostato",
                            tint = colors.primary,
                            modifier = Modifier.padding(end = 6.dp).size(16.dp),
                        )
                    }
                    if (override != null) {
                        if (override.lesson != null) {
                            InfoChip(Icons.Rounded.SwapHoriz, "Supplenza", colors.tertiary, colors.onTertiary)
                        } else {
                            InfoChip(Icons.Rounded.EventBusy, "Libera oggi", colors.tertiary, colors.onTertiary)
                        }
                    }
                }
                if (lesson == null) {
                    Text("Libera", style = MaterialTheme.typography.titleMedium, color = secondary)
                } else {
                    Text(lesson.title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Medium)
                }
                // Con una supplenza o un'ora liberata, barrata, la lezione dell'orario fisso
                if (override != null && original != null) {
                    Text(
                        listOfNotNull(original.title, original.room).joinToString(" · "),
                        style = MaterialTheme.typography.bodySmall,
                        color = secondary,
                        textDecoration = TextDecoration.LineThrough,
                    )
                }
                if (lesson != null) {
                    if (lesson.room != null || lesson.teacher != null) {
                        Row(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            lesson.room?.let { InfoChip(Icons.Outlined.MeetingRoom, it, colors.tertiaryContainer, colors.onTertiaryContainer) }
                            lesson.teacher?.let { InfoChip(Icons.Outlined.Person, it, colors.secondaryContainer, colors.onSecondaryContainer) }
                        }
                    }
                }
                if (active) {
                    val progress = (minute - slot.start).toFloat() / (slot.end - slot.start).coerceAtLeast(1)
                    LinearProgressIndicator(
                        progress = { progress },
                        modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                        color = colors.onPrimaryContainer,
                        trackColor = colors.onPrimaryContainer.copy(alpha = 0.2f),
                    )
                    Text(
                        "Termina alle ${formatMinutes(slot.end)} · mancano ${slot.end - minute} min",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.onPrimaryContainer,
                        modifier = Modifier.padding(top = 6.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun InfoChip(icon: ImageVector, text: String, container: Color, content: Color) {
    Surface(shape = RoundedCornerShape(8.dp), color = container, contentColor = content) {
        Row(Modifier.padding(horizontal = 8.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(14.dp))
            Spacer(Modifier.width(4.dp))
            Text(text, style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun BreakRow(slot: BreakSlot, active: Boolean) {
    val color by animateColorAsState(
        if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
        label = "break",
    )
    val thickness = if (active) 2.dp else 1.dp
    Row(Modifier.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        HorizontalDivider(Modifier.weight(1f), thickness = thickness, color = color)
        Text(
            text = "${slot.kind.label} · ${formatMinutes(slot.start)}–${formatMinutes(slot.end)}",
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
            color = color,
            modifier = Modifier.padding(horizontal = 12.dp),
        )
        HorizontalDivider(Modifier.weight(1f), thickness = thickness, color = color)
    }
}
