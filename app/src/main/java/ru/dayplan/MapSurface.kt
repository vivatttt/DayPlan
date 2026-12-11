package ru.dayplan

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withLink
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.delay
import org.maplibre.android.MapLibre
import kotlin.math.roundToInt

@Composable
fun RouteMap(
    events: List<Event>,
    focusedId: String?,
    onOpen: (Event) -> Unit,
    modifier: Modifier = Modifier,
) {
    val stops = remember(events) { events.filter { it.place != null } }
    val places = stops.mapNotNull(Event::place)
    var showAll by remember(focusedId, events) { mutableStateOf(false) }
    var request by remember { mutableIntStateOf(0) }
    val focus = if (showAll) -1 else stops.indexOfFirst { it.id == focusedId }
    val visible = places.getOrNull(focus)?.let { listOf(it) } ?: places
    Box(modifier.clip(RoundedCornerShape(28.dp))) {
        MapSurface(
            places = places,
            framing = MapFraming(visible, request = request),
            modifier = Modifier.fillMaxSize(),
            focus = focus,
            markerLabels = stops.map { "${it.start} · ${it.title}" },
            onMarker = { onOpen(stops[it]) },
        )
        if (stops.isEmpty()) {
            GlassBar(Modifier.align(Alignment.TopCenter).padding(14.dp)) {
                Text(
                    "На этот день нет мест",
                    Modifier.padding(horizontal = 18.dp),
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        } else {
            GlassBar(Modifier.align(Alignment.TopEnd).padding(14.dp)) {
                IconButton(onClick = { showAll = true; request++ }) {
                    PlanIcon("target", "Показать весь маршрут")
                }
            }
        }
    }
}

@Composable
internal fun MapSurface(
    places: List<Place>,
    framing: MapFraming,
    modifier: Modifier = Modifier,
    focus: Int = -1,
    markerLabels: List<String> = emptyList(),
    onMarker: ((Int) -> Unit)? = null,
    onTap: (Place) -> Unit = {},
) {
    val colors = MaterialTheme.colorScheme
    val dark = colors.surface.luminance() < 0.45f
    val style = if (dark) "dark" else "positron"
    val owner = LocalLifecycleOwner.current
    val context = LocalContext.current
    val latestOnTap by rememberUpdatedState(onTap)
    var projected by remember { mutableStateOf(emptyList<Offset>()) }
    var state by remember { mutableStateOf(MapLoad.Loading) }
    var retry by remember { mutableIntStateOf(0) }

    LaunchedEffect(state, retry, style) {
        if (state == MapLoad.Loading) {
            delay(14_000)
            state = MapLoad.Failed
        }
    }

    Box(modifier.clip(RoundedCornerShape(26.dp)).background(colors.surfaceContainer)) {
        key(owner) {
            AndroidView(
                factory = { viewContext ->
                    MapLibre.getInstance(viewContext.applicationContext)
                    PlanMapView(
                        viewContext, owner.lifecycle, colors.surfaceContainer.toArgb(), framing,
                        onProjection = { projected = it },
                        onTap = { latestOnTap(it) },
                        onLoad = { state = it },
                    )
                },
                modifier = Modifier.fillMaxSize().semantics { contentDescription = "Карта" },
                onRelease = { it.release() },
                update = { it.render(places, framing, "https://tiles.openfreemap.org/styles/$style", retry) },
            )
        }

        RouteOverlay(
            count = places.size,
            position = { projected },
            labels = markerLabels,
            focus = focus,
            onMarker = onMarker,
        )

        when (state) {
            MapLoad.Loading -> CircularProgressIndicator(
                modifier = Modifier.align(Alignment.TopStart).padding(20.dp).size(20.dp),
                strokeWidth = 2.dp,
            )
            MapLoad.Failed -> GlassBar(Modifier.align(Alignment.BottomCenter).padding(bottom = 36.dp)) {
                TextButton(onClick = { retry++ }) { Text("Загрузить карту ещё раз") }
            }
            MapLoad.Ready -> Unit
        }
        val attribution = remember(context, colors.onSurfaceVariant) {
            val linkStyle = TextLinkStyles(
                style = SpanStyle(color = colors.onSurfaceVariant, textDecoration = TextDecoration.None),
            )
            buildAnnotatedString {
                withLink(LinkAnnotation.Clickable("OpenFreeMap", linkStyle) { openWebLink(context, "https://openfreemap.org/") }) {
                    append("OpenFreeMap")
                }
                append(" · ")
                withLink(LinkAnnotation.Clickable("OpenMapTiles", linkStyle) { openWebLink(context, "https://openmaptiles.org/") }) {
                    append("© OpenMapTiles")
                }
                append(" · ")
                withLink(LinkAnnotation.Clickable("OpenStreetMap", linkStyle) { openWebLink(context, "https://www.openstreetmap.org/copyright") }) {
                    append("© OpenStreetMap")
                }
            }
        }
        Text(
            attribution,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(start = 12.dp, end = 12.dp, bottom = 7.dp)
                .background(colors.surface.copy(alpha = 0.9f), RoundedCornerShape(8.dp))
                .padding(horizontal = 6.dp, vertical = 3.dp),
            color = colors.onSurface,
            textAlign = TextAlign.Center,
            style = MaterialTheme.typography.labelSmall,
            fontSize = 10.sp,
            lineHeight = 12.sp,
        )
    }
}

@Composable
private fun RouteOverlay(
    count: Int,
    position: () -> List<Offset>,
    labels: List<String>,
    focus: Int,
    onMarker: ((Int) -> Unit)?,
) {
    val colors = MaterialTheme.colorScheme
    if (count > 1) {
        Canvas(Modifier.fillMaxSize()) {
            val points = position()
            if (points.size != count) return@Canvas
            val path = Path().apply {
                moveTo(points.first().x, points.first().y)
                for (point in points.drop(1)) lineTo(point.x, point.y)
            }
            val stroke = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
            drawPath(path, Color.White.copy(alpha = 0.85f), style = Stroke(7.dp.toPx(), join = StrokeJoin.Round))
            drawPath(path, colors.primary, style = stroke)
        }
    }
    repeat(count) { index ->
        val focused = index == focus
        val label = labels.getOrNull(index)
        val clickable = if (onMarker == null) Modifier else Modifier
            .clip(CircleShape)
            .clickable(onClickLabel = "Открыть событие") { onMarker(index) }
        Box(
            Modifier
                .offset {
                    val point = position().getOrNull(index) ?: Offset(-500f, -500f)
                    val half = 24.dp.roundToPx()
                    IntOffset(point.x.roundToInt() - half, point.y.roundToInt() - half)
                }
                .size(48.dp)
                .then(clickable)
                .semantics { contentDescription = label ?: "Выбранное место" },
            contentAlignment = Alignment.Center,
        ) {
            Box(
                Modifier
                    .size(if (focused) 40.dp else 34.dp)
                    .shadow(4.dp, CircleShape)
                    .background(colors.primary, CircleShape)
                    .border(if (focused) 3.dp else 2.dp, Color.White, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                if (label == null) {
                    PlanIcon("pin", null, Modifier.size(19.dp), colors.onPrimary)
                } else {
                    Text(
                        (index + 1).toString(),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = colors.onPrimary,
                    )
                }
            }
        }
    }
}
