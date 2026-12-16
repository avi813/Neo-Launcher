package com.neolauncher.data

import android.annotation.SuppressLint
import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.Geocoder
import android.location.Location
import android.location.LocationManager
import android.os.Build
import android.os.CancellationSignal
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Locale
import kotlin.coroutines.resume

/** Open-Meteo weather (no API key) with a small on-disk cache. */
class WeatherRepository(private val context: Context) {

    private val prefs = context.getSharedPreferences("weather_cache", Context.MODE_PRIVATE)

    fun cached(): WeatherState.Ready? {
        if (!prefs.contains("t")) return null
        return WeatherState.Ready(
            tempC = prefs.getFloat("t", 0f).toDouble(),
            code = prefs.getInt("c", 0),
            place = prefs.getString("p", "") ?: "",
            fetchedAt = prefs.getLong("at", 0L),
        )
    }

    suspend fun fetch(auto: Boolean, city: String, lat: Double, lon: Double): WeatherState =
        withContext(Dispatchers.IO) {
            val latitude: Double
            val longitude: Double
            val place: String
            if (auto) {
                if (!hasLocationPermission()) return@withContext WeatherState.NeedsPermission
                val loc = currentLocation() ?: return@withContext WeatherState.NoLocation
                latitude = loc.latitude
                longitude = loc.longitude
                place = placeName(latitude, longitude)
            } else {
                if (city.isBlank()) return@withContext WeatherState.NoLocation
                latitude = lat
                longitude = lon
                place = city
            }
            try {
                val url = String.format(
                    Locale.US,
                    "https://api.open-meteo.com/v1/forecast?latitude=%.4f&longitude=%.4f&current=temperature_2m,weather_code&timezone=auto",
                    latitude, longitude,
                )
                val current = JSONObject(httpGet(url)).getJSONObject("current")
                val ready = WeatherState.Ready(
                    tempC = current.getDouble("temperature_2m"),
                    code = current.getInt("weather_code"),
                    place = place.uppercase(),
                    fetchedAt = System.currentTimeMillis(),
                )
                prefs.edit()
                    .putFloat("t", ready.tempC.toFloat())
                    .putInt("c", ready.code)
                    .putString("p", ready.place)
                    .putLong("at", ready.fetchedAt)
                    .apply()
                ready
            } catch (e: Exception) {
                WeatherState.Offline
            }
        }

    /** Looks a city up by name. Returns latitude, longitude and the canonical name. */
    suspend fun geocode(name: String): Triple<Double, Double, String>? = withContext(Dispatchers.IO) {
        try {
            val url = "https://geocoding-api.open-meteo.com/v1/search?name=" +
                URLEncoder.encode(name, "UTF-8") + "&count=1&format=json"
            val results = JSONObject(httpGet(url)).optJSONArray("results")
            if (results == null || results.length() == 0) {
                null
            } else {
                val o = results.getJSONObject(0)
                Triple(o.getDouble("latitude"), o.getDouble("longitude"), o.getString("name"))
            }
        } catch (e: Exception) {
            null
        }
    }

    private fun hasLocationPermission() =
        ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED

    @SuppressLint("MissingPermission")
    private suspend fun currentLocation(): Location? {
        val lm = context.getSystemService(LocationManager::class.java) ?: return null
        val providers = runCatching { lm.getProviders(true) }.getOrDefault(emptyList())
        val last = providers
            .mapNotNull { runCatching { lm.getLastKnownLocation(it) }.getOrNull() }
            .maxByOrNull { it.time }
        if (last != null) return last
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && providers.isNotEmpty()) {
            val provider = if (LocationManager.NETWORK_PROVIDER in providers) {
                LocationManager.NETWORK_PROVIDER
            } else {
                providers.first()
            }
            return withTimeoutOrNull(10_000L) {
                suspendCancellableCoroutine<Location?> { cont ->
                    val signal = CancellationSignal()
                    cont.invokeOnCancellation { signal.cancel() }
                    lm.getCurrentLocation(provider, signal, context.mainExecutor) { location ->
                        if (cont.isActive) cont.resume(location)
                    }
                }
            }
        }
        return null
    }

    @Suppress("DEPRECATION")
    private fun placeName(lat: Double, lon: Double): String {
        val name = runCatching {
            if (Geocoder.isPresent()) {
                Geocoder(context, Locale.getDefault()).getFromLocation(lat, lon, 1)
                    ?.firstOrNull()
                    ?.let { it.locality ?: it.subAdminArea ?: it.adminArea }
            } else {
                null
            }
        }.getOrNull()
        return name ?: "LOCAL"
    }

    private fun httpGet(url: String): String {
        val connection = URL(url).openConnection() as HttpURLConnection
        connection.connectTimeout = 8_000
        connection.readTimeout = 8_000
        try {
            return connection.inputStream.bufferedReader().use { it.readText() }
        } finally {
            connection.disconnect()
        }
    }
}
