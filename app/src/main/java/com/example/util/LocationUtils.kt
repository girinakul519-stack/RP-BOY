package com.example.util

import android.content.Context
import android.location.Geocoder
import android.os.Build
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.coroutines.resume
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

object LocationUtils {

    private const val EARTH_RADIUS_METERS = 6_371_000.0

    fun distanceMeters(lat1: Double, lng1: Double, lat2: Double, lng2: Double): Double {
        val dLat = Math.toRadians(lat2 - lat1)
        val dLng = Math.toRadians(lng2 - lng1)
        val a = sin(dLat / 2).pow(2) +
            cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) * sin(dLng / 2).pow(2)
        val c = 2 * atan2(sqrt(a), sqrt(1 - a))
        return EARTH_RADIUS_METERS * c
    }

    fun todayDateKey(timeMillis: Long = System.currentTimeMillis()): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        return sdf.format(Date(timeMillis))
    }

    fun formatDurationMinutes(minutes: Long): String {
        val hrs = minutes / 60
        val mins = minutes % 60
        return if (hrs > 0) "${hrs}h ${mins}m" else "${mins}m"
    }

    fun formatTime(timeMillis: Long): String {
        val sdf = SimpleDateFormat("hh:mm a", Locale.getDefault())
        return sdf.format(Date(timeMillis))
    }

    fun formatDateTime(timeMillis: Long): String {
        val sdf = SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault())
        return sdf.format(Date(timeMillis))
    }

    suspend fun resolveAddress(context: Context, lat: Double, lng: Double): String {
        val fallback = String.format(Locale.US, "%.5f, %.5f", lat, lng)
        return withContext(Dispatchers.IO) {
            try {
                if (!Geocoder.isPresent()) return@withContext fallback
                val geocoder = Geocoder(context, Locale.getDefault())
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    suspendCancellableCoroutine { cont ->
                        geocoder.getFromLocation(lat, lng, 1) { addresses ->
                            val line = addresses.firstOrNull()?.let { addr ->
                                listOfNotNull(
                                    addr.subLocality,
                                    addr.thoroughfare,
                                    addr.locality,
                                    addr.adminArea
                                ).distinct().joinToString(", ")
                            }
                            if (cont.isActive) {
                                cont.resume(if (line.isNullOrBlank()) fallback else line.take(180))
                            }
                        }
                    }
                } else {
                    @Suppress("DEPRECATION")
                    val list = geocoder.getFromLocation(lat, lng, 1)
                    val line = list?.firstOrNull()?.let { addr ->
                        listOfNotNull(
                            addr.subLocality,
                            addr.thoroughfare,
                            addr.locality,
                            addr.adminArea
                        ).distinct().joinToString(", ")
                    }
                    if (line.isNullOrBlank()) fallback else line.take(180)
                }
            } catch (_: Exception) {
                fallback
            }
        }
    }
}
