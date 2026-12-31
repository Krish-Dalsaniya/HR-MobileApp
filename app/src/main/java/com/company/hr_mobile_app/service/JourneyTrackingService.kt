package com.company.hr_mobile_app.service

import android.annotation.SuppressLint
import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.IBinder
import android.os.Looper
import android.os.SystemClock
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.company.hr_mobile_app.config.ApiConfig
import com.company.hr_mobile_app.data.network.ApiClient
import com.company.hr_mobile_app.data.network.ApiException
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
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.json.JSONArray
import org.json.JSONObject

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
            if (now - lastSentAtMs < 20_000L) return
            lastSentAtMs = now
            serviceScope.launch {
                enqueueBreadcrumb(applicationContext, tripId, loc.latitude, loc.longitude)
                flushPending(applicationContext, apiClient, tripId)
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
        val fromIntent = intent?.getStringExtra(EXTRA_TRIP_ID)
        val tripId = if (!fromIntent.isNullOrBlank()) {
            saveActiveTripId(this, fromIntent)
            fromIntent
        } else {
            getSavedActiveTripId(this)
        }
        if (tripId.isNullOrBlank()) {
            stopSelf()
            return START_NOT_STICKY
        }

        activeTripId = tripId
        startForeground(NOTIFICATION_ID, buildNotification())
        startLocationUpdates()
        return START_STICKY
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        val tripId = activeTripId ?: getSavedActiveTripId(this)
        if (!tripId.isNullOrBlank()) {
            val restartIntent = Intent(applicationContext, JourneyTrackingService::class.java).apply {
                putExtra(EXTRA_TRIP_ID, tripId)
            }
            val pi = PendingIntent.getService(
                applicationContext,
                NOTIFICATION_ID,
                restartIntent,
                PendingIntent.FLAG_ONE_SHOT or PendingIntent.FLAG_IMMUTABLE,
            )
            val alarm = getSystemService(ALARM_SERVICE) as? AlarmManager
            alarm?.set(AlarmManager.ELAPSED_REALTIME_WAKEUP, SystemClock.elapsedRealtime() + 1000L, pi)
        }
        super.onTaskRemoved(rootIntent)
    }

    @SuppressLint("MissingPermission")
    private fun startLocationUpdates() {
        if (!LocationService.hasLocationPermission(this)) return
        fusedClient.removeLocationUpdates(locationCallback)
        val req = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 30_000L)
            .setMinUpdateDistanceMeters(50f)
            .setMinUpdateIntervalMillis(20_000L)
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
        private const val PREFS_NAME = "ooo_tracking_prefs"
        private const val KEY_ACTIVE_TRIP_ID = "active_trip_id"
        private const val KEY_BREADCRUMB_QUEUE = "offline_breadcrumb_queue"
        private const val MAX_QUEUED_POINTS = 500
        private val queueMutex = Mutex()

        private fun saveActiveTripId(context: Context, tripId: String?) {
            context.getSharedPreferences(PREFS_NAME, MODE_PRIVATE)
                .edit()
                .apply {
                    if (tripId.isNullOrBlank()) remove(KEY_ACTIVE_TRIP_ID) else putString(KEY_ACTIVE_TRIP_ID, tripId)
                }
                .apply()
        }

        private fun getSavedActiveTripId(context: Context): String? =
            context.getSharedPreferences(PREFS_NAME, MODE_PRIVATE)
                .getString(KEY_ACTIVE_TRIP_ID, null)

        private fun readQueue(context: Context): MutableList<JSONObject> {
            val raw = context.getSharedPreferences(PREFS_NAME, MODE_PRIVATE)
                .getString(KEY_BREADCRUMB_QUEUE, null)
                ?: return mutableListOf()
            return try {
                val arr = JSONArray(raw)
                MutableList(arr.length()) { idx -> arr.getJSONObject(idx) }
            } catch (_: Exception) {
                mutableListOf()
            }
        }

        private fun writeQueue(context: Context, items: List<JSONObject>) {
            val arr = JSONArray()
            items.forEach { arr.put(it) }
            context.getSharedPreferences(PREFS_NAME, MODE_PRIVATE)
                .edit()
                .putString(KEY_BREADCRUMB_QUEUE, arr.toString())
                .apply()
        }

        suspend fun enqueueBreadcrumb(context: Context, tripId: String, lat: Double, lng: Double) {
            queueMutex.withLock {
                val items = readQueue(context)
                items.add(
                    JSONObject().apply {
                        put("tripId", tripId)
                        put("lat", lat)
                        put("lng", lng)
                        put("ts", System.currentTimeMillis())
                    },
                )
                val trimmed = if (items.size > MAX_QUEUED_POINTS) items.takeLast(MAX_QUEUED_POINTS) else items
                writeQueue(context, trimmed)
            }
        }

        suspend fun flushPending(context: Context, apiClient: ApiClient, targetTripId: String? = null) {
            queueMutex.withLock {
                val items = readQueue(context)
                if (items.isEmpty()) return@withLock
                val remaining = mutableListOf<JSONObject>()
                var networkFailed = false
                for (item in items) {
                    val itemTripId = item.optString("tripId")
                    if (itemTripId.isBlank()) continue
                    if (networkFailed || (targetTripId != null && itemTripId != targetTripId)) {
                        remaining.add(item)
                        continue
                    }
                    val lat = item.optDouble("lat", Double.NaN)
                    val lng = item.optDouble("lng", Double.NaN)
                    if (lat.isNaN() || lng.isNaN()) continue
                    try {
                        apiClient.post(
                            ApiConfig.addJourneyBreadcrumb(itemTripId),
                            body = mapOf("lat" to lat, "lng" to lng),
                        )
                    } catch (e: ApiException) {
                        val code = e.statusCode
                        if (code != null && code in 400..499 && code != 408 && code != 429) {
                            // Non-retryable (e.g. trip already completed or deleted); drop stale entry
                        } else {
                            networkFailed = true
                            remaining.add(item)
                        }
                    } catch (_: Exception) {
                        networkFailed = true
                        remaining.add(item)
                    }
                }
                writeQueue(context, remaining)
            }
        }

        fun start(context: Context, tripId: String) {
            if (!LocationService.hasLocationPermission(context)) return
            saveActiveTripId(context, tripId)
            val intent = Intent(context, JourneyTrackingService::class.java).apply {
                putExtra(EXTRA_TRIP_ID, tripId)
            }
            ContextCompat.startForegroundService(context, intent)
        }

        fun stop(context: Context) {
            saveActiveTripId(context, null)
            context.stopService(Intent(context, JourneyTrackingService::class.java))
        }
    }
}
