package com.company.hr_mobile_app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ListAlt
import androidx.compose.material.icons.automirrored.rounded.Login
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.AccessTime
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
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
import com.company.hr_mobile_app.models.AttendanceBadgeStyle
import com.company.hr_mobile_app.models.AttendanceCode
import com.company.hr_mobile_app.models.AttendanceEmployee
import com.company.hr_mobile_app.models.AttendanceLogEntry
import com.company.hr_mobile_app.models.badgeStyleFor
import com.company.hr_mobile_app.ui.theme.AppColors
import com.company.hr_mobile_app.utils.DateFormatCompat
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import java.util.Calendar
import java.util.Date

private enum class EmployeeAttendanceTab { PUNCH_LOG, CALENDAR }

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun EmployeeAttendanceView(
    api: ApiClient,
    auth: AuthUiState,
    initialDate: Date = Date(),
) {
    val scope = rememberCoroutineScope()
    val now = remember(initialDate) { initialDate }
    val initCal = remember(now) { Calendar.getInstance().apply { time = now } }

    var selectedYear by remember { mutableStateOf(initCal.get(Calendar.YEAR)) }
    var selectedMonth1Based by remember { mutableStateOf(initCal.get(Calendar.MONTH) + 1) }
    var selectedDay by remember { mutableStateOf(DateFormatCompat.stripTime(now)) }

    var activeTab by remember { mutableStateOf(EmployeeAttendanceTab.PUNCH_LOG) }
    var isLoading by remember { mutableStateOf(true) }
    var isRefreshing by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    var logsByDate by remember { mutableStateOf<Map<String, AttendanceLogEntry>>(emptyMap()) }
    var holidayDates by remember { mutableStateOf<Set<String>>(emptySet()) }
    var holidayNames by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    var detailLog by remember { mutableStateOf<AttendanceLogEntry?>(null) }

    suspend fun loadMonthAttendance(refresh: Boolean = false) {
        if (!refresh) isLoading = true else isRefreshing = true
        error = null
        val daysInMonth = DateFormatCompat.daysInMonth(selectedYear, selectedMonth1Based)
        val startIso = DateFormatCompat.formatIso(selectedYear, selectedMonth1Based, 1)
        val endIso = DateFormatCompat.formatIso(selectedYear, selectedMonth1Based, daysInMonth)

        try {
            coroutineScope {
                val attDef = async {
                    api.get(
                        ApiConfig.MY_TEAM_OFFICE_MONTHLY_ATTENDANCE,
                        queryParams = mapOf(
                            "start_date" to startIso,
                            "end_date" to endIso,
                            "include_absent" to "true",
                        ),
                    )
                }
                val holDef = async {
                    runCatching { api.get(ApiConfig.HOLIDAYS) }.getOrDefault(emptyList<Any>())
                }

                val rows = extractMapList(attDef.await())
                val holidays = extractMapList(holDef.await())

                val byDate = LinkedHashMap<String, AttendanceLogEntry>()
                for (r in rows) {
                    val entry = AttendanceLogEntry.fromMap(r)
                    if (entry.dateIso.isNotEmpty()) byDate[entry.dateIso] = entry
                }

                val hDates = HashSet<String>()
                val hNames = HashMap<String, String>()
                for (h in holidays) {
                    val iso = DateFormatCompat.normalizeIsoDate(h["holiday_date"] ?: h["date"] ?: h["date_str"])
                    if (iso.isNotEmpty()) {
                        hDates.add(iso)
                        hNames[iso] = (h["holiday_name"] ?: h["name"]).asStringOrEmpty().ifEmpty { "Holiday" }
                    }
                }

                logsByDate = byDate
                holidayDates = hDates
                holidayNames = hNames
            }
        } catch (e: Exception) {
            error = e.message ?: e.toString()
        } finally {
            isLoading = false
            isRefreshing = false
        }
    }

    LaunchedEffect(Unit) { loadMonthAttendance() }

    fun entryForDate(date: Date): AttendanceLogEntry {
        val iso = DateFormatCompat.formatDateIso(date)
        logsByDate[iso]?.let { return it }
        val todayOnly = DateFormatCompat.stripTime(now)
        val cal = Calendar.getInstance().apply { time = date }
        val isSunday = cal.get(Calendar.DAY_OF_WEEK) == Calendar.SUNDAY
        val isHoliday = holidayDates.contains(iso)
        val isFuture = date.after(todayOnly)
        val fallback = when {
            isHoliday || isSunday -> AttendanceCode.OFF
            isFuture -> AttendanceCode.FUTURE
            else -> AttendanceCode.ABSENT
        }
        return AttendanceLogEntry.synthetic(
            employee = AttendanceEmployee(
                key = "self",
                code = auth.employeeId?.toString() ?: "-",
                name = auth.userName,
                company = "",
                department = "",
            ),
            dateIso = iso,
            statusCode = fallback,
        )
    }

    val dates = remember(selectedYear, selectedMonth1Based, logsByDate, now) {
        val daysInMonth = DateFormatCompat.daysInMonth(selectedYear, selectedMonth1Based)
        val todayOnly = DateFormatCompat.stripTime(now)
        buildList {
            for (d in daysInMonth downTo 1) {
                val dt = DateFormatCompat.calendarOf(selectedYear, selectedMonth1Based, d).time
                if (!dt.after(todayOnly) || logsByDate.containsKey(DateFormatCompat.formatDateIso(dt))) {
                    add(dt)
                }
            }
        }
    }

    var presentCount = 0
    var lateCount = 0
    var halfDayCount = 0
    var absentCount = 0
    dates.forEach { d ->
        when (entryForDate(d).statusCode) {
            AttendanceCode.PRESENT -> presentCount++
            AttendanceCode.LATE -> lateCount++
            AttendanceCode.HALF_DAY -> halfDayCount++
            AttendanceCode.ABSENT -> absentCount++
            else -> {}
        }
    }

    val isCalendar = activeTab == EmployeeAttendanceTab.CALENDAR
    val monthLabel = DateFormatCompat.formatDate(
        DateFormatCompat.calendarOf(selectedYear, selectedMonth1Based, 1).time,
        "MMMM yyyy",
    )

    PullToRefreshBox(
        isRefreshing = isRefreshing,
        onRefresh = { scope.launch { loadMonthAttendance(refresh = true) } },
        modifier = Modifier
            .fillMaxSize()
            .background(AppColors.SurfaceBg),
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
                        modifier = Modifier.padding(top = 2.dp).size(26.dp),
                    )
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "My Attendance",
                            fontSize = 21.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = AppColors.TextPrimary,
                            letterSpacing = (-0.4).sp,
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = "View your daily punch-in/punch-out timings and monthly attendance calendar",
                            fontSize = 12.5.sp,
                            color = AppColors.TextSecondary,
                        )
                    }
                }
                Spacer(Modifier.height(14.dp))
            }

            // Month Navigator + Today pill
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = Color.White,
                    border = BorderStroke(1.dp, AppColors.BorderColor),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        IconButton(onClick = {
                            val c = DateFormatCompat.calendarOf(selectedYear, selectedMonth1Based, 1)
                            c.add(Calendar.MONTH, -1)
                            selectedYear = c.get(Calendar.YEAR)
                            selectedMonth1Based = c.get(Calendar.MONTH) + 1
                            scope.launch { loadMonthAttendance() }
                        }) {
                            Icon(Icons.Rounded.ChevronLeft, contentDescription = "Previous Month")
                        }
                        Row(
                            modifier = Modifier.weight(1f),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(Icons.Rounded.CalendarToday, contentDescription = null, modifier = Modifier.size(15.dp), tint = AppColors.TextPrimary)
                            Spacer(Modifier.width(7.dp))
                            Text(monthLabel, maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 14.5.sp, fontWeight = FontWeight.Bold, color = AppColors.TextPrimary)
                        }
                        TextButton(
                            onClick = {
                                val c = Calendar.getInstance().apply { time = now }
                                selectedYear = c.get(Calendar.YEAR)
                                selectedMonth1Based = c.get(Calendar.MONTH) + 1
                                selectedDay = DateFormatCompat.stripTime(now)
                                scope.launch { loadMonthAttendance() }
                            },
                            shape = RoundedCornerShape(12.dp),
                            colors = androidx.compose.material3.ButtonDefaults.textButtonColors(
                                containerColor = Color(0xFFF1F5F9),
                                contentColor = AppColors.TextPrimary,
                            ),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        ) {
                            Text("Today", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                        IconButton(onClick = {
                            val c = DateFormatCompat.calendarOf(selectedYear, selectedMonth1Based, 1)
                            c.add(Calendar.MONTH, 1)
                            selectedYear = c.get(Calendar.YEAR)
                            selectedMonth1Based = c.get(Calendar.MONTH) + 1
                            scope.launch { loadMonthAttendance() }
                        }) {
                            Icon(Icons.Rounded.ChevronRight, contentDescription = "Next Month")
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
            }

            // Segmented Switcher
            item {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = Color.White,
                    border = BorderStroke(1.dp, AppColors.BorderColor),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(modifier = Modifier.padding(4.dp)) {
                        EmpSegmentButton(
                            icon = Icons.AutoMirrored.Rounded.ListAlt,
                            label = "Daily Punch Log",
                            isActive = !isCalendar,
                            onClick = { activeTab = EmployeeAttendanceTab.PUNCH_LOG },
                            modifier = Modifier.weight(1f),
                        )
                        EmpSegmentButton(
                            icon = Icons.Rounded.CalendarToday,
                            label = "Calendar View",
                            isActive = isCalendar,
                            onClick = { activeTab = EmployeeAttendanceTab.CALENDAR },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
            }

            // Summary Tiles
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    MiniSummaryTile("Present", presentCount, Color(0xFFECFDF5), Color(0xFF047857), Modifier.weight(1f))
                    MiniSummaryTile("Late", lateCount, Color(0xFFFEF3C7), Color(0xFFB45309), Modifier.weight(1f))
                    MiniSummaryTile("Half Day", halfDayCount, Color(0xFFE0F2FE), Color(0xFF0369A1), Modifier.weight(1f))
                    MiniSummaryTile("Absent", absentCount, Color(0xFFFFE4E6), Color(0xFFE11D48), Modifier.weight(1f))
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
                        Column(
                            modifier = Modifier.padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text(error!!, textAlign = TextAlign.Center)
                            Spacer(Modifier.height(12.dp))
                            OutlinedButton(onClick = { scope.launch { loadMonthAttendance() } }) {
                                Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Retry")
                            }
                        }
                    }
                }
                !isCalendar -> item {
                    if (dates.isEmpty()) {
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = Color.White,
                            border = BorderStroke(1.dp, AppColors.BorderColor),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Box(Modifier.fillMaxWidth().padding(28.dp), contentAlignment = Alignment.Center) {
                                Text("No attendance records for this month.", color = AppColors.TextSecondary)
                            }
                        }
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            dates.forEach { d ->
                                val entry = entryForDate(d)
                                val isSunday = Calendar.getInstance().apply { time = d }.get(Calendar.DAY_OF_WEEK) == Calendar.SUNDAY
                                val badge = employeeBadgeStyle(entry.statusCode, isSunday = isSunday)
                                val dateLabel = DateFormatCompat.formatDate(d, "EEE, dd MMM, yyyy")

                                Surface(
                                    onClick = { detailLog = entry },
                                    shape = RoundedCornerShape(18.dp),
                                    color = Color.White,
                                    border = BorderStroke(1.dp, AppColors.BorderColor),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Column(modifier = Modifier.padding(14.dp)) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text(
                                                text = dateLabel,
                                                fontSize = 14.5.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = AppColors.TextPrimary,
                                                modifier = Modifier.weight(1f),
                                            )
                                            Box(
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(12.dp))
                                                    .background(badge.bgColor)
                                                    .padding(horizontal = 10.dp, vertical = 4.dp),
                                            ) {
                                                Text(badge.fullLabel, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, color = badge.textColor)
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
                                                .padding(horizontal = 12.dp, vertical = 9.dp),
                                        ) {
                                            PunchStatItem(Icons.AutoMirrored.Rounded.Login, Color(0xFF059669), "In", entry.clockIn, modifier = Modifier.weight(1f))
                                            PunchStatItem(Icons.AutoMirrored.Rounded.Logout, Color(0xFFDC2626), "Out", entry.clockOut, modifier = Modifier.weight(1f))
                                            PunchStatItem(Icons.Rounded.AccessTime, Color(0xFF475569), "Hrs", entry.workHours, modifier = Modifier.weight(1f))
                                            PunchStatItem(
                                                Icons.Rounded.Schedule,
                                                if (entry.hasNonZeroLate) Color(0xFFD97706) else Color(0xFF94A3B8),
                                                "Late",
                                                entry.late,
                                                valueColor = if (entry.hasNonZeroLate) Color(0xFFD97706) else AppColors.TextSecondary,
                                                modifier = Modifier.weight(1f),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                else -> item {
                    // CALENDAR VIEW
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        CalLegendItem("P", "Present", Color(0xFFDCFCE7), Color(0xFF15803D))
                        CalLegendItem("LATE", "Late", Color(0xFFFEF3C7), Color(0xFFB45309))
                        CalLegendItem("HD", "Half Day", Color(0xFFE0F2FE), Color(0xFF0369A1))
                        CalLegendItem("A", "Absent", Color(0xFFFFE4E6), Color(0xFFE11D48))
                        CalLegendItem("L", "Leave", Color(0xFFEDE9FE), Color(0xFF6D28D9))
                        CalLegendItem("H", "Holiday", Color(0xFFE0E7FF), Color(0xFF4338CA))
                    }
                    Spacer(Modifier.height(10.dp))

                    val firstCal = DateFormatCompat.calendarOf(selectedYear, selectedMonth1Based, 1)
                    val daysInMonth = DateFormatCompat.daysInMonth(selectedYear, selectedMonth1Based)
                    val leadingEmpty = firstCal.get(Calendar.DAY_OF_WEEK) - Calendar.SUNDAY
                    val totalCells = ((leadingEmpty + daysInMonth + 6) / 7) * 7
                    val gridStart = DateFormatCompat.calendarOf(selectedYear, selectedMonth1Based, 1).apply {
                        add(Calendar.DAY_OF_MONTH, -leadingEmpty)
                    }

                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = Color.White,
                        border = BorderStroke(1.dp, AppColors.BorderColor),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(Color(0xFFF8FAFC))
                                    .padding(vertical = 9.dp),
                            ) {
                                CalWeekday("SUN", isSunday = true, modifier = Modifier.weight(1f))
                                CalWeekday("MON", modifier = Modifier.weight(1f))
                                CalWeekday("TUE", modifier = Modifier.weight(1f))
                                CalWeekday("WED", modifier = Modifier.weight(1f))
                                CalWeekday("THU", modifier = Modifier.weight(1f))
                                CalWeekday("FRI", modifier = Modifier.weight(1f))
                                CalWeekday("SAT", modifier = Modifier.weight(1f))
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
                                        val inMonth = (cellCal.get(Calendar.MONTH) + 1) == selectedMonth1Based
                                        val isSunday = cellCal.get(Calendar.DAY_OF_WEEK) == Calendar.SUNDAY
                                        val iso = DateFormatCompat.formatDateIso(dayDate)
                                        val isSelected = iso == DateFormatCompat.formatDateIso(selectedDay)
                                        val isHoliday = holidayDates.contains(iso)
                                        val entry = if (inMonth) entryForDate(dayDate) else null
                                        val style = entry?.let { employeeBadgeStyle(it.statusCode, isSunday, isHoliday) }
                                        val showStatus = inMonth && entry != null &&
                                            entry.statusCode != AttendanceCode.FUTURE &&
                                            !(isSunday && entry.statusCode == AttendanceCode.OFF)

                                        Column(
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(60.dp)
                                                .background(
                                                    when {
                                                        !inMonth -> Color(0xFFFAFAFA)
                                                        showStatus && style != null -> style.bgColor.copy(alpha = 0.45f)
                                                        else -> Color.White
                                                    },
                                                )
                                                .border(
                                                    width = if (isSelected) 1.5.dp else 0.5.dp,
                                                    color = if (isSelected) Color(0xFF0F172A) else Color(0xFFF1F5F9),
                                                )
                                                .clickable {
                                                    selectedDay = dayDate
                                                    if (entry != null) detailLog = entry
                                                }
                                                .padding(4.dp),
                                        ) {
                                            Text(
                                                text = "${cellCal.get(Calendar.DAY_OF_MONTH)}",
                                                fontSize = 11.5.sp,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = when {
                                                    !inMonth -> Color(0xFFCBD5E1)
                                                    isSunday -> Color(0xFFE11D48)
                                                    else -> AppColors.TextPrimary
                                                },
                                                textAlign = TextAlign.End,
                                                modifier = Modifier.fillMaxWidth(),
                                            )
                                            if (inMonth && isSunday && !showStatus) {
                                                Text(
                                                    text = "Sun",
                                                    fontSize = 9.5.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = Color(0xFFF43F5E),
                                                    textAlign = TextAlign.Center,
                                                    modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                                                )
                                            } else if (showStatus && entry != null && style != null) {
                                                Spacer(Modifier.height(3.dp))
                                                Text(
                                                    text = when {
                                                        isHoliday -> "H"
                                                        entry.statusCode == AttendanceCode.LATE -> "LATE"
                                                        else -> style.shortCode
                                                    },
                                                    textAlign = TextAlign.Center,
                                                    fontSize = 10.sp,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    color = if (isHoliday) Color(0xFF4338CA) else style.textColor,
                                                    modifier = Modifier.fillMaxWidth(),
                                                )
                                                if (entry.clockIn != "--:--") {
                                                    Text(
                                                        text = entry.clockIn.replace(" AM", "a").replace(" PM", "p"),
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                        textAlign = TextAlign.Center,
                                                        fontSize = 8.5.sp,
                                                        fontWeight = FontWeight.SemiBold,
                                                        color = AppColors.TextSecondary,
                                                        modifier = Modifier.fillMaxWidth(),
                                                    )
                                                } else if (isHoliday && holidayNames[iso] != null) {
                                                    Text(
                                                        text = holidayNames[iso]!!,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                        textAlign = TextAlign.Center,
                                                        fontSize = 8.sp,
                                                        color = Color(0xFF4338CA),
                                                        modifier = Modifier.fillMaxWidth(),
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(12.dp))
                    val selectedEntry = entryForDate(selectedDay)
                    val selectedIsSunday = Calendar.getInstance().apply { time = selectedDay }.get(Calendar.DAY_OF_WEEK) == Calendar.SUNDAY
                    val selectedBadge = employeeBadgeStyle(selectedEntry.statusCode, isSunday = selectedIsSunday)

                    Surface(
                        onClick = { detailLog = selectedEntry },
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
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(selectedBadge.bgColor)
                                    .padding(10.dp),
                            ) {
                                Text(selectedBadge.shortCode, fontSize = 13.sp, fontWeight = FontWeight.ExtraBold, color = selectedBadge.textColor)
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = DateFormatCompat.formatDate(selectedDay, "EEE, dd MMM yyyy"),
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = AppColors.TextPrimary,
                                )
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = "In: ${selectedEntry.clockIn}  •  Out: ${selectedEntry.clockOut}  •  Late: ${selectedEntry.late}",
                                    fontSize = 12.sp,
                                    color = AppColors.TextSecondary,
                                )
                            }
                            Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = Color(0xFF94A3B8), modifier = Modifier.size(20.dp))
                        }
                    }
                }
            }
        }
    }

    detailLog?.let { log ->
        DailyLogDetailSheet(log = log, onDismiss = { detailLog = null })
    }
}

private fun employeeBadgeStyle(
    code: AttendanceCode,
    isSunday: Boolean = false,
    isHoliday: Boolean = false,
): AttendanceBadgeStyle {
    if (isHoliday) {
        return AttendanceBadgeStyle("H", "Holiday", Color(0xFFE0E7FF), Color(0xFF4338CA))
    }
    return when (code) {
        AttendanceCode.HALF_DAY -> AttendanceBadgeStyle("HD", "Half Day", Color(0xFFE0F2FE), Color(0xFF0369A1))
        AttendanceCode.ABSENT -> AttendanceBadgeStyle("A", "Absent", Color(0xFFFFE4E6), Color(0xFFE11D48))
        AttendanceCode.LATE -> AttendanceBadgeStyle("LATE", "Late", Color(0xFFFEF3C7), Color(0xFFB45309))
        AttendanceCode.PRESENT -> AttendanceBadgeStyle("P", "Present", Color(0xFFDCFCE7), Color(0xFF15803D))
        AttendanceCode.LEAVE -> AttendanceBadgeStyle("L", "Leave", Color(0xFFEDE9FE), Color(0xFF6D28D9))
        AttendanceCode.OFF -> AttendanceBadgeStyle(
            if (isSunday) "SUN" else "OFF",
            if (isSunday) "Sunday" else "Week Off",
            Color(0xFFF1F5F9),
            if (isSunday) Color(0xFFE11D48) else Color(0xFF475569),
        )
        else -> badgeStyleFor(code)
    }
}

@Composable
private fun EmpSegmentButton(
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
            .padding(vertical = 9.dp, horizontal = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, contentDescription = null, tint = if (isActive) Color.White else AppColors.SlateAction, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 12.5.sp, fontWeight = FontWeight.Bold, color = if (isActive) Color.White else AppColors.SlateAction)
        }
    }
}

@Composable
private fun MiniSummaryTile(
    label: String,
    count: Int,
    bg: Color,
    fg: Color,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(bg)
            .padding(vertical = 9.dp, horizontal = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("$count", fontSize = 16.sp, fontWeight = FontWeight.ExtraBold, color = fg)
        Spacer(Modifier.height(1.dp))
        Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 10.5.sp, fontWeight = FontWeight.Bold, color = fg)
    }
}

@Composable
private fun PunchStatItem(
    icon: ImageVector,
    iconColor: Color,
    label: String,
    value: String,
    valueColor: Color = AppColors.TextPrimary,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, contentDescription = null, tint = iconColor, modifier = Modifier.size(12.dp))
            Spacer(Modifier.width(3.dp))
            Text(label, fontSize = 10.sp, color = AppColors.TextSecondary)
        }
        Spacer(Modifier.height(2.dp))
        Text(value, maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = valueColor)
    }
}

@Composable
private fun CalLegendItem(code: String, label: String, bg: Color, fg: Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(5.dp))
                .background(bg)
                .padding(horizontal = 5.dp, vertical = 2.dp),
        ) {
            Text(code, fontSize = 10.sp, fontWeight = FontWeight.ExtraBold, color = fg)
        }
        Spacer(Modifier.width(4.dp))
        Text(label, fontSize = 11.5.sp, color = AppColors.TextSecondary)
    }
}

@Composable
private fun CalWeekday(label: String, isSunday: Boolean = false, modifier: Modifier = Modifier) {
    Text(
        text = label,
        textAlign = TextAlign.Center,
        fontSize = 10.5.sp,
        fontWeight = FontWeight.Bold,
        color = if (isSunday) Color(0xFFE11D48) else AppColors.TextSecondary,
        modifier = modifier,
    )
}
