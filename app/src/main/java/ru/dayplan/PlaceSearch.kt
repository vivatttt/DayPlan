package ru.dayplan

import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONException
import org.json.JSONObject

private val coordinateSeparator = Regex("""[,;\s]+""")

internal fun String.looksLikeCoordinates(): Boolean =
    any { it == ',' || it == ';' || it.isWhitespace() } && all { it.isDigit() || it.isWhitespace() || it in "+-.,;" }

internal fun parseCoordinates(input: String): Place? {
    val tokens = input.trim().split(coordinateSeparator)
    if (tokens.size != 2) return null
    val latitude = tokens.first().toDoubleOrNull() ?: return null
    val longitude = tokens.last().toDoubleOrNull() ?: return null
    return mapPlace(latitude, longitude)
}

// Web Mercator has no finite y coordinate at the poles.
private fun mapPlace(lat: Double, lon: Double, label: String = ""): Place? {
    if (lat !in -85.05112878..85.05112878 || lon !in -180.0..180.0) return null
    return Place(lat, lon, label)
}

// AOSP builds can ship without a Geocoder service. Only an explicit search
// contacts Photon. Local coordinate parsing and map taps never call this API.
internal object PhotonSearch {
    private val endpoint = "https://photon.komoot.io/api/".toHttpUrl()
    private val client = OkHttpClient.Builder()
        .callTimeout(10, TimeUnit.SECONDS)
        .retryOnConnectionFailure(false)
        .build()

    suspend fun find(query: String): Place? = withContext(Dispatchers.IO) {
        val url = endpoint.newBuilder()
            .addQueryParameter("q", query)
            .addQueryParameter("limit", "1")
            .build()
        val request = Request.Builder().url(url).header("User-Agent", "DayPlanAndroid/1.0 (ru.dayplan)").build()
        try {
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@use null
                val body = response.body?.string() ?: return@use null
                val feature = JSONObject(body).getJSONArray("features").optJSONObject(0) ?: return@use null
                val point = feature.getJSONObject("geometry").getJSONArray("coordinates")
                val lat = point.getDouble(1)
                val lon = point.getDouble(0)
                val address = feature.getJSONObject("properties")
                val label = listOf(address.optString("name"), address.optString("city"))
                    .filter { it.isNotBlank() }.distinct().joinToString(", ")
                mapPlace(lat, lon, label.ifBlank { query })
            }
        } catch (_: IOException) {
            null
        } catch (_: JSONException) {
            null
        }
    }
}
