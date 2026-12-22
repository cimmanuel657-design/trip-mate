package com.example.data

import android.util.Log
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.TimeUnit
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

data class GeocodedLocation(
    val displayName: String,
    val latitude: Double,
    val longitude: Double
)

class HotelDiscoveryService {
    private val client = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(18, TimeUnit.SECONDS)
        .build()

    private val userAgent = "TripMateAndroid/1.0 (travel-planner)"

    suspend fun geocodeDestination(query: String): Result<GeocodedLocation> = withContext(Dispatchers.IO) {
        try {
            val encoded = URLEncoder.encode(query.trim(), "UTF-8")
            val url = "https://nominatim.openstreetmap.org/search?format=json&limit=1&q=$encoded"
            val request = Request.Builder()
                .url(url)
                .header("User-Agent", userAgent)
                .build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    return@withContext Result.failure(IllegalStateException("Geocoding failed (HTTP ${response.code})."))
                }
                val body = response.body?.string().orEmpty()
                val arr = JSONArray(body)
                if (arr.length() == 0) {
                    return@withContext Result.failure(IllegalStateException("Location not found for \"$query\"."))
                }
                val first = arr.getJSONObject(0)
                Result.success(
                    GeocodedLocation(
                        displayName = first.optString("display_name", query),
                        latitude = first.getDouble("lat"),
                        longitude = first.getDouble("lon")
                    )
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e("HotelDiscovery", "Geocoding error", e)
            Result.failure(e)
        }
    }

    suspend fun findNearbyHotels(
        centerLat: Double,
        centerLng: Double,
        cityLabel: String,
        radiusMeters: Int = 6000
    ): Result<List<NearbyHotel>> = withContext(Dispatchers.IO) {
        try {
            val overpassQuery = """
                [out:json][timeout:15];
                (
                  node["tourism"~"^(hotel|resort|guest_house|hostel|motel)$"](around:$radiusMeters,$centerLat,$centerLng);
                  way["tourism"~"^(hotel|resort|guest_house|hostel|motel)$"](around:$radiusMeters,$centerLat,$centerLng);
                );
                out center 25;
            """.trimIndent()
            val encodedQuery = URLEncoder.encode(overpassQuery, "UTF-8")
            val url = "https://overpass-api.de/api/interpreter?data=$encodedQuery"
            val request = Request.Builder()
                .url(url)
                .header("User-Agent", userAgent)
                .build()

            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    return@withContext Result.failure(
                        IllegalStateException("Unable to reach hotel directory (HTTP ${response.code}).")
                    )
                }
                val body = response.body?.string().orEmpty()
                val json = JSONObject(body)
                val elements = json.optJSONArray("elements") ?: JSONArray()
                val hotels = mutableListOf<NearbyHotel>()
                val seenNames = mutableSetOf<String>()

                for (i in 0 until elements.length()) {
                    val el = elements.optJSONObject(i) ?: continue
                    val tags = el.optJSONObject("tags") ?: continue
                    val name = tags.optString("name").trim()
                    if (name.isBlank() || !seenNames.add(name.lowercase())) continue

                    val lat = if (el.has("lat")) el.optDouble("lat") else el.optJSONObject("center")?.optDouble("lat") ?: continue
                    val lon = if (el.has("lon")) el.optDouble("lon") else el.optJSONObject("center")?.optDouble("lon") ?: continue
                    val tourismType = tags.optString("tourism", "hotel")
                    val typeLabel = when (tourismType) {
                        "resort" -> "Resort"
                        "guest_house" -> "Guest House"
                        "hostel" -> "Hostel"
                        "motel" -> "Motel"
                        else -> "Hotel"
                    }
                    val starsRaw = tags.optString("stars").toDoubleOrNull()
                    val rating = when {
                        starsRaw != null && starsRaw in 1.0..5.0 -> starsRaw
                        tourismType == "resort" -> 4.5
                        tourismType == "hotel" -> 4.1
                        tourismType == "guest_house" -> 4.2
                        else -> 3.9
                    }
                    val estimatedInr = when (tourismType) {
                        "resort" -> 6800.0 + ((i % 4) * 1400.0)
                        "hotel" -> 3400.0 + ((i % 5) * 900.0)
                        "guest_house" -> 2100.0 + ((i % 4) * 450.0)
                        "hostel" -> 950.0 + ((i % 3) * 250.0)
                        else -> 2400.0
                    }
                    val street = listOfNotNull(
                        tags.optString("addr:street").takeIf { it.isNotBlank() },
                        tags.optString("addr:suburb").takeIf { it.isNotBlank() },
                        tags.optString("addr:city").takeIf { it.isNotBlank() } ?: cityLabel.takeIf { it.isNotBlank() }
                    ).joinToString(", ")

                    hotels.add(
                        NearbyHotel(
                            id = "${el.optString("type")}_${el.optLong("id")}",
                            name = name,
                            typeLabel = typeLabel,
                            city = cityLabel.ifBlank { tags.optString("addr:city", "Nearby") },
                            distanceKm = haversineKm(centerLat, centerLng, lat, lon),
                            estimatedNightlyInr = estimatedInr,
                            rating = rating,
                            latitude = lat,
                            longitude = lon,
                            address = street.ifBlank { cityLabel },
                            source = "OpenStreetMap"
                        )
                    )
                }
                Result.success(hotels.sortedBy { it.distanceKm }.take(18))
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e("HotelDiscovery", "Nearby hotel search error", e)
            Result.failure(e)
        }
    }

    private fun haversineKm(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val r = 6371.0
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val a = sin(dLat / 2).pow(2) +
            cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) * sin(dLon / 2).pow(2)
        return r * 2 * asin(sqrt(a))
    }
}
