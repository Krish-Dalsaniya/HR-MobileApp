package com.company.hr_mobile_app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Cancel
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.rounded.AccessTime
import androidx.compose.material.icons.rounded.AccessTimeFilled
import androidx.compose.material.icons.rounded.BeachAccess
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.EventAvailable
import androidx.compose.material.icons.rounded.EventNote
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.NorthEast
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.SouthWest
import androidx.compose.material.icons.rounded.Timelapse
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.company.hr_mobile_app.auth.AuthUiState
import com.company.hr_mobile_app.config.ApiConfig
import com.company.hr_mobile_app.data.network.ApiClient
import com.company.hr_mobile_app.data.network.asStringOrEmpty
import com.company.hr_mobile_app.data.network.extractMapList
import com.company.hr_mobile_app.ui.theme.AppColors
import com.company.hr_mobile_app.utils.DateFormatCompat
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

private data class DashboardStats(
    val present: Int,
    val late: Int,
    val halfDay: Int,
    val onLeave: Int,
    val absent: Int,
    val total: Int,
    val activePresent: Int,
    val rate: Int,
    val pendingLeaves: List<Map<String, Any?>>,
    val pendingRegs: List<Map<String, Any?>>,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen(
    api: ApiClient,
    auth: AuthUiState,
    onAlertCountChanged: (Int) -> Unit,
    onOpenLeaves: () -> Unit,
    onOpenAttendance: () -> Unit,
    onOpenRegularizations: () -> Unit,
    onOpenHolidays: () -> Unit,
) {
    var isLoading by remember { mutableStateOf(true) }
    var isRefreshing by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    var todayRecords by remember { mutableStateOf<List<Map<String, Any?>>>(emptyList()) }
    var livePunches by remember { mutableStateOf<List<Map<String, Any?>>>(emptyList()) }
    var leaveRequests by remember { mutableStateOf<List<Map<String, Any?>>>(emptyList()) }
    var regularizations by remember { mutableStateOf<List<Map<String, Any?>>>(emptyList()) }
    var holidays by remember { mutableStateOf<List<Map<String, Any?>>>(emptyList()) }
    var showAllHolidaysSheet by remember { mutableStateOf(false) }

    val scope = rememberCoroutineScope()

    suspend fun loadDashboard(refresh: Boolean = false) {
        if (!refresh) isLoading = true else isRefreshing = true
        error = null

        val now = Date()
        val todayStr = DateFormatCompat.formatDateIso(now)
        val sevenDaysAgoCal = Calendar.getInstance().apply {
            time = now
            add(Calendar.DAY_OF_MONTH, -6)
        }
        val sevenDaysAgoStr = DateFormatCompat.formatDateIso(sevenDaysAgoCal.time)
        val isManager = auth.isHrOrAdmin

        try {
            coroutineScope {
                val attDeferred = async {
                    runCatching {
                        api.get(
                            if (isManager) ApiConfig.TEAM_OFFICE_MONTHLY_ATTENDANCE else ApiConfig.MY_TEAM_OFFICE_MONTHLY_ATTENDANCE,
                            queryParams = mapOf(
                                "start_date" to sevenDaysAgoStr,
                                "end_date" to todayStr,
                                "include_absent" to "true",
                            ),
                        )
                    }.getOrDefault(emptyList<Any>())
                }
                val punchDeferred = async {
                    if (isManager) {
                        runCatching { api.get(ApiConfig.TEAM_OFFICE_LIVE_PUNCHES) }.getOrDefault(emptyList<Any>())
                    } else {
                        emptyList<Any>()
                    }
                }
                val leavesDeferred = async {
                    runCatching {
                        api.get(if (isManager) ApiConfig.ALL_LEAVE_REQUESTS else ApiConfig.MY_LEAVE_HISTORY)
                    }.getOrDefault(emptyList<Any>())
                }
                val regDeferred = async {
                    runCatching {
                        api.get(if (isManager) ApiConfig.REGULARIZATIONS else ApiConfig.MY_REGULARIZATIONS)
                    }.getOrDefault(emptyList<Any>())
                }
                val holDeferred = async {
                    runCatching { api.get(ApiConfig.HOLIDAYS) }.getOrDefault(emptyList<Any>())
                }

                val attList = extractMapList(attDeferred.await(), listOf("data", "records", "requests", "rows"))
                val punchList = extractMapList(punchDeferred.await(), listOf("data", "records", "requests", "rows"))
                val leaveList = extractMapList(leavesDeferred.await(), listOf("data", "records", "requests", "rows"))
                    .filter { it["leave_type"].asStringOrEmpty() != "Waiver" }
                val regList = extractMapList(regDeferred.await(), listOf("data", "records", "requests", "rows"))
                val holList = extractMapList(holDeferred.await(), listOf("data", "records", "requests", "rows"))

                val todayRows = attList.filter { r ->
                    val d = DateFormatCompat.normalizeIsoDate(r["date_str"] ?: r["att_date"] ?: r["date"])
                    d == todayStr
                }

                val pendingLeavesCount = leaveList.count { it["status"].asStringOrEmpty().lowercase(Locale.US) == "pending" }
                val pendingRegsCount = regList.count { it["status"].asStringOrEmpty().lowercase(Locale.US) == "pending" }
                onAlertCountChanged(pendingLeavesCount + pendingRegsCount)

                todayRecords = todayRows
                livePunches = punchList
                leaveRequests = leaveList
                regularizations = regList
                holidays = holList
            }
        } catch (e: Exception) {
            error = e.message ?: e.toString()
        } finally {
            isLoading = false
            isRefreshing = false
        }
    }

    LaunchedEffect(auth.isHrOrAdmin) { loadDashboard() }

    val stats = remember(todayRecords, leaveRequests, regularizations) {
        var present = 0
        var late = 0
        var halfDay = 0
        var onLeave = 0
        var absent = 0
        for (r in todayRecords) {
            val s = r["status"].asStringOrEmpty().lowercase(Locale.US)
            when {
                s == "present" -> present++
                s.contains("late") -> late++
                s.contains("half") -> halfDay++
                s.contains("leave") -> onLeave++
                s == "absent" -> absent++
            }
        }
        val total = todayRecords.size
        val activePresent = present + late + halfDay
        val rate = if (total > 0) ((activePresent.toDouble() / total) * 100.0).roundToInt() else 0
        val pendingLeaves = leaveRequests.filter { it["status"].asStringOrEmpty().lowercase(Locale.US) == "pending" }
        val pendingRegs = regularizations.filter { it["status"].asStringOrEmpty().lowercase(Locale.US) == "pending" }
        DashboardStats(
            present = present,
            late = late,
            halfDay = halfDay,
            onLeave = onLeave,
            absent = absent,
            total = total,
            activePresent = activePresent,
            rate = rate,
            pendingLeaves = pendingLeaves,
            pendingRegs = pendingRegs,
        )
    }

    val todayIso = DateFormatCompat.formatDateIso(Date())
    val upcomingHolidays = remember(holidays, todayIso) {
        holidays.filter { h ->
            DateFormatCompat.normalizeIsoDate(h["holiday_date"] ?: h["date"]) >= todayIso
        }.sortedBy { h ->
            DateFormatCompat.normalizeIsoDate(h["holiday_date"] ?: h["date"])
        }
    }

    PullToRefreshBox(
        isRefreshing = isRefreshing,
        onRefresh = { scope.launch { loadDashboard(refresh = true) } },
        modifier = Modifier
            .fillMaxSize()
            .background(AppColors.SurfaceBg),
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, top = 12.dp, end = 16.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item {
                MobileHeroCard(
                    auth = auth,
                    stats = stats,
                    todayMyLog = todayRecords.firstOrNull(),
                    onOpenAttendance = onOpenAttendance,
                    onOpenLeaves = onOpenLeaves,
                )
            }

            item {
                QuickActionsStrip(
                    auth = auth,
                    pendingCount = stats.pendingLeaves.size,
                    onOpenAttendance = onOpenAttendance,
                    onOpenLeaves = onOpenLeaves,
                    onRefresh = { scope.launch { loadDashboard() } },
                )
            }

            when {
                isLoading -> item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 48.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator()
                    }
                }
                error != null -> item {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = Color.White,
                        border = BorderStroke(0.8.dp, AppColors.BorderColor),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Icon(Icons.Rounded.ErrorOutline, contentDescription = null, tint = Color(0xFFDC2626), modifier = Modifier.size(34.dp))
                            Spacer(Modifier.height(8.dp))
                            Text("Could not load dashboard: $error", textAlign = TextAlign.Center)
                            Spacer(Modifier.height(12.dp))
                            Button(
                                onClick = { scope.launch { loadDashboard() } },
                                colors = ButtonDefaults.buttonColors(containerColor = AppColors.PrimaryColor),
                                shape = RoundedCornerShape(12.dp),
                            ) {
                                Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Retry")
                            }
                        }
                    }
                }
                else -> {
                    if (auth.isHrOrAdmin) {
                        item {
                            MobileStatsStrip(stats = stats, onOpenAttendance = onOpenAttendance)
                        }
                    }
                    if (stats.pendingLeaves.isNotEmpty() || !auth.isHrOrAdmin) {
                        item {
                            LeaveAlertsCard(
                                pendingLeaves = stats.pendingLeaves,
                                isManager = auth.isHrOrAdmin,
                                onClick = onOpenLeaves,
                            )
                        }
                    }
                    if (auth.isHrOrAdmin) {
                        item {
                            LivePunchFeedCard(livePunches = livePunches)
                        }
                    }
                    item {
                        RecentLeavesCard(
                            leaveRequests = leaveRequests,
                            isManager = auth.isHrOrAdmin,
                            onClick = onOpenLeaves,
                        )
                    }
                    item {
                        UpcomingHolidaysStrip(
                            holidays = upcomingHolidays,
                            onViewAll = {
                                onOpenHolidays()
                            },
                        )
                    }
                    if (stats.pendingRegs.isNotEmpty()) {
                        item {
                            RegularizationAlertsCard(
                                pendingRegs = stats.pendingRegs,
                                onClick = onOpenRegularizations,
                            )
                        }
                    }
                }
            }
        }
    }

    if (showAllHolidaysSheet) {
        AllHolidaysSheet(
            holidays = upcomingHolidays,
            onDismiss = { showAllHolidaysSheet = false },
        )
    }
}

@Composable
private fun MobileHeroCard(
    auth: AuthUiState,
    stats: DashboardStats,
    todayMyLog: Map<String, Any?>?,
    onOpenAttendance: () -> Unit,
    onOpenLeaves: () -> Unit,
) {
    val todayLabel = DateFormatCompat.formatDate(Date(), "EEE, dd MMM yyyy")
    val myStatus = todayMyLog?.get("status").asStringOrEmpty().ifEmpty { "No Punch" }
    val myClockIn = formatDashboardPunchTime(todayMyLog?.get("in_time") ?: todayMyLog?.get("clock_in"))

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(8.dp, RoundedCornerShape(22.dp), ambientColor = Color(0xFF1E3A8A).copy(alpha = 0.22f))
            .clip(RoundedCornerShape(22.dp))
            .background(
                Brush.linearGradient(
                    colors = listOf(Color(0xFF0F172A), Color(0xFF1E3A8A)),
                ),
            )
            .padding(18.dp),
    ) {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(52.dp)
                        .clip(CircleShape)
                        .border(1.5.dp, Color.White.copy(alpha = 0.4f), CircleShape)
                        .padding(2.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center,
                ) {
                    if (!auth.imageUrl.isNullOrEmpty()) {
                        AsyncImage(
                            model = auth.imageUrl,
                            contentDescription = auth.userName,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize().clip(CircleShape),
                        )
                    } else {
                        Text(
                            text = dashInitials(auth.userName),
                            fontSize = 17.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White,
                        )
                    }
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Hi, ${auth.userName}",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        fontSize = 18.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.White,
                        letterSpacing = (-0.3).sp,
                    )
                    Spacer(Modifier.height(3.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(Color.White.copy(alpha = 0.16f))
                                .padding(horizontal = 8.dp, vertical = 2.dp),
                        ) {
                            Text(
                                text = auth.userRole.uppercase(Locale.US),
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White,
                                letterSpacing = 0.5.sp,
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = todayLabel,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            fontSize = 11.5.sp,
                            color = Color.White.copy(alpha = 0.78f),
                        )
                    }
                }
            }

            Spacer(Modifier.height(16.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color.White.copy(alpha = 0.12f))
                    .padding(horizontal = 12.dp, vertical = 11.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (auth.isHrOrAdmin) {
                    HeroStat("Total Staff", "${stats.total}", onOpenAttendance, Modifier.weight(1f))
                    HeroStatDivider()
                    HeroStat("Clocked In", "${stats.activePresent}", onOpenAttendance, Modifier.weight(1f))
                    HeroStatDivider()
                    HeroStat("Rate", "${stats.rate}%", onOpenAttendance, Modifier.weight(1f))
                    HeroStatDivider()
                    HeroStat("Pending", "${stats.pendingLeaves.size}", onOpenLeaves, Modifier.weight(1f))
                } else {
                    HeroStat("Today", myStatus, onOpenAttendance, Modifier.weight(1f))
                    HeroStatDivider()
                    HeroStat("Clock In", myClockIn, onOpenAttendance, Modifier.weight(1f))
                    HeroStatDivider()
                    HeroStat("Pending Leaves", "${stats.pendingLeaves.size}", onOpenLeaves, Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun HeroStat(
    label: String,
    value: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = value,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            fontSize = 16.sp,
            fontWeight = FontWeight.ExtraBold,
            color = Color.White,
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = label,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            fontSize = 10.5.sp,
            fontWeight = FontWeight.Medium,
            color = Color.White.copy(alpha = 0.72f),
        )
    }
}

@Composable
private fun HeroStatDivider() {
    VerticalDivider(
        modifier = Modifier.height(26.dp),
        thickness = 1.dp,
        color = Color.White.copy(alpha = 0.16f),
    )
}

@Composable
private fun QuickActionsStrip(
    auth: AuthUiState,
    pendingCount: Int,
    onOpenAttendance: () -> Unit,
    onOpenLeaves: () -> Unit,
    onRefresh: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        QuickActionPill(
            icon = Icons.Rounded.AccessTimeFilled,
            label = if (auth.isHrOrAdmin) "Attendance" else "My Punches",
            color = Color(0xFF059669),
            bg = Color(0xFFECFDF5),
            onClick = onOpenAttendance,
            modifier = Modifier.weight(1f),
        )
        Spacer(Modifier.width(8.dp))
        QuickActionPill(
            icon = Icons.Rounded.EventAvailable,
            label = if (pendingCount > 0) "Leaves ($pendingCount)" else "Leaves",
            color = Color(0xFFE11D48),
            bg = Color(0xFFFFF1F2),
            onClick = onOpenLeaves,
            modifier = Modifier.weight(1f),
        )
        Spacer(Modifier.width(8.dp))
        Surface(
            onClick = onRefresh,
            shape = CircleShape,
            color = Color.White,
            border = BorderStroke(1.dp, AppColors.BorderColor),
            modifier = Modifier.size(44.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    Icons.Rounded.Refresh,
                    contentDescription = "Refresh",
                    tint = AppColors.TextPrimary,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}

@Composable
private fun QuickActionPill(
    icon: ImageVector,
    label: String,
    color: Color,
    bg: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(24.dp),
        color = Color.White,
        border = BorderStroke(1.dp, AppColors.BorderColor),
        modifier = modifier,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(bg)
                    .padding(5.dp),
            ) {
                Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(15.dp))
            }
            Spacer(Modifier.width(8.dp))
            Text(
                text = label,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                color = AppColors.TextPrimary,
            )
        }
    }
}

private data class StatTileSpec(
    val label: String,
    val count: Int,
    val icon: ImageVector,
    val fg: Color,
    val bg: Color,
)

@Composable
private fun MobileStatsStrip(
    stats: DashboardStats,
    onOpenAttendance: () -> Unit,
) {
    val items = listOf(
        StatTileSpec("Present", stats.present, Icons.Outlined.CheckCircle, Color(0xFF059669), Color(0xFFECFDF5)),
        StatTileSpec("Late", stats.late, Icons.Rounded.Schedule, Color(0xFFD97706), Color(0xFFFEF3C7)),
        StatTileSpec("Half Day", stats.halfDay, Icons.Rounded.Timelapse, Color(0xFF7C3AED), Color(0xFFEDE9FE)),
        StatTileSpec("On Leave", stats.onLeave, Icons.Rounded.BeachAccess, Color(0xFF2563EB), Color(0xFFDBEAFE)),
        StatTileSpec("Absent", stats.absent, Icons.Outlined.Cancel, Color(0xFFE11D48), Color(0xFFFFE4E6)),
    )

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            StatTile(items[0], onOpenAttendance, Modifier.weight(1f))
            StatTile(items[1], onOpenAttendance, Modifier.weight(1f))
            StatTile(items[2], onOpenAttendance, Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            StatTile(items[3], onOpenAttendance, Modifier.weight(1f))
            StatTile(items[4], onOpenAttendance, Modifier.weight(1f))
        }
    }
}

@Composable
private fun StatTile(
    spec: StatTileSpec,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = Color.White,
        border = BorderStroke(1.dp, AppColors.BorderColor),
        modifier = modifier,
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 11.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(spec.bg)
                        .padding(5.dp),
                ) {
                    Icon(spec.icon, contentDescription = null, tint = spec.fg, modifier = Modifier.size(15.dp))
                }
                Spacer(Modifier.weight(1f))
                Text(
                    text = "${spec.count}",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = AppColors.TextPrimary,
                )
            }
            Spacer(Modifier.height(6.dp))
            Text(
                text = spec.label,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                color = AppColors.TextSecondary,
            )
        }
    }
}

@Composable
private fun LeaveAlertsCard(
    pendingLeaves: List<Map<String, Any?>>,
    isManager: Boolean,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = Color(0xFFFFF1F2),
        border = BorderStroke(1.dp, Color(0xFFFECDD3)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0xFFFFE4E6))
                        .padding(7.dp),
                ) {
                    Icon(Icons.Rounded.EventNote, contentDescription = null, tint = Color(0xFFE11D48), modifier = Modifier.size(18.dp))
                }
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isManager) "New Leave Alerts" else "Pending Leave Requests",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = AppColors.TextPrimary,
                    )
                    Text("Awaiting approval", fontSize = 11.sp, color = AppColors.TextSecondary)
                }
                PillBadge("${pendingLeaves.size} pending", Color(0xFFFFE4E6), Color(0xFFBE123C))
            }
            Spacer(Modifier.height(10.dp))
            if (pendingLeaves.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color.White.copy(alpha = 0.7f))
                        .padding(vertical = 16.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text("No pending leave requests", fontSize = 12.sp, color = AppColors.TextSecondary)
                }
            } else {
                pendingLeaves.take(3).forEachIndexed { idx, l ->
                    val name = l["employee_name"].asStringOrEmpty().ifEmpty { "Employee" }
                    val leaveType = l["leave_type"].asStringOrEmpty().ifEmpty { "Leave" }
                    val startIso = DateFormatCompat.normalizeIsoDate(l["start_date"])
                    val dateLabel = DateFormatCompat.parseIsoDate(startIso)?.let {
                        DateFormatCompat.formatDate(it, "d MMM")
                    } ?: ""
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color.White,
                        border = BorderStroke(1.dp, AppColors.BorderColor),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = if (idx < minOf(2, pendingLeaves.lastIndex)) 8.dp else 0.dp),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFFFFE4E6)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(dashInitials(name), fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, color = Color(0xFFE11D48))
                            }
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(name, maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = AppColors.TextPrimary)
                                Text(
                                    text = if (dateLabel.isNotEmpty()) "$leaveType • $dateLabel" else leaveType,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    fontSize = 11.sp,
                                    color = AppColors.TextSecondary,
                                )
                            }
                            PillBadge("Pending", Color(0xFFFEF3C7), Color(0xFFB45309))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LivePunchFeedCard(livePunches: List<Map<String, Any?>>) {
    val punches = livePunches.take(5)
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = Color(0xFFF0FDF4),
        border = BorderStroke(1.dp, Color(0xFFBBF7D0)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0xFFDCFCE7))
                        .padding(7.dp),
                ) {
                    Icon(Icons.Rounded.AccessTime, contentDescription = null, tint = Color(0xFF059669), modifier = Modifier.size(18.dp))
                }
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text("Live Punch Feed", fontSize = 14.sp, fontWeight = FontWeight.ExtraBold, color = AppColors.TextPrimary)
                    Text("Latest punch-in & punch-out", fontSize = 11.sp, color = AppColors.TextSecondary)
                }
                PillBadge("${punches.size} latest", Color(0xFFDCFCE7), Color(0xFF047857))
            }
            Spacer(Modifier.height(10.dp))
            if (punches.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 14.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text("No punches recorded today", fontSize = 12.sp, color = AppColors.TextSecondary)
                }
            } else {
                punches.take(3).forEachIndexed { idx, p ->
                    val name = p["full_name"].asStringOrEmpty().ifEmpty { "Employee" }
                    val isOut = p["punch_type"].asStringOrEmpty().lowercase(Locale.US).contains("out")
                    val timeStr = formatDashboardPunchTime(p["punch_time"] ?: p["clock_in"])
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color.White,
                        border = BorderStroke(1.dp, AppColors.BorderColor),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = if (idx < minOf(2, punches.lastIndex)) 8.dp else 0.dp),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(if (isOut) Color(0xFFFFE4E6) else Color(0xFFD1FAE5)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    dashInitials(name),
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = if (isOut) Color(0xFFE11D48) else Color(0xFF047857),
                                )
                            }
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(name, maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = AppColors.TextPrimary)
                                Text(timeStr, fontSize = 11.sp, color = AppColors.TextSecondary)
                            }
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (isOut) Color(0xFFFFE4E6) else Color(0xFFD1FAE5))
                                    .padding(horizontal = 9.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    imageVector = if (isOut) Icons.Rounded.NorthEast else Icons.Rounded.SouthWest,
                                    contentDescription = null,
                                    tint = if (isOut) Color(0xFFE11D48) else Color(0xFF047857),
                                    modifier = Modifier.size(12.dp),
                                )
                                Spacer(Modifier.width(3.dp))
                                Text(
                                    text = if (isOut) "OUT" else "IN",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = if (isOut) Color(0xFFE11D48) else Color(0xFF047857),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RecentLeavesCard(
    leaveRequests: List<Map<String, Any?>>,
    isManager: Boolean,
    onClick: () -> Unit,
) {
    val nonPending = leaveRequests.filter {
        !it["status"].asStringOrEmpty().equals("pending", ignoreCase = true)
    }
    val recent = nonPending.take(3)
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = Color.White,
        border = BorderStroke(0.8.dp, AppColors.BorderColor),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0xFFFEF3C7))
                        .padding(7.dp),
                ) {
                    Icon(Icons.Rounded.Groups, contentDescription = null, tint = Color(0xFFD97706), modifier = Modifier.size(18.dp))
                }
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isManager) "Recent Leave Decisions" else "My Leave History",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = AppColors.TextPrimary,
                    )
                    Text(
                        text = if (isManager) "Approved & rejected leaves across the team" else "Your approved & rejected leaves",
                        fontSize = 11.sp,
                        color = AppColors.TextSecondary,
                    )
                }
                PillBadge("${nonPending.size} total", Color(0xFFFEF3C7), Color(0xFFB45309))
            }
            Spacer(Modifier.height(12.dp))
            if (recent.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 16.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text("No recent leave decisions", fontSize = 12.sp, color = AppColors.TextSecondary)
                }
            } else {
                recent.forEachIndexed { idx, r ->
                    val name = r["employee_name"].asStringOrEmpty().ifEmpty { "Employee" }
                    val type = r["leave_type"].asStringOrEmpty().ifEmpty { "Leave" }
                    val status = r["status"].asStringOrEmpty().ifEmpty { "Pending" }
                    val iso = DateFormatCompat.normalizeIsoDate(r["start_date"])
                    val dateStr = DateFormatCompat.parseIsoDate(iso)?.let {
                        DateFormatCompat.formatDate(it, "dd MMM yyyy")
                    } ?: iso.ifEmpty { "-" }
                    val isApproved = status.equals("approved", ignoreCase = true)
                    val isRejected = status.equals("rejected", ignoreCase = true)

                    Surface(
                        onClick = onClick,
                        shape = RoundedCornerShape(14.dp),
                        color = Color(0xFFF8FAFC),
                        border = BorderStroke(1.dp, AppColors.BorderColor),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = if (idx < recent.lastIndex) 8.dp else 0.dp),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFFFEF3C7)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(dashInitials(name), fontSize = 11.5.sp, fontWeight = FontWeight.ExtraBold, color = Color(0xFFB45309))
                            }
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(name, maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 13.5.sp, fontWeight = FontWeight.Bold, color = AppColors.TextPrimary)
                                Spacer(Modifier.height(2.dp))
                                Text("$type • $dateStr", maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 11.5.sp, color = AppColors.TextSecondary)
                            }
                            Spacer(Modifier.width(8.dp))
                            PillBadge(
                                text = status,
                                bg = when {
                                    isApproved -> Color(0xFFD1FAE5)
                                    isRejected -> Color(0xFFFFE4E6)
                                    else -> Color(0xFFFEF3C7)
                                },
                                fg = when {
                                    isApproved -> Color(0xFF047857)
                                    isRejected -> Color(0xFFE11D48)
                                    else -> Color(0xFFB45309)
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun UpcomingHolidaysStrip(
    holidays: List<Map<String, Any?>>,
    onViewAll: () -> Unit,
) {
    val preview = holidays.take(3)
    Column {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Upcoming Holidays",
                fontSize = 15.sp,
                fontWeight = FontWeight.ExtraBold,
                color = AppColors.TextPrimary,
                modifier = Modifier.weight(1f),
            )
            TextButton(
                onClick = onViewAll,
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
            ) {
                Text(
                    text = "View All",
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = AppColors.PrimaryLight,
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        if (preview.isEmpty()) {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = Color.White,
                border = BorderStroke(0.8.dp, AppColors.BorderColor),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Box(Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
                    Text("No upcoming holidays", fontSize = 12.5.sp, color = AppColors.TextSecondary)
                }
            }
        } else {
            preview.forEachIndexed { idx, h ->
                HolidayPreviewRow(
                    h = h,
                    modifier = Modifier.padding(bottom = if (idx < preview.lastIndex) 10.dp else 0.dp),
                )
            }
        }
    }
}

@Composable
private fun HolidayPreviewRow(h: Map<String, Any?>, modifier: Modifier = Modifier) {
    val iso = DateFormatCompat.normalizeIsoDate(h["holiday_date"] ?: h["date"])
    val d = DateFormatCompat.parseIsoDate(iso)
    val dayNum = d?.let {
        Calendar.getInstance().apply { time = it }.get(Calendar.DAY_OF_MONTH).toString()
    } ?: "H"
    val monStr = d?.let { DateFormatCompat.formatDate(it, "MMM").uppercase(Locale.US) } ?: ""
    val dateStr = d?.let { DateFormatCompat.formatDate(it, "EEEE, dd MMM yyyy") } ?: iso
    val name = (h["holiday_name"] ?: h["name"]).asStringOrEmpty().ifEmpty { "Holiday" }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = Color.White,
        border = BorderStroke(1.dp, AppColors.BorderColor),
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0xFFEEF2FF)),
                contentAlignment = Alignment.Center,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(dayNum, fontSize = 15.sp, fontWeight = FontWeight.ExtraBold, color = Color(0xFF4F46E5), lineHeight = 16.sp)
                    if (monStr.isNotEmpty()) {
                        Text(monStr, fontSize = 9.5.sp, fontWeight = FontWeight.Bold, color = Color(0xFF4F46E5))
                    }
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(name, maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = AppColors.TextPrimary)
                Spacer(Modifier.height(2.dp))
                Text(dateStr, fontSize = 12.sp, color = AppColors.TextSecondary)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AllHolidaysSheet(
    holidays: List<Map<String, Any?>>,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = Color.White,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 520.dp)
                .navigationBarsPadding(),
        ) {
            Row(
                modifier = Modifier.padding(start = 18.dp, end = 10.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Upcoming Holidays",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = AppColors.TextPrimary,
                    modifier = Modifier.weight(1f),
                )
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close")
                }
            }
            HorizontalDivider(color = AppColors.BorderColor)
            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(holidays) { h ->
                    HolidayPreviewRow(h = h)
                }
            }
        }
    }
}

@Composable
private fun RegularizationAlertsCard(
    pendingRegs: List<Map<String, Any?>>,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = Color(0xFFEEF2FF),
        border = BorderStroke(1.dp, Color(0xFFC7D2FE)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0xFFE0E7FF))
                        .padding(7.dp),
                ) {
                    Icon(Icons.Rounded.AccessTime, contentDescription = null, tint = Color(0xFF4F46E5), modifier = Modifier.size(18.dp))
                }
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text("Regularization Alerts", fontSize = 14.sp, fontWeight = FontWeight.ExtraBold, color = AppColors.TextPrimary)
                    Text("Awaiting approval", fontSize = 11.sp, color = AppColors.TextSecondary)
                }
                PillBadge("${pendingRegs.size} pending", Color(0xFFE0E7FF), Color(0xFF4338CA))
            }
            Spacer(Modifier.height(10.dp))
            pendingRegs.take(3).forEachIndexed { idx, r ->
                val name = r["employee_name"].asStringOrEmpty().ifEmpty { "Employee" }
                val reqType = r["request_type"].asStringOrEmpty().ifEmpty { "Regularization" }
                val iso = DateFormatCompat.normalizeIsoDate(r["request_date"] ?: r["date"])
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color.White,
                    border = BorderStroke(1.dp, AppColors.BorderColor),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = if (idx < minOf(2, pendingRegs.lastIndex)) 8.dp else 0.dp),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .background(Color(0xFFE0E7FF)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(dashInitials(name), fontSize = 10.sp, fontWeight = FontWeight.ExtraBold, color = Color(0xFF4338CA))
                        }
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(name, maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = AppColors.TextPrimary)
                            Text("$reqType • $iso", fontSize = 11.sp, color = AppColors.TextSecondary)
                        }
                        PillBadge("Pending", Color(0xFFFEF3C7), Color(0xFFB45309))
                    }
                }
            }
        }
    }
}

@Composable
private fun PillBadge(text: String, bg: Color, fg: Color) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(bg)
            .padding(horizontal = 8.dp, vertical = 3.dp),
    ) {
        Text(
            text = text,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            fontSize = 10.5.sp,
            fontWeight = FontWeight.Bold,
            color = fg,
        )
    }
}

private fun dashInitials(name: String): String {
    val parts = name.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
    if (parts.isEmpty()) return "E"
    if (parts.size == 1) return parts[0][0].uppercaseChar().toString()
    return "${parts[0][0]}${parts[1][0]}".uppercase(Locale.US)
}

private fun formatDashboardPunchTime(raw: Any?): String {
    val s = raw.asStringOrEmpty()
    if (s.isEmpty()) return "--:--"
    val parsed = DateFormatCompat.parseIsoDateTime(s)
    if (parsed != null) return DateFormatCompat.formatDate(parsed, "hh:mm a")
    val match = Regex("(\\d{1,2}):(\\d{2})").find(s)
    if (match != null) {
        val h = match.groupValues[1].toIntOrNull() ?: 0
        val m = match.groupValues[2]
        val ampm = if (h >= 12) "PM" else "AM"
        val h12 = if (h % 12 == 0) 12 else h % 12
        return String.format(Locale.US, "%02d:%s %s", h12, m, ampm)
    }
    return s
}
