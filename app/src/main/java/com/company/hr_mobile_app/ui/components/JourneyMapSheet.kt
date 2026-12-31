package com.company.hr_mobile_app.ui.components

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.drawable.BitmapDrawable
import android.os.Looper
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.company.hr_mobile_app.config.ApiConfig
import com.company.hr_mobile_app.data.network.ApiClient
import com.company.hr_mobile_app.data.network.extractMapList
import com.company.hr_mobile_app.data.network.parseJsonDynamic
import com.company.hr_mobile_app.models.RegularizationRecord
import com.company.hr_mobile_app.service.LocationService
import com.company.hr_mobile_app.ui.theme.AppColors
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.osmdroid.tileprovider.MapTileProviderBasic
import org.osmdroid.tileprovider.tilesource.OnlineTileSourceBase
import org.osmdroid.util.BoundingBox
import org.osmdroid.util.GeoPoint
import org.osmdroid.util.MapTileIndex
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker
import org.osmdroid.views.overlay.Polyline
import org.osmdroid.views.overlay.TilesOverlay
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.math.abs

private fun arcGisTileSource(name: String, layerPath: String): OnlineTileSourceBase {
    return object : OnlineTileSourceBase(name, 0, 19, 256, ".png", arrayOf("https://server.arcgisonline.com/")) {
        override fun getTileURLString(pMapTileIndex: Long): String {
            val z = MapTileIndex.getZoom(pMapTileIndex)
            val y = MapTileIndex.getY(pMapTileIndex)
            val x = MapTileIndex.getX(pMapTileIndex)
            return "https://server.arcgisonline.com/ArcGIS/rest/services/$layerPath/MapServer/tile/$z/$y/$x"
        }
    }
}

private fun createPinDrawable(context: Context, label: String, fillColor: Int): BitmapDrawable {
    val density = context.resources.displayMetrics.density
    val sizePx = (28 * density).toInt().coerceAtLeast(48)
    val bmp = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bmp)
    val radius = sizePx / 2f
    val borderW = 2.5f * density

    val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = fillColor
        style = Paint.Style.FILL
    }
    val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.WHITE
        style = Paint.Style.STROKE
        strokeWidth = borderW
    }
    val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.WHITE
        textSize = 12f * density
        textAlign = Paint.Align.CENTER
        isFakeBoldText = true
    }

    canvas.drawCircle(radius, radius, radius - borderW / 2f, fillPaint)
    canvas.drawCircle(radius, radius, radius - borderW / 2f, strokePaint)
    val textY = radius - (textPaint.descent() + textPaint.ascent()) / 2f
    canvas.drawText(label, radius, textY, textPaint)
    return BitmapDrawable(context.resources, bmp)
}

private fun createLiveRiderDrawable(
    context: Context,
    vehicleType: String,
    employeeName: String,
): BitmapDrawable {
    val d = context.resources.displayMetrics.density
    val firstName = employeeName.trim().split(Regex("\\s+")).firstOrNull()?.take(12).orEmpty().ifEmpty { "Live" }

    val namePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.WHITE
        textSize = 10.5f * d
        isFakeBoldText = true
        textAlign = Paint.Align.CENTER
    }
    val pillW = (namePaint.measureText(firstName) + 16f * d).coerceAtLeast(44f * d)
    val pillH = 19f * d
    val haloRadius = 24f * d
    val badgeRadius = 18f * d
    val gap = 4f * d

    val widthPx = maxOf(pillW, haloRadius * 2f).toInt().coerceAtLeast(64)
    val heightPx = (pillH + gap + haloRadius * 2f).toInt().coerceAtLeast(80)
    val bmp = Bitmap.createBitmap(widthPx, heightPx, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bmp)
    val cx = widthPx / 2f

    // 1. Name Pill
    val pillRect = RectF(cx - pillW / 2f, 0f, cx + pillW / 2f, pillH)
    val pillBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF0F172A.toInt() }
    val pillBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0x66FFFFFF
        style = Paint.Style.STROKE
        strokeWidth = 1f * d
    }
    canvas.drawRoundRect(pillRect, pillH / 2f, pillH / 2f, pillBgPaint)
    canvas.drawRoundRect(pillRect, pillH / 2f, pillH / 2f, pillBorderPaint)
    val pillTextY = pillH / 2f - (namePaint.descent() + namePaint.ascent()) / 2f
    canvas.drawText(firstName, cx, pillTextY, namePaint)

    // 2. Pulsing Halo & White Circle Badge
    val cy = pillH + gap + haloRadius
    val haloPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x482563EB }
    canvas.drawCircle(cx, cy, haloRadius, haloPaint)

    val badgeBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.WHITE }
    val badgeBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFF2563EB.toInt()
        style = Paint.Style.STROKE
        strokeWidth = 2.5f * d
    }
    canvas.drawCircle(cx, cy, badgeRadius, badgeBg)
    canvas.drawCircle(cx, cy, badgeRadius, badgeBorder)

    // 3. Rider / Driver Doodle inside badge
    val vt = vehicleType.lowercase(Locale.US)
    val is2W = vt.contains("2w")
    val isEv = vt.startsWith("ev_")
    val s = badgeRadius / 18f

    val wheelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF1E293B.toInt() }
    val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF0284C7.toInt() }
    val darkPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFF0F172A.toInt()
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }

    if (is2W) {
        // Wheels
        canvas.drawCircle(cx - 7.5f * s, cy + 7.5f * s, 3.2f * s, wheelPaint)
        canvas.drawCircle(cx + 7.5f * s, cy + 7.5f * s, 3.2f * s, wheelPaint)
        // Scooter frame & handlebar
        val framePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF0284C7.toInt()
            style = Paint.Style.STROKE
            strokeWidth = 2.4f * s
            strokeCap = Paint.Cap.ROUND
        }
        val frame = Path().apply {
            moveTo(cx - 7.5f * s, cy + 7.5f * s)
            lineTo(cx - 2f * s, cy + 2f * s)
            lineTo(cx + 5f * s, cy + 2f * s)
            lineTo(cx + 7.5f * s, cy + 7.5f * s)
            moveTo(cx + 3f * s, cy - 3f * s)
            lineTo(cx + 6.5f * s, cy + 2f * s)
        }
        canvas.drawPath(frame, framePaint)
        // Rider torso + arms
        val riderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF1E293B.toInt()
            style = Paint.Style.STROKE
            strokeWidth = 2.5f * s
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        val rider = Path().apply {
            moveTo(cx - 2f * s, cy - 4.5f * s)
            lineTo(cx - 3.5f * s, cy + 1.5f * s)
            lineTo(cx + 1f * s, cy + 1.5f * s)
            moveTo(cx - 2f * s, cy - 3.5f * s)
            lineTo(cx + 3.5f * s, cy - 2f * s)
        }
        canvas.drawPath(rider, riderPaint)
        // Head & orange helmet
        canvas.drawCircle(cx - 1.5f * s, cy - 8f * s, 2.9f * s, darkPaint)
        val helmetPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFF97316.toInt() }
        canvas.drawArc(
            RectF(cx - 4.6f * s, cy - 11.2f * s, cx + 1.6f * s, cy - 5.2f * s),
            180f,
            180f,
            true,
            helmetPaint,
        )
    } else {
        // Car body
        val carPath = Path().apply {
            moveTo(cx - 11f * s, cy + 2f * s)
            lineTo(cx - 8f * s, cy - 5f * s)
            lineTo(cx + 4f * s, cy - 5f * s)
            lineTo(cx + 8f * s, cy - 1f * s)
            lineTo(cx + 11.5f * s, cy + 1f * s)
            lineTo(cx + 11.5f * s, cy + 5.5f * s)
            lineTo(cx - 11.5f * s, cy + 5.5f * s)
            close()
        }
        canvas.drawPath(carPath, bodyPaint)
        // Cabin window
        val winPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFBAE6FD.toInt() }
        val winPath = Path().apply {
            moveTo(cx - 6.5f * s, cy - 0.5f * s)
            lineTo(cx - 5f * s, cy - 3.8f * s)
            lineTo(cx + 3f * s, cy - 3.8f * s)
            lineTo(cx + 5.5f * s, cy - 0.5f * s)
            close()
        }
        canvas.drawPath(winPath, winPaint)
        // Driver silhouette inside window
        canvas.drawCircle(cx - 1.5f * s, cy - 2.3f * s, 1.5f * s, darkPaint)
        // Wheels
        canvas.drawCircle(cx - 6f * s, cy + 6.5f * s, 2.9f * s, wheelPaint)
        canvas.drawCircle(cx + 6f * s, cy + 6.5f * s, 2.9f * s, wheelPaint)
    }

    if (isEv) {
        val evBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF16A34A.toInt() }
        val evX = cx + badgeRadius * 0.72f
        val evY = cy + badgeRadius * 0.72f
        canvas.drawCircle(evX, evY, 5.5f * d, evBg)
        val evStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.WHITE
            style = Paint.Style.STROKE
            strokeWidth = 1.2f * d
        }
        canvas.drawCircle(evX, evY, 5.5f * d, evStroke)
    }

    return BitmapDrawable(context.resources, bmp)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun JourneyMapSheet(
    record: RegularizationRecord,
    onDismiss: () -> Unit,
    api: ApiClient? = null,
    isManagerView: Boolean = false,
    isOwnTrip: Boolean = false,
) {
    val context = LocalContext.current
    val screenHeight = LocalConfiguration.current.screenHeightDp.dp

    var activeRecord by remember(record) { mutableStateOf(record) }
    var livePoint by remember(record.id) { mutableStateOf<GeoPoint?>(null) }
    val targetLivePoint = if (activeRecord.isInProgressJourney) {
        livePoint ?: activeRecord.journeyBreadcrumbs.lastOrNull()?.let { GeoPoint(it.lat, it.lng) }
    } else null
    var animatedLivePoint by remember(record.id) { mutableStateOf(targetLivePoint) }

    LaunchedEffect(targetLivePoint) {
        val target = targetLivePoint ?: run {
            animatedLivePoint = null
            return@LaunchedEffect
        }
        val start = animatedLivePoint ?: run {
            animatedLivePoint = target
            return@LaunchedEffect
        }
        if (start.latitude == target.latitude && start.longitude == target.longitude) return@LaunchedEffect
        val steps = 16
        for (step in 1..steps) {
            val t = step / steps.toFloat()
            val ease = 1f - (1f - t) * (1f - t) * (1f - t)
            animatedLivePoint = GeoPoint(
                start.latitude + (target.latitude - start.latitude) * ease,
                start.longitude + (target.longitude - start.longitude) * ease,
            )
            delay(45L)
        }
    }

    val waypoints = remember(activeRecord, livePoint) {
        val base = if (activeRecord.journeyBreadcrumbs.size >= 2) {
            activeRecord.journeyBreadcrumbs.map { GeoPoint(it.lat, it.lng) }
        } else {
            buildList {
                if (activeRecord.startLat != null && activeRecord.startLng != null) {
                    add(GeoPoint(activeRecord.startLat!!, activeRecord.startLng!!))
                }
                activeRecord.journeyBreadcrumbs.forEach { add(GeoPoint(it.lat, it.lng)) }
                if (activeRecord.endLat != null && activeRecord.endLng != null) {
                    add(GeoPoint(activeRecord.endLat!!, activeRecord.endLng!!))
                }
            }
        }
        val lp = livePoint
        if (activeRecord.isInProgressJourney && lp != null && (base.isEmpty() || base.last() != lp)) {
            base + lp
        } else {
            base
        }
    }

    var routePoints by remember(waypoints) { mutableStateOf(waypoints) }
    var mapViewRef by remember { mutableStateOf<MapView?>(null) }

    // Live GPS dot on own device while journey is In Progress
    @SuppressLint("MissingPermission")
    DisposableEffect(activeRecord.id, activeRecord.isInProgressJourney, isOwnTrip) {
        if (!activeRecord.isInProgressJourney || !isOwnTrip || !LocationService.hasLocationPermission(context)) {
            onDispose { }
        } else {
            val client = LocationServices.getFusedLocationProviderClient(context)
            val req = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 4_000L)
                .setMinUpdateDistanceMeters(5f)
                .setMinUpdateIntervalMillis(3_000L)
                .build()
            val callback = object : LocationCallback() {
                override fun onLocationResult(res: LocationResult) {
                    val loc = res.lastLocation ?: return
                    val pt = GeoPoint(loc.latitude, loc.longitude)
                    livePoint = pt
                }
            }
            try {
                client.requestLocationUpdates(req, callback, Looper.getMainLooper())
            } catch (_: Exception) {
            }
            onDispose {
                client.removeLocationUpdates(callback)
            }
        }
    }

    // Auto-poll backend every 15s while journey is In Progress (for HR/Admin & route updates)
    LaunchedEffect(activeRecord.id, activeRecord.isInProgressJourney, api, isManagerView) {
        if (!activeRecord.isInProgressJourney || api == null) return@LaunchedEffect
        while (isActive && activeRecord.isInProgressJourney) {
            delay(15_000L)
            try {
                val endpoint = if (isManagerView) ApiConfig.REGULARIZATIONS else ApiConfig.MY_REGULARIZATIONS
                val res = api.get(endpoint)
                val rows = extractMapList(res, listOf("data", "requests", "regularizations", "rows"))
                val matched = rows.map { RegularizationRecord.fromMap(it) }
                    .firstOrNull { it.id?.toString() == activeRecord.id?.toString() }
                if (matched != null) {
                    activeRecord = matched
                    if (!isOwnTrip) {
                        matched.journeyBreadcrumbs.lastOrNull()?.let { last ->
                            livePoint = GeoPoint(last.lat, last.lng)
                        }
                    }
                }
            } catch (_: Exception) {
            }
        }
    }

    LaunchedEffect(waypoints) {
        if (waypoints.size < 2) return@LaunchedEffect
        val loaded = withContext(Dispatchers.IO) {
            try {
                val client = OkHttpClient.Builder()
                    .connectTimeout(6, TimeUnit.SECONDS)
                    .readTimeout(6, TimeUnit.SECONDS)
                    .build()
                val coords = waypoints.joinToString(";") { "${it.longitude},${it.latitude}" }
                val url = "https://router.project-osrm.org/route/v1/driving/$coords?overview=full&geometries=geojson"
                val req = Request.Builder().url(url).build()
                client.newCall(req).execute().use { resp ->
                    if (resp.isSuccessful) {
                        val map = parseJsonDynamic(resp.body?.string().orEmpty()) as? Map<*, *>
                        val routes = map?.get("routes") as? List<*>
                        val first = routes?.firstOrNull() as? Map<*, *>
                        val geom = first?.get("geometry") as? Map<*, *>
                        val rawCoords = geom?.get("coordinates") as? List<*>
                        if (rawCoords != null && rawCoords.size >= 2) {
                            rawCoords.mapNotNull { c ->
                                val pair = c as? List<*> ?: return@mapNotNull null
                                val lng = (pair.getOrNull(0) as? Number)?.toDouble() ?: return@mapNotNull null
                                val lat = (pair.getOrNull(1) as? Number)?.toDouble() ?: return@mapNotNull null
                                GeoPoint(lat, lng)
                            }
                        } else null
                    } else null
                }
            } catch (_: Exception) {
                null
            }
        }
        if (loaded != null && loaded.size >= 2) {
            routePoints = loaded
            mapViewRef?.let { mv ->
                val north = loaded.maxOf { it.latitude }
                val south = loaded.minOf { it.latitude }
                val east = loaded.maxOf { it.longitude }
                val west = loaded.minOf { it.longitude }
                if (abs(north - south) > 0.0002 || abs(east - west) > 0.0002) {
                    mv.post {
                        mv.zoomToBoundingBox(BoundingBox(north, east, south, west), true, 80)
                    }
                }
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            mapViewRef?.onDetach()
            mapViewRef = null
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = Color.White,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(top = 10.dp)
                    .size(40.dp, 4.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(Color(0xFFCBD5E1)),
            )
        },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .height(screenHeight * 0.85f)
                .navigationBarsPadding(),
        ) {
            // Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 10.dp, top = 2.dp, end = 14.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close")
                }
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Route Map", fontSize = 16.sp, fontWeight = FontWeight.ExtraBold, color = AppColors.TextPrimary)
                        if (activeRecord.isInProgressJourney) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = Color(0xFFDBEAFE),
                                border = BorderStroke(1.dp, Color(0xFF93C5FD)),
                            ) {
                                Text(
                                    text = "● LIVE",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color(0xFF1D4ED8),
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                )
                            }
                        }
                    }
                    Text(
                        text = "${activeRecord.startDestination.ifEmpty { "Start" }} → ${activeRecord.finalDestination.ifEmpty { "Destination" }}",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        fontSize = 11.5.sp,
                        color = AppColors.TextSecondary,
                    )
                }
                if (activeRecord.distanceKm != null) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color(0xFFF0FDFA),
                        border = BorderStroke(1.dp, Color(0xFF99F6E4)),
                    ) {
                        Text(
                            text = if (activeRecord.reimbursementAmount != null) {
                                String.format(Locale.US, "%.2f km • ₹%.2f", activeRecord.distanceKm, activeRecord.reimbursementAmount)
                            } else {
                                String.format(Locale.US, "%.2f km", activeRecord.distanceKm)
                            },
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color(0xFF0F766E),
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        )
                    }
                }
            }

            // Map Box
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp)
                    .clip(RoundedCornerShape(16.dp)),
            ) {
                val center = waypoints.firstOrNull() ?: GeoPoint(22.3072, 73.1812)
                AndroidView(
                    factory = { ctx ->
                        MapView(ctx).apply {
                            setMultiTouchControls(true)
                            setTileSource(arcGisTileSource("ArcGISImagery", "World_Imagery"))

                            val transProvider = MapTileProviderBasic(ctx, arcGisTileSource("ArcGISTransport", "Reference/World_Transportation"))
                            val transOverlay = TilesOverlay(transProvider, ctx).apply {
                                loadingBackgroundColor = android.graphics.Color.TRANSPARENT
                            }
                            overlays.add(transOverlay)

                            val labelsProvider = MapTileProviderBasic(ctx, arcGisTileSource("ArcGISBoundaries", "Reference/World_Boundaries_and_Places"))
                            val labelsOverlay = TilesOverlay(labelsProvider, ctx).apply {
                                loadingBackgroundColor = android.graphics.Color.TRANSPARENT
                            }
                            overlays.add(labelsOverlay)

                            controller.setZoom(15.0)
                            controller.setCenter(center)
                            mapViewRef = this
                        }
                    },
                    update = { mv ->
                        mv.overlays.removeAll { it is Polyline || it is Marker }
                        if (routePoints.size >= 2) {
                            val line = Polyline(mv).apply {
                                setPoints(routePoints)
                                outlinePaint.color = Color(0xFF0EA5E9).toArgb()
                                outlinePaint.strokeWidth = 10f
                            }
                            mv.overlays.add(line)
                        }
                        if (activeRecord.startLat != null && activeRecord.startLng != null) {
                            mv.overlays.add(
                                Marker(mv).apply {
                                    position = GeoPoint(activeRecord.startLat!!, activeRecord.startLng!!)
                                    setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
                                    icon = createPinDrawable(context, "S", Color(0xFF16A34A).toArgb())
                                    title = "Start"
                                },
                            )
                        }
                        if (activeRecord.endLat != null && activeRecord.endLng != null) {
                            mv.overlays.add(
                                Marker(mv).apply {
                                    position = GeoPoint(activeRecord.endLat!!, activeRecord.endLng!!)
                                    setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
                                    icon = createPinDrawable(context, "E", Color(0xFFE11D48).toArgb())
                                    title = "End"
                                },
                            )
                        }
                        val currentLive = animatedLivePoint
                        if (currentLive != null && activeRecord.isInProgressJourney) {
                            mv.overlays.add(
                                Marker(mv).apply {
                                    position = currentLive
                                    setAnchor(Marker.ANCHOR_CENTER, 0.7f)
                                    icon = createLiveRiderDrawable(
                                        context,
                                        activeRecord.vehicleType,
                                        activeRecord.employeeName,
                                    )
                                    title = "${activeRecord.employeeName} (Live)"
                                },
                            )
                        }
                        mv.invalidate()
                    },
                    modifier = Modifier.fillMaxSize(),
                )

                // Zoom +/- Controls
                Column(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Surface(
                        onClick = { mapViewRef?.controller?.zoomIn() },
                        shape = RoundedCornerShape(8.dp),
                        color = Color.White,
                        shadowElevation = 2.dp,
                    ) {
                        Box(Modifier.padding(6.dp)) {
                            Icon(Icons.Rounded.Add, contentDescription = "Zoom In", modifier = Modifier.size(18.dp))
                        }
                    }
                    Surface(
                        onClick = { mapViewRef?.controller?.zoomOut() },
                        shape = RoundedCornerShape(8.dp),
                        color = Color.White,
                        shadowElevation = 2.dp,
                    ) {
                        Box(Modifier.padding(6.dp)) {
                            Icon(Icons.Rounded.Remove, contentDescription = "Zoom Out", modifier = Modifier.size(18.dp))
                        }
                    }
                }

                // Legend Pill
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(10.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color.Black.copy(alpha = 0.72f))
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(Modifier.size(9.dp).clip(CircleShape).background(Color(0xFF22C55E)))
                    Spacer(Modifier.width(5.dp))
                    Text("Start", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.width(10.dp))
                    Box(Modifier.size(9.dp).clip(CircleShape).background(Color(0xFFF43F5E)))
                    Spacer(Modifier.width(5.dp))
                    Text("End", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    if (activeRecord.isInProgressJourney) {
                        Spacer(Modifier.width(10.dp))
                        Box(Modifier.size(9.dp).clip(CircleShape).background(Color(0xFF3B82F6)))
                        Spacer(Modifier.width(5.dp))
                        Text("Live", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }

            // Start & End Address Cards
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 14.dp, top = 10.dp, end = 14.dp, bottom = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Surface(
                    onClick = {
                        if (record.startLat != null && record.startLng != null) {
                            mapViewRef?.controller?.animateTo(GeoPoint(record.startLat, record.startLng), 17.0, 650L)
                        }
                    },
                    shape = RoundedCornerShape(12.dp),
                    color = Color(0xFFF0FDF4),
                    border = BorderStroke(1.dp, Color(0xFFBBF7D0)),
                    modifier = Modifier.weight(1f),
                ) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Text("START", fontSize = 10.sp, fontWeight = FontWeight.ExtraBold, color = Color(0xFF15803D))
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = record.startAddress.ifEmpty { record.startDestination.ifEmpty { "—" } },
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = AppColors.TextPrimary,
                        )
                    }
                }
                Surface(
                    onClick = {
                        if (record.endLat != null && record.endLng != null) {
                            mapViewRef?.controller?.animateTo(GeoPoint(record.endLat, record.endLng), 17.0, 650L)
                        }
                    },
                    shape = RoundedCornerShape(12.dp),
                    color = Color(0xFFFFF1F2),
                    border = BorderStroke(1.dp, Color(0xFFFECDD3)),
                    modifier = Modifier.weight(1f),
                ) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Text("END", fontSize = 10.sp, fontWeight = FontWeight.ExtraBold, color = Color(0xFFBE123C))
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = record.endAddress.ifEmpty { record.finalDestination.ifEmpty { "—" } },
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = AppColors.TextPrimary,
                        )
                    }
                }
            }
        }
    }
}
