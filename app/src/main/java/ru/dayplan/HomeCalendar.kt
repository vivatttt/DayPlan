package ru.dayplan

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale
import kotlinx.coroutines.flow.drop

private val russian = Locale.forLanguageTag("ru")
private val weekStart = LocalDate.of(1, 1, 1) // Monday
private val lastDay = LocalDate.of(9999, 12, 31)
private val weekCount = ChronoUnit.WEEKS.between(weekStart, lastDay).toInt() + 1
private val selectionColor = Color(0xFFDB3337)
private val shortDays = listOf("Пн", "Вт", "Ср", "Чт", "Пт", "Сб", "Вс")
private val spokenDate = DateTimeFormatter.ofPattern("EEEE, d MMMM yyyy", russian)
private val monthName = DateTimeFormatter.ofPattern("LLLL", russian)
private val dayName = DateTimeFormatter.ofPattern("d MMMM", russian)

internal fun LocalDate.monthTitle(): String = format(monthName).replaceFirstChar { it.titlecase(russian) }

internal fun LocalDate.agendaTitle(today: LocalDate): String = when (this) {
    today -> "Сегодня"
    today.plusDays(1) -> "Завтра"
    today.minusDays(1) -> "Вчера"
    else -> format(dayName)
}

@Composable
internal fun WeekStrip(
    date: LocalDate,
    today: LocalDate,
    markedDays: Set<LocalDate>,
    onDate: (LocalDate) -> Unit,
    modifier: Modifier = Modifier,
) {
    val selectedPage = ChronoUnit.WEEKS.between(weekStart, date).toInt()
    val pager = rememberPagerState(initialPage = selectedPage) { weekCount }
    val currentDate by rememberUpdatedState(date)
    val chooseDay by rememberUpdatedState(onDate)

    // A calendar jump is authoritative. A swipe preserves the weekday on the newly settled page.
    LaunchedEffect(selectedPage, pager) {
        if (pager.settledPage != selectedPage) pager.scrollToPage(selectedPage)
        snapshotFlow { pager.settledPage }.drop(1).collect { page ->
            if (page != selectedPage) {
                chooseDay(minOf(weekStart.plusWeeks(page.toLong()).with(currentDate.dayOfWeek), lastDay))
            }
        }
    }
    HorizontalPager(
        state = pager,
        key = { it },
        modifier = modifier,
    ) { page ->
        val monday = remember(page) { weekStart.plusWeeks(page.toLong()) }
        Row(Modifier.fillMaxWidth().padding(horizontal = 10.dp)) {
            repeat(7) { index ->
                val day = monday.plusDays(index.toLong())
                if (day > lastDay) {
                    Spacer(Modifier.weight(1f))
                    return@repeat
                }
                CalendarDay(
                    day = day,
                    selected = day == date,
                    today = today == day,
                    hasPlans = day in markedDays,
                    onClick = { onDate(day) },
                    modifier = Modifier.weight(1f),
                    showWeekday = true,
                )
            }
        }
    }
}

@Composable
private fun CalendarDay(
    day: LocalDate,
    selected: Boolean,
    today: Boolean,
    hasPlans: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    showWeekday: Boolean = false,
) {
    val colors = MaterialTheme.colorScheme
    val index = day.dayOfWeek.ordinal
    val weekend = index >= 5
    val caption = remember(day, today, hasPlans) {
        buildString {
            append(day.format(spokenDate))
            if (today) append(", сегодня")
            if (hasPlans) append(", есть события")
        }
    }
    val fill = animateColorAsState(
        targetValue = if (selected) selectionColor else Color.Transparent,
        animationSpec = tween(145),
        label = "Selected date",
    )
    Column(
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(MaterialTheme.shapes.medium)
            .semantics { contentDescription = caption }
            .selectable(selected, onClick = onClick, role = Role.RadioButton),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (showWeekday) {
            Text(
                shortDays[index],
                style = MaterialTheme.typography.labelMedium,
                color = if (weekend) colors.onSurfaceVariant else colors.onSurface,
            )
            Spacer(Modifier.height(6.dp))
        }
        Box(
            Modifier
                .size(if (showWeekday) 39.dp else 36.dp)
                .drawBehind { drawCircle(fill.value, radius = size.minDimension / 2) },
            contentAlignment = Alignment.Center,
        ) {
            Text(
                day.dayOfMonth.toString(),
                fontSize = if (showWeekday) 19.sp else 16.sp,
                autoSize = if (LocalDensity.current.fontScale > 1.25f) {
                    TextAutoSize.StepBased(11.sp, if (showWeekday) 19.sp else 16.sp, 1.sp)
                } else null,
                fontWeight = if (selected || today) FontWeight.SemiBold else FontWeight.Normal,
                color = when {
                    selected -> Color.White
                    today -> colors.primary
                    weekend -> colors.onSurfaceVariant
                    else -> colors.onSurface
                },
                maxLines = 1,
            )
        }
        Spacer(
            Modifier.height(8.dp).fillMaxWidth().drawBehind {
                if (hasPlans) {
                    drawCircle(
                        if (selected) colors.primary else colors.onSurfaceVariant,
                        radius = 2.dp.toPx(),
                        center = Offset(center.x, 4.5.dp.toPx()),
                    )
                }
            },
        )
    }
}

@Composable
internal fun ChooseDateDialog(
    date: LocalDate,
    today: LocalDate,
    markedDays: Set<LocalDate>,
    onDate: (LocalDate) -> Unit,
    onDismiss: () -> Unit,
) {
    var monthEpoch by rememberSaveable(date) { mutableLongStateOf(date.withDayOfMonth(1).toEpochDay()) }
    val month = LocalDate.ofEpochDay(monthEpoch)
    val leading = month.dayOfWeek.ordinal
    val rows = (leading + month.lengthOfMonth() + 6) / 7
    val colors = MaterialTheme.colorScheme
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            modifier = Modifier.padding(14.dp).widthIn(max = 408.dp).fillMaxWidth(),
            shape = MaterialTheme.shapes.extraLarge,
            color = colors.surfaceContainer,
        ) {
            Column(Modifier.verticalScroll(rememberScrollState()).padding(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "${month.monthTitle()} ${month.year}",
                        modifier = Modifier.weight(1f).padding(start = 8.dp),
                        style = MaterialTheme.typography.titleLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    IconButton(
                        onClick = { monthEpoch = month.minusMonths(1).toEpochDay() },
                        enabled = month.year > 1 || month.monthValue > 1,
                    ) { PlanIcon("chevron-left", "Предыдущий месяц") }
                    IconButton(
                        onClick = { monthEpoch = month.plusMonths(1).toEpochDay() },
                        enabled = month.year < 9999 || month.monthValue < 12,
                    ) { PlanIcon("chevron-right", "Следующий месяц") }
                }
                Row(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                    shortDays.forEach { label ->
                        Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                            Text(label, style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant)
                        }
                    }
                }
                repeat(rows) { row ->
                    Row(Modifier.fillMaxWidth()) {
                        repeat(7) { column ->
                            val number = 7 * row + column - leading + 1
                            if (number in 1..month.lengthOfMonth()) {
                                val day = month.withDayOfMonth(number)
                                CalendarDay(
                                    day = day,
                                    selected = day == date,
                                    today = day == today,
                                    hasPlans = day in markedDays,
                                    onClick = { onDate(day) },
                                    modifier = Modifier.weight(1f),
                                )
                            } else {
                                Spacer(Modifier.weight(1f))
                            }
                        }
                    }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    TextButton(onClick = { onDate(today) }) { Text("Сегодня") }
                    TextButton(onClick = onDismiss) { Text("Закрыть") }
                }
            }
        }
    }
}
