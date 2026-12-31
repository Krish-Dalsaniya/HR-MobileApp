package com.company.hr_mobile_app.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Assignment
import androidx.compose.material.icons.outlined.Category
import androidx.compose.material.icons.outlined.FactCheck
import androidx.compose.material.icons.outlined.PersonOutline
import androidx.compose.material.icons.outlined.StopCircle
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.outlined.Verified
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.DirectionsWalk
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.company.hr_mobile_app.auth.AuthUiState
import com.company.hr_mobile_app.config.ApiConfig
import com.company.hr_mobile_app.data.network.ApiClient
import com.company.hr_mobile_app.data.network.asStringOrEmpty
import com.company.hr_mobile_app.data.network.extractMapList
import com.company.hr_mobile_app.models.RegularizationRecord
import com.company.hr_mobile_app.models.RegularizationType
import com.company.hr_mobile_app.service.JourneyTrackingService
import com.company.hr_mobile_app.service.LocationPermissionRequiredException
import com.company.hr_mobile_app.service.LocationService
import com.company.hr_mobile_app.ui.components.AppDatePickerDialog
import com.company.hr_mobile_app.ui.components.ApplyRegularizationSheet
import com.company.hr_mobile_app.ui.components.MobileFilterChip
import com.company.hr_mobile_app.ui.components.MobileOption
import com.company.hr_mobile_app.ui.components.MobileOptionBottomSheet
import com.company.hr_mobile_app.ui.components.RegularizationDetailSheet
import com.company.hr_mobile_app.ui.theme.AppColors
import com.company.hr_mobile_app.utils.DateFormatCompat
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Date
import java.util.Locale

private enum class RegSubTab { REQUESTS, OUT_OF_OFFICE }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RegularizationScreen(
    api: ApiClient,
    auth: AuthUiState,
    initialDate: Date = Date(),
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val now = remember(initialDate) { initialDate }

    val showTeam = auth.isHrOrAdmin
    val isSuperAdmin = auth.isSuperAdmin

    var subTab by remember { mutableStateOf(RegSubTab.REQUESTS) }
    var isLoading by remember { mutableStateOf(true) }
    var isRefreshing by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    var requests by remember { mutableStateOf<List<RegularizationRecord>>(emptyList()) }
    var employeeNames by remember { mutableStateOf<List<String>>(emptyList()) }
    var busyJourneyId by remember { mutableStateOf<Any?>(null) }
    var tickMs by remember { mutableLongStateOf(System.currentTimeMillis()) }

    var employeeFilter by remember { mutableStateOf<String?>(null) }
    var typeFilter by remember { mutableStateOf<RegularizationType?>(null) }
    var statusFilter by remember { mutableStateOf<String?>(null) }
    var dateFilter by remember { mutableStateOf<Date?>(null) }

    var showEmpSheet by remember { mutableStateOf(false) }
    var showTypeSheet by remember { mutableStateOf(false) }
    var showStatusSheet by remember { mutableStateOf(false) }
    var showDatePicker by remember { mutableStateOf(false) }
    var showApplySheet by remember { mutableStateOf(false) }
    var detailRecord by remember { mutableStateOf<RegularizationRecord?>(null) }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) { }

    fun requestPermissionsIfNeeded() {
        val perms = buildList {
            add(Manifest.permission.ACCESS_FINE_LOCATION)
            add(Manifest.permission.ACCESS_COARSE_LOCATION)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                add(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
        permissionLauncher.launch(perms.toTypedArray())
    }

    fun syncJourneyTrackingService(list: List<RegularizationRecord>) {
        val currentEmail = auth.userEmail.lowercase(Locale.US).trim()
        val activeTrips = list.filter { r ->
            if (!r.isInProgressJourney) return@filter false
            if (r.employeeEmail.isNotEmpty() && currentEmail.isNotEmpty()) {
                r.employeeEmail.lowercase(Locale.US).trim() == currentEmail
            } else {
                true
            }
        }
        val activeId = activeTrips.firstOrNull()?.id?.toString()
        if (!activeId.isNullOrEmpty() && LocationService.hasLocationPermission(context)) {
            JourneyTrackingService.start(context, activeId)
        } else {
            JourneyTrackingService.stop(context)
        }
    }

    LaunchedEffect(requests) {
        if (requests.any { it.isInProgressJourney }) {
            while (true) {
                tickMs = System.currentTimeMillis()
                delay(1000L)
            }
        }
    }

    suspend fun loadRequests(refresh: Boolean = false) {
        if (!refresh) isLoading = true else isRefreshing = true
        error = null
        try {
            val endpoint = if (showTeam) ApiConfig.REGULARIZATIONS else ApiConfig.MY_REGULARIZATIONS
            val res = api.get(endpoint)
            val rows = extractMapList(res, listOf("data", "requests", "regularizations", "rows"))
            val parsed = rows.map { RegularizationRecord.fromMap(it) }
            requests = parsed
            syncJourneyTrackingService(parsed)

            if (employeeNames.isEmpty()) {
                scope.launch {
                    try {
                        val empRes = api.get(ApiConfig.EMPLOYEES)
                        val empRows = extractMapList(empRes, listOf("data", "employees", "rows"))
                        val names = empRows
                            .filter { row ->
                                val name = (row["full_name"] ?: row["name"]).asStringOrEmpty().trim()
                                val email = row["email"].asStringOrEmpty().trim()
                                name.isNotEmpty() &&
                                    !name.equals("Admin User", ignoreCase = true) &&
                                    !email.equals("admin@example.com", ignoreCase = true) &&
                                    !email.equals("kd@example.com", ignoreCase = true)
                            }
                            .map { (it["full_name"] ?: it["name"]).asStringOrEmpty().trim() }
                            .distinct()
                            .sorted()
                        if (names.isNotEmpty()) employeeNames = names
                    } catch (_: Exception) {
                    }
                }
            }
        } catch (e: Exception) {
            error = e.message ?: e.toString()
        } finally {
            isLoading = false
            isRefreshing = false
        }
    }

    LaunchedEffect(Unit) { loadRequests() }

    suspend fun updateStatus(record: RegularizationRecord, status: String, remarks: String) {
        try {
            api.patch(
                ApiConfig.updateRegularizationStatus(record.id),
                body = mapOf("status" to status, "rejection_reason" to remarks),
            )
            snackbarHostState.showSnackbar("Request ${status.lowercase(Locale.US)}")
            loadRequests()
        } catch (e: Exception) {
            snackbarHostState.showSnackbar(e.message ?: e.toString())
        }
    }

    suspend fun startJourney(record: RegularizationRecord) {
        busyJourneyId = record.id
        try {
            val loc = LocationService.captureCurrentLocation(context)
            api.post(
                ApiConfig.startJourney(record.id),
                body = mapOf("lat" to loc.lat, "lng" to loc.lng, "address" to loc.address),
            )
            snackbarHostState.showSnackbar("Journey started! GPS location captured.")
            loadRequests()
        } catch (_: LocationPermissionRequiredException) {
            requestPermissionsIfNeeded()
            snackbarHostState.showSnackbar("Location permission required. Please allow GPS access and try again.")
        } catch (e: Exception) {
            snackbarHostState.showSnackbar(e.message ?: e.toString())
        } finally {
            busyJourneyId = null
        }
    }

    suspend fun endJourney(record: RegularizationRecord) {
        busyJourneyId = record.id
        try {
            val loc = LocationService.captureCurrentLocation(context)
            JourneyTrackingService.flushPending(context, api, record.id?.toString())
            api.post(
                ApiConfig.endJourney(record.id),
                body = mapOf("lat" to loc.lat, "lng" to loc.lng, "address" to loc.address),
            )
            snackbarHostState.showSnackbar("Journey ended! Duration & distance recorded.")
            loadRequests()
        } catch (_: LocationPermissionRequiredException) {
            requestPermissionsIfNeeded()
            snackbarHostState.showSnackbar("Location permission required. Please allow GPS access and try again.")
        } catch (e: Exception) {
            snackbarHostState.showSnackbar(e.message ?: e.toString())
        } finally {
            busyJourneyId = null
        }
    }

    suspend fun withdrawRequest(record: RegularizationRecord) {
        try {
            api.delete(ApiConfig.deleteRegularization(record.id))
            snackbarHostState.showSnackbar("Request withdrawn")
            loadRequests()
        } catch (e: Exception) {
            snackbarHostState.showSnackbar(e.message ?: e.toString())
        }
    }

    val tabList = remember(requests, subTab) {
        requests.filter { r ->
            if (subTab == RegSubTab.OUT_OF_OFFICE) r.isOutOfOffice else !r.isOutOfOffice
        }
    }
    val tabEmpNames = remember(tabList) {
        tabList.map { it.employeeName }.filter { it.isNotEmpty() }.distinct().sorted()
    }
    val filtered = remember(tabList, showTeam, employeeFilter, subTab, typeFilter, statusFilter, dateFilter) {
        tabList.filter { r ->
            if (showTeam && employeeFilter != null && r.employeeName != employeeFilter) return@filter false
            if (subTab == RegSubTab.REQUESTS && typeFilter != null && r.type != typeFilter) return@filter false
            if (statusFilter != null && !r.status.equals(statusFilter, ignoreCase = true)) return@filter false
            if (dateFilter != null && !r.coversDate(dateFilter!!)) return@filter false
            true
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        containerColor = AppColors.SurfaceBg,
    ) { _ ->
        PullToRefreshBox(
            isRefreshing = isRefreshing,
            onRefresh = { scope.launch { loadRequests(refresh = true) } },
            modifier = Modifier.fillMaxSize(),
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, top = 14.dp, end = 16.dp, bottom = 28.dp),
            ) {
                item {
                    Row(verticalAlignment = Alignment.Top) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = Color(0xFFF1F5F9),
                            border = BorderStroke(1.dp, AppColors.BorderColor),
                            modifier = Modifier.size(44.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Outlined.FactCheck, contentDescription = null, tint = Color(0xFF475569), modifier = Modifier.size(24.dp))
                            }
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Regularization & Permission", fontSize = 19.5.sp, fontWeight = FontWeight.ExtraBold, color = AppColors.TextPrimary, letterSpacing = (-0.3).sp)
                            Spacer(Modifier.height(2.dp))
                            Text("Apply and manage On Duty, Waiver, and Regularization requests", fontSize = 12.5.sp, color = AppColors.TextSecondary)
                        }
                    }
                    Spacer(Modifier.height(14.dp))

                    Button(
                        onClick = { showApplySheet = true },
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = AppColors.SlateAction),
                        contentPadding = PaddingValues(vertical = 13.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Apply Request", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    }
                    Spacer(Modifier.height(12.dp))

                    Surface(
                        shape = RoundedCornerShape(24.dp),
                        color = Color.White,
                        border = BorderStroke(1.dp, AppColors.BorderColor),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(modifier = Modifier.padding(4.dp)) {
                            RegToggleBtn(
                                label = if (showTeam) "Team Requests" else "Requests",
                                icon = Icons.AutoMirrored.Outlined.Assignment,
                                active = subTab == RegSubTab.REQUESTS,
                                onClick = { subTab = RegSubTab.REQUESTS },
                                modifier = Modifier.weight(1f),
                            )
                            RegToggleBtn(
                                label = "Out of Office",
                                icon = Icons.Rounded.DirectionsWalk,
                                active = subTab == RegSubTab.OUT_OF_OFFICE,
                                onClick = {
                                    subTab = RegSubTab.OUT_OF_OFFICE
                                    typeFilter = null
                                },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                    Spacer(Modifier.height(12.dp))

                    Row(modifier = Modifier.horizontalScroll(rememberScrollState())) {
                        if (showTeam) {
                            MobileFilterChip(
                                label = employeeFilter ?: "All Employees",
                                icon = Icons.Outlined.PersonOutline,
                                isActive = employeeFilter != null,
                                onTap = { showEmpSheet = true },
                                onClear = if (employeeFilter != null) ({ employeeFilter = null }) else null,
                            )
                            Spacer(Modifier.width(8.dp))
                        }
                        if (subTab == RegSubTab.REQUESTS) {
                            MobileFilterChip(
                                label = typeFilter?.apiValue ?: "All Types",
                                icon = Icons.Outlined.Category,
                                isActive = typeFilter != null,
                                onTap = { showTypeSheet = true },
                                onClear = if (typeFilter != null) ({ typeFilter = null }) else null,
                            )
                            Spacer(Modifier.width(8.dp))
                        }
                        MobileFilterChip(
                            label = statusFilter ?: "All Statuses",
                            icon = Icons.Outlined.Verified,
                            isActive = statusFilter != null,
                            onTap = { showStatusSheet = true },
                            onClear = if (statusFilter != null) ({ statusFilter = null }) else null,
                        )
                        Spacer(Modifier.width(8.dp))
                        MobileFilterChip(
                            label = dateFilter?.let { DateFormatCompat.formatDate(it, "dd/MM/yyyy") } ?: "Date Filter",
                            icon = Icons.Rounded.CalendarToday,
                            isActive = dateFilter != null,
                            onTap = { showDatePicker = true },
                            onClear = if (dateFilter != null) ({ dateFilter = null }) else null,
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                }

                when {
                    isLoading -> item {
                        Box(Modifier.fillMaxWidth().padding(40.dp), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator()
                        }
                    }
                    error != null -> item {
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = Color.White,
                            border = BorderStroke(1.dp, AppColors.BorderColor),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(modifier = Modifier.padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(error!!, textAlign = TextAlign.Center)
                                Spacer(Modifier.height(12.dp))
                                OutlinedButton(onClick = { scope.launch { loadRequests() } }) {
                                    Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Retry")
                                }
                            }
                        }
                    }
                    filtered.isEmpty() -> item {
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = Color.White,
                            border = BorderStroke(1.dp, AppColors.BorderColor),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Box(Modifier.fillMaxWidth().padding(28.dp), contentAlignment = Alignment.Center) {
                                Text("No regularization or permission requests found.", textAlign = TextAlign.Center, color = AppColors.TextSecondary)
                            }
                        }
                    }
                    else -> item {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            filtered.forEach { rec ->
                                val badgeText = if (rec.isOutOfOffice) rec.journeyStatus else rec.status
                                val (statusBg, statusFg) = if (rec.isOutOfOffice) {
                                    when (rec.journeyStatus.lowercase(Locale.US)) {
                                        "completed" -> Color(0xFFDCFCE7) to Color(0xFF15803D)
                                        "in progress" -> Color(0xFFDBEAFE) to Color(0xFF1D4ED8)
                                        "auto-ended" -> Color(0xFFFEF3C7) to Color(0xFFB45309)
                                        else -> Color(0xFFF1F5F9) to Color(0xFF475569)
                                    }
                                } else {
                                    when {
                                        rec.isApproved -> Color(0xFFDCFCE7) to Color(0xFF15803D)
                                        rec.isRejected -> Color(0xFFFFE4E6) to Color(0xFFE11D48)
                                        else -> Color(0xFFFEF3C7) to Color(0xFFB45309)
                                    }
                                }

                                Surface(
                                    onClick = { detailRecord = rec },
                                    shape = RoundedCornerShape(18.dp),
                                    color = Color.White,
                                    border = BorderStroke(1.dp, AppColors.BorderColor),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Column(modifier = Modifier.padding(14.dp)) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            if (showTeam) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(34.dp)
                                                        .clip(CircleShape)
                                                        .background(rec.type.bgColor),
                                                    contentAlignment = Alignment.Center,
                                                ) {
                                                    Text(rec.initials, fontSize = 11.5.sp, fontWeight = FontWeight.ExtraBold, color = rec.type.textColor)
                                                }
                                                Spacer(Modifier.width(10.dp))
                                                Text(
                                                    text = rec.employeeName,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    fontSize = 15.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = AppColors.TextPrimary,
                                                    modifier = Modifier.weight(1f),
                                                )
                                            } else {
                                                Text(
                                                    text = rec.formattedDate,
                                                    fontSize = 14.5.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = AppColors.TextPrimary,
                                                    modifier = Modifier.weight(1f),
                                                )
                                            }
                                            Box(
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(8.dp))
                                                    .background(rec.type.bgColor)
                                                    .padding(horizontal = 8.dp, vertical = 3.dp),
                                            ) {
                                                Text(rec.type.apiValue.uppercase(Locale.US), fontSize = 10.sp, fontWeight = FontWeight.ExtraBold, color = rec.type.textColor)
                                            }
                                            Spacer(Modifier.width(6.dp))
                                            Box(
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(10.dp))
                                                    .background(statusBg)
                                                    .padding(horizontal = 8.dp, vertical = 3.dp),
                                            ) {
                                                Text(badgeText.uppercase(Locale.US), fontSize = 10.sp, fontWeight = FontWeight.ExtraBold, color = statusFg)
                                            }
                                        }
                                        Spacer(Modifier.height(8.dp))
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(Icons.Rounded.Schedule, contentDescription = null, modifier = Modifier.size(14.dp), tint = AppColors.TextSecondary)
                                            Spacer(Modifier.width(5.dp))
                                            Text(
                                                text = if (showTeam) "${rec.formattedDate}  •  ${rec.timeRangeLabel}" else rec.timeRangeLabel,
                                                fontSize = 12.5.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = AppColors.TextPrimary,
                                                modifier = Modifier.weight(1f),
                                            )
                                            Text(rec.totalHoursLabel, fontSize = 12.5.sp, fontWeight = FontWeight.ExtraBold, color = AppColors.PrimaryColor)
                                        }
                                        Spacer(Modifier.height(6.dp))
                                        Text(
                                            text = if (rec.isOutOfOffice) {
                                                "Purpose: ${rec.reason}${if (rec.assignedBy.isNotEmpty()) " • By ${rec.assignedBy}" else ""}"
                                            } else {
                                                rec.reason
                                            },
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                            fontSize = 12.5.sp,
                                            color = AppColors.TextSecondary,
                                        )
                                        if (rec.isOutOfOffice && (rec.startDestination.isNotEmpty() || rec.finalDestination.isNotEmpty())) {
                                            Spacer(Modifier.height(6.dp))
                                            val distStr = rec.distanceKm?.let { String.format(Locale.US, " • %.2f km", it) } ?: ""
                                            val reimbStr = rec.reimbursementAmount?.let { String.format(Locale.US, " • ₹%.2f", it) } ?: ""
                                            Text(
                                                text = "${rec.startDestination.ifEmpty { "Start" }} → ${rec.finalDestination.ifEmpty { "Destination" }}$distStr$reimbStr",
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = Color(0xFF0F766E),
                                            )
                                        }
                                        if (rec.isInProgressJourney) {
                                            Spacer(Modifier.height(8.dp))
                                            Surface(
                                                shape = RoundedCornerShape(10.dp),
                                                color = Color(0xFFEFF6FF),
                                                border = BorderStroke(1.dp, Color(0xFFBFDBFE)),
                                                modifier = Modifier.fillMaxWidth(),
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                ) {
                                                    Icon(Icons.Outlined.Timer, contentDescription = null, modifier = Modifier.size(15.dp), tint = Color(0xFF1D4ED8))
                                                    Spacer(Modifier.width(6.dp))
                                                    Text(
                                                        text = "Elapsed: ${formatElapsedJourney(rec.journeyStartedAt, tickMs)}",
                                                        fontSize = 12.sp,
                                                        fontWeight = FontWeight.ExtraBold,
                                                        color = Color(0xFF1D4ED8),
                                                    )
                                                }
                                            }
                                        }
                                        if (rec.isPlannedJourney || rec.isInProgressJourney) {
                                            Spacer(Modifier.height(10.dp))
                                            val isBusy = busyJourneyId != null && busyJourneyId.toString() == rec.id?.toString()
                                            Button(
                                                onClick = {
                                                    scope.launch {
                                                        if (rec.isPlannedJourney) startJourney(rec) else endJourney(rec)
                                                    }
                                                },
                                                enabled = !isBusy,
                                                shape = RoundedCornerShape(12.dp),
                                                colors = ButtonDefaults.buttonColors(
                                                    containerColor = if (rec.isPlannedJourney) Color(0xFF0F766E) else Color(0xFFE11D48),
                                                ),
                                                contentPadding = PaddingValues(vertical = 10.dp),
                                                modifier = Modifier.fillMaxWidth(),
                                            ) {
                                                Icon(
                                                    imageVector = if (rec.isPlannedJourney) Icons.Rounded.PlayArrow else Icons.Outlined.StopCircle,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(18.dp),
                                                )
                                                Spacer(Modifier.width(6.dp))
                                                Text(
                                                    when {
                                                        isBusy -> "Capturing GPS..."
                                                        rec.isPlannedJourney -> "Start Journey"
                                                        else -> "End Journey"
                                                    },
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showEmpSheet) {
        MobileOptionBottomSheet(
            title = "Filter by Employee",
            allLabel = "All Employees",
            selectedValue = employeeFilter,
            options = tabEmpNames.map { MobileOption<String?>(it, it) },
            onDismiss = { showEmpSheet = false },
            onSelected = { employeeFilter = it },
        )
    }
    if (showTypeSheet) {
        MobileOptionBottomSheet(
            title = "Filter by Type",
            allLabel = "All Types",
            selectedValue = typeFilter,
            options = listOf(
                RegularizationType.ON_DUTY,
                RegularizationType.WAIVER,
                RegularizationType.REGULARIZATION,
            ).map { MobileOption<RegularizationType?>(it, it.apiValue) },
            onDismiss = { showTypeSheet = false },
            onSelected = { typeFilter = it },
        )
    }
    if (showStatusSheet) {
        MobileOptionBottomSheet(
            title = "Filter by Status",
            allLabel = "All Statuses",
            selectedValue = statusFilter,
            options = listOf("Pending", "Approved", "Rejected").map { MobileOption<String?>(it, it) },
            onDismiss = { showStatusSheet = false },
            onSelected = { statusFilter = it },
        )
    }
    if (showDatePicker) {
        AppDatePickerDialog(dateFilter ?: now, onDismiss = { showDatePicker = false }) { dateFilter = it }
    }
    if (showApplySheet) {
        val isOooTab = subTab == RegSubTab.OUT_OF_OFFICE
        ApplyRegularizationSheet(
            initialType = if (isOooTab) RegularizationType.OUT_OF_OFFICE else RegularizationType.ON_DUTY,
            availableTypes = if (isOooTab) {
                listOf(RegularizationType.OUT_OF_OFFICE)
            } else {
                listOf(RegularizationType.ON_DUTY, RegularizationType.WAIVER, RegularizationType.REGULARIZATION)
            },
            employeeNames = employeeNames,
            onRequestLocationPermission = { requestPermissionsIfNeeded() },
            onDismiss = { showApplySheet = false },
            onSubmit = { payload ->
                showApplySheet = false
                scope.launch {
                    try {
                        api.post(ApiConfig.REGULARIZATIONS, body = payload)
                        snackbarHostState.showSnackbar("Request submitted successfully")
                        loadRequests()
                    } catch (e: Exception) {
                        snackbarHostState.showSnackbar(e.message ?: e.toString())
                    }
                }
            },
        )
    }
    detailRecord?.let { rec ->
        val canWithdraw = isSuperAdmin || (!showTeam && rec.isPending)
        val isOwnTrip = !showTeam || rec.employeeEmail.equals(auth.userEmail, ignoreCase = true)
        RegularizationDetailSheet(
            record = rec,
            isManager = showTeam,
            canWithdraw = canWithdraw,
            onDismiss = { detailRecord = null },
            api = api,
            isOwnTrip = isOwnTrip,
            onStatusAction = { r, st, rem -> updateStatus(r, st, rem) },
            onWithdraw = { r -> withdrawRequest(r) },
            onStartJourney = { r -> startJourney(r) },
            onEndJourney = { r -> endJourney(r) },
        )
    }
}

private fun formatElapsedJourney(startedAtIso: String, nowMs: Long): String {
    val started = DateFormatCompat.parseIsoDateTime(startedAtIso) ?: return "00:00:00 / 04:00:00"
    var diffSec = ((nowMs - started.time) / 1000L).coerceAtLeast(0L)
    val maxSec = 4L * 3600L
    if (diffSec > maxSec) diffSec = maxSec
    val hh = diffSec / 3600L
    val mm = (diffSec % 3600L) / 60L
    val ss = diffSec % 60L
    return String.format(Locale.US, "%02d:%02d:%02d / 04:00:00", hh, mm, ss)
}

@Composable
private fun RegToggleBtn(
    label: String,
    icon: ImageVector,
    active: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(20.dp))
            .background(if (active) AppColors.SlateAction else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp, horizontal = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(15.dp), tint = if (active) Color.White else AppColors.SlateAction)
            Spacer(Modifier.width(5.dp))
            Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = if (active) Color.White else AppColors.SlateAction)
        }
    }
}
