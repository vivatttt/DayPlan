package ru.dayplan

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import coil3.compose.AsyncImage
import java.time.LocalTime

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun EditorTimePicker(
    time: LocalTime,
    title: String,
    onCancel: () -> Unit,
    onConfirm: (LocalTime) -> Unit,
) {
    val state = rememberTimePickerState(time.hour, time.minute, is24Hour = true)
    var keyboard by rememberSaveable { mutableStateOf(false) }
    Dialog(onDismissRequest = onCancel) {
        Surface(shape = RoundedCornerShape(30.dp), color = MaterialTheme.colorScheme.surfaceContainerHigh) {
            Column(
                Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 12.dp, vertical = 18.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(18.dp))
                if (keyboard) TimeInput(state) else TimePicker(state)
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { keyboard = !keyboard }) {
                        if (keyboard) PlanIcon("clock", "Циферблат") else PlanIcon("edit", "Ввести время")
                    }
                    Spacer(Modifier.weight(1f))
                    TextButton(onClick = onCancel) { Text("Отмена") }
                    TextButton(onClick = { onConfirm(LocalTime.of(state.hour, state.minute)) }) { Text("Готово") }
                }
            }
        }
    }
}

@Composable
internal fun EditorLinkDialog(
    initial: String,
    onCancel: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    var value by rememberSaveable(initial) { mutableStateOf(initial) }
    var showError by rememberSaveable { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onCancel,
        title = { Text("Ссылка") },
        text = {
            OutlinedTextField(
                value = value,
                onValueChange = { value = it; showError = false },
                modifier = Modifier.fillMaxWidth(),
                placeholder = { Text("https://…") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                singleLine = true,
                isError = showError,
                supportingText = if (showError) ({ Text("Введите адрес сайта") }) else null,
                shape = RoundedCornerShape(16.dp),
            )
        },
        confirmButton = {
            TextButton(onClick = {
                val link = normalizedWebUrl(value)
                if (link == null) showError = true else onConfirm(link)
            }) { Text("Готово") }
        },
        dismissButton = { TextButton(onClick = onCancel) { Text("Отмена") } },
    )
}

@Composable
internal fun EditorPhotos(photos: List<String>, onRemove: (String) -> Unit) {
    LazyRow(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        items(photos, key = { it }) { photo ->
            Box(Modifier.size(100.dp).clip(RoundedCornerShape(16.dp))) {
                AsyncImage(
                    model = photo,
                    contentDescription = "Фото события",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
                IconButton(
                    onClick = { onRemove(photo) },
                    modifier = Modifier.align(Alignment.TopEnd).size(44.dp),
                ) {
                    Box(Modifier.size(28.dp).background(Color.Black.copy(alpha = 0.66f), CircleShape), contentAlignment = Alignment.Center) {
                        PlanIcon("close", "Убрать фото", Modifier.size(16.dp), Color.White)
                    }
                }
            }
        }
    }
}
