package ru.dayplan

import android.content.Context
import android.location.Address
import android.location.Geocoder
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import java.io.IOException
import java.util.Locale
import kotlin.coroutines.resume
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

internal val Place.coordinates: String get() = String.format(Locale.ROOT, "%.5f, %.5f", lat, lon)
internal val Place.displayName: String get() = label.ifBlank { coordinates }

@Composable
internal fun PlacePicker(initial: Place?, onBack: () -> Unit, onConfirm: (Place) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val focus = LocalFocusManager.current
    var selectedLat by rememberSaveable { mutableStateOf(initial?.lat) }
    var selectedLon by rememberSaveable { mutableStateOf(initial?.lon) }
    var label by rememberSaveable { mutableStateOf(initial?.label.orEmpty()) }
    var query by rememberSaveable { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val selected = selectedLat?.let { lat -> selectedLon?.let { lon -> Place(lat, lon, label.trim()) } }
    var framing by remember { mutableStateOf(MapFraming(listOfNotNull(selected))) }
    val geocoderAvailable = remember { Geocoder.isPresent() }
    val select: (Place) -> Unit = { place ->
        selectedLat = place.lat
        selectedLon = place.lon
        label = place.label
        error = null
        focus.clearFocus()
    }
    val search: () -> Unit = {
        if (!busy && query.isNotBlank()) {
            focus.clearFocus()
            val submitted = query.trim()
            busy = true
            error = null
            scope.launch {
                try {
                    val result = when {
                        submitted.looksLikeCoordinates() -> parseCoordinates(submitted)
                        geocoderAvailable -> withTimeoutOrNull(8_000) { findAddress(context, submitted) }
                        else -> PhotonSearch.find(submitted)
                    }
                    if (result == null) {
                        error = "Место не найдено. Укажите точку на карте"
                    } else {
                        select(result)
                        framing = MapFraming(listOf(result), request = framing.request + 1)
                    }
                } finally {
                    busy = false
                }
            }
        }
    }

    BackHandler(onBack = onBack)
    val colors = MaterialTheme.colorScheme
    Column(
        Modifier.fillMaxSize().background(colors.surface).safeDrawingPadding().imePadding()
            .padding(horizontal = 18.dp).padding(bottom = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        EventToolbar(onBack = onBack, label = "Место") {
            SaveAction(onSave = { selected?.let(onConfirm) }, enabled = selected != null && !busy)
        }
        OutlinedTextField(
            value = query,
            onValueChange = { query = it; error = null },
            enabled = !busy,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(22.dp),
            placeholder = { Text("Адрес или координаты") },
            singleLine = true,
            trailingIcon = {
                if (busy) {
                    CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                } else {
                    IconButton(onClick = search, enabled = query.isNotBlank()) { PlanIcon("search", "Найти") }
                }
            },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { search() }),
        )
        MapSurface(
            places = listOfNotNull(selected),
            framing = framing,
            modifier = Modifier.fillMaxWidth().weight(1f),
            onTap = { if (!busy) select(it) },
        )
        Text(
            error ?: selected?.coordinates ?: "Нажмите на карту, чтобы поставить точку",
            modifier = Modifier.align(Alignment.CenterHorizontally),
            color = if (error == null) colors.onSurfaceVariant else colors.error,
            style = MaterialTheme.typography.bodyMedium,
        )
        if (selected != null) {
            OutlinedTextField(
                value = label,
                onValueChange = { label = it },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                singleLine = true,
                placeholder = { Text("Название места") },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { focus.clearFocus() }),
            )
        }
    }
}

@Suppress("DEPRECATION")
private suspend fun findAddress(context: Context, query: String): Place? = try {
    val geocoder = Geocoder(context, Locale.forLanguageTag("ru"))
    val address = if (Build.VERSION.SDK_INT >= 33) {
        suspendCancellableCoroutine<Address?> { continuation ->
            geocoder.getFromLocationName(query, 1, object : Geocoder.GeocodeListener {
                override fun onGeocode(addresses: MutableList<Address>) {
                    if (continuation.isActive) continuation.resume(addresses.firstOrNull())
                }

                override fun onError(errorMessage: String?) {
                    if (continuation.isActive) continuation.resume(null)
                }
            })
        }
    } else {
        withContext(Dispatchers.IO) { geocoder.getFromLocationName(query, 1)?.firstOrNull() }
    }
    address?.takeIf { it.hasLatitude() && it.hasLongitude() }?.let {
        Place(it.latitude, it.longitude, it.getAddressLine(0) ?: query)
    }
} catch (_: IOException) {
    null
} catch (_: IllegalArgumentException) {
    null
} catch (_: SecurityException) {
    null
}
