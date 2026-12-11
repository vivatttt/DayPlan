package ru.dayplan

import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts.PickMultipleVisualMedia
import androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.UUID
import kotlinx.serialization.json.Json

internal val eventDayFormat: DateTimeFormatter =
    DateTimeFormatter.ofPattern("d MMMM, EEEE", Locale.forLanguageTag("ru"))

private val eventSaver = Saver<Event, String>(
    save = { Json.encodeToString(it) },
    restore = { Json.decodeFromString<Event>(it) },
)

private enum class EditPanel { Start, End, Location, Link, Discard }

@Composable
fun EditorScreen(
    date: LocalDate,
    initial: Event?,
    onBack: () -> Unit,
    onSave: (Event) -> Unit,
) {
    val context = LocalContext.current
    val original = rememberSaveable(initial?.id, date, saver = eventSaver) {
        initial ?: Event(UUID.randomUUID().toString(), date, "", LocalTime.now().withSecond(0).withNano(0))
    }
    var draft by rememberSaveable(original.id, stateSaver = eventSaver) { mutableStateOf(original) }
    var panel by rememberSaveable { mutableStateOf<EditPanel?>(null) }
    var linkIndex by rememberSaveable { mutableIntStateOf(-1) }
    var showErrors by rememberSaveable { mutableStateOf(false) }
    val badTime = draft.end?.let { it <= draft.start } == true
    val close = { if (draft == original) onBack() else panel = EditPanel.Discard }
    val picker = rememberLauncherForActivityResult(PickMultipleVisualMedia()) { uris ->
        val additions = uris.mapNotNull { uri ->
            try {
                context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
                uri.toString()
            } catch (_: SecurityException) {
                Toast.makeText(context, "Не удалось сохранить доступ к фото", Toast.LENGTH_SHORT).show()
                null
            }
        }
        draft = draft.copy(photos = (draft.photos + additions).distinct())
    }
    BackHandler(enabled = panel == null, onBack = close)
    if (panel == EditPanel.Location) {
        PlacePicker(
            initial = draft.place,
            onBack = { panel = null },
            onConfirm = { draft = draft.copy(place = it); panel = null },
        )
        return
    }

    EditorContent(
        draft = draft,
        titleError = showErrors && draft.title.isBlank(),
        timeError = badTime,
        onChange = { draft = it },
        onBack = close,
        onSave = {
            showErrors = true
            if (draft.title.isNotBlank() && !badTime) {
                onSave(draft.copy(title = draft.title.trim(), notes = draft.notes.trim()))
            }
        },
        onTime = { panel = if (it) EditPanel.End else EditPanel.Start },
        onLocation = { panel = EditPanel.Location },
        onLink = { linkIndex = it; panel = EditPanel.Link },
        onPhotos = { picker.launch(PickVisualMediaRequest(PickVisualMedia.ImageOnly)) },
    )

    when (panel) {
        EditPanel.Discard -> AlertDialog(
            onDismissRequest = { panel = null },
            title = { Text("Выйти без сохранения?") },
            confirmButton = { TextButton(onClick = onBack) { Text("Выйти") } },
            dismissButton = { TextButton(onClick = { panel = null }) { Text("Продолжить") } },
        )
        EditPanel.Start, EditPanel.End -> {
            val editingEnd = panel == EditPanel.End
            val time = if (editingEnd) {
                draft.end ?: draft.start.plusHours(1).takeIf { it > draft.start } ?: LocalTime.of(23, 59)
            } else draft.start
            EditorTimePicker(
                time = time,
                title = if (editingEnd) "Окончание" else "Начало",
                onCancel = { panel = null },
                onConfirm = {
                    draft = if (editingEnd) draft.copy(end = it) else draft.copy(start = it)
                    panel = null
                },
            )
        }
        EditPanel.Link -> EditorLinkDialog(
            initial = draft.links.getOrNull(linkIndex),
            onCancel = { panel = null },
            onConfirm = { link ->
                val links = draft.links.toMutableList()
                if (linkIndex in links.indices) links[linkIndex] = link else links.add(link)
                draft = draft.copy(links = links.distinct())
                panel = null
            },
        )
        else -> Unit
    }
}

@Composable
private fun EditorContent(
    draft: Event,
    titleError: Boolean,
    timeError: Boolean,
    onChange: (Event) -> Unit,
    onBack: () -> Unit,
    onSave: () -> Unit,
    onTime: (end: Boolean) -> Unit,
    onLocation: () -> Unit,
    onLink: (Int) -> Unit,
    onPhotos: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Column(
        Modifier.fillMaxSize().background(colors.surface)
            .safeDrawingPadding().imePadding().wrapContentWidth().widthIn(max = 680.dp)
            .fillMaxWidth().padding(horizontal = 20.dp),
    ) {
        EventToolbar(onBack = onBack, label = draft.date.format(eventDayFormat)) {
            SaveAction(onSave)
        }
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(bottom = 36.dp)) {
            Spacer(Modifier.height(26.dp))
            EditorText(
                value = draft.title,
                onValueChange = { onChange(draft.copy(title = it)) },
                hint = "Название события",
                style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.SemiBold),
                modifier = Modifier.padding(horizontal = 4.dp, vertical = 8.dp),
                singleLine = true,
            )
            if (titleError) Text("Введите название", color = colors.error)
            Spacer(Modifier.height(22.dp))
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(23.dp)).background(colors.surfaceContainer),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TimeCell("Начало", draft.start, { onTime(false) }, Modifier.weight(1f))
                VerticalDivider(Modifier.height(38.dp), color = colors.outlineVariant)
                TimeCell("Конец", draft.end, { onTime(true) }, Modifier.weight(1f))
                if (draft.end != null) {
                    RemoveAction("Убрать время окончания") { onChange(draft.copy(end = null)) }
                }
            }
            if (timeError) {
                Text("Конец должен быть позже начала", Modifier.padding(top = 8.dp), color = colors.error)
            }
            Spacer(Modifier.height(22.dp))
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(23.dp)).background(colors.surfaceContainer)) {
                EditorRow(
                    icon = "pin",
                    onClick = onLocation,
                    end = {
                        if (draft.place != null) {
                            RemoveAction("Убрать место") { onChange(draft.copy(place = null)) }
                        }
                    },
                ) {
                    Text(draft.place?.displayName ?: "Добавить место", maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
                EditorDivider()
                EditorRow("photo", onPhotos) { Text("Добавить фото") }
                if (draft.photos.isNotEmpty()) {
                    EditorPhotos(draft.photos) { photo -> onChange(draft.copy(photos = draft.photos - photo)) }
                }
                EditorDivider()
                draft.links.forEachIndexed { index, link ->
                    EditorRow(
                        icon = "link",
                        onClick = { onLink(index) },
                        end = {
                            RemoveAction("Убрать ссылку") {
                                onChange(draft.copy(links = draft.links.filterIndexed { i, _ -> i != index }))
                            }
                        },
                    ) { EventLinkText(link) }
                    EditorDivider()
                }
                EditorRow("link", { onLink(-1) }) { Text("Добавить ссылку") }
            }
            Spacer(Modifier.height(20.dp))
            NotesSection(
                Modifier.clip(RoundedCornerShape(23.dp)).background(colors.surfaceContainer)
                    .padding(horizontal = 18.dp, vertical = 14.dp),
            ) {
                EditorText(
                    value = draft.notes,
                    onValueChange = { onChange(draft.copy(notes = it)) },
                    hint = "Добавить заметку",
                    label = "Заметки",
                    style = LocalTextStyle.current,
                    modifier = Modifier.heightIn(min = 48.dp),
                )
            }
        }
    }
}

@Composable
internal fun NotesSection(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(
            "Заметки",
            modifier = Modifier.semantics { heading() },
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        ProvideTextStyle(MaterialTheme.typography.bodyLarge.copy(lineHeight = 25.sp), content)
    }
}

@Composable
private fun EditorText(
    value: String,
    onValueChange: (String) -> Unit,
    hint: String,
    style: TextStyle,
    modifier: Modifier = Modifier,
    singleLine: Boolean = false,
    label: String = hint,
) {
    val colors = MaterialTheme.colorScheme
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier.fillMaxWidth().semantics { contentDescription = label },
        textStyle = style.copy(color = colors.onSurface),
        cursorBrush = SolidColor(colors.primary),
        singleLine = singleLine,
        decorationBox = { field ->
            Box {
                if (value.isEmpty()) Text(hint, color = colors.onSurfaceVariant, style = style)
                field()
            }
        },
    )
}

@Composable
internal fun EventToolbar(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    label: String? = null,
    actions: @Composable RowScope.() -> Unit,
) {
    Row(modifier.fillMaxWidth().padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        GlassBar { IconButton(onClick = onBack) { PlanIcon("back", "Назад") } }
        Box(Modifier.weight(1f).padding(horizontal = 8.dp), contentAlignment = Alignment.Center) {
            if (label != null) {
                Text(label, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        actions()
    }
}

@Composable
internal fun SaveAction(onSave: () -> Unit, enabled: Boolean = true) {
    FilledIconButton(
        onClick = onSave,
        enabled = enabled,
        modifier = Modifier.size(48.dp),
        shape = CircleShape,
    ) {
        PlanIcon("check", "Сохранить")
    }
}

@Composable
private fun TimeCell(label: String, time: LocalTime?, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Column(modifier.clickable(onClick = onClick).padding(horizontal = 18.dp, vertical = 14.dp)) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(4.dp))
        Text(
            time?.toString() ?: "— —",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Medium,
            color = if (time == null) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
        )
    }
}

@Composable
private fun EditorRow(
    icon: String,
    onClick: () -> Unit,
    end: @Composable () -> Unit = {},
    label: @Composable () -> Unit,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Row(
            Modifier.weight(1f).clickable(role = Role.Button, onClick = onClick).heightIn(min = 60.dp)
                .padding(horizontal = 18.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            PlanIcon(icon, null, Modifier.size(21.dp), MaterialTheme.colorScheme.onSurfaceVariant)
            ProvideTextStyle(MaterialTheme.typography.bodyLarge, label)
        }
        end()
    }
}

@Composable
private fun EditorDivider() {
    HorizontalDivider(Modifier.padding(start = 53.dp), color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = .55f))
}

@Composable
private fun RemoveAction(label: String, onRemove: () -> Unit) {
    IconButton(onClick = onRemove) {
        PlanIcon("close", label, Modifier.size(18.dp), MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
