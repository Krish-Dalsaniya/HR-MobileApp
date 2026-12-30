package com.company.hr_mobile_app.service

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.LocationManager
import androidx.core.content.ContextCompat
import com.company.hr_mobile_app.data.network.parseJsonDynamic
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume

data class LocationResult(
    val lat: Double,
    val lng: Double,
    val address: String,
)

class LocationPermissionRequiredException(message: String) : Exception(message)

object LocationService {
    private val geoClient = OkHttpClient.Builder()
        .connectTimeout(2500, TimeUnit.MILLISECONDS)
        .readTimeout(2500, TimeUnit.MILLISECONDS)
        .build()

    fun hasLocationPermission(context: Context): Boolean {
        val fine = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION,
        ) == PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION,
        ) == PackageManager.PERMISSION_GRANTED
        return fine || coarse
    }

    fun isLocationEnabled(context: Context): Boolean {
        val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return false
        return lm.isProviderEnabled(LocationManager.GPS_PROVIDER) ||
            lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER)
    }

    @SuppressLint("MissingPermission")
    suspend fun captureCurrentLocation(context: Context): LocationResult {
        if (!isLocationEnabled(context)) {
            throw Exception("Location services are disabled. Please enable GPS.")
        }
        if (!hasLocationPermission(context)) {
            throw LocationPermissionRequiredException("Location permission denied.")
        }

        val fused = LocationServices.getFusedLocationProviderClient(context)
        val location = withTimeoutOrNull(5000L) {
            suspendCancellableCoroutine { cont ->
                val cts = CancellationTokenSource()
                cont.invokeOnCancellation { cts.cancel() }
                fused.getCurrentLocation(Priority.PRIORITY_BALANCED_POWER_ACCURACY, cts.token)
                    .addOnSuccessListener { loc ->
                        if (cont.isActive) cont.resume(loc)
                    }
                    .addOnFailureListener {
                        if (cont.isActive) cont.resume(null)
                    }
            }
        } ?: suspendCancellableCoroutine { cont ->
            fused.lastLocation
                .addOnSuccessListener { loc -> if (cont.isActive) cont.resume(loc) }
                .addOnFailureListener { if (cont.isActive) cont.resume(null) }
        }

        if (location == null) {
            throw Exception("Unable to obtain current GPS position.")
        }

        val address = reverseGeocode(location.latitude, location.longitude)
        return LocationResult(
            lat = location.latitude,
            lng = location.longitude,
            address = address,
        )
    }

    suspend fun reverseGeocode(lat: Double, lng: Double): String = withContext(Dispatchers.IO) {
        try {
            val url = "https://nominatim.openstreetmap.org/reverse?format=json&lat=$lat&lon=$lng&zoom=18&addressdetails=1"
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", "CrudexHRMobileApp/1.0")
                .build()
            geoClient.newCall(req).execute().use { resp ->
                if (resp.isSuccessful) {
                    val raw = resp.body?.string().orEmpty()
                    val map = parseJsonDynamic(raw) as? Map<*, *>
                    val display = map?.get("display_name")?.toString()?.trim()
                    if (!display.isNullOrEmpty() && display != "null") {
                        return@withContext display
                    }
                }
            }
        } catch (_: Exception) {
        }
        String.format(Locale.US, "%.5f, %.5f", lat, lng)
    }
}
