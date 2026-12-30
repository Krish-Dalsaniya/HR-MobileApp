package com.company.hr_mobile_app.service

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.IBinder
import android.os.Looper
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.company.hr_mobile_app.config.ApiConfig
import com.company.hr_mobile_app.data.network.ApiClient
import com.company.hr_mobile_app.data.network.PrefsTokenStore
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

class JourneyTrackingService : Service() {
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private lateinit var fusedClient: FusedLocationProviderClient
    private lateinit var apiClient: ApiClient

    private var activeTripId: String? = null
    private var lastSentAtMs: Long = 0L

    private val locationCallback = object : LocationCallback() {
        override fun onLocationResult(result: LocationResult) {
            val tripId = activeTripId ?: return
            val loc = result.lastLocation ?: return
            val now = System.currentTimeMillis()
            if (now - lastSentAtMs < 60_000L) return
            lastSentAtMs = now
            serviceScope.launch {
                try {
                    apiClient.post(
                        ApiConfig.addJourneyBreadcrumb(tripId),
                        body = mapOf("lat" to loc.latitude, "lng" to loc.longitude),
                    )
                } catch (_: Exception) {
                }
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        fusedClient = LocationServices.getFusedLocationProviderClient(this)
        apiClient = ApiClient(PrefsTokenStore(applicationContext))
        ensureChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val tripId = intent?.getStringExtra(EXTRA_TRIP_ID)
        if (tripId.isNullOrBlank()) {
            stopSelf()
            return START_NOT_STICKY
        }

        activeTripId = tripId
        startForeground(NOTIFICATION_ID, buildNotification())
        startLocationUpdates()
        return START_STICKY
    }

    @SuppressLint("MissingPermission")
    private fun startLocationUpdates() {
        if (!LocationService.hasLocationPermission(this)) return
        fusedClient.removeLocationUpdates(locationCallback)
        val req = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 120_000L)
            .setMinUpdateDistanceMeters(150f)
            .setMinUpdateIntervalMillis(60_000L)
            .build()
        try {
            fusedClient.requestLocationUpdates(req, locationCallback, Looper.getMainLooper())
        } catch (_: Exception) {
        }
    }

    private fun ensureChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val mgr = getSystemService(NotificationManager::class.java) ?: return
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Out of Office Tracking",
                NotificationManager.IMPORTANCE_LOW,
            ).apply {
                description = "Records route checkpoints while Out of Office trip is active."
            }
            mgr.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(): Notification =
        NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("Out of Office Trip Active")
            .setContentText("Recording route checkpoints for your trip.")
            .setSmallIcon(android.R.drawable.ic_menu_mylocation)
            .setOngoing(true)
            .build()

    override fun onDestroy() {
        fusedClient.removeLocationUpdates(locationCallback)
        serviceScope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        private const val CHANNEL_ID = "ooo_journey_tracking"
        private const val NOTIFICATION_ID = 4401
        private const val EXTRA_TRIP_ID = "extra_trip_id"

        fun start(context: Context, tripId: String) {
            if (!LocationService.hasLocationPermission(context)) return
            val intent = Intent(context, JourneyTrackingService::class.java).apply {
                putExtra(EXTRA_TRIP_ID, tripId)
            }
            ContextCompat.startForegroundService(context, intent)
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, JourneyTrackingService::class.java))
        }
    }
}
