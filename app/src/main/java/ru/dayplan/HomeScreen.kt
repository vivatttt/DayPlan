package ru.dayplan

import androidx.activity.compose.BackHandler
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import java.time.LocalDate
import java.time.format.DateTimeFormatter

@Composable
fun HomeScreen(
    date: LocalDate,
    today: LocalDate,
    activeEventId: String?,
    events: List<Event>,
    markedDays: Set<LocalDate>,
    onDate: (LocalDate) -> Unit,
    onAdd: () -> Unit,
    onOpen: (Event) -> Unit,
) {
    var calendarOpen by rememberSaveable { mutableStateOf(false) }
    var mapOpen by rememberSaveable { mutableStateOf(false) }
    var focusedId by rememberSaveable(date) { mutableStateOf<String?>(null) }
    val list = key(date) { rememberLazyListState() }
    val colors = MaterialTheme.colorScheme
    val dark = colors.background.luminance() < 0.5f
    BackHandler(enabled = mapOpen && !calendarOpen) { mapOpen = false }

    BoxWithConstraints(
        Modifier
            .fillMaxSize()
            .background(colors.background)
            .headerLight(dark)
            .safeDrawingPadding(),
        contentAlignment = Alignment.TopCenter,
    ) {
        val shortScreen = maxHeight < 460.dp
        val narrow = maxWidth < 360.dp || LocalDensity.current.fontScale > 1.2f
        Column(Modifier.widthIn(max = 680.dp).fillMaxSize()) {
            HomeToolbar(
                date = date,
                today = today,
                mapOpen = mapOpen,
                onToggle = {
                    focusedId = null
                    mapOpen = !mapOpen
                },
                onCalendar = { calendarOpen = true },
                onAdd = onAdd,
                modifier = Modifier.padding(
                    horizontal = 20.dp,
                    vertical = if (shortScreen) 4.dp else 14.dp,
                ),
            )
            WeekStrip(date, today, markedDays, onDate, Modifier.padding(top = if (shortScreen) 0.dp else 6.dp))
            Spacer(Modifier.height(if (shortScreen) 6.dp else 16.dp))
            if (mapOpen) {
                RouteMap(
                    events = events,
                    focusedId = focusedId,
                    onOpen = onOpen,
                    modifier = Modifier.fillMaxSize().padding(start = 14.dp, end = 14.dp, bottom = 16.dp),
                )
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    state = list,
                    contentPadding = PaddingValues(bottom = 24.dp),
                ) {
                    item(key = "heading", contentType = "heading") {
                        AgendaHeading(date, today, events.size)
                    }
                    if (events.isEmpty()) {
                        item(key = "empty", contentType = "empty") {
                            EmptyAgenda(onAdd, Modifier.fillParentMaxHeight(if (shortScreen) 1f else 0.65f))
                        }
                    }
                    itemsIndexed(
                        items = events,
                        key = { _, event -> "event-${event.id}" },
                        contentType = { _, _ -> "event" },
                    ) { index, event ->
                        AgendaRow(
                            event = event,
                            active = date == today && event.id == activeEventId && !event.completed,
                            first = index == 0,
                            last = index == events.lastIndex,
                            compact = narrow,
                            onOpen = { onOpen(event) },
                            onPin = {
                                focusedId = event.id
                                mapOpen = true
                            },
                        )
                    }
                }
            }
        }
    }
    if (calendarOpen) {
        ChooseDateDialog(
            date = date,
            today = today,
            markedDays = markedDays,
            onDate = {
                calendarOpen = false
                onDate(it)
            },
            onDismiss = { calendarOpen = false },
        )
    }
}

@Composable
private fun HomeToolbar(
    date: LocalDate,
    today: LocalDate,
    mapOpen: Boolean,
    onToggle: () -> Unit,
    onCalendar: () -> Unit,
    onAdd: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        GlassBar {
            IconButton(onClick = onToggle) {
                Crossfade(mapOpen, animationSpec = tween(160), label = "Map or list") { map ->
                    if (map) PlanIcon("list", "К списку", Modifier.size(26.dp))
                    else PlanIcon("map", "Показать маршрут", Modifier.size(23.dp))
                }
            }
        }
        Spacer(Modifier.width(10.dp))
        GlassBar {
            IconButton(onClick = onCalendar) { PlanIcon("calendar", "Выбрать дату", Modifier.size(22.dp)) }
            Spacer(
                Modifier.width(1.dp).height(19.dp)
                    .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.15f)),
            )
            IconButton(onClick = onAdd) { PlanIcon("plus", "Добавить событие", Modifier.size(25.dp)) }
        }
        Spacer(Modifier.width(8.dp))
        val month = date.monthTitle()
        Text(
            text = if (date.year == today.year) month else "$month ${date.year}",
            modifier = Modifier.weight(1f).clip(MaterialTheme.shapes.small)
                .clickable(role = Role.Button, onClickLabel = "Выбрать дату", onClick = onCalendar)
                .heightIn(min = 48.dp).padding(vertical = 9.dp),
            style = MaterialTheme.typography.headlineSmall,
            textAlign = TextAlign.End,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun AgendaHeading(date: LocalDate, today: LocalDate, count: Int) {
    Row(
        Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 9.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            date.agendaTitle(today),
            Modifier.weight(1f).semantics { heading() },
            style = MaterialTheme.typography.headlineLarge,
        )
        if (count > 0 && LocalDensity.current.fontScale <= 1.3f) {
            Text(
                eventCount(count),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

private fun eventCount(count: Int): String = when {
    count % 100 in 11..14 -> "$count событий"
    count % 10 == 1 -> "$count событие"
    count % 10 in 2..4 -> "$count события"
    else -> "$count событий"
}

private val timeFormat = DateTimeFormatter.ofPattern("HH:mm")

@Composable
private fun AgendaRow(
    event: Event,
    active: Boolean,
    first: Boolean,
    last: Boolean,
    compact: Boolean,
    onOpen: () -> Unit,
    onPin: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val start = event.start.format(timeFormat)
    val end = event.end?.format(timeFormat)
    val place = event.place?.label?.takeIf(String::isNotBlank)
    val photo = event.photos.firstOrNull()
    val timeColor = when {
        active -> colors.primary
        event.completed || compact -> colors.onSurfaceVariant
        else -> colors.onSurface
    }
    val timeWeight = if (active) FontWeight.SemiBold else FontWeight.Medium
    val highlight = animateFloatAsState(
        targetValue = if (active) 1f else 0f,
        animationSpec = tween(320),
        label = "Подсветка ближайшего события",
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .semantics {
                if (event.completed) stateDescription = "Завершено"
                else if (active) stateDescription = "Активное событие"
            }
            .timeline(first, last, compact, event.completed, colors) { highlight.value }
            .clickable(role = Role.Button, onClickLabel = "Открыть событие", onClick = onOpen)
            .padding(start = if (compact) 36.dp else 20.dp, end = 7.dp)
            .heightIn(min = 96.dp)
            .padding(vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (!compact) {
            Column(Modifier.width(76.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    start,
                    style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
                    color = timeColor,
                    fontWeight = timeWeight,
                )
                if (end != null) {
                    Text(end, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                }
            }
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            if (compact) {
                Text(
                    if (end == null) start else "$start – $end",
                    style = MaterialTheme.typography.labelMedium,
                    color = timeColor,
                    fontWeight = timeWeight,
                )
            }
            Text(
                event.title,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (place != null) {
                Text(
                    place,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (photo != null) {
            val shape = RoundedCornerShape(16.dp)
            Spacer(Modifier.width(10.dp))
            AsyncImage(
                model = photo,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(if (compact) 52.dp else 60.dp)
                    .clip(shape)
                    .background(colors.surfaceContainerHigh)
                    .border(0.6.dp, colors.onSurface.copy(alpha = 0.12f), shape),
            )
        }
        if (event.place != null) {
            IconButton(onClick = onPin) {
                PlanIcon(
                    "pin",
                    "Показать на карте: ${event.title}",
                    Modifier.size(22.dp),
                    tint = colors.onSurfaceVariant,
                )
            }
        } else {
            Spacer(Modifier.width(16.dp))
        }
    }
}

private fun Modifier.timeline(
    first: Boolean,
    last: Boolean,
    compact: Boolean,
    completed: Boolean,
    colors: ColorScheme,
    highlight: () -> Float,
) = drawWithCache {
    val anchor = Offset((if (compact) 19.dp else 81.dp).toPx(), size.height / 2)
    val gap = 9.dp.toPx()
    val width = 1.dp.toPx()
    val dark = colors.background.luminance() < 0.5f
    val radius = minOf(size.height / 2, 70.dp.toPx())
    val glow = Brush.radialGradient(
        0f to Color(0xFFFF394A).copy(alpha = if (dark) 0.26f else 0.17f),
        0.52f to Color(0xFFFF4757).copy(alpha = if (dark) 0.11f else 0.075f),
        1f to Color(0x00FF4757),
        center = anchor,
        radius = radius,
    )
    onDrawBehind {
        val intensity = highlight()
        if (intensity > 0f) {
            // Stretch the light along the row while keeping its origin at the timeline dot.
            clipRect {
                scale(scaleX = size.width * 0.68f / radius, scaleY = 1f, pivot = anchor) {
                    drawCircle(glow, radius, anchor, alpha = intensity)
                }
            }
        }
        if (!first) drawLine(colors.outlineVariant, Offset(anchor.x, 0f), anchor.copy(y = anchor.y - gap), width)
        if (!last) drawLine(colors.outlineVariant, anchor.copy(y = anchor.y + gap), Offset(anchor.x, size.height), width)
        if (completed) {
            if (dark) drawCircle(colors.outline, 4.75.dp.toPx(), anchor)
            drawCircle(Color.Black, 3.75.dp.toPx(), anchor)
        } else {
            val halo = colors.primary.copy(alpha = 0.15f + 0.14f * intensity)
            drawCircle(halo, (6f + 2f * intensity).dp.toPx(), anchor)
            drawCircle(colors.primary, (3.25f + intensity).dp.toPx(), anchor)
        }
    }
}

@Composable
private fun EmptyAgenda(onAdd: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier.fillMaxWidth().padding(horizontal = 22.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        PlanIcon("calendar", null, Modifier.size(36.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(14.dp))
        Text("Планов пока нет", style = MaterialTheme.typography.titleLarge)
        TextButton(onClick = onAdd) {
            Text("Добавить событие", style = MaterialTheme.typography.labelLarge)
        }
    }
}

private fun Modifier.headerLight(dark: Boolean) = drawWithCache {
    val glow = Brush.radialGradient(
        colors = listOf(
            if (dark) Color(0xFF242531) else Color(0xFFE8E8F3),
            Color.Transparent,
        ),
        center = Offset(size.width * 0.24f, 0f),
        radius = 245.dp.toPx(),
    )
    val warmth = Brush.radialGradient(
        listOf(if (dark) Color(0x1EE35062) else Color(0x1CFF776A), Color.Transparent),
        center = Offset(size.width * 0.94f, 72.dp.toPx()),
        radius = 177.dp.toPx(),
    )
    onDrawBehind {
        drawRect(glow)
        drawRect(warmth)
    }
}
