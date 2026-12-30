package com.company.hr_mobile_app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Category
import androidx.compose.material.icons.outlined.PersonOutline
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.Verified
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.BeachAccess
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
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
import com.company.hr_mobile_app.models.AttendanceEmployee
import com.company.hr_mobile_app.models.LeaveBalanceRow
import com.company.hr_mobile_app.models.LeaveRecord
import com.company.hr_mobile_app.models.LeaveStatus
import com.company.hr_mobile_app.models.formatDateRange
import com.company.hr_mobile_app.models.leaveStatusStyle
import com.company.hr_mobile_app.models.metaForLeaveType
import com.company.hr_mobile_app.ui.components.AppDatePickerDialog
import com.company.hr_mobile_app.ui.components.AppDateRangePickerDialog
import com.company.hr_mobile_app.ui.components.ApplyLeaveSheet
import com.company.hr_mobile_app.ui.components.EmployeeLeaveView
import com.company.hr_mobile_app.ui.components.LeaveDetailsSheet
import com.company.hr_mobile_app.ui.components.LeavesOnDateSheet
import com.company.hr_mobile_app.ui.components.MobileFilterChip
import com.company.hr_mobile_app.ui.components.MobileOption
import com.company.hr_mobile_app.ui.components.MobileOptionBottomSheet
import com.company.hr_mobile_app.ui.theme.AppColors
import com.company.hr_mobile_app.utils.DateFormatCompat
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import java.util.Calendar
import java.util.Date
import java.util.Locale

private enum class LeaveMainTab { APPROVALS, CALENDAR, EMPLOYEE }
private enum class EmployeePeriodMode { DAY, MONTH, YEAR, RANGE }

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun LeavesScreen(
    api: ApiClient,
    auth: AuthUiState,
    initialDate: Date = Date(),
) {
    if (!auth.isHrOrAdmin) {
        EmployeeLeaveView(api = api, initialDate = initialDate)
        return
    }

    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val now = remember(initialDate) { initialDate }
    val nowCal = remember(now) { Calendar.getInstance().apply { time = now } }

    var activeTab by remember { mutableStateOf(LeaveMainTab.APPROVALS) }
    var isLoading by remember { mutableStateOf(true) }
    var isRefreshing by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    var allLeaves by remember { mutableStateOf<List<LeaveRecord>>(emptyList()) }
    var myLeaves by remember { mutableStateOf<List<LeaveRecord>>(emptyList()) }
    var employees by remember { mutableStateOf<List<AttendanceEmployee>>(emptyList()) }
    var holidayDates by remember { mutableStateOf<Set<String>>(emptySet()) }
    var holidayNames by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    var apiBalances by remember { mutableStateOf<List<LeaveBalanceRow>>(emptyList()) }

    // Approvals filters
    var filterEmployee by remember { mutableStateOf<String?>(null) }
    var filterLeaveType by remember { mutableStateOf<String?>(null) }
    var filterStatus by remember { mutableStateOf<LeaveStatus?>(null) }
    var filterDate by remember { mutableStateOf<Date?>(null) }

    // Calendar state
    var calendarYear by remember { mutableIntStateOf(nowCal.get(Calendar.YEAR)) }
    var calendarMonth1Based by remember { mutableIntStateOf(nowCal.get(Calendar.MONTH) + 1) }
    var selectedCalendarDay by remember { mutableStateOf(DateFormatCompat.stripTime(now)) }

    // Employee Leave tab state
    var selectedEmployeeKey by remember { mutableStateOf<String?>(null) }
    var periodMode by remember { mutableStateOf(EmployeePeriodMode.YEAR) }
    var periodAnchor by remember { mutableStateOf(DateFormatCompat.stripTime(now)) }
    var periodRange by remember { mutableStateOf<Pair<Date, Date>?>(null) }
    var employeeSubTab by remember { mutableStateOf("Overview") }
    var historyYear by remember { mutableIntStateOf(nowCal.get(Calendar.YEAR)) }

    // Dialog / Sheet triggers
    var showEmpFilterSheet by remember { mutableStateOf(false) }
    var showTypeFilterSheet by remember { mutableStateOf(false) }
    var showStatusFilterSheet by remember { mutableStateOf(false) }
    var showApprovalDatePicker by remember { mutableStateOf(false) }
    var showEmpSelectSheet by remember { mutableStateOf(false) }
    var showPeriodAnchorPicker by remember { mutableStateOf(false) }
    var showPeriodRangePicker by remember { mutableStateOf(false) }
    var showHistoryYearSheet by remember { mutableStateOf(false) }
    var showApplyLeaveSheet by remember { mutableStateOf(false) }
    var detailRecord by remember { mutableStateOf<LeaveRecord?>(null) }
    var calendarDaySheetDate by remember { mutableStateOf<Date?>(null) }

    suspend fun loadLeaveData(refresh: Boolean = false) {
        if (!refresh) isLoading = true else isRefreshing = true
        error = null
        try {
            coroutineScope {
                val allDef = async { runCatching { api.get(ApiConfig.ALL_LEAVE_REQUESTS) }.getOrDefault(emptyList<Any>()) }
                val myDef = async { runCatching { api.get(ApiConfig.MY_LEAVE_HISTORY) }.getOrDefault(emptyList<Any>()) }
                val empDef = async { runCatching { api.get(ApiConfig.EMPLOYEES) }.getOrDefault(emptyList<Any>()) }
                val holDef = async { runCatching { api.get(ApiConfig.HOLIDAYS) }.getOrDefault(emptyList<Any>()) }
                val balDef = async { runCatching { api.get(ApiConfig.LEAVE_BALANCES) }.getOrDefault(emptyList<Any>()) }

                val leaveRows = extractMapList(allDef.await(), listOf("data", "requests", "leaves", "records", "rows"))
                val myRows = extractMapList(myDef.await(), listOf("data", "requests", "leaves", "records", "rows"))
                val empRows = extractMapList(empDef.await())
                val holRows = extractMapList(holDef.await())
                val balRows = extractMapList(balDef.await(), listOf("data", "balances", "summary", "rows"))

                val parsedLeaves = leaveRows.map { LeaveRecord.fromMap(it) }
                    .filter { !it.isWaiver }
                    .sortedByDescending { it.startDateIso }
                val parsedMy = myRows.map { LeaveRecord.fromMap(it) }
                    .filter { !it.isWaiver }
                    .sortedByDescending { it.startDateIso }

                val empMap = LinkedHashMap<String, AttendanceEmployee>()
                for (m in empRows) {
                    val emp = AttendanceEmployee.fromMap(m)
                    empMap[emp.key] = emp
                }
                for (l in parsedLeaves) {
                    if (!empMap.containsKey(l.employeeKey)) {
                        empMap[l.employeeKey] = AttendanceEmployee(
                            key = l.employeeKey,
                            code = l.employeeCode,
                            name = l.employeeName,
                            company = "",
                            department = l.department,
                        )
                    }
                }
                val sortedEmployees = empMap.values.sortedBy { it.name.lowercase(Locale.US) }

                val hDates = HashSet<String>()
                val hNames = HashMap<String, String>()
                for (h in holRows) {
                    val iso = DateFormatCompat.normalizeIsoDate(h["date"] ?: h["holiday_date"] ?: h["date_str"])
                    if (iso.isNotEmpty()) {
                        hDates.add(iso)
                        hNames[iso] = (h["name"] ?: h["title"] ?: h["holiday_name"]).asStringOrEmpty().ifEmpty { "Holiday" }
                    }
                }

                allLeaves = parsedLeaves
                myLeaves = parsedMy.ifEmpty { parsedLeaves }
                employees = sortedEmployees
                holidayDates = hDates
                holidayNames = hNames
                apiBalances = balRows.map { LeaveBalanceRow.fromMap(it) }
                if (selectedEmployeeKey == null || sortedEmployees.none { it.key == selectedEmployeeKey }) {
                    selectedEmployeeKey = sortedEmployees.firstOrNull()?.key
                }
            }
        } catch (e: Exception) {
            error = e.message ?: e.toString()
        } finally {
            isLoading = false
            isRefreshing = false
        }
    }

    LaunchedEffect(Unit) { loadLeaveData() }

    suspend fun updateLeaveStatus(record: LeaveRecord, newStatus: String) {
        try {
            api.put(ApiConfig.updateLeaveStatus(record.id), body = mapOf("status" to newStatus))
            snackbarHostState.showSnackbar("Leave ${newStatus.lowercase(Locale.US)}")
            loadLeaveData()
        } catch (e: Exception) {
            snackbarHostState.showSnackbar(e.message ?: e.toString())
        }
    }

    suspend fun cancelLeave(record: LeaveRecord) {
        try {
            api.put(ApiConfig.cancelLeave(record.id))
            snackbarHostState.showSnackbar("Leave request cancelled")
            loadLeaveData()
        } catch (e: Exception) {
            snackbarHostState.showSnackbar(e.message ?: e.toString())
        }
    }

    val pendingApprovalsCount = allLeaves.count { it.status == LeaveStatus.PENDING && !it.isRegularization }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        containerColor = AppColors.SurfaceBg,
    ) { _ ->
        PullToRefreshBox(
            isRefreshing = isRefreshing,
            onRefresh = { scope.launch { loadLeaveData(refresh = true) } },
            modifier = Modifier.fillMaxSize(),
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, top = 14.dp, end = 16.dp, bottom = 28.dp),
            ) {
                // Header + 3-tab switcher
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
                            Text("Leave Management", fontSize = 21.sp, fontWeight = FontWeight.ExtraBold, color = AppColors.TextPrimary, letterSpacing = (-0.4).sp)
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = "Oversee company-wide absences, approve team requests, and review metrics",
                                fontSize = 12.5.sp,
                                color = AppColors.TextSecondary,
                            )
                        }
                    }
                    Spacer(Modifier.height(14.dp))

                    Surface(
                        shape = RoundedCornerShape(24.dp),
                        color = Color.White,
                        border = BorderStroke(1.dp, AppColors.BorderColor),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(modifier = Modifier.padding(4.dp)) {
                            LeaveSegmentTab(
                                icon = Icons.Rounded.Checklist,
                                label = "Team Leave\nApprovals",
                                badgeCount = pendingApprovalsCount,
                                isActive = activeTab == LeaveMainTab.APPROVALS,
                                onClick = { activeTab = LeaveMainTab.APPROVALS },
                                modifier = Modifier.weight(1f),
                            )
                            LeaveSegmentTab(
                                icon = Icons.Rounded.CalendarToday,
                                label = "Company\nCalendar",
                                isActive = activeTab == LeaveMainTab.CALENDAR,
                                onClick = { activeTab = LeaveMainTab.CALENDAR },
                                modifier = Modifier.weight(1f),
                            )
                            LeaveSegmentTab(
                                icon = Icons.Outlined.PersonOutline,
                                label = "Employee\nLeave",
                                isActive = activeTab == LeaveMainTab.EMPLOYEE,
                                onClick = { activeTab = LeaveMainTab.EMPLOYEE },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                }

                when {
                    isLoading -> item {
                        Box(Modifier.fillMaxWidth().padding(40.dp), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator()
                        }
                    }
                    error != null -> item {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = Color.White,
                            border = BorderStroke(1.dp, AppColors.BorderColor),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(modifier = Modifier.padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(error!!, textAlign = TextAlign.Center)
                                Spacer(Modifier.height(12.dp))
                                OutlinedButton(onClick = { scope.launch { loadLeaveData() } }) {
                                    Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Retry")
                                }
                            }
                        }
                    }
                    activeTab == LeaveMainTab.APPROVALS -> item {
                        val leaveOnly = allLeaves.filter { !it.isRegularization }
                        val filtered = leaveOnly.filter { l ->
                            if (filterEmployee != null && l.employeeName != filterEmployee) return@filter false
                            if (filterLeaveType != null && l.leaveType != filterLeaveType) return@filter false
                            if (filterStatus != null && l.status != filterStatus) return@filter false
                            if (filterDate != null && !l.coversDate(filterDate!!)) return@filter false
                            true
                        }

                        Row(modifier = Modifier.horizontalScroll(rememberScrollState())) {
                            MobileFilterChip(
                                label = filterEmployee ?: "All Employees",
                                icon = Icons.Outlined.PersonOutline,
                                isActive = filterEmployee != null,
                                onTap = { showEmpFilterSheet = true },
                                onClear = if (filterEmployee != null) ({ filterEmployee = null }) else null,
                            )
                            Spacer(Modifier.width(8.dp))
                            MobileFilterChip(
                                label = filterLeaveType ?: "All Leave Types",
                                icon = Icons.Outlined.Category,
                                isActive = filterLeaveType != null,
                                onTap = { showTypeFilterSheet = true },
                                onClear = if (filterLeaveType != null) ({ filterLeaveType = null }) else null,
                            )
                            Spacer(Modifier.width(8.dp))
                            MobileFilterChip(
                                label = filterStatus?.let { leaveStatusStyle(it).label } ?: "All Statuses",
                                icon = Icons.Outlined.Verified,
                                isActive = filterStatus != null,
                                onTap = { showStatusFilterSheet = true },
                                onClear = if (filterStatus != null) ({ filterStatus = null }) else null,
                            )
                            Spacer(Modifier.width(8.dp))
                            MobileFilterChip(
                                label = filterDate?.let { DateFormatCompat.formatDate(it, "dd/MM/yyyy") } ?: "Date Filter",
                                icon = Icons.Rounded.CalendarToday,
                                isActive = filterDate != null,
                                onTap = { showApprovalDatePicker = true },
                                onClear = if (filterDate != null) ({ filterDate = null }) else null,
                            )
                        }
                        Spacer(Modifier.height(12.dp))

                        if (filtered.isEmpty()) {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = Color.White,
                                border = BorderStroke(1.dp, AppColors.BorderColor),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Box(Modifier.fillMaxWidth().padding(28.dp), contentAlignment = Alignment.Center) {
                                    Text("No leave requests match the selected filters.", color = AppColors.TextSecondary)
                                }
                            }
                        } else {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                filtered.forEach { rec ->
                                    TeamLeaveRequestCard(rec) { detailRecord = rec }
                                }
                            }
                        }
                    }
                    activeTab == LeaveMainTab.CALENDAR -> item {
                        val monthCal = DateFormatCompat.calendarOf(calendarYear, calendarMonth1Based, 1)
                        val daysInMonth = DateFormatCompat.daysInMonth(calendarYear, calendarMonth1Based)
                        val leadingEmpty = monthCal.get(Calendar.DAY_OF_WEEK) - Calendar.SUNDAY
                        val totalCells = ((leadingEmpty + daysInMonth + 6) / 7) * 7
                        val gridStart = DateFormatCompat.calendarOf(calendarYear, calendarMonth1Based, 1).apply {
                            add(Calendar.DAY_OF_MONTH, -leadingEmpty)
                        }

                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = Color.White,
                            border = BorderStroke(1.dp, AppColors.BorderColor),
                            modifier = Modifier.fillMaxWidth().height(46.dp),
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(onClick = {
                                    val c = DateFormatCompat.calendarOf(calendarYear, calendarMonth1Based, 1)
                                    c.add(Calendar.MONTH, -1)
                                    calendarYear = c.get(Calendar.YEAR)
                                    calendarMonth1Based = c.get(Calendar.MONTH) + 1
                                }) {
                                    Icon(Icons.Rounded.ChevronLeft, contentDescription = "Previous")
                                }
                                Row(
                                    modifier = Modifier.weight(1f),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(Icons.Rounded.CalendarToday, contentDescription = null, modifier = Modifier.size(16.dp), tint = AppColors.TextPrimary)
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = DateFormatCompat.formatDate(monthCal.time, "MMMM yyyy"),
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = AppColors.TextPrimary,
                                    )
                                }
                                IconButton(onClick = {
                                    val c = DateFormatCompat.calendarOf(calendarYear, calendarMonth1Based, 1)
                                    c.add(Calendar.MONTH, 1)
                                    calendarYear = c.get(Calendar.YEAR)
                                    calendarMonth1Based = c.get(Calendar.MONTH) + 1
                                }) {
                                    Icon(Icons.Rounded.ChevronRight, contentDescription = "Next")
                                }
                            }
                        }
                        Spacer(Modifier.height(10.dp))

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            DotLegend(Color(0xFF34D399), "Approved")
                            DotLegend(Color(0xFFFBBF24), "Pending")
                            DotLegend(Color(0xFFF472B6), "Rejected")
                            DotLegend(Color(0xFFCBD5E1), "Cancelled")
                            DotLegend(Color(0xFFC4B5FD), "Holiday")
                            DotLegend(Color(0xFFE2E8F0), "Leave")
                        }
                        Spacer(Modifier.height(10.dp))

                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = Color.White,
                            border = BorderStroke(1.dp, AppColors.BorderColor),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(Color(0xFFF8FAFC))
                                        .padding(vertical = 8.dp),
                                ) {
                                    LeaveWeekdayHeader("SUN", true, Modifier.weight(1f))
                                    LeaveWeekdayHeader("MON", false, Modifier.weight(1f))
                                    LeaveWeekdayHeader("TUE", false, Modifier.weight(1f))
                                    LeaveWeekdayHeader("WED", false, Modifier.weight(1f))
                                    LeaveWeekdayHeader("THU", false, Modifier.weight(1f))
                                    LeaveWeekdayHeader("FRI", false, Modifier.weight(1f))
                                    LeaveWeekdayHeader("SAT", false, Modifier.weight(1f))
                                }
                                HorizontalDivider(color = AppColors.BorderColor)

                                val weeks = totalCells / 7
                                for (w in 0 until weeks) {
                                    Row(modifier = Modifier.fillMaxWidth()) {
                                        for (d in 0 until 7) {
                                            val cellCal = (gridStart.clone() as Calendar).apply {
                                                add(Calendar.DAY_OF_MONTH, w * 7 + d)
                                            }
                                            val dayDate = cellCal.time
                                            val inCurrentMonth = (cellCal.get(Calendar.MONTH) + 1) == calendarMonth1Based
                                            val isSunday = cellCal.get(Calendar.DAY_OF_WEEK) == Calendar.SUNDAY
                                            val iso = DateFormatCompat.formatDateIso(dayDate)
                                            val isSelected = iso == DateFormatCompat.formatDateIso(selectedCalendarDay)
                                            val isHoliday = holidayDates.contains(iso)
                                            val dayLeaves = if (inCurrentMonth) allLeaves.filter { it.coversDate(dayDate) } else emptyList()

                                            Column(
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .heightIn(min = 68.dp)
                                                    .background(if (isSelected) Color(0xFFF0FDF4) else Color.White)
                                                    .border(
                                                        width = if (isSelected) 1.5.dp else 0.5.dp,
                                                        color = if (isSelected) Color(0xFF059669) else Color(0xFFF1F5F9),
                                                    )
                                                    .clickable {
                                                        selectedCalendarDay = dayDate
                                                        if (dayLeaves.isNotEmpty()) {
                                                            calendarDaySheetDate = dayDate
                                                        }
                                                    }
                                                    .padding(horizontal = 3.dp, vertical = 4.dp),
                                            ) {
                                                Text(
                                                    text = "${cellCal.get(Calendar.DAY_OF_MONTH)}",
                                                    fontSize = 12.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = if (!inCurrentMonth) {
                                                        if (isSunday) Color(0xFFFDA4AF) else Color(0xFFCBD5E1)
                                                    } else {
                                                        if (isSunday) Color(0xFFE11D48) else AppColors.TextPrimary
                                                    },
                                                    textAlign = TextAlign.End,
                                                    modifier = Modifier.fillMaxWidth().padding(end = 2.dp),
                                                )
                                                if (isHoliday && inCurrentMonth) {
                                                    Spacer(Modifier.height(2.dp))
                                                    CalendarChip(holidayNames[iso] ?: "Holiday", Color(0xFFEDE9FE), Color(0xFF6D28D9))
                                                }
                                                dayLeaves.take(2).forEach { l ->
                                                    val st = leaveStatusStyle(l.status)
                                                    Spacer(Modifier.height(2.dp))
                                                    CalendarChip(l.shortCalendarName, st.bgColor, st.textColor, l.isRegularization)
                                                }
                                                if (dayLeaves.size > 2) {
                                                    Text(
                                                        text = "+${dayLeaves.size - 2} more",
                                                        textAlign = TextAlign.Center,
                                                        fontSize = 8.5.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        color = AppColors.TextSecondary,
                                                        modifier = Modifier.fillMaxWidth().padding(top = 2.dp),
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        Spacer(Modifier.height(12.dp))

                        Surface(
                            onClick = { calendarDaySheetDate = selectedCalendarDay },
                            shape = RoundedCornerShape(14.dp),
                            color = Color(0xFFECFDF5),
                            border = BorderStroke(1.dp, Color(0xFFD1FAE5)),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 13.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(Icons.Rounded.CalendarToday, contentDescription = null, modifier = Modifier.size(18.dp), tint = Color(0xFF047857))
                                Spacer(Modifier.width(10.dp))
                                Text(
                                    text = "View Leave List for ${DateFormatCompat.formatDate(selectedCalendarDay, "d MMM yyyy")}",
                                    textAlign = TextAlign.Center,
                                    fontSize = 13.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = AppColors.TextPrimary,
                                    modifier = Modifier.weight(1f),
                                )
                                Icon(Icons.Rounded.ChevronRight, contentDescription = null, modifier = Modifier.size(20.dp), tint = AppColors.TextPrimary)
                            }
                        }
                    }
                    else -> item {
                        // TAB 3: EMPLOYEE LEAVE
                        val selectedEmp = employees.firstOrNull { it.key == selectedEmployeeKey }
                            ?: employees.firstOrNull()
                            ?: AttendanceEmployee("self", "-", auth.userName, "", "")
                        val empLeaves = allLeaves.filter { it.employeeKey == selectedEmp.key }
                        val isSelfSelected = selectedEmp.name.equals(auth.userName, ignoreCase = true)

                        if (employeeSubTab != "Overview" && employeeSubTab != "All") {
                            val balances = buildEmployeeBalances(empLeaves, historyYear, apiBalances)
                            val bal = balances.firstOrNull { it.code == employeeSubTab }
                                ?: LeaveBalanceRow(employeeSubTab, metaForLeaveType(employeeSubTab).displayName, 0, 0, 0, 0)
                            val history = empLeaves.filter { l ->
                                if (l.leaveTypeCode != employeeSubTab) return@filter false
                                val dt = DateFormatCompat.parseIsoDate(l.startDateIso) ?: return@filter true
                                Calendar.getInstance().apply { time = dt }.get(Calendar.YEAR) == historyYear
                            }

                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(onClick = { employeeSubTab = "Overview" }) {
                                    Icon(Icons.Rounded.ChevronLeft, contentDescription = "Back", modifier = Modifier.size(26.dp))
                                }
                                Text("${bal.leaveType} (${bal.code})", fontSize = 18.sp, fontWeight = FontWeight.ExtraBold, color = AppColors.TextPrimary)
                            }
                            Spacer(Modifier.height(12.dp))

                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = Color.White,
                                border = BorderStroke(1.dp, AppColors.BorderColor),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Box(
                                        modifier = Modifier.size(46.dp).clip(CircleShape).background(Color(0xFFDCFCE7)),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(selectedEmp.initials, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Color(0xFF047857))
                                    }
                                    Spacer(Modifier.width(12.dp))
                                    Column {
                                        Text(selectedEmp.name, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = AppColors.TextPrimary)
                                        if (selectedEmp.department.isNotEmpty()) {
                                            Spacer(Modifier.height(2.dp))
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Icon(Icons.Outlined.School, contentDescription = null, modifier = Modifier.size(14.dp), tint = AppColors.TextSecondary)
                                                Spacer(Modifier.width(5.dp))
                                                Text("Department: ${selectedEmp.department}", fontSize = 12.5.sp, color = AppColors.TextSecondary)
                                            }
                                        }
                                    }
                                }
                            }
                            Spacer(Modifier.height(12.dp))

                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = Color(0xFFF0FDF4),
                                border = BorderStroke(1.dp, Color(0xFFD1FAE5)),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(modifier = Modifier.padding(14.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Box(
                                            modifier = Modifier.clip(RoundedCornerShape(10.dp)).background(Color(0xFFDCFCE7)).padding(8.dp),
                                        ) {
                                            Icon(Icons.Rounded.CalendarToday, contentDescription = null, modifier = Modifier.size(18.dp), tint = Color(0xFF047857))
                                        }
                                        Spacer(Modifier.width(12.dp))
                                        Column {
                                            Text("${bal.leaveType} (${bal.code})", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = AppColors.TextPrimary)
                                            Text("Leave balance for $historyYear", fontSize = 12.sp, color = AppColors.TextSecondary)
                                        }
                                    }
                                    Spacer(Modifier.height(12.dp))
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = Color.White,
                                        border = BorderStroke(1.dp, AppColors.BorderColor),
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        Row(modifier = Modifier.padding(vertical = 12.dp)) {
                                            BalanceStatCol("Granted", "${bal.granted}", AppColors.TextPrimary, Modifier.weight(1f))
                                            BalanceStatCol("Available", "${bal.available}", Color(0xFF059669), Modifier.weight(1f))
                                            BalanceStatCol("Applied", "${bal.applied}", Color(0xFFD97706), Modifier.weight(1f))
                                            BalanceStatCol("Balance", "${bal.balance}", AppColors.TextPrimary, Modifier.weight(1f))
                                        }
                                    }
                                }
                            }
                            Spacer(Modifier.height(16.dp))

                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("Leave History", fontSize = 16.sp, fontWeight = FontWeight.ExtraBold, color = AppColors.TextPrimary, modifier = Modifier.weight(1f))
                                Surface(
                                    onClick = { showHistoryYearSheet = true },
                                    shape = RoundedCornerShape(18.dp),
                                    color = Color.White,
                                    border = BorderStroke(1.dp, AppColors.BorderColor),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Icon(Icons.Rounded.CalendarToday, contentDescription = null, modifier = Modifier.size(13.dp))
                                        Spacer(Modifier.width(5.dp))
                                        Text("$historyYear", fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                                        Spacer(Modifier.width(4.dp))
                                        Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = null, modifier = Modifier.size(16.dp))
                                    }
                                }
                            }
                            Spacer(Modifier.height(10.dp))
                            EmployeeLeavesList(history) { detailRecord = it }
                        } else {
                            // Overview / All view
                            val anchorYear = Calendar.getInstance().apply { time = periodAnchor }.get(Calendar.YEAR)
                            val balances = buildEmployeeBalances(empLeaves, anchorYear, apiBalances)
                            val periodLeaves = filterLeavesByPeriod(empLeaves, periodMode, periodAnchor, periodRange)

                            // + My Leaves / + Apply for Leave pill bar
                            Surface(
                                shape = RoundedCornerShape(24.dp),
                                color = Color.White,
                                border = BorderStroke(1.dp, AppColors.BorderColor),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(modifier = Modifier.padding(4.dp)) {
                                    val myActive = isSelfSelected || employeeSubTab == "All"
                                    Row(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(20.dp))
                                            .background(if (myActive) Color(0xFF059669) else Color.Transparent)
                                            .clickable {
                                                val selfMatch = employees.firstOrNull { it.name.equals(auth.userName, ignoreCase = true) }
                                                if (selfMatch != null) selectedEmployeeKey = selfMatch.key
                                                employeeSubTab = "All"
                                            }
                                            .padding(horizontal = 8.dp, vertical = 9.dp),
                                        horizontalArrangement = Arrangement.Center,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp), tint = if (myActive) Color.White else AppColors.TextPrimary)
                                        Spacer(Modifier.width(5.dp))
                                        Text("My Leaves", maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = if (myActive) Color.White else AppColors.TextPrimary)
                                    }
                                    Row(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(20.dp))
                                            .clickable { showApplyLeaveSheet = true }
                                            .padding(horizontal = 8.dp, vertical = 9.dp),
                                        horizontalArrangement = Arrangement.Center,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp), tint = AppColors.TextPrimary)
                                        Spacer(Modifier.width(5.dp))
                                        Text("Apply for Leave", maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = AppColors.TextPrimary)
                                    }
                                }
                            }
                            Spacer(Modifier.height(12.dp))

                            if (employees.isNotEmpty()) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text("Employee", fontSize = 13.sp, fontWeight = FontWeight.Medium, color = AppColors.TextSecondary, modifier = Modifier.width(68.dp))
                                    Surface(
                                        onClick = { showEmpSelectSheet = true },
                                        shape = RoundedCornerShape(14.dp),
                                        color = Color.White,
                                        border = BorderStroke(1.dp, AppColors.BorderColor),
                                        modifier = Modifier.weight(1f).height(42.dp),
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 12.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Icon(Icons.Outlined.PersonOutline, contentDescription = null, modifier = Modifier.size(16.dp), tint = AppColors.TextSecondary)
                                            Spacer(Modifier.width(8.dp))
                                            Text(selectedEmp.name, maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                                            Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = null, modifier = Modifier.size(18.dp))
                                        }
                                    }
                                }
                                Spacer(Modifier.height(10.dp))
                            }

                            // Period row
                            Row(verticalAlignment = Alignment.Top) {
                                Text("Period", fontSize = 13.sp, fontWeight = FontWeight.Medium, color = AppColors.TextSecondary, modifier = Modifier.padding(top = 10.dp).width(68.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Surface(
                                        shape = RoundedCornerShape(20.dp),
                                        color = Color.White,
                                        border = BorderStroke(1.dp, AppColors.BorderColor),
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        Row(modifier = Modifier.padding(3.dp)) {
                                            PeriodChip("Day", periodMode == EmployeePeriodMode.DAY, { periodMode = EmployeePeriodMode.DAY }, Modifier.weight(1f))
                                            PeriodChip("Month", periodMode == EmployeePeriodMode.MONTH, { periodMode = EmployeePeriodMode.MONTH }, Modifier.weight(1f))
                                            PeriodChip("Year", periodMode == EmployeePeriodMode.YEAR, { periodMode = EmployeePeriodMode.YEAR }, Modifier.weight(1f))
                                            PeriodChip("Range", periodMode == EmployeePeriodMode.RANGE, { showPeriodRangePicker = true }, Modifier.weight(1f))
                                        }
                                    }
                                    Spacer(Modifier.height(8.dp))
                                    val periodLabel = when (periodMode) {
                                        EmployeePeriodMode.DAY -> DateFormatCompat.formatDate(periodAnchor, "dd MMM yyyy")
                                        EmployeePeriodMode.MONTH -> DateFormatCompat.formatDate(periodAnchor, "MMMM yyyy")
                                        EmployeePeriodMode.RANGE -> periodRange?.let {
                                            "${DateFormatCompat.formatDate(it.first, "dd MMM")} – ${DateFormatCompat.formatDate(it.second, "dd MMM yyyy")}"
                                        } ?: "Select range"
                                        EmployeePeriodMode.YEAR -> "Jan $anchorYear – Dec $anchorYear"
                                    }
                                    Surface(
                                        onClick = {
                                            if (periodMode == EmployeePeriodMode.RANGE) showPeriodRangePicker = true
                                            else showPeriodAnchorPicker = true
                                        },
                                        shape = RoundedCornerShape(14.dp),
                                        color = Color.White,
                                        border = BorderStroke(1.dp, AppColors.BorderColor),
                                        modifier = Modifier.fillMaxWidth().height(40.dp),
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 12.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Icon(Icons.Rounded.CalendarToday, contentDescription = null, modifier = Modifier.size(15.dp), tint = AppColors.TextPrimary)
                                            Spacer(Modifier.width(8.dp))
                                            Text(periodLabel, maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = AppColors.TextPrimary, modifier = Modifier.weight(1f))
                                            Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = null, modifier = Modifier.size(18.dp), tint = AppColors.TextSecondary)
                                        }
                                    }
                                }
                            }
                            Spacer(Modifier.height(12.dp))

                            Row(modifier = Modifier.horizontalScroll(rememberScrollState())) {
                                listOf("Overview", "PL", "SL", "EML", "LOP", "All").forEach { tab ->
                                    val active = employeeSubTab == tab
                                    Surface(
                                        onClick = { employeeSubTab = tab },
                                        shape = RoundedCornerShape(20.dp),
                                        color = if (active) AppColors.SlateAction else Color.White,
                                        border = BorderStroke(1.dp, if (active) AppColors.SlateAction else AppColors.BorderColor),
                                        modifier = Modifier.padding(end = 6.dp),
                                    ) {
                                        Text(
                                            text = tab,
                                            fontSize = 12.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = if (active) Color.White else AppColors.TextPrimary,
                                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                        )
                                    }
                                }
                            }
                            Spacer(Modifier.height(12.dp))

                            if (employeeSubTab == "Overview") {
                                Text(
                                    text = "${selectedEmp.name} — Leave Balance ($anchorYear)",
                                    fontSize = 15.5.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = AppColors.TextPrimary,
                                    modifier = Modifier.padding(start = 2.dp, top = 2.dp, end = 2.dp, bottom = 10.dp),
                                )
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    balances.forEach { row ->
                                        val meta = metaForLeaveType(row.leaveType)
                                        Surface(
                                            onClick = { employeeSubTab = row.code },
                                            shape = RoundedCornerShape(16.dp),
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
                                                            .padding(horizontal = 9.dp, vertical = 5.dp),
                                                    ) {
                                                        Text(row.code, fontSize = 11.5.sp, fontWeight = FontWeight.ExtraBold, color = meta.accentColor)
                                                    }
                                                    Spacer(Modifier.width(10.dp))
                                                    Text(row.leaveType, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = AppColors.TextPrimary, modifier = Modifier.weight(1f))
                                                    Icon(Icons.Rounded.ChevronRight, contentDescription = null, modifier = Modifier.size(20.dp), tint = Color(0xFF94A3B8))
                                                }
                                                Spacer(Modifier.height(10.dp))
                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .clip(RoundedCornerShape(12.dp))
                                                        .background(Color(0xFFF8FAFC))
                                                        .padding(vertical = 8.dp),
                                                ) {
                                                    BalanceMiniStat("Granted", "${row.granted}", AppColors.TextPrimary, Modifier.weight(1f))
                                                    BalanceMiniStat("Available", "${row.available}", Color(0xFF059669), Modifier.weight(1f))
                                                    BalanceMiniStat("Applied", "${row.applied}", Color(0xFFD97706), Modifier.weight(1f))
                                                    BalanceMiniStat("Balance", "${row.balance}", AppColors.TextPrimary, Modifier.weight(1f))
                                                }
                                            }
                                        }
                                    }
                                }
                            } else {
                                EmployeeLeavesList(periodLeaves) { detailRecord = it }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showEmpFilterSheet) {
        val empNames = allLeaves.filter { !it.isRegularization }.map { it.employeeName }.filter { it.isNotEmpty() }.distinct().sorted()
        MobileOptionBottomSheet(
            title = "Filter by Employee",
            allLabel = "All Employees",
            selectedValue = filterEmployee,
            options = empNames.map { MobileOption<String?>(it, it) },
            onDismiss = { showEmpFilterSheet = false },
            onSelected = { filterEmployee = it },
        )
    }
    if (showTypeFilterSheet) {
        val leaveTypes = allLeaves.filter { !it.isRegularization }.map { it.leaveType }.filter { it.isNotEmpty() }.distinct().sorted()
        MobileOptionBottomSheet(
            title = "Filter by Leave Type",
            allLabel = "All Leave Types",
            selectedValue = filterLeaveType,
            options = leaveTypes.map { MobileOption<String?>(it, it) },
            onDismiss = { showTypeFilterSheet = false },
            onSelected = { filterLeaveType = it },
        )
    }
    if (showStatusFilterSheet) {
        MobileOptionBottomSheet(
            title = "Filter by Status",
            allLabel = "All Statuses",
            selectedValue = filterStatus,
            options = LeaveStatus.entries.map { MobileOption<LeaveStatus?>(it, leaveStatusStyle(it).label) },
            onDismiss = { showStatusFilterSheet = false },
            onSelected = { filterStatus = it },
        )
    }
    if (showApprovalDatePicker) {
        AppDatePickerDialog(filterDate ?: now, onDismiss = { showApprovalDatePicker = false }) { filterDate = it }
    }
    if (showEmpSelectSheet) {
        MobileOptionBottomSheet(
            title = "Select Employee",
            includeAllOption = false,
            selectedValue = selectedEmployeeKey,
            options = employees.map { MobileOption<String?>(it.key, it.name) },
            onDismiss = { showEmpSelectSheet = false },
            onSelected = { if (it != null) selectedEmployeeKey = it },
        )
    }
    if (showPeriodAnchorPicker) {
        AppDatePickerDialog(periodAnchor, onDismiss = { showPeriodAnchorPicker = false }) { picked ->
            periodAnchor = picked
            historyYear = Calendar.getInstance().apply { time = picked }.get(Calendar.YEAR)
        }
    }
    if (showPeriodRangePicker) {
        val defStart = DateFormatCompat.calendarOf(nowCal.get(Calendar.YEAR), nowCal.get(Calendar.MONTH) + 1, 1).time
        AppDateRangePickerDialog(
            initialStart = periodRange?.first ?: defStart,
            initialEnd = periodRange?.second ?: now,
            onDismiss = { showPeriodRangePicker = false },
            onRangeSelected = { s, e ->
                periodMode = EmployeePeriodMode.RANGE
                periodRange = s to e
            },
        )
    }
    if (showHistoryYearSheet) {
        val y = nowCal.get(Calendar.YEAR)
        MobileOptionBottomSheet(
            title = "Select Year",
            includeAllOption = false,
            selectedValue = historyYear,
            options = listOf(y - 1, y, y + 1).map { MobileOption<Int?>(it, "$it") },
            onDismiss = { showHistoryYearSheet = false },
            onSelected = { if (it != null) historyYear = it },
        )
    }
    if (showApplyLeaveSheet) {
        ApplyLeaveSheet(
            onDismiss = { showApplyLeaveSheet = false },
            onSubmit = { payload ->
                showApplyLeaveSheet = false
                scope.launch {
                    try {
                        api.post(ApiConfig.APPLY_LEAVE, body = payload)
                        snackbarHostState.showSnackbar("Leave request submitted")
                        loadLeaveData()
                    } catch (e: Exception) {
                        snackbarHostState.showSnackbar(e.message ?: e.toString())
                    }
                }
            },
        )
    }
    calendarDaySheetDate?.let { d ->
        val dayLeaves = allLeaves.filter { it.coversDate(d) }
        LeavesOnDateSheet(
            date = d,
            records = dayLeaves,
            onDismiss = { calendarDaySheetDate = null },
            onSelectRecord = { rec -> detailRecord = rec },
        )
    }
    detailRecord?.let { rec ->
        LeaveDetailsSheet(
            record = rec,
            canApprove = true,
            canCancel = false,
            onDismiss = { detailRecord = null },
            onStatusAction = { r, st -> updateLeaveStatus(r, st) },
            onCancel = { r -> cancelLeave(r) },
        )
    }
}

private fun filterLeavesByPeriod(
    leaves: List<LeaveRecord>,
    mode: EmployeePeriodMode,
    anchor: Date,
    range: Pair<Date, Date>?,
): List<LeaveRecord> {
    val anchorCal = Calendar.getInstance().apply { time = anchor }
    return leaves.filter { l ->
        val start = DateFormatCompat.parseIsoDate(l.startDateIso) ?: return@filter true
        val startCal = Calendar.getInstance().apply { time = start }
        when (mode) {
            EmployeePeriodMode.DAY -> startCal.get(Calendar.YEAR) == anchorCal.get(Calendar.YEAR) &&
                startCal.get(Calendar.MONTH) == anchorCal.get(Calendar.MONTH) &&
                startCal.get(Calendar.DAY_OF_MONTH) == anchorCal.get(Calendar.DAY_OF_MONTH)
            EmployeePeriodMode.MONTH -> startCal.get(Calendar.YEAR) == anchorCal.get(Calendar.YEAR) &&
                startCal.get(Calendar.MONTH) == anchorCal.get(Calendar.MONTH)
            EmployeePeriodMode.YEAR -> startCal.get(Calendar.YEAR) == anchorCal.get(Calendar.YEAR)
            EmployeePeriodMode.RANGE -> {
                if (range == null) return@filter true
                val s = DateFormatCompat.stripTime(range.first)
                val e = DateFormatCompat.stripTime(range.second)
                val t = DateFormatCompat.stripTime(start)
                !t.before(s) && !t.after(e)
            }
        }
    }
}

private fun buildEmployeeBalances(
    empLeaves: List<LeaveRecord>,
    year: Int,
    apiBalances: List<LeaveBalanceRow>,
): List<LeaveBalanceRow> {
    val defaults = linkedMapOf(
        "PL" to ("Paid Leave" to 12),
        "SL" to ("Sick Leave" to 6),
        "EML" to ("Emergency Leave" to 8),
        "CL" to ("Compensatory Leave" to 1),
        "LOP" to ("LOP (Loss of Pay)" to 0),
    )
    val apiMap = apiBalances.associateBy { it.code }
    val yearLeaves = empLeaves.filter { l ->
        val dt = DateFormatCompat.parseIsoDate(l.startDateIso) ?: return@filter true
        Calendar.getInstance().apply { time = dt }.get(Calendar.YEAR) == year
    }
    return defaults.map { (code, pair) ->
        val fromApi = apiMap[code]
        if (fromApi != null) return@map fromApi
        val approvedDays = yearLeaves.filter { it.leaveTypeCode == code && it.status == LeaveStatus.APPROVED }.sumOf { it.durationDays }
        val pendingDays = yearLeaves.filter { it.leaveTypeCode == code && it.status == LeaveStatus.PENDING }.sumOf { it.durationDays }
        val granted = pair.second
        val available = (granted - approvedDays).coerceIn(0, 999)
        val balance = (granted - approvedDays - pendingDays).coerceIn(0, 999)
        LeaveBalanceRow(code, pair.first, granted, available, pendingDays, balance)
    }
}

@Composable
private fun EmployeeLeavesList(
    leaves: List<LeaveRecord>,
    onClick: (LeaveRecord) -> Unit,
) {
    if (leaves.isEmpty()) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = Color.White,
            border = BorderStroke(1.dp, AppColors.BorderColor),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Box(Modifier.fillMaxWidth().padding(26.dp), contentAlignment = Alignment.Center) {
                Text("No leave history found for this period.", color = AppColors.TextSecondary)
            }
        }
        return
    }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        leaves.forEach { rec ->
            val meta = metaForLeaveType(rec.leaveType)
            val st = leaveStatusStyle(rec.status)
            Surface(
                onClick = { onClick(rec) },
                shape = RoundedCornerShape(16.dp),
                color = Color.White,
                border = BorderStroke(1.dp, AppColors.BorderColor),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(meta.bgColor),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Rounded.CalendarToday, contentDescription = null, modifier = Modifier.size(18.dp), tint = meta.accentColor)
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(rec.leaveType, fontSize = 14.5.sp, fontWeight = FontWeight.Bold, color = AppColors.TextPrimary)
                        Spacer(Modifier.height(2.dp))
                        Text("${formatDateRange(rec.startDateIso, rec.endDateIso)} (${rec.durationLabel})", fontSize = 12.sp, color = AppColors.TextSecondary)
                        if (rec.reason.isNotEmpty() && rec.reason != "-") {
                            Spacer(Modifier.height(2.dp))
                            Text(rec.reason, maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 12.sp, color = AppColors.TextPrimary)
                        }
                    }
                    Spacer(Modifier.width(8.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(st.bgColor)
                                .padding(horizontal = 9.dp, vertical = 3.dp),
                        ) {
                            Text(st.label, fontSize = 10.sp, fontWeight = FontWeight.ExtraBold, color = st.textColor)
                        }
                        Spacer(Modifier.width(4.dp))
                        Icon(Icons.Rounded.ChevronRight, contentDescription = null, modifier = Modifier.size(18.dp), tint = AppColors.TextSecondary)
                    }
                }
            }
        }
    }
}

@Composable
private fun LeaveSegmentTab(
    icon: ImageVector,
    label: String,
    badgeCount: Int = 0,
    isActive: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(20.dp))
            .background(if (isActive) AppColors.SlateAction else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 7.dp),
        contentAlignment = Alignment.Center,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(15.dp), tint = if (isActive) Color.White else AppColors.SlateAction)
            Spacer(Modifier.width(5.dp))
            Text(
                text = label,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                fontSize = 10.5.sp,
                lineHeight = 12.sp,
                fontWeight = FontWeight.Bold,
                color = if (isActive) Color.White else AppColors.SlateAction,
            )
            if (badgeCount > 0) {
                Spacer(Modifier.width(4.dp))
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (isActive) Color.White else AppColors.SlateAction)
                        .padding(horizontal = 5.dp, vertical = 1.dp),
                ) {
                    Text(
                        text = "$badgeCount",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = if (isActive) AppColors.SlateAction else Color.White,
                    )
                }
            }
        }
    }
}

@Composable
private fun TeamLeaveRequestCard(record: LeaveRecord, onClick: () -> Unit) {
    val statusStyle = leaveStatusStyle(record.status)
    val typeMeta = metaForLeaveType(record.leaveType)
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = Color.White,
        border = BorderStroke(1.dp, AppColors.BorderColor),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(typeMeta.bgColor.copy(alpha = 0.75f)),
                contentAlignment = Alignment.Center,
            ) {
                Text(record.initials, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = typeMeta.accentColor)
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = record.employeeName,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = AppColors.TextPrimary,
                        modifier = Modifier.weight(1f),
                    )
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(statusStyle.bgColor)
                            .padding(horizontal = 9.dp, vertical = 3.dp),
                    ) {
                        Text(statusStyle.label, fontSize = 10.sp, fontWeight = FontWeight.ExtraBold, color = statusStyle.textColor)
                    }
                }
                Spacer(Modifier.height(3.dp))
                Text("${formatDateRange(record.startDateIso, record.endDateIso)} (${record.durationLabel})", fontSize = 12.sp, color = AppColors.TextSecondary)
                Spacer(Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.CalendarToday, contentDescription = null, modifier = Modifier.size(13.dp), tint = typeMeta.accentColor)
                    Spacer(Modifier.width(5.dp))
                    Text(
                        text = "${record.leaveType} • ${record.reason}",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = AppColors.TextPrimary,
                    )
                }
            }
            Spacer(Modifier.width(4.dp))
            Icon(Icons.Rounded.ChevronRight, contentDescription = null, modifier = Modifier.size(18.dp), tint = AppColors.TextSecondary)
        }
    }
}

@Composable
private fun BalanceMiniStat(label: String, value: String, color: Color, modifier: Modifier = Modifier) {
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, fontSize = 10.5.sp, color = AppColors.TextSecondary)
        Spacer(Modifier.height(2.dp))
        Text(value, fontSize = 14.5.sp, fontWeight = FontWeight.ExtraBold, color = color)
    }
}

@Composable
private fun BalanceStatCol(label: String, value: String, color: Color, modifier: Modifier = Modifier) {
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, fontSize = 11.5.sp, color = AppColors.TextSecondary)
        Spacer(Modifier.height(4.dp))
        Text(value, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold, color = color)
    }
}

@Composable
private fun DotLegend(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(modifier = Modifier.size(10.dp).clip(CircleShape).background(color))
        Spacer(Modifier.width(5.dp))
        Text(label, fontSize = 11.5.sp, color = AppColors.TextSecondary)
    }
}

@Composable
private fun LeaveWeekdayHeader(label: String, isSunday: Boolean, modifier: Modifier = Modifier) {
    Text(
        text = label,
        textAlign = TextAlign.Center,
        fontSize = 10.5.sp,
        fontWeight = FontWeight.Bold,
        color = if (isSunday) Color(0xFFE11D48) else AppColors.TextSecondary,
        modifier = modifier,
    )
}

@Composable
private fun CalendarChip(text: String, bg: Color, fg: Color, hasBorder: Boolean = false) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(4.dp))
            .background(bg)
            .then(if (hasBorder) Modifier.border(0.7.dp, fg.copy(alpha = 0.45f), RoundedCornerShape(4.dp)) else Modifier)
            .padding(horizontal = 3.dp, vertical = 2.dp),
    ) {
        Text(text, maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 8.5.sp, fontWeight = FontWeight.Bold, color = fg)
    }
}

@Composable
private fun PeriodChip(label: String, isActive: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(if (isActive) AppColors.SlateAction else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(vertical = 7.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = if (isActive) Color.White else AppColors.TextPrimary)
    }
}
