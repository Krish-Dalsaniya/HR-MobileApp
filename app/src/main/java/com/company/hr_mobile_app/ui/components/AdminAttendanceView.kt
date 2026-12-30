package com.company.hr_mobile_app.ui.components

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ListAlt
import androidx.compose.material.icons.automirrored.rounded.Login
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.outlined.Business
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.DateRange
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.rounded.AccessTime
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.company.hr_mobile_app.config.ApiConfig
import com.company.hr_mobile_app.data.network.ApiClient
import com.company.hr_mobile_app.data.network.asStringOrEmpty
import com.company.hr_mobile_app.data.network.extractMapList
import com.company.hr_mobile_app.models.AttendanceCode
import com.company.hr_mobile_app.models.AttendanceEmployee
import com.company.hr_mobile_app.models.AttendanceLogEntry
import com.company.hr_mobile_app.models.badgeStyleFor
import com.company.hr_mobile_app.ui.theme.AppColors
import com.company.hr_mobile_app.utils.CsvExporter
import com.company.hr_mobile_app.utils.DateFormatCompat
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import java.util.Calendar
import java.util.Date
import java.util.Locale

private enum class AttendanceViewTab { MUSTER, DAILY_LOGS }

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AdminAttendanceView(
    api: ApiClient,
    initialDate: Date = Date(),
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    val now = remember(initialDate) { initialDate }
    val initCal = remember(now) { Calendar.getInstance().apply { time = now } }

    var activeTab by remember { mutableStateOf(AttendanceViewTab.MUSTER) }

    var companies by remember { mutableStateOf<List<String>>(emptyList()) }
    var departments by remember { mutableStateOf<List<String>>(emptyList()) }
    var selectedCompany by remember { mutableStateOf<String?>(null) }
    var selectedDepartment by remember { mutableStateOf<String?>(null) }

    var employees by remember { mutableStateOf<List<AttendanceEmployee>>(emptyList()) }
    var holidayDates by remember { mutableStateOf<Set<String>>(emptySet()) }

    var musterYear by remember { mutableStateOf(initCal.get(Calendar.YEAR)) }
    var musterMonth1Based by remember { mutableStateOf(initCal.get(Calendar.MONTH) + 1) }
    var musterLoading by remember { mutableStateOf(true) }
    var musterError by remember { mutableStateOf<String?>(null) }
    var musterMatrix by remember { mutableStateOf<Map<String, Map<String, AttendanceLogEntry>>>(emptyMap()) }
    val musterScrollState = rememberScrollState()
    val density = LocalDensity.current

    var startDate by remember { mutableStateOf(DateFormatCompat.stripTime(now)) }
    var endDate by remember { mutableStateOf<Date?>(null) }
    var logsLoading by remember { mutableStateOf(false) }
    var logsError by remember { mutableStateOf<String?>(null) }
    var dailyLogs by remember { mutableStateOf<List<AttendanceLogEntry>>(emptyList()) }
    var searchQuery by remember { mutableStateOf("") }
    var isRefreshing by remember { mutableStateOf(false) }

    var showCompanySheet by remember { mutableStateOf(false) }
    var showDeptSheet by remember { mutableStateOf(false) }
    var showMusterMonthPicker by remember { mutableStateOf(false) }
    var showStartPicker by remember { mutableStateOf(false) }
    var showEndPicker by remember { mutableStateOf(false) }
    var showLegendDialog by remember { mutableStateOf(false) }
    var detailLog by remember { mutableStateOf<AttendanceLogEntry?>(null) }

    fun collectNames(rawList: Any?, target: MutableSet<String>) {
        if (rawList !is List<*>) return
        for (item in rawList) {
            if (item is String && item.trim().isNotEmpty()) {
                target.add(item.trim())
            } else if (item is Map<*, *>) {
                val name = (item["name"] ?: item["company_name"] ?: item["department_name"] ?: item["title"])
                    .asStringOrEmpty()
                if (name.isNotEmpty()) target.add(name)
            }
        }
    }

    suspend fun loadMetadataAndMasters() {
        try {
            coroutineScope {
                val metaDef = async { runCatching { api.get(ApiConfig.HR_METADATA) }.getOrNull() }
                val toEmpDef = async { runCatching { api.get(ApiConfig.TEAM_OFFICE_EMPLOYEES) }.getOrDefault(emptyList<Any>()) }
                val hrEmpDef = async { runCatching { api.get(ApiConfig.EMPLOYEES) }.getOrDefault(emptyList<Any>()) }
                val holDef = async { runCatching { api.get(ApiConfig.HOLIDAYS) }.getOrDefault(emptyList<Any>()) }

                val meta = metaDef.await()
                val toEmps = extractMapList(toEmpDef.await())
                val hrEmps = extractMapList(hrEmpDef.await())
                val holidays = extractMapList(holDef.await())

                val empSource = toEmps.ifEmpty { hrEmps }
                val empMap = LinkedHashMap<String, AttendanceEmployee>()
                for (raw in empSource) {
                    val emp = AttendanceEmployee.fromMap(raw)
                    empMap[emp.key] = emp
                }

                val companySet = companies.toMutableSet()
                val deptSet = departments.toMutableSet()
                if (meta is Map<*, *>) {
                    collectNames(meta["companies"], companySet)
                    collectNames(meta["departments"], deptSet)
                }
                for (emp in empMap.values) {
                    if (emp.company.isNotEmpty()) companySet.add(emp.company)
                    if (emp.department.isNotEmpty()) deptSet.add(emp.department)
                }

                val holSet = HashSet<String>()
                for (h in holidays) {
                    val iso = DateFormatCompat.normalizeIsoDate(h["date"] ?: h["holiday_date"] ?: h["date_str"])
                    if (iso.isNotEmpty()) holSet.add(iso)
                }

                employees = empMap.values.sortedBy { it.name.lowercase(Locale.US) }
                companies = companySet.sorted()
                departments = deptSet.sorted()
                holidayDates = holSet
            }
        } catch (_: Exception) {
        }
    }

    suspend fun loadMusterMonth() {
        musterLoading = true
        musterError = null
        val daysInMonth = DateFormatCompat.daysInMonth(musterYear, musterMonth1Based)
        val startIso = DateFormatCompat.formatIso(musterYear, musterMonth1Based, 1)
        val endIso = DateFormatCompat.formatIso(musterYear, musterMonth1Based, daysInMonth)

        try {
            val res = api.get(
                ApiConfig.TEAM_OFFICE_MONTHLY_ATTENDANCE,
                queryParams = mapOf(
                    "start_date" to startIso,
                    "end_date" to endIso,
                    "include_absent" to "true",
                ),
            )
            val rows = extractMapList(res)
            val matrix = LinkedHashMap<String, MutableMap<String, AttendanceLogEntry>>()
            val discovered = employees.associateBy { it.key }.toMutableMap()
            val companySet = companies.toMutableSet()
            val deptSet = departments.toMutableSet()

            for (r in rows) {
                val entry = AttendanceLogEntry.fromMap(r)
                if (entry.dateIso.isEmpty()) continue
                matrix.getOrPut(entry.employeeKey) { LinkedHashMap() }[entry.dateIso] = entry
                if (!discovered.containsKey(entry.employeeKey)) {
                    discovered[entry.employeeKey] = AttendanceEmployee(
                        key = entry.employeeKey,
                        code = entry.code,
                        name = entry.name,
                        company = entry.company,
                        department = entry.department,
                    )
                }
                if (entry.company.isNotEmpty()) companySet.add(entry.company)
                if (entry.department.isNotEmpty()) deptSet.add(entry.department)
            }

            musterMatrix = matrix
            employees = discovered.values.sortedBy { it.name.lowercase(Locale.US) }
            companies = companySet.sorted()
            departments = deptSet.sorted()
            musterLoading = false

            val nowCal = Calendar.getInstance().apply { time = now }
            val isCurrentMonth = musterYear == nowCal.get(Calendar.YEAR) &&
                musterMonth1Based == (nowCal.get(Calendar.MONTH) + 1)
            val targetDay = if (isCurrentMonth) (nowCal.get(Calendar.DAY_OF_MONTH) - 6).coerceIn(0, 24) else 0
            val targetPx = with(density) { (targetDay * 46).dp.roundToPx() }
            musterScrollState.scrollTo(targetPx.coerceIn(0, musterScrollState.maxValue))
        } catch (e: Exception) {
            musterError = e.message ?: e.toString()
            musterLoading = false
        }
    }

    suspend fun loadDailyLogs() {
        logsLoading = true
        logsError = null
        val effectiveEnd = endDate ?: startDate
        try {
            val res = api.get(
                ApiConfig.TEAM_OFFICE_MONTHLY_ATTENDANCE,
                queryParams = mapOf(
                    "start_date" to DateFormatCompat.formatDateIso(startDate),
                    "end_date" to DateFormatCompat.formatDateIso(effectiveEnd),
                    "include_absent" to "true",
                ),
            )
            val rows = extractMapList(res)
            val entries = rows.map { AttendanceLogEntry.fromMap(it) }
                .sortedWith(compareByDescending<AttendanceLogEntry> { it.late }.thenBy { it.name.lowercase(Locale.US) })

            val companySet = companies.toMutableSet()
            val deptSet = departments.toMutableSet()
            for (e in entries) {
                if (e.company.isNotEmpty()) companySet.add(e.company)
                if (e.department.isNotEmpty()) deptSet.add(e.department)
            }
            dailyLogs = entries
            companies = companySet.sorted()
            departments = deptSet.sorted()
            logsLoading = false
        } catch (e: Exception) {
            logsError = e.message ?: e.toString()
            logsLoading = false
        }
    }

    LaunchedEffect(Unit) {
        coroutineScope {
            launch { loadMetadataAndMasters() }
            launch { loadMusterMonth() }
            launch { loadDailyLogs() }
        }
    }

    val filteredEmployees = remember(employees, selectedCompany, selectedDepartment) {
        employees.filter { e ->
            if (selectedCompany != null && e.company != selectedCompany) return@filter false
            if (selectedDepartment != null && e.department != selectedDepartment) return@filter false
            true
        }
    }

    val filteredDailyLogs = remember(dailyLogs, selectedCompany, selectedDepartment, searchQuery) {
        val q = searchQuery.trim().lowercase(Locale.US)
        dailyLogs.filter { log ->
            if (selectedCompany != null && log.company != selectedCompany) return@filter false
            if (selectedDepartment != null && log.department != selectedDepartment) return@filter false
            if (q.isNotEmpty()) {
                val mName = log.name.lowercase(Locale.US).contains(q)
                val mCode = log.code.lowercase(Locale.US).contains(q)
                val mDept = log.department.lowercase(Locale.US).contains(q)
                if (!mName && !mCode && !mDept) return@filter false
            }
            true
        }
    }

    fun exportDailyLogsCsv() {
        val rows = filteredDailyLogs
        if (rows.isEmpty()) {
            scope.launch { snackbarHostState.showSnackbar("No daily logs to export") }
            return
        }
        fun esc(v: String) = "\"${v.replace("\"", "\"\"")}\""
        val sb = StringBuilder()
        sb.appendLine("Code,Employee,Company,Department,Date,Status,Clock In,Clock Out,Work Hours,Late,Early,Break,OT")
        for (r in rows) {
            sb.appendLine(
                listOf(
                    esc(r.code),
                    esc(r.name),
                    esc(r.company),
                    esc(r.department),
                    esc(r.dateIso),
                    esc(badgeStyleFor(r.statusCode).fullLabel),
                    esc(r.clockIn),
                    esc(r.clockOut),
                    esc(r.workHours),
                    esc(r.late),
                    esc(r.early),
                    esc(r.breakTime),
                    esc(r.ot),
                ).joinToString(","),
            )
        }
        val startStr = DateFormatCompat.formatDateIso(startDate)
        val endStr = endDate?.let { "_to_${DateFormatCompat.formatDateIso(it)}" } ?: ""
        val filename = "attendance_logs_$startStr$endStr.csv"
        val msg = CsvExporter.exportCsvFile(context, filename, sb.toString())
        scope.launch { snackbarHostState.showSnackbar(msg) }
    }

    val isDailyLogs = activeTab == AttendanceViewTab.DAILY_LOGS

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        containerColor = AppColors.SurfaceBg,
    ) { _ ->
        PullToRefreshBox(
            isRefreshing = isRefreshing,
            onRefresh = {
                scope.launch {
                    isRefreshing = true
                    if (isDailyLogs) loadDailyLogs() else loadMusterMonth()
                    isRefreshing = false
                }
            },
            modifier = Modifier.fillMaxSize(),
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, top = 14.dp, end = 16.dp, bottom = 28.dp),
            ) {
                // Header
                item {
                    Row(verticalAlignment = Alignment.Top) {
                        Icon(
                            Icons.Rounded.AccessTime,
                            contentDescription = null,
                            tint = AppColors.TextPrimary,
                            modifier = Modifier
                                .padding(top = 2.dp)
                                .size(26.dp),
                        )
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Attendance Overview",
                                fontSize = 21.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = AppColors.TextPrimary,
                                letterSpacing = (-0.4).sp,
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = "Monthly TeamOffice attendance muster across all employees",
                                fontSize = 12.5.sp,
                                color = AppColors.TextSecondary,
                            )
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                }

                // Mode Switcher + Export Excel
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Surface(
                            shape = RoundedCornerShape(24.dp),
                            color = Color.White,
                            border = BorderStroke(1.dp, AppColors.BorderColor),
                            modifier = Modifier.weight(1f),
                        ) {
                            Row(modifier = Modifier.padding(3.dp)) {
                                AdminSegmentButton(
                                    icon = Icons.Outlined.CalendarMonth,
                                    label = "Muster",
                                    isActive = !isDailyLogs,
                                    onClick = { activeTab = AttendanceViewTab.MUSTER },
                                    modifier = Modifier.weight(1f),
                                )
                                AdminSegmentButton(
                                    icon = Icons.AutoMirrored.Rounded.ListAlt,
                                    label = "Daily Logs",
                                    isActive = isDailyLogs,
                                    onClick = { activeTab = AttendanceViewTab.DAILY_LOGS },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                        if (isDailyLogs) {
                            Spacer(Modifier.width(8.dp))
                            Button(
                                onClick = { exportDailyLogsCsv() },
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = Color(0xFF059669),
                                    contentColor = Color.White,
                                ),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 11.dp),
                            ) {
                                Icon(Icons.Outlined.Description, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(5.dp))
                                Text("Export Excel", fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                }

                if (!isDailyLogs) {
                    // MUSTER VIEW
                    item {
                        val monthCal = DateFormatCompat.calendarOf(musterYear, musterMonth1Based, 1)
                        val monthLabel = DateFormatCompat.formatDate(monthCal.time, "MMMM yyyy")

                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = Color.White,
                            border = BorderStroke(1.dp, AppColors.BorderColor),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(46.dp),
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(onClick = {
                                    val c = DateFormatCompat.calendarOf(musterYear, musterMonth1Based, 1)
                                    c.add(Calendar.MONTH, -1)
                                    musterYear = c.get(Calendar.YEAR)
                                    musterMonth1Based = c.get(Calendar.MONTH) + 1
                                    scope.launch { loadMusterMonth() }
                                }) {
                                    Icon(Icons.Rounded.ChevronLeft, contentDescription = "Previous Month")
                                }
                                Row(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clickable { showMusterMonthPicker = true },
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(Icons.Rounded.CalendarToday, contentDescription = null, modifier = Modifier.size(16.dp), tint = AppColors.TextPrimary)
                                    Spacer(Modifier.width(8.dp))
                                    Text(monthLabel, fontSize = 14.5.sp, fontWeight = FontWeight.Bold, color = AppColors.TextPrimary)
                                }
                                IconButton(onClick = {
                                    val c = DateFormatCompat.calendarOf(musterYear, musterMonth1Based, 1)
                                    c.add(Calendar.MONTH, 1)
                                    musterYear = c.get(Calendar.YEAR)
                                    musterMonth1Based = c.get(Calendar.MONTH) + 1
                                    scope.launch { loadMusterMonth() }
                                }) {
                                    Icon(Icons.Rounded.ChevronRight, contentDescription = "Next Month")
                                }
                            }
                        }
                        Spacer(Modifier.height(10.dp))

                        Row(modifier = Modifier.horizontalScroll(rememberScrollState())) {
                            MobileFilterChip(
                                label = selectedCompany ?: "All Companies",
                                icon = Icons.Outlined.Business,
                                isActive = selectedCompany != null,
                                onTap = { showCompanySheet = true },
                                onClear = if (selectedCompany != null) ({ selectedCompany = null }) else null,
                            )
                            Spacer(Modifier.width(8.dp))
                            MobileFilterChip(
                                label = selectedDepartment ?: "All Departments",
                                icon = Icons.Outlined.Layers,
                                isActive = selectedDepartment != null,
                                onTap = { showDeptSheet = true },
                                onClear = if (selectedDepartment != null) ({ selectedDepartment = null }) else null,
                            )
                        }
                        Spacer(Modifier.height(10.dp))

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            FlowRow(
                                modifier = Modifier.weight(1f),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                LegendPill(AttendanceCode.PRESENT, "Present")
                                LegendPill(AttendanceCode.UNKNOWN, "Unknown")
                                LegendPill(AttendanceCode.HALF_DAY, "Half Day")
                                LegendPill(AttendanceCode.LATE, "Late")
                            }
                            Spacer(Modifier.width(6.dp))
                            Surface(
                                onClick = { showLegendDialog = true },
                                shape = RoundedCornerShape(12.dp),
                                color = Color.White,
                                border = BorderStroke(1.dp, AppColors.BorderColor),
                                modifier = Modifier.size(width = 28.dp, height = 24.dp),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(Icons.Rounded.MoreHoriz, contentDescription = "Legend", tint = AppColors.TextSecondary, modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                        Spacer(Modifier.height(10.dp))

                        when {
                            musterLoading -> StatusCard {
                                Box(Modifier.fillMaxWidth().padding(36.dp), contentAlignment = Alignment.Center) {
                                    CircularProgressIndicator()
                                }
                            }
                            musterError != null -> StatusCard {
                                ErrorStateBox(musterError!!) { scope.launch { loadMusterMonth() } }
                            }
                            filteredEmployees.isEmpty() -> StatusCard {
                                Box(Modifier.fillMaxWidth().padding(28.dp), contentAlignment = Alignment.Center) {
                                    Text("No employees match the selected filters.", color = AppColors.TextSecondary)
                                }
                            }
                            else -> MusterGridCard(
                                employees = filteredEmployees,
                                year = musterYear,
                                month1Based = musterMonth1Based,
                                now = now,
                                holidayDates = holidayDates,
                                musterMatrix = musterMatrix,
                                horizontalScrollState = musterScrollState,
                                onCellClick = { detailLog = it },
                            )
                        }
                    }
                } else {
                    // DAILY LOGS VIEW
                    item {
                        val startLabel = DateFormatCompat.formatDate(startDate, "dd/MM/yyyy")
                        val endLabel = endDate?.let { DateFormatCompat.formatDate(it, "dd/MM/yyyy") }

                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            placeholder = { Text("Search by name or code...", fontSize = 13.5.sp, color = AppColors.TextSecondary) },
                            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, modifier = Modifier.size(20.dp)) },
                            trailingIcon = if (searchQuery.isNotEmpty()) {
                                {
                                    IconButton(onClick = { searchQuery = "" }) {
                                        Icon(Icons.Rounded.Close, contentDescription = "Clear", modifier = Modifier.size(18.dp))
                                    }
                                }
                            } else null,
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = Color.White,
                                unfocusedContainerColor = Color.White,
                                focusedBorderColor = AppColors.PrimaryLight,
                                unfocusedBorderColor = AppColors.BorderColor,
                            ),
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Spacer(Modifier.height(10.dp))

                        Row(modifier = Modifier.horizontalScroll(rememberScrollState())) {
                            MobileFilterChip(
                                label = startLabel,
                                icon = Icons.Rounded.CalendarToday,
                                isActive = true,
                                onTap = { showStartPicker = true },
                            )
                            Spacer(Modifier.width(8.dp))
                            MobileFilterChip(
                                label = endLabel ?: "End Date",
                                icon = Icons.Outlined.DateRange,
                                isActive = endDate != null,
                                onTap = { showEndPicker = true },
                                onClear = if (endDate != null) ({
                                    endDate = null
                                    scope.launch { loadDailyLogs() }
                                }) else null,
                            )
                            Spacer(Modifier.width(8.dp))
                            MobileFilterChip(
                                label = selectedCompany ?: "All Companies",
                                icon = Icons.Outlined.Business,
                                isActive = selectedCompany != null,
                                onTap = { showCompanySheet = true },
                                onClear = if (selectedCompany != null) ({ selectedCompany = null }) else null,
                            )
                            Spacer(Modifier.width(8.dp))
                            MobileFilterChip(
                                label = selectedDepartment ?: "All Departments",
                                icon = Icons.Outlined.Layers,
                                isActive = selectedDepartment != null,
                                onTap = { showDeptSheet = true },
                                onClear = if (selectedDepartment != null) ({ selectedDepartment = null }) else null,
                            )
                        }
                        Spacer(Modifier.height(12.dp))

                        when {
                            logsLoading -> StatusCard {
                                Box(Modifier.fillMaxWidth().padding(36.dp), contentAlignment = Alignment.Center) {
                                    CircularProgressIndicator()
                                }
                            }
                            logsError != null -> StatusCard {
                                ErrorStateBox(logsError!!) { scope.launch { loadDailyLogs() } }
                            }
                            filteredDailyLogs.isEmpty() -> StatusCard {
                                Box(Modifier.fillMaxWidth().padding(28.dp), contentAlignment = Alignment.Center) {
                                    Text(
                                        "No daily attendance logs found for the selected filters.",
                                        textAlign = TextAlign.Center,
                                        color = AppColors.TextSecondary,
                                    )
                                }
                            }
                            else -> Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                filteredDailyLogs.forEach { log ->
                                    DailyLogRowCard(log = log, onClick = { detailLog = log })
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCompanySheet) {
        MobileOptionBottomSheet(
            title = "Select Company",
            allLabel = "All Companies",
            selectedValue = selectedCompany,
            options = companies.map { MobileOption<String?>(it, it) },
            onDismiss = { showCompanySheet = false },
            onSelected = { selectedCompany = it },
        )
    }
    if (showDeptSheet) {
        MobileOptionBottomSheet(
            title = "Select Department",
            allLabel = "All Departments",
            selectedValue = selectedDepartment,
            options = departments.map { MobileOption<String?>(it, it) },
            onDismiss = { showDeptSheet = false },
            onSelected = { selectedDepartment = it },
        )
    }
    if (showMusterMonthPicker) {
        AppDatePickerDialog(
            initialDate = DateFormatCompat.calendarOf(musterYear, musterMonth1Based, 1).time,
            onDismiss = { showMusterMonthPicker = false },
            onDateSelected = { picked ->
                val c = Calendar.getInstance().apply { time = picked }
                musterYear = c.get(Calendar.YEAR)
                musterMonth1Based = c.get(Calendar.MONTH) + 1
                scope.launch { loadMusterMonth() }
            },
        )
    }
    if (showStartPicker) {
        AppDatePickerDialog(
            initialDate = startDate,
            onDismiss = { showStartPicker = false },
            onDateSelected = { picked ->
                startDate = picked
                val curEnd = endDate
                if (curEnd != null && curEnd.before(startDate)) {
                    endDate = startDate
                }
                scope.launch { loadDailyLogs() }
            },
        )
    }
    if (showEndPicker) {
        AppDatePickerDialog(
            initialDate = endDate ?: startDate,
            minDate = startDate,
            onDismiss = { showEndPicker = false },
            onDateSelected = { picked ->
                endDate = picked
                scope.launch { loadDailyLogs() }
            },
        )
    }
    if (showLegendDialog) {
        FullLegendDialog(onDismiss = { showLegendDialog = false })
    }
    detailLog?.let { log ->
        DailyLogDetailSheet(log = log, onDismiss = { detailLog = null })
    }
}

@Composable
private fun MusterGridCard(
    employees: List<AttendanceEmployee>,
    year: Int,
    month1Based: Int,
    now: Date,
    holidayDates: Set<String>,
    musterMatrix: Map<String, Map<String, AttendanceLogEntry>>,
    horizontalScrollState: androidx.compose.foundation.ScrollState,
    onCellClick: (AttendanceLogEntry) -> Unit,
) {
    val daysInMonth = DateFormatCompat.daysInMonth(year, month1Based)
    val weekdays = listOf("M", "T", "W", "T", "F", "S", "S")
    val todayIso = DateFormatCompat.formatDateIso(now)
    val todayOnly = DateFormatCompat.stripTime(now)

    val empColWidth = 136.dp
    val dayColWidth = 46.dp
    val headerHeight = 46.dp
    val rowHeight = 52.dp

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = Color.White,
        border = BorderStroke(1.dp, AppColors.BorderColor),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(modifier = Modifier.fillMaxWidth()) {
            // Sticky Left Employee Column
            Column(modifier = Modifier.width(empColWidth)) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(headerHeight)
                        .background(Color(0xFFF8FAFC))
                        .border(0.5.dp, AppColors.BorderColor)
                        .padding(horizontal = 12.dp),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    Text(
                        text = "Employee",
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = AppColors.TextPrimary,
                    )
                }
                employees.forEach { emp ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(rowHeight)
                            .background(Color.White)
                            .border(0.5.dp, Color(0xFFF1F5F9))
                            .padding(horizontal = 12.dp),
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Text(
                            text = emp.name,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = AppColors.TextPrimary,
                        )
                        Text(
                            text = emp.code,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            fontSize = 11.sp,
                            color = AppColors.TextSecondary,
                        )
                    }
                }
            }

            // Scrollable Day Matrix
            Row(
                modifier = Modifier
                    .weight(1f)
                    .horizontalScroll(horizontalScrollState),
            ) {
                Column(modifier = Modifier.width(dayColWidth * daysInMonth)) {
                    // Header row
                    Row {
                        for (dayNum in 1..daysInMonth) {
                            val cal = DateFormatCompat.calendarOf(year, month1Based, dayNum)
                            val iso = DateFormatCompat.formatIso(year, month1Based, dayNum)
                            val dow = cal.get(Calendar.DAY_OF_WEEK)
                            val isSunday = dow == Calendar.SUNDAY
                            val isToday = iso == todayIso
                            val mondayBasedIdx = if (dow == Calendar.SUNDAY) 6 else dow - Calendar.MONDAY
                            val letter = weekdays[mondayBasedIdx]

                            Column(
                                modifier = Modifier
                                    .width(dayColWidth)
                                    .height(headerHeight)
                                    .background(if (isToday) Color(0xFFFFF1F2) else Color(0xFFF8FAFC))
                                    .border(0.5.dp, Color(0xFFF1F5F9)),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center,
                            ) {
                                Text(
                                    text = "$dayNum",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isToday || isSunday) Color(0xFFE11D48) else AppColors.TextPrimary,
                                )
                                Text(
                                    text = letter,
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (isSunday) Color(0xFFE11D48) else AppColors.TextSecondary,
                                )
                            }
                        }
                    }

                    // Employee rows
                    employees.forEach { emp ->
                        val empLogs = musterMatrix[emp.key].orEmpty()
                        Row {
                            for (dayNum in 1..daysInMonth) {
                                val cal = DateFormatCompat.calendarOf(year, month1Based, dayNum)
                                val iso = DateFormatCompat.formatIso(year, month1Based, dayNum)
                                val existing = empLogs[iso]
                                val cellLog = existing ?: run {
                                    val isSunday = cal.get(Calendar.DAY_OF_WEEK) == Calendar.SUNDAY
                                    val isHoliday = holidayDates.contains(iso)
                                    val isFuture = cal.time.after(todayOnly)
                                    val fallback = when {
                                        isSunday || isHoliday -> AttendanceCode.OFF
                                        isFuture -> AttendanceCode.FUTURE
                                        else -> AttendanceCode.UNKNOWN
                                    }
                                    AttendanceLogEntry.synthetic(emp, iso, fallback)
                                }
                                val badge = badgeStyleFor(cellLog.statusCode)
                                Box(
                                    modifier = Modifier
                                        .width(dayColWidth)
                                        .height(rowHeight)
                                        .background(badge.bgColor.copy(alpha = 0.62f))
                                        .border(0.5.dp, Color(0xFFF1F5F9))
                                        .clickable { onCellClick(cellLog) },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = badge.shortCode,
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = badge.textColor,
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

@Composable
private fun DailyLogRowCard(log: AttendanceLogEntry, onClick: () -> Unit) {
    val badge = badgeStyleFor(log.statusCode)
    val avatarColors = avatarColorsFor(log.name)

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(18.dp),
        color = Color.White,
        border = BorderStroke(1.dp, AppColors.BorderColor),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(CircleShape)
                        .background(avatarColors.first),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(log.initials, fontSize = 13.sp, fontWeight = FontWeight.ExtraBold, color = avatarColors.second)
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = log.name,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = AppColors.TextPrimary,
                    )
                    Spacer(Modifier.height(2.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(log.code, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = AppColors.TextSecondary)
                        if (log.department.isNotEmpty()) {
                            Text("  •  ", fontSize = 12.sp, color = AppColors.TextSecondary)
                            Text(
                                text = log.department,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                fontSize = 12.sp,
                                color = AppColors.TextSecondary,
                            )
                        }
                    }
                }
                Spacer(Modifier.width(8.dp))
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(badge.bgColor)
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                ) {
                    Text(badge.fullLabel, fontSize = 10.5.sp, fontWeight = FontWeight.ExtraBold, color = badge.textColor)
                }
                Spacer(Modifier.width(4.dp))
                Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = Color(0xFF94A3B8), modifier = Modifier.size(20.dp))
            }
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0xFFF8FAFC))
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.AutoMirrored.Rounded.Login, contentDescription = null, tint = Color(0xFF16A34A), modifier = Modifier.size(14.dp))
                Spacer(Modifier.width(5.dp))
                Text(log.clockIn, fontSize = 12.5.sp, fontWeight = FontWeight.Bold, color = AppColors.TextPrimary)
                Spacer(Modifier.width(14.dp))
                Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null, tint = Color(0xFFDC2626), modifier = Modifier.size(14.dp))
                Spacer(Modifier.width(5.dp))
                Text(log.clockOut, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, color = AppColors.TextSecondary)
                Spacer(Modifier.weight(1f))
                Icon(
                    Icons.Rounded.AccessTime,
                    contentDescription = null,
                    tint = if (log.hasNonZeroLate) Color(0xFFD97706) else AppColors.TextSecondary,
                    modifier = Modifier.size(14.dp),
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    text = log.late,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (log.hasNonZeroLate) Color(0xFFD97706) else AppColors.TextSecondary,
                )
            }
        }
    }
}

@Composable
private fun FullLegendDialog(onDismiss: () -> Unit) {
    val items = listOf(
        AttendanceCode.PRESENT,
        AttendanceCode.LATE,
        AttendanceCode.HALF_DAY,
        AttendanceCode.UNKNOWN,
        AttendanceCode.ABSENT,
        AttendanceCode.LEAVE,
        AttendanceCode.OFF,
    )
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Attendance Legend", fontSize = 17.sp, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items.forEach { c ->
                    val s = badgeStyleFor(c)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(width = 40.dp, height = 26.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(s.bgColor),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(s.shortCode, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold, color = s.textColor)
                        }
                        Spacer(Modifier.width(12.dp))
                        Text(s.fullLabel, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = AppColors.TextPrimary)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        },
    )
}

@Composable
private fun AdminSegmentButton(
    icon: ImageVector,
    label: String,
    isActive: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(20.dp))
            .background(if (isActive) AppColors.SlateAction else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(vertical = 9.dp, horizontal = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, contentDescription = null, tint = if (isActive) Color.White else AppColors.SlateAction, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text(
                text = label,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.Bold,
                color = if (isActive) Color.White else AppColors.SlateAction,
            )
        }
    }
}

@Composable
private fun LegendPill(code: AttendanceCode, label: String) {
    val style = badgeStyleFor(code)
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(5.dp))
                .background(style.bgColor)
                .padding(horizontal = 6.dp, vertical = 2.dp),
        ) {
            Text(style.shortCode, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, color = style.textColor)
        }
        Spacer(Modifier.width(4.dp))
        Text(label, fontSize = 11.5.sp, fontWeight = FontWeight.Medium, color = AppColors.TextSecondary)
    }
}

@Composable
private fun StatusCard(content: @Composable () -> Unit) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = Color.White,
        border = BorderStroke(1.dp, AppColors.BorderColor),
        modifier = Modifier.fillMaxWidth(),
    ) {
        content()
    }
}

@Composable
private fun ErrorStateBox(message: String, onRetry: () -> Unit) {
    Column(
        modifier = Modifier.padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(Icons.Outlined.ErrorOutline, contentDescription = null, tint = Color(0xFFDC2626), modifier = Modifier.size(32.dp))
        Spacer(Modifier.height(8.dp))
        Text(message, textAlign = TextAlign.Center, fontSize = 13.sp, color = AppColors.TextSecondary)
        Spacer(Modifier.height(12.dp))
        OutlinedButton(onClick = onRetry) {
            Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text("Retry")
        }
    }
}

private fun avatarColorsFor(name: String): Pair<Color, Color> {
    val palette = listOf(
        Color(0xFFD1FAE5) to Color(0xFF047857),
        Color(0xFFDBEAFE) to Color(0xFF1D4ED8),
        Color(0xFFE0E7FF) to Color(0xFF4338CA),
        Color(0xFFF3E8FF) to Color(0xFF6D28D9),
        Color(0xFFFEF3C7) to Color(0xFFB45309),
    )
    val idx = if (name.isEmpty()) 0 else name[0].code % palette.size
    return palette[idx]
}
