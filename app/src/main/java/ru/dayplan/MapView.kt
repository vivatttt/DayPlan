package ru.dayplan

import android.content.Context
import androidx.compose.ui.geometry.Offset
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.geometry.LatLngBounds
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapLibreMapOptions
import org.maplibre.android.maps.MapView

internal val defaultMapCenter = Place(48.8566, 2.3522, "Париж")

internal data class MapFraming(
    val points: List<Place>,
    val zoom: Double = 15.7,
    val request: Int = 0,
)

private fun Place.toLatLng() = LatLng(lat, lon)

// MapLibre owns the camera and projection. Compose draws its controls and markers
// over a TextureView so that rounded clips and screen transitions work together.
internal class PlanMapView(
    context: Context,
    private val lifecycle: Lifecycle,
    background: Int,
    framing: MapFraming,
    private val onProjection: (List<Offset>) -> Unit,
    private val onTap: (Place) -> Unit,
    private val onLoad: (MapLoad) -> Unit,
) : MapView(
    context,
    MapLibreMapOptions.createFromAttributes(context)
        .textureMode(true)
        .foregroundLoadColor(background)
        .compassEnabled(false)
        .logoEnabled(false)
        .attributionEnabled(false)
        .tiltGesturesEnabled(false)
        .rotateGesturesEnabled(false)
        .camera(
            CameraPosition.Builder()
                .target((framing.points.firstOrNull() ?: defaultMapCenter).toLatLng())
                .zoom(if (framing.points.size == 1) framing.zoom else 12.0)
                .build(),
        ),
), DefaultLifecycleObserver {
    private var controller: MapLibreMap? = null
    private var target = framing
    private var locations = emptyList<LatLng>()
    private var styleUrl: String? = null
    private var attempt = 0

    init {
        super<MapView>.onCreate(null)
        lifecycle.addObserver(this)
        addOnDidFailLoadingMapListener { if (!isDestroyed) onLoad(MapLoad.Failed) }
        getMapAsync { map ->
            if (isDestroyed) return@getMapAsync
            controller = map
            map.addOnMapClickListener { point ->
                onTap(Place(point.latitude, point.longitude))
                true
            }
            map.addOnCameraMoveListener(::project)
            map.addOnCameraIdleListener(::project)
            loadStyle()
            frame()
        }
    }

    fun render(places: List<Place>, framing: MapFraming, url: String, retry: Int) {
        if (styleUrl != url || retry != attempt) {
            styleUrl = url
            attempt = retry
            loadStyle()
        }
        val coordinates = places.map(Place::toLatLng)
        if (locations != coordinates) {
            locations = coordinates
            project()
        }
        if (target != framing) {
            target = framing
            frame()
        }
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super<MapView>.onSizeChanged(w, h, oldw, oldh)
        if (w > 0 && h > 0) post {
            if (isDestroyed) return@post
            // The address field and IME can resize the map after a tap.
            // Keep the user's camera when only the viewport has changed.
            if (oldw == 0 || oldh == 0 || target.points.size > 1) frame() else project()
        }
    }

    private fun loadStyle() {
        val url = styleUrl ?: return
        val map = controller ?: return
        onLoad(MapLoad.Loading)
        map.setStyle(url) {
            if (!isDestroyed) {
                onLoad(MapLoad.Ready)
                project()
            }
        }
    }

    private fun frame() {
        val map = controller ?: return
        if (width == 0 || height == 0 || isDestroyed) return
        val coordinates = target.points.map(Place::toLatLng).distinct()
        val camera = when (coordinates.size) {
            0 -> CameraUpdateFactory.newLatLngZoom(defaultMapCenter.toLatLng(), 11.8)
            1 -> CameraUpdateFactory.newLatLngZoom(coordinates.single(), target.zoom)
            else -> {
                val inset = minOf((54 * resources.displayMetrics.density).toInt(), minOf(width, height) / 4)
                val bounds = LatLngBounds.Builder().includes(coordinates).build()
                CameraUpdateFactory.newLatLngBounds(bounds, inset)
            }
        }
        map.moveCamera(camera)
        project()
    }

    private fun project() {
        val map = controller ?: return
        if (isDestroyed) return
        onProjection(locations.map { position ->
            val point = map.projection.toScreenLocation(position)
            Offset(point.x, point.y)
        })
    }

    override fun onStart(owner: LifecycleOwner) = super<MapView>.onStart()
    override fun onResume(owner: LifecycleOwner) = super<MapView>.onResume()
    override fun onPause(owner: LifecycleOwner) = super<MapView>.onPause()
    override fun onStop(owner: LifecycleOwner) = super<MapView>.onStop()
    override fun onDestroy(owner: LifecycleOwner) = release()

    fun release() {
        if (isDestroyed) return
        lifecycle.removeObserver(this)
        if (lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) super<MapView>.onPause()
        if (lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) super<MapView>.onStop()
        controller = null
        super<MapView>.onDestroy()
    }
}

internal enum class MapLoad { Loading, Ready, Failed }
