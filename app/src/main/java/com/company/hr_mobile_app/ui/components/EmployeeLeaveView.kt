package com.company.hr_mobile_app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Category
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.BeachAccess
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.company.hr_mobile_app.config.ApiConfig
import com.company.hr_mobile_app.data.network.ApiClient
import com.company.hr_mobile_app.data.network.extractMapList
import com.company.hr_mobile_app.models.LeaveBalanceRow
import com.company.hr_mobile_app.models.LeaveRecord
import com.company.hr_mobile_app.models.LeaveStatus
import com.company.hr_mobile_app.models.formatDateRange
import com.company.hr_mobile_app.models.formatDisplayDate
import com.company.hr_mobile_app.models.leaveStatusStyle
import com.company.hr_mobile_app.models.metaForLeaveType
import com.company.hr_mobile_app.ui.theme.AppColors
import com.company.hr_mobile_app.utils.DateFormatCompat
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

private data class EntitlementCardData(
    val code: String,
    val name: String,
    val periodBadge: String,
    val quotaLabel: String,
    val left: Int,
    val used: Int,
    val percent: Int,
    val accent: Color,
    val bg: Color,
    val isMonthly: Boolean,
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun EmployeeLeaveView(
    api: ApiClient,
    initialDate: Date = Date(),
) {
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val now = remember(initialDate) { initialDate }
    val nowYear = remember(now) { Calendar.getInstance().apply { time = now }.get(Calendar.YEAR) }

    var isLoading by remember { mutableStateOf(true) }
    var isRefreshing by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    var myLeaves by remember { mutableStateOf<List<LeaveRecord>>(emptyList()) }
    var apiBalances by remember { mutableStateOf<List<LeaveBalanceRow>>(emptyList()) }

    var statusFilter by remember { mutableStateOf<LeaveStatus?>(null) }
    var typeFilter by remember { mutableStateOf<String?>(null) }
    var dateFilter by remember { mutableStateOf<Date?>(null) }

    var showTypeSheet by remember { mutableStateOf(false) }
    var showDatePicker by remember { mutableStateOf(false) }
    var showApplySheet by remember { mutableStateOf(false) }
    var detailRecord by remember { mutableStateOf<LeaveRecord?>(null) }

    suspend fun loadData(refresh: Boolean = false) {
        if (!refresh) isLoading = true else isRefreshing = true
        error = null
        try {
            coroutineScope {
                val histDef = async { runCatching { api.get(ApiConfig.MY_LEAVE_HISTORY) }.getOrDefault(emptyList<Any>()) }
                val balDef = async { runCatching { api.get(ApiConfig.LEAVE_BALANCES) }.getOrDefault(emptyList<Any>()) }

                val leaveRows = extractMapList(histDef.await(), listOf("data", "requests", "leaves", "records", "rows"))
                val balRows = extractMapList(balDef.await(), listOf("data", "balances", "summary", "rows"))

                myLeaves = leaveRows.map { LeaveRecord.fromMap(it) }
                    .filter { !it.isWaiver }
                    .sortedByDescending { it.startDateIso }
                apiBalances = balRows.map { LeaveBalanceRow.fromMap(it) }
            }
        } catch (e: Exception) {
            error = e.message ?: e.toString()
        } finally {
            isLoading = false
            isRefreshing = false
        }
    }

    LaunchedEffect(Unit) { loadData() }

    val entitlements = remember(myLeaves, apiBalances) {
        data class Spec(val code: String, val name: String, val period: String, val defQuota: Int, val accent: Color, val bg: Color)
        val specs = listOf(
            Spec("PL", "Paid Leave", "ANNUAL", 3, Color(0xFF059669), Color(0xFFDCFCE7)),
            Spec("SL", "Sick Leave", "ANNUAL", 6, Color(0xFFE11D48), Color(0xFFFFE4E6)),
            Spec("EML", "Emergency Leave", "ANNUAL", 3, Color(0xFFEA580C), Color(0xFFFFEDD5)),
            Spec("CL", "Compensatory Leave", "ANNUAL", 0, Color(0xFF2563EB), Color(0xFFDBEAFE)),
            Spec("LOP", "LOP (Loss Of Pay)", "ANNUAL", 0, Color(0xFF2563EB), Color(0xFFDBEAFE)),
        )
        val apiMap = apiBalances.associateBy { it.code }
        specs.map { s ->
            val apiRow = apiMap[s.code]
            val approvedUsed = myLeaves
                .filter { it.leaveTypeCode == s.code && it.status == LeaveStatus.APPROVED }
                .sumOf { it.durationDays }
            val granted = apiRow?.granted ?: s.defQuota
            val used = apiRow?.applied ?: approvedUsed
            val left = apiRow?.available ?: (granted - used).coerceIn(0, 999)
            val pct = if (granted > 0) ((left.toDouble() / granted) * 100).roundToInt().coerceIn(0, 100) else 0
            EntitlementCardData(
                code = s.code,
                name = s.name,
                periodBadge = s.period,
                quotaLabel = if (s.period == "MONTHLY") "$granted / mo" else "${granted}d",
                left = left,
                used = used,
                percent = pct,
                accent = s.accent,
                bg = s.bg,
                isMonthly = s.period == "MONTHLY",
            )
        }
    }

    val leaveTypes = remember(myLeaves) {
        myLeaves.map { it.leaveType }.filter { it.isNotEmpty() }.distinct().sorted()
    }
    val filtered = remember(myLeaves, statusFilter, typeFilter, dateFilter) {
        myLeaves.filter { l ->
            if (statusFilter != null && l.status != statusFilter) return@filter false
            if (typeFilter != null && l.leaveType != typeFilter) return@filter false
            if (dateFilter != null && !l.coversDate(dateFilter!!)) return@filter false
            true
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        containerColor = AppColors.SurfaceBg,
    ) { _ ->
        PullToRefreshBox(
            isRefreshing = isRefreshing,
            onRefresh = { scope.launch { loadData(refresh = true) } },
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
                                Icon(Icons.Rounded.BeachAccess, contentDescription = null, tint = Color(0xFF475569), modifier = Modifier.size(24.dp))
                            }
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Text("Leave Management", fontSize = 20.sp, fontWeight = FontWeight.ExtraBold, color = AppColors.TextPrimary, letterSpacing = (-0.4).sp)
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(Color(0xFFDBEAFE))
                                        .padding(horizontal = 8.dp, vertical = 3.dp),
                                ) {
                                    Text("EMPLOYEE PORTAL", fontSize = 9.5.sp, fontWeight = FontWeight.ExtraBold, color = Color(0xFF1D4ED8))
                                }
                            }
                            Spacer(Modifier.height(3.dp))
                            Text(
                                text = "View your personal leave entitlement, submit requests, and check leave history",
                                fontSize = 12.5.sp,
                                color = AppColors.TextSecondary,
                            )
                        }
                    }
                    Spacer(Modifier.height(12.dp))

                    Button(
                        onClick = { showApplySheet = true },
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = AppColors.SlateAction),
                        contentPadding = PaddingValues(vertical = 13.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("APPLY FOR LEAVE", fontSize = 13.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 0.4.sp)
                    }
                    Spacer(Modifier.height(16.dp))

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp), tint = AppColors.TextSecondary)
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "MY LEAVE ENTITLEMENTS & BALANCES",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = AppColors.TextSecondary,
                            letterSpacing = 0.4.sp,
                            modifier = Modifier.weight(1f),
                        )
                        Text("Quota $nowYear", fontSize = 11.sp, color = AppColors.TextSecondary)
                    }
                    Spacer(Modifier.height(10.dp))

                    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(entitlements) { item ->
                            EntitlementCard(item)
                        }
                    }
                    Spacer(Modifier.height(18.dp))

                    Text(
                        text = "MY LEAVE APPLICATIONS (${myLeaves.size})",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = AppColors.TextPrimary,
                        letterSpacing = 0.4.sp,
                    )
                    Spacer(Modifier.height(10.dp))

                    Row(modifier = Modifier.horizontalScroll(rememberScrollState())) {
                        StatusPillFilter("All", statusFilter == null) { statusFilter = null }
                        LeaveStatus.entries.forEach { st ->
                            val label = st.name.lowercase(Locale.US).replaceFirstChar { it.titlecase(Locale.US) }
                            Spacer(Modifier.width(6.dp))
                            StatusPillFilter(label, statusFilter == st) { statusFilter = st }
                        }
                    }
                    Spacer(Modifier.height(10.dp))

                    Row(modifier = Modifier.horizontalScroll(rememberScrollState())) {
                        MobileFilterChip(
                            label = typeFilter ?: "All Leave Types",
                            icon = Icons.Outlined.Category,
                            isActive = typeFilter != null,
                            onTap = { showTypeSheet = true },
                            onClear = if (typeFilter != null) ({ typeFilter = null }) else null,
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
                        Box(Modifier.fillMaxWidth().padding(36.dp), contentAlignment = Alignment.Center) {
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
                                OutlinedButton(onClick = { scope.launch { loadData() } }) {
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
                                Text("No leave applications found.", color = AppColors.TextSecondary)
                            }
                        }
                    }
                    else -> item {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            filtered.forEach { rec ->
                                val meta = metaForLeaveType(rec.leaveType)
                                val st = leaveStatusStyle(rec.status)
                                Surface(
                                    onClick = { detailRecord = rec },
                                    shape = RoundedCornerShape(18.dp),
                                    color = Color.White,
                                    border = BorderStroke(1.dp, AppColors.BorderColor),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Column(modifier = Modifier.padding(14.dp)) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Box(
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(8.dp))
                                                    .background(meta.bgColor)
                                                    .padding(horizontal = 9.dp, vertical = 4.dp),
                                            ) {
                                                Text(rec.leaveType.uppercase(Locale.US), fontSize = 10.5.sp, fontWeight = FontWeight.ExtraBold, color = meta.accentColor)
                                            }
                                            Spacer(Modifier.weight(1f))
                                            Box(
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(10.dp))
                                                    .background(st.bgColor)
                                                    .padding(horizontal = 9.dp, vertical = 4.dp),
                                            ) {
                                                Text(st.label, fontSize = 10.5.sp, fontWeight = FontWeight.ExtraBold, color = st.textColor)
                                            }
                                            Spacer(Modifier.width(4.dp))
                                            Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = Color(0xFF94A3B8), modifier = Modifier.size(18.dp))
                                        }
                                        Spacer(Modifier.height(8.dp))
                                        Text(
                                            text = "${formatDateRange(rec.startDateIso, rec.endDateIso)} (${rec.durationLabel})",
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = AppColors.TextPrimary,
                                        )
                                        if (rec.reason.isNotEmpty() && rec.reason != "-") {
                                            Spacer(Modifier.height(3.dp))
                                            Text(rec.reason, maxLines = 2, overflow = TextOverflow.Ellipsis, fontSize = 12.5.sp, color = AppColors.TextSecondary)
                                        }
                                        Spacer(Modifier.height(6.dp))
                                        Text("Applied on ${formatDisplayDate(rec.submittedIso)}", fontSize = 11.sp, color = AppColors.TextSecondary)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showTypeSheet) {
        MobileOptionBottomSheet(
            title = "Filter by Leave Type",
            allLabel = "All Leave Types",
            selectedValue = typeFilter,
            options = leaveTypes.map { MobileOption<String?>(it, it) },
            onDismiss = { showTypeSheet = false },
            onSelected = { typeFilter = it },
        )
    }
    if (showDatePicker) {
        AppDatePickerDialog(
            initialDate = dateFilter ?: now,
            onDismiss = { showDatePicker = false },
            onDateSelected = { dateFilter = it },
        )
    }
    if (showApplySheet) {
        val balMap = entitlements.associate { it.name to (it.left to (it.left + it.used)) }
        ApplyLeaveSheet(
            balancesByType = balMap,
            onDismiss = { showApplySheet = false },
            onSubmit = { payload ->
                showApplySheet = false
                scope.launch {
                    try {
                        api.post(ApiConfig.APPLY_LEAVE, body = payload)
                        snackbarHostState.showSnackbar("Leave request submitted")
                        loadData()
                    } catch (e: Exception) {
                        snackbarHostState.showSnackbar(e.message ?: e.toString())
                    }
                }
            },
        )
    }
    detailRecord?.let { rec ->
        LeaveDetailsSheet(
            record = rec,
            canApprove = false,
            canCancel = rec.status == LeaveStatus.PENDING,
            onDismiss = { detailRecord = null },
            onCancel = { toCancel ->
                try {
                    api.put(ApiConfig.cancelLeave(toCancel.id))
                    snackbarHostState.showSnackbar("Leave request cancelled")
                    loadData()
                } catch (e: Exception) {
                    snackbarHostState.showSnackbar(e.message ?: e.toString())
                }
            },
        )
    }
}

@Composable
private fun EntitlementCard(data: EntitlementCardData) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = Color.White,
        border = BorderStroke(1.dp, AppColors.BorderColor),
        modifier = Modifier
            .width(162.dp)
            .height(132.dp),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(data.bg)
                        .padding(horizontal = 7.dp, vertical = 2.dp),
                ) {
                    Text(data.periodBadge, fontSize = 9.sp, fontWeight = FontWeight.ExtraBold, color = data.accent)
                }
                Spacer(Modifier.weight(1f))
                Text(data.quotaLabel, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = AppColors.TextSecondary)
            }
            Text(data.name, maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 12.5.sp, fontWeight = FontWeight.Bold, color = AppColors.TextPrimary)
            Text(
                text = buildAnnotatedString {
                    withStyle(SpanStyle(fontSize = 20.sp, fontWeight = FontWeight.ExtraBold, color = AppColors.TextPrimary)) {
                        append("${data.left} ")
                    }
                    withStyle(SpanStyle(fontSize = 11.5.sp, color = AppColors.TextSecondary)) {
                        append(if (data.isMonthly) "left" else "days left")
                    }
                },
            )
            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text("Used: ${data.used}", fontSize = 10.5.sp, color = AppColors.TextSecondary)
                    Text("${data.percent}%", fontSize = 10.5.sp, fontWeight = FontWeight.Bold, color = AppColors.TextSecondary)
                }
                Spacer(Modifier.height(4.dp))
                LinearProgressIndicator(
                    progress = { data.percent / 100f },
                    color = data.accent,
                    trackColor = Color(0xFFF1F5F9),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .clip(RoundedCornerShape(4.dp)),
                )
            }
        }
    }
}

@Composable
private fun StatusPillFilter(label: String, active: Boolean, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(20.dp),
        color = if (active) AppColors.TextPrimary else Color.White,
        border = BorderStroke(1.dp, if (active) AppColors.TextPrimary else AppColors.BorderColor),
    ) {
        Text(
            text = label,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            color = if (active) Color.White else AppColors.TextPrimary,
            modifier = Modifier.padding(horizontal = 13.dp, vertical = 7.dp),
        )
    }
}
