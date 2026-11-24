package com.litephone.app.data

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Geocoder
import android.location.Location
import android.location.LocationManager
import android.os.Build
import androidx.core.content.ContextCompat
import com.litephone.app.domain.model.CitySearchResult
import com.litephone.app.domain.model.WeatherCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Locale
import kotlin.coroutines.resume

/**
 * Fetches current weather and city geocoding from Open-Meteo (no API key required)
 * and resolves coarse device location when permitted.
 */
class WeatherRepository(context: Context) {

    private val appContext: Context = context.applicationContext
    private val json = Json { ignoreUnknownKeys = true }

    suspend fun fetchWeather(
        lat: Double,
        lon: Double,
        locationName: String,
        isManual: Boolean,
    ): Result<WeatherCache> = withContext(Dispatchers.IO) {
        runCatching {
            val endpoint = String.format(
                Locale.US,
                "https://api.open-meteo.com/v1/forecast?latitude=%.4f&longitude=%.4f&current=temperature_2m,weather_code&timezone=auto",
                lat,
                lon,
            )
            val body = httpGetString(endpoint)
            val parsed = json.decodeFromString(OpenMeteoForecastResponse.serializer(), body)
            val current = parsed.current
                ?: throw IllegalStateException("Weather response missing current conditions")

            WeatherCache(
                locationName = locationName.ifBlank { "Local weather" },
                latitude = lat,
                longitude = lon,
                temperatureCelsius = current.temperature2m,
                weatherCode = current.weatherCode,
                updatedAtEpochMs = System.currentTimeMillis(),
                isManualLocation = isManual,
            )
        }
    }

    suspend fun searchCities(query: String): Result<List<CitySearchResult>> =
        withContext(Dispatchers.IO) {
            val trimmed = query.trim()
            if (trimmed.length < 2) {
                return@withContext Result.success(emptyList())
            }
            runCatching {
                val encoded = URLEncoder.encode(trimmed, "UTF-8")
                val endpoint =
                    "https://geocoding-api.open-meteo.com/v1/search?name=$encoded&count=6&language=en&format=json"
                val body = httpGetString(endpoint)
                val parsed = json.decodeFromString(OpenMeteoGeocodingResponse.serializer(), body)
                parsed.results.orEmpty().map { item ->
                    CitySearchResult(
                        name = item.name,
                        admin1 = item.admin1,
                        country = item.country,
                        latitude = item.latitude,
                        longitude = item.longitude,
                    )
                }
            }
        }

    @SuppressLint("MissingPermission")
    suspend fun resolveCoarseLocation(): Pair<Double, Double>? {
        val granted = ContextCompat.checkSelfPermission(
            appContext,
            Manifest.permission.ACCESS_COARSE_LOCATION,
        ) == PackageManager.PERMISSION_GRANTED
        if (!granted) {
            return null
        }

        val locationManager = appContext.getSystemService(LocationManager::class.java) ?: return null
        val providers = buildList {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                add(LocationManager.FUSED_PROVIDER)
            }
            add(LocationManager.NETWORK_PROVIDER)
            add(LocationManager.PASSIVE_PROVIDER)
            add(LocationManager.GPS_PROVIDER)
        }

        var freshest: Location? = null
        for (provider in providers) {
            val candidate = runCatching {
                if (locationManager.isProviderEnabled(provider)) {
                    locationManager.getLastKnownLocation(provider)
                } else {
                    null
                }
            }.getOrNull() ?: continue
            if (freshest == null || candidate.time > freshest.time) {
                freshest = candidate
            }
        }

        if (freshest != null) {
            return freshest.latitude to freshest.longitude
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val targetProvider = providers.firstOrNull { provider ->
                runCatching { locationManager.isProviderEnabled(provider) }.getOrDefault(false)
            } ?: return null

            val current = withTimeoutOrNull(CURRENT_LOCATION_TIMEOUT_MS) {
                suspendCancellableCoroutine<Location?> { cont ->
                    runCatching {
                        locationManager.getCurrentLocation(
                            targetProvider,
                            null,
                            appContext.mainExecutor,
                        ) { location ->
                            if (cont.isActive) {
                                cont.resume(location)
                            }
                        }
                    }.onFailure {
                        if (cont.isActive) {
                            cont.resume(null)
                        }
                    }
                }
            }
            if (current != null) {
                return current.latitude to current.longitude
            }
        }

        return null
    }

    suspend fun reverseGeocodeCity(lat: Double, lon: Double): String = withContext(Dispatchers.IO) {
        if (!Geocoder.isPresent()) {
            return@withContext "Local weather"
        }
        val geocoder = Geocoder(appContext, Locale.getDefault())
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val name = withTimeoutOrNull(GEOCODER_TIMEOUT_MS) {
                suspendCancellableCoroutine<String?> { cont ->
                    runCatching {
                        geocoder.getFromLocation(lat, lon, 1) { addresses ->
                            val first = addresses.firstOrNull()
                            val resolved = first?.locality
                                ?: first?.subAdminArea
                                ?: first?.adminArea
                            if (cont.isActive) {
                                cont.resume(resolved)
                            }
                        }
                    }.onFailure {
                        if (cont.isActive) {
                            cont.resume(null)
                        }
                    }
                }
            }
            return@withContext name?.takeIf { it.isNotBlank() } ?: "Local weather"
        }

        @Suppress("DEPRECATION")
        val legacyAddress = runCatching {
            geocoder.getFromLocation(lat, lon, 1)?.firstOrNull()
        }.getOrNull()

        legacyAddress?.locality?.takeIf { it.isNotBlank() }
            ?: legacyAddress?.subAdminArea?.takeIf { it.isNotBlank() }
            ?: legacyAddress?.adminArea?.takeIf { it.isNotBlank() }
            ?: "Local weather"
    }

    private fun httpGetString(urlString: String): String {
        val connection = (URL(urlString).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = HTTP_TIMEOUT_MS
            readTimeout = HTTP_TIMEOUT_MS
            setRequestProperty("Accept", "application/json")
        }
        try {
            val status = connection.responseCode
            val stream = if (status in 200..299) {
                connection.inputStream
            } else {
                connection.errorStream
            }
            val body = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
            if (status !in 200..299) {
                throw IllegalStateException("HTTP $status from Open-Meteo")
            }
            return body
        } finally {
            connection.disconnect()
        }
    }

    @Serializable
    private data class OpenMeteoForecastResponse(
        val current: OpenMeteoCurrent? = null,
    )

    @Serializable
    private data class OpenMeteoCurrent(
        @SerialName("temperature_2m") val temperature2m: Double = 0.0,
        @SerialName("weather_code") val weatherCode: Int = 0,
    )

    @Serializable
    private data class OpenMeteoGeocodingResponse(
        val results: List<OpenMeteoGeoItem>? = null,
    )

    @Serializable
    private data class OpenMeteoGeoItem(
        val name: String = "",
        val admin1: String? = null,
        val country: String? = null,
        val latitude: Double = 0.0,
        val longitude: Double = 0.0,
    )

    private companion object {
        const val HTTP_TIMEOUT_MS = 8_000
        const val CURRENT_LOCATION_TIMEOUT_MS = 6_000L
        const val GEOCODER_TIMEOUT_MS = 4_000L
    }
}
