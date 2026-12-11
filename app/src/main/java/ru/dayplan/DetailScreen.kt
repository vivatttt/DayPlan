package ru.dayplan

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil3.compose.AsyncImage

@Composable
fun DetailScreen(
    event: Event,
    onBack: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    var confirmDelete by rememberSaveable(event.id) { mutableStateOf(false) }
    val colors = MaterialTheme.colorScheme
    Column(
        Modifier.fillMaxSize().background(colors.surface).safeDrawingPadding().wrapContentWidth()
            .widthIn(max = 680.dp).fillMaxWidth().padding(horizontal = 20.dp),
    ) {
        EventToolbar(onBack = onBack) {
            GlassBar {
                IconButton(onClick = { confirmDelete = true }) {
                    PlanIcon("trash", "Удалить событие", Modifier.size(20.dp))
                }
                VerticalDivider(Modifier.height(20.dp), color = colors.outlineVariant)
                Row(
                    Modifier.clickable(onClick = onEdit).heightIn(min = 48.dp).padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                ) {
                    PlanIcon("edit", null, Modifier.size(18.dp))
                    Text("Изменить", style = MaterialTheme.typography.labelLarge)
                }
            }
        }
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
            if (event.notes.isNotBlank()) {
                Spacer(Modifier.height(22.dp))
                SelectionContainer {
                    Text(event.notes, style = MaterialTheme.typography.bodyLarge.copy(lineHeight = 25.sp))
                }
            }
            if (event.links.isNotEmpty()) {
                Spacer(Modifier.height(24.dp))
                DetailLinks(event.links)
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
private fun DetailLinks(links: List<String>) {
    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(colors.surfaceContainer)) {
        links.forEachIndexed { index, link ->
            if (index > 0) HorizontalDivider(Modifier.padding(start = 50.dp), color = colors.outlineVariant)
            Row(
                Modifier.fillMaxWidth().clickable { openWebLink(context, link) }.padding(horizontal = 16.dp, vertical = 17.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                PlanIcon("link", null, Modifier.size(20.dp), colors.onSurfaceVariant)
                Text(
                    link.substringAfter("://").removePrefix("www.").trimEnd('/'),
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                PlanIcon("external", "Открыть в браузере", Modifier.size(18.dp), colors.onSurfaceVariant)
            }
        }
    }
}

internal fun openWebLink(context: Context, link: String) {
    val url = normalizedWebUrl(link)
    val opened = if (url == null) {
        false
    } else {
        try {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addCategory(Intent.CATEGORY_BROWSABLE))
            true
        } catch (_: ActivityNotFoundException) {
            false
        } catch (_: SecurityException) {
            false
        }
    }
    if (!opened) Toast.makeText(context, "Не удалось открыть ссылку", Toast.LENGTH_SHORT).show()
}
