package com.example.hardware

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Geocoder
import android.location.LocationManager
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.util.Locale
import java.util.concurrent.TimeUnit

data class LiveWeatherLocation(
    val cityLabel: String = "New Delhi, India",
    val latitude: Double = 28.6139,
    val longitude: Double = 77.2090,
    val temperatureC: Double = 28.0,
    val conditionLabel: String = "Clear Sky",
    val windKmh: Double = 8.4,
    val humidityPct: Int = 52,
    val fetchedLive: Boolean = false
)

/**
 * Fetches real device GPS/Network coordinates (when ACCESS_COARSE_LOCATION is granted)
 * and real live local weather from Open-Meteo over HTTPS without requiring an API key.
 */
class WeatherLocationService(private val context: Context) {
    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .build()

    @SuppressLint("MissingPermission")
    suspend fun fetchLiveWeather(
        overrideLat: Double? = null,
        overrideLon: Double? = null,
        overrideCity: String? = null
    ): LiveWeatherLocation = withContext(Dispatchers.IO) {
        var lat = overrideLat ?: 28.6139
        var lon = overrideLon ?: 77.2090
        var city = overrideCity ?: "New Delhi, India"

        if (overrideLat == null && overrideLon == null) {
            val hasLoc = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.ACCESS_COARSE_LOCATION
            ) == PackageManager.PERMISSION_GRANTED
            if (hasLoc) {
                runCatching {
                    val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
                    val loc = lm?.getLastKnownLocation(LocationManager.NETWORK_PROVIDER)
                        ?: lm?.getLastKnownLocation(LocationManager.PASSIVE_PROVIDER)
                    if (loc != null) {
                        lat = loc.latitude
                        lon = loc.longitude
                        @Suppress("DEPRECATION")
                        val addresses = runCatching {
                            Geocoder(context, Locale.getDefault()).getFromLocation(lat, lon, 1)
                        }.getOrNull()
                        val addr = addresses?.firstOrNull()
                        val locality = addr?.locality ?: addr?.subAdminArea ?: addr?.adminArea
                        val country = addr?.countryName
                        if (!locality.isNullOrBlank()) {
                            city = if (!country.isNullOrBlank()) "$locality, $country" else locality
                        }
                    }
                }
            }
        }

        val url = "https://api.open-meteo.com/v1/forecast?latitude=$lat&longitude=$lon&current=temperature_2m,relative_humidity_2m,weather_code,wind_speed_10m"
        val result = runCatching {
            val req = Request.Builder().url(url).get().build()
            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use null
                val body = resp.body?.string().orEmpty()
                val current = JSONObject(body).optJSONObject("current") ?: return@use null
                val temp = current.optDouble("temperature_2m", 28.0)
                val humidity = current.optInt("relative_humidity_2m", 52)
                val wind = current.optDouble("wind_speed_10m", 8.0)
                val code = current.optInt("weather_code", 0)
                LiveWeatherLocation(
                    cityLabel = city,
                    latitude = lat,
                    longitude = lon,
                    temperatureC = temp,
                    conditionLabel = decodeWmoCode(code),
                    windKmh = wind,
                    humidityPct = humidity,
                    fetchedLive = true
                )
            }
        }.getOrNull()

        result ?: LiveWeatherLocation(
            cityLabel = city,
            latitude = lat,
            longitude = lon,
            fetchedLive = false
        )
    }

    private fun decodeWmoCode(code: Int): String = when (code) {
        0 -> "Clear Sky"
        1, 2 -> "Partly Cloudy"
        3 -> "Overcast"
        45, 48 -> "Foggy"
        51, 53, 55 -> "Light Drizzle"
        61, 63, 65 -> "Rain"
        71, 73, 75 -> "Snow"
        80, 81, 82 -> "Rain Showers"
        95, 96, 99 -> "Thunderstorm"
        else -> "Clear Sky"
    }
}
