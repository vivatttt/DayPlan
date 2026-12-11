package ru.dayplan

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.net.toUri
import coil3.compose.AsyncImage

@Composable
fun DetailScreen(
    event: Event,
    onBack: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onComplete: (() -> Unit)? = null,
) {
    var confirmDelete by rememberSaveable(event.id) { mutableStateOf(false) }
    val colors = MaterialTheme.colorScheme
    Column(
        Modifier.fillMaxSize().background(colors.surface).safeDrawingPadding().wrapContentWidth()
            .widthIn(max = 680.dp).fillMaxWidth().padding(horizontal = 20.dp),
    ) {
        DetailToolbar(
            onBack = onBack,
            onEdit = onEdit,
            onDelete = { confirmDelete = true },
            onComplete = onComplete,
        )
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(bottom = 26.dp)) {
            if (event.photos.isNotEmpty()) {
                Spacer(Modifier.height(12.dp))
                DetailPhotos(event.photos)
            }
            Spacer(Modifier.height(24.dp))
            Text(
                event.title,
                style = MaterialTheme.typography.headlineLarge,
                fontWeight = FontWeight.SemiBold,
            )
            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                PlanIcon("clock", null, Modifier.size(18.dp), colors.primary)
                Text(
                    event.end?.let { "${event.start} – $it" } ?: event.start.toString(),
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.primary,
                    fontWeight = FontWeight.SemiBold,
                )
                Text("·", color = colors.onSurfaceVariant)
                Text(
                    event.date.format(eventDayFormat),
                    color = colors.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            if (event.notes.isNotBlank() || event.links.isNotEmpty()) {
                Spacer(Modifier.height(20.dp))
                NotesAndLinks(event.notes, event.links)
            }
            event.place?.let { place ->
                Spacer(Modifier.height(28.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(9.dp),
                ) {
                    PlanIcon("pin", null, Modifier.size(20.dp), colors.onSurfaceVariant)
                    SelectionContainer {
                        Text(place.displayName, style = MaterialTheme.typography.titleMedium)
                    }
                }
                Spacer(Modifier.height(13.dp))
                MapSurface(
                    places = listOf(place),
                    framing = MapFraming(listOf(place), zoom = 15.2),
                    modifier = Modifier.fillMaxWidth().height(225.dp),
                )
            }
        }
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Удалить событие?") },
            text = { Text(event.title, maxLines = 3, overflow = TextOverflow.Ellipsis) },
            confirmButton = {
                TextButton(onClick = { confirmDelete = false; onDelete() }) {
                    Text("Удалить", color = colors.error)
                }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Отмена") } },
        )
    }
}

@Composable
private fun DetailToolbar(
    onBack: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onComplete: (() -> Unit)?,
) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val compact = maxWidth < 308.dp || LocalDensity.current.fontScale > 1.15f
        Column(horizontalAlignment = Alignment.End) {
            EventToolbar(onBack = onBack) {
                GlassBar {
                    IconButton(onClick = onDelete, modifier = Modifier.size(48.dp)) {
                        PlanIcon("trash", "Удалить событие", Modifier.size(20.dp))
                    }
                    VerticalDivider(Modifier.height(20.dp), color = MaterialTheme.colorScheme.outlineVariant)
                    IconButton(onClick = onEdit, modifier = Modifier.size(48.dp)) {
                        PlanIcon("edit", "Изменить", Modifier.size(20.dp))
                    }
                }
                if (onComplete != null && !compact) {
                    Spacer(Modifier.width(10.dp))
                    CompleteButton(onComplete)
                }
            }
            if (onComplete != null && compact) CompleteButton(onComplete)
        }
    }
}

@Composable
private fun CompleteButton(onComplete: () -> Unit) {
    Button(
        onClick = onComplete,
        modifier = Modifier.heightIn(min = 48.dp),
        contentPadding = PaddingValues(horizontal = 15.dp, vertical = 10.dp),
        shape = CircleShape,
    ) {
        PlanIcon("check", null, Modifier.size(19.dp))
        Spacer(Modifier.width(6.dp))
        Text("Завершить", style = MaterialTheme.typography.labelLarge)
    }
}

@Composable
private fun DetailPhotos(photos: List<String>) {
    val pager = rememberPagerState(pageCount = { photos.size })
    var expanded by rememberSaveable { mutableStateOf(false) }
    Box(Modifier.fillMaxWidth().aspectRatio(1.62f).clip(RoundedCornerShape(26.dp))) {
        HorizontalPager(state = pager, modifier = Modifier.fillMaxSize()) { page ->
            AsyncImage(
                model = photos[page],
                contentDescription = "Фото ${page + 1} из ${photos.size}",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surfaceContainer)
                    .clickable(onClickLabel = "Открыть фото") { expanded = true },
            )
        }
        if (photos.size > 1) {
            Text(
                "${pager.currentPage + 1} / ${photos.size}",
                modifier = Modifier.align(Alignment.BottomEnd).padding(12.dp)
                    .background(Color.Black.copy(alpha = 0.55f), CircleShape).padding(horizontal = 12.dp, vertical = 5.dp),
                color = Color.White,
                style = MaterialTheme.typography.labelMedium,
            )
        }
    }
    if (expanded) {
        Dialog(
            onDismissRequest = { expanded = false },
            properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
        ) {
            val fullPager = rememberPagerState(initialPage = pager.currentPage, pageCount = { photos.size })
            Box(Modifier.fillMaxSize().background(Color.Black)) {
                HorizontalPager(state = fullPager, modifier = Modifier.fillMaxSize()) { page ->
                    AsyncImage(photos[page], "Фото ${page + 1} из ${photos.size}", Modifier.fillMaxSize())
                }
                IconButton(
                    onClick = { expanded = false },
                    modifier = Modifier.align(Alignment.TopEnd).statusBarsPadding().padding(14.dp)
                        .background(Color.DarkGray.copy(alpha = .8f), CircleShape),
                ) {
                    PlanIcon("close", "Закрыть фото", tint = Color.White)
                }
            }
        }
    }
}

@Composable
private fun NotesAndLinks(notes: String, links: List<EventLink>) {
    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(23.dp)).background(colors.surfaceContainer)) {
        if (notes.isNotBlank()) {
            NotesSection(Modifier.padding(horizontal = 18.dp, vertical = 16.dp)) {
                SelectionContainer { Text(notes) }
            }
            if (links.isNotEmpty()) {
                HorizontalDivider(Modifier.padding(horizontal = 16.dp), color = colors.outlineVariant)
            }
        }
        links.forEachIndexed { index, link ->
            if (index > 0) HorizontalDivider(Modifier.padding(start = 48.dp), color = colors.outlineVariant)
            Row(
                Modifier.fillMaxWidth()
                    .clickable(role = Role.Button, onClickLabel = "Открыть в браузере") {
                        openWebLink(context, link.url)
                    }
                    .heightIn(min = 56.dp)
                    .padding(horizontal = 16.dp, vertical = 13.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                PlanIcon("link", null, Modifier.size(20.dp), colors.onSurfaceVariant)
                EventLinkText(link, Modifier.weight(1f))
                PlanIcon("external", null, Modifier.size(18.dp), colors.onSurfaceVariant)
            }
        }
    }
}

@Composable
internal fun EventLinkText(link: EventLink, modifier: Modifier = Modifier) {
    val address = remember(link.url) {
        link.url.trim().substringAfter("://").removePrefix("www.").trimEnd('/')
    }
    val named = link.title.isNotBlank()
    Column(modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = if (named) link.title else address,
            style = if (named) MaterialTheme.typography.titleSmall else MaterialTheme.typography.bodyMedium,
            maxLines = if (named) 2 else 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (named) {
            val domain = remember(link.url) {
                (normalizedWebUrl(link.url) ?: link.url).toUri().host?.removePrefix("www.")
            }
            Text(
                text = domain ?: address,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

internal fun openWebLink(context: Context, link: String) {
    val url = normalizedWebUrl(link)
    val opened = if (url == null) {
        false
    } else {
        try {
            context.startActivity(Intent(Intent.ACTION_VIEW, url.toUri()).addCategory(Intent.CATEGORY_BROWSABLE))
            true
        } catch (_: ActivityNotFoundException) {
            false
        } catch (_: SecurityException) {
            false
        }
    }
    if (!opened) Toast.makeText(context, "Не удалось открыть ссылку", Toast.LENGTH_SHORT).show()
}
