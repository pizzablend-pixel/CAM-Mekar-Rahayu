package com.example.service

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.TimeUnit

object IndonesianDateFormatter {
    private val indonesianLocale = Locale.forLanguageTag("id-ID")

    private val shortMonths = arrayOf(
        "Jan", "Feb", "Mar", "Apr", "Mei", "Jun",
        "Jul", "Agu", "Sep", "Okt", "Nov", "Des"
    )

    private val fullMonths = arrayOf(
        "Januari", "Februari", "Maret", "April", "Mei", "Juni",
        "Juli", "Agustus", "September", "Oktober", "November", "Desember"
    )

    fun formatTimestamp(timeMillis: Long = System.currentTimeMillis()): String {
        val cal = java.util.Calendar.getInstance().apply { timeInMillis = timeMillis }
        val day = cal.get(java.util.Calendar.DAY_OF_MONTH)
        val month = shortMonths[cal.get(java.util.Calendar.MONTH).coerceIn(0, 11)]
        val year = cal.get(java.util.Calendar.YEAR)
        val hour = cal.get(java.util.Calendar.HOUR_OF_DAY)
        val minute = cal.get(java.util.Calendar.MINUTE)
        val second = cal.get(java.util.Calendar.SECOND)
        val tzCode = resolveIndonesianTzCode(cal.timeZone)
        return String.format(
            Locale.US,
            "%02d %s %04d %02d:%02d:%02d %s",
            day, month, year, hour, minute, second, tzCode
        )
    }

    fun formatUploadDateFolder(
        timeMillis: Long = System.currentTimeMillis(),
        timeZone: TimeZone = TimeZone.getDefault()
    ): String {
        val cal = java.util.Calendar.getInstance(timeZone).apply { timeInMillis = timeMillis }
        val day = cal.get(java.util.Calendar.DAY_OF_MONTH)
        val month = fullMonths[cal.get(java.util.Calendar.MONTH).coerceIn(0, 11)]
        val year = cal.get(java.util.Calendar.YEAR)
        return "$day $month $year"
    }

    fun formatFileTimestamp(timeMillis: Long = System.currentTimeMillis()): String {
        val sdf = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US)
        return sdf.format(Date(timeMillis))
    }

    fun formatShortDate(timeMillis: Long = System.currentTimeMillis()): String {
        val sdf = SimpleDateFormat("dd MMM yyyy, HH:mm", indonesianLocale)
        return sdf.format(Date(timeMillis))
    }

    private fun resolveIndonesianTzCode(timeZone: TimeZone): String {
        val offsetHours = timeZone.getOffset(System.currentTimeMillis()) / (1000 * 60 * 60)
        return when (offsetHours) {
            7 -> "WIB"
            8 -> "WITA"
            9 -> "WIT"
            else -> timeZone.getDisplayName(false, TimeZone.SHORT, Locale.US)
        }
    }
}

class NominatimGeocoder {
    private val client = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .build()

    suspend fun reverseGeocode(lat: Double, lon: Double): String? = withContext(Dispatchers.IO) {
        val url = String.format(
            Locale.US,
            "https://nominatim.openstreetmap.org/reverse?format=jsonv2&lat=%.6f&lon=%.6f&zoom=18&addressdetails=1&accept-language=id",
            lat,
            lon
        )
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", "FieldCamPro-Android/1.0 (Field Timestamp Camera)")
            .header("Accept", "application/json")
            .build()

        runCatching {
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@runCatching null
                val body = response.body?.string() ?: return@runCatching null
                val json = JSONObject(body)
                val addr = json.optJSONObject("address")
                if (addr != null) {
                    val road = listOf(
                        addr.optString("road"),
                        addr.optString("pedestrian"),
                        addr.optString("footway"),
                        addr.optString("building"),
                        addr.optString("amenity")
                    ).firstOrNull { it.isNotBlank() }

                    val houseNumber = addr.optString("house_number").takeIf { it.isNotBlank() }
                    val streetFull = when {
                        road != null && houseNumber != null -> "$road No. $houseNumber"
                        road != null -> road
                        else -> null
                    }

                    val subLocality = listOf(
                        addr.optString("village"),
                        addr.optString("suburb"),
                        addr.optString("neighbourhood"),
                        addr.optString("hamlet")
                    ).firstOrNull { it.isNotBlank() }

                    val district = listOf(
                        addr.optString("city_district"),
                        addr.optString("subdistrict"),
                        addr.optString("municipality")
                    ).firstOrNull { it.isNotBlank() && it != subLocality }

                    val city = listOf(
                        addr.optString("city"),
                        addr.optString("town"),
                        addr.optString("county"),
                        addr.optString("regency")
                    ).firstOrNull { it.isNotBlank() && it != district }

                    val state = addr.optString("state").takeIf { it.isNotBlank() }

                    val parts = listOfNotNull(streetFull, subLocality, district, city, state)
                    if (parts.isNotEmpty()) {
                        return@runCatching parts.joinToString(", ")
                    }
                }
                json.optString("display_name").takeIf { it.isNotBlank() }
            }
        }.getOrNull()
    }
}
