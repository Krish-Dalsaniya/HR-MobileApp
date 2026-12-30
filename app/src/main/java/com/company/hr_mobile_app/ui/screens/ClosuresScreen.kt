package com.company.hr_mobile_app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.outlined.CheckBox
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.PersonOutline
import androidx.compose.material.icons.outlined.Verified
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Schedule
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.company.hr_mobile_app.auth.AuthUiState
import com.company.hr_mobile_app.config.ApiConfig
import com.company.hr_mobile_app.data.network.ApiClient
import com.company.hr_mobile_app.data.network.asMapOrNull
import com.company.hr_mobile_app.data.network.extractMapList
import com.company.hr_mobile_app.models.ClosureMetrics
import com.company.hr_mobile_app.models.ClosureRecord
import com.company.hr_mobile_app.models.computeClosureLateStatus
import com.company.hr_mobile_app.ui.components.AppDatePickerDialog
import com.company.hr_mobile_app.ui.components.ClosureDetailSheet
import com.company.hr_mobile_app.ui.components.ClosureFormSheet
import com.company.hr_mobile_app.ui.components.MobileFilterChip
import com.company.hr_mobile_app.ui.components.MobileOption
import com.company.hr_mobile_app.ui.components.MobileOptionBottomSheet
import com.company.hr_mobile_app.ui.theme.AppColors
import com.company.hr_mobile_app.utils.CsvExporter
import com.company.hr_mobile_app.utils.DateFormatCompat
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ClosuresScreen(
    api: ApiClient,
    auth: AuthUiState,
    initialDate: Date = Date(),
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val now = remember(initialDate) { initialDate }
    val isAdmin = auth.isHrOrAdmin
    val isSuperAdmin = auth.isSuperAdmin

    var isLoading by remember { mutableStateOf(true) }
    var isRefreshing by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    var closures by remember { mutableStateOf<List<ClosureRecord>>(emptyList()) }
    var metrics by remember { mutableStateOf(ClosureMetrics()) }

    var searchTerm by remember { mutableStateOf("") }
    var employeeFilter by remember { mutableStateOf<String?>(null) }
    var statusFilter by remember { mutableStateOf<String?>(null) }
    var dateFilter by remember { mutableStateOf<Date?>(null) }

    var showEmployeeSheet by remember { mutableStateOf(false) }
    var showStatusSheet by remember { mutableStateOf(false) }
    var showDatePicker by remember { mutableStateOf(false) }
    var detailRecord by remember { mutableStateOf<ClosureRecord?>(null) }
    var formTarget by remember { mutableStateOf<ClosureFormMode?>(null) }
    var deleteConfirmRecord by remember { mutableStateOf<ClosureRecord?>(null) }

    suspend fun loadData(refresh: Boolean = false) {
        if (!refresh) isLoading = true else isRefreshing = true
        error = null
        try {
            coroutineScope {
                val listDef = async { api.get(ApiConfig.PMS_CLOSURES) }
                val metDef = async {
                    runCatching { api.get(ApiConfig.PMS_CLOSURE_METRICS) }.getOrDefault(emptyMap<String, Any?>())
                }
                val rows = extractMapList(listDef.await(), listOf("data", "closures", "rows"))
                val parsed = rows.map { ClosureRecord.fromMap(it) }

                val rawMetrics = metDef.await().asMapOrNull()
                val parsedMetrics = if (rawMetrics != null) {
                    val inner = rawMetrics["data"].asMapOrNull() ?: rawMetrics
                    ClosureMetrics.fromMap(inner)
                } else {
                    ClosureMetrics()
                }

                closures = parsed
                metrics = parsedMetrics
            }
        } catch (e: Exception) {
            error = e.message ?: e.toString()
        } finally {
            isLoading = false
            isRefreshing = false
        }
    }

    LaunchedEffect(Unit) { loadData() }

    suspend fun approveClosure(rec: ClosureRecord) {
        try {
            api.put(ApiConfig.pmsClosureById(rec.id), body = mapOf("status" to "Approved"))
            snackbarHostState.showSnackbar("Closure approved successfully")
            loadData()
        } catch (e: Exception) {
            snackbarHostState.showSnackbar(e.message ?: e.toString())
        }
    }

    suspend fun deleteClosure(rec: ClosureRecord) {
        try {
            api.delete(ApiConfig.pmsClosureById(rec.id))
            snackbarHostState.showSnackbar("Closure deleted successfully")
            loadData()
        } catch (e: Exception) {
            snackbarHostState.showSnackbar(e.message ?: e.toString())
        }
    }

    val employeeNames = remember(closures) {
        closures.map { it.employeeName }.filter { it.isNotEmpty() }.distinct().sorted()
    }
    val dateFilterIso = dateFilter?.let { DateFormatCompat.formatDateIso(it) }

    val filtered = remember(closures, isAdmin, employeeFilter, statusFilter, dateFilterIso, searchTerm) {
        val q = searchTerm.trim().lowercase(Locale.US)
        closures.filter { c ->
            if (isAdmin && employeeFilter != null && c.employeeName != employeeFilter) return@filter false
            if (statusFilter != null && !c.status.equals(statusFilter, ignoreCase = true)) return@filter false
            if (dateFilterIso != null && c.closureDateIso != dateFilterIso) return@filter false
            if (q.isNotEmpty()) {
                val matched = c.employeeName.lowercase(Locale.US).contains(q) ||
                    c.status.lowercase(Locale.US).contains(q) ||
                    c.formattedClosureDate.lowercase(Locale.US).contains(q) ||
                    c.remarks.lowercase(Locale.US).contains(q) ||
                    c.items.any {
                        it.projectName.lowercase(Locale.US).contains(q) ||
                            it.plainDescription.lowercase(Locale.US).contains(q)
                    }
                if (!matched) return@filter false
            }
            true
        }
    }

    fun exportCsv() {
        if (filtered.isEmpty()) {
            scope.launch { snackbarHostState.showSnackbar("No closures to export") }
            return
        }
        fun csvCell(v: String) = "\"${v.replace("\"", "\"\"")}\""
        val sb = StringBuilder()
        sb.appendLine("Date,Employee,Project,Task Details,Hours,Total Hours,Status,Submitted Time")
        for (c in filtered) {
            val lateLabel = computeClosureLateStatus(c, closures).label
            if (c.items.isEmpty()) {
                sb.appendLine(
                    listOf(
                        csvCell(c.formattedClosureDate),
                        csvCell(c.employeeName),
                        csvCell(""),
                        csvCell(c.remarks),
                        csvCell("${c.totalHours}"),
                        csvCell("${c.totalHours}"),
                        csvCell(c.status),
                        csvCell("${c.formattedSubmittedTime} ${c.formattedSubmittedDate} ($lateLabel)"),
                    ).joinToString(","),
                )
            } else {
                for (it in c.items) {
                    sb.appendLine(
                        listOf(
                            csvCell(c.formattedClosureDate),
                            csvCell(c.employeeName),
                            csvCell(it.projectName),
                            csvCell(it.plainDescription),
                            csvCell("${it.hoursSpent}"),
                            csvCell("${c.totalHours}"),
                            csvCell(c.status),
                            csvCell("${c.formattedSubmittedTime} ${c.formattedSubmittedDate} ($lateLabel)"),
                        ).joinToString(","),
                    )
                }
            }
        }
        val filename = "closures_${DateFormatCompat.formatDate(now, "yyyyMMdd")}.csv"
        val msg = CsvExporter.exportCsvFile(context, filename, sb.toString())
        scope.launch { snackbarHostState.showSnackbar(msg) }
    }

    val hasFilters = employeeFilter != null || statusFilter != null || dateFilter != null || searchTerm.isNotEmpty()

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
                contentPadding = PaddingValues(start = 16.dp, top = 12.dp, end = 16.dp, bottom = 28.dp),
            ) {
                item {
                    Row(verticalAlignment = Alignment.Top) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = Color(0xFFEEF2FF),
                            border = BorderStroke(1.dp, Color(0xFFE0E7FF)),
                            modifier = Modifier.size(44.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Outlined.CheckBox, contentDescription = null, tint = Color(0xFF4F46E5), modifier = Modifier.size(24.dp))
                            }
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Closure Management", fontSize = 20.sp, fontWeight = FontWeight.ExtraBold, color = AppColors.TextPrimary, letterSpacing = (-0.3).sp)
                            Spacer(Modifier.height(2.dp))
                            Text("Daily work reporting and closure tracking", fontSize = 12.5.sp, color = AppColors.TextSecondary)
                        }
                    }
                    Spacer(Modifier.height(12.dp))

                    // Add Closure + Export buttons
                    Row(modifier = Modifier.fillMaxWidth()) {
                        Button(
                            onClick = { formTarget = ClosureFormMode.Add },
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = AppColors.SlateAction),
                            contentPadding = PaddingValues(vertical = 12.dp),
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Add Closure", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        }
                        Spacer(Modifier.width(8.dp))
                        OutlinedButton(
                            onClick = { exportCsv() },
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = Color.White,
                                contentColor = AppColors.TextPrimary,
                            ),
                            border = BorderStroke(1.dp, AppColors.BorderColor),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                        ) {
                            Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(17.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Export", fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                    Spacer(Modifier.height(14.dp))

                    // 2x2 Metrics Grid
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                            ClosureMetricCard(
                                label = if (isAdmin) "Today's Closures" else "My Today's Closures",
                                count = metrics.todaysClosures,
                                icon = Icons.Rounded.CalendarToday,
                                bg = Color(0xFFEFF6FF),
                                fg = Color(0xFF2563EB),
                                modifier = Modifier.weight(1f),
                            )
                            ClosureMetricCard(
                                label = if (isAdmin) "Total Closures" else "My Total Closures",
                                count = metrics.totalClosures,
                                icon = Icons.Outlined.Description,
                                bg = Color(0xFFF5F3FF),
                                fg = Color(0xFF7C3AED),
                                modifier = Modifier.weight(1f),
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                            ClosureMetricCard(
                                label = if (isAdmin) "Pending Review" else "My Pending Review",
                                count = metrics.pendingReview,
                                icon = Icons.Rounded.Schedule,
                                bg = Color(0xFFFFF7ED),
                                fg = Color(0xFFEA580C),
                                modifier = Modifier.weight(1f),
                            )
                            ClosureMetricCard(
                                label = if (isAdmin) "Approved" else "My Approved",
                                count = metrics.approved,
                                icon = Icons.Outlined.CheckCircle,
                                bg = Color(0xFFECFDF5),
                                fg = Color(0xFF059669),
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                    Spacer(Modifier.height(14.dp))

                    OutlinedTextField(
                        value = searchTerm,
                        onValueChange = { searchTerm = it },
                        placeholder = { Text("Search Closures...") },
                        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, modifier = Modifier.size(20.dp)) },
                        trailingIcon = if (searchTerm.isNotEmpty()) {
                            {
                                IconButton(onClick = { searchTerm = "" }) {
                                    Icon(Icons.Rounded.Close, contentDescription = "Clear", modifier = Modifier.size(18.dp))
                                }
                            }
                        } else null,
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = Color.White,
                            unfocusedContainerColor = Color.White,
                            focusedBorderColor = AppColors.PrimaryLight,
                            unfocusedBorderColor = AppColors.BorderColor,
                        ),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(10.dp))

                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (isAdmin) {
                            MobileFilterChip(
                                label = employeeFilter ?: "All Employees",
                                icon = Icons.Outlined.PersonOutline,
                                isActive = employeeFilter != null,
                                onTap = { showEmployeeSheet = true },
                                onClear = if (employeeFilter != null) ({ employeeFilter = null }) else null,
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
                        if (hasFilters) {
                            Spacer(Modifier.width(8.dp))
                            TextButton(onClick = {
                                searchTerm = ""
                                employeeFilter = null
                                statusFilter = null
                                dateFilter = null
                            }) {
                                Text("Clear All", fontSize = 12.5.sp, fontWeight = FontWeight.Bold, color = Color(0xFFE11D48))
                            }
                        }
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
                                Text("No closures found.", color = AppColors.TextSecondary)
                            }
                        }
                    }
                    else -> item {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            filtered.forEach { c ->
                                val lateStatus = computeClosureLateStatus(c, closures)
                                val isApproved = c.status.equals("approved", ignoreCase = true)
                                val statusBg = if (isApproved) Color(0xFFDCFCE7) else Color(0xFFFFEDD5)
                                val statusFg = if (isApproved) Color(0xFF15803D) else Color(0xFFEA580C)
                                val lateBg = when {
                                    lateStatus.isInTime -> Color(0xFFDCFCE7)
                                    lateStatus.isWaived -> Color(0xFFFEF3C7)
                                    else -> Color(0xFFFFE4E6)
                                }
                                val lateFg = when {
                                    lateStatus.isInTime -> Color(0xFF15803D)
                                    lateStatus.isWaived -> Color(0xFFB45309)
                                    else -> Color(0xFFE11D48)
                                }
                                val previewProj = c.items.map { it.projectName }.filter { it.isNotEmpty() }.distinct().joinToString(", ")

                                Surface(
                                    onClick = { detailRecord = c },
                                    shape = RoundedCornerShape(18.dp),
                                    color = Color.White,
                                    border = BorderStroke(1.dp, AppColors.BorderColor),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Column(modifier = Modifier.padding(14.dp)) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            if (isAdmin) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(34.dp)
                                                        .clip(CircleShape)
                                                        .background(Color(0xFFEEF2FF)),
                                                    contentAlignment = Alignment.Center,
                                                ) {
                                                    Text(c.initials, fontSize = 11.5.sp, fontWeight = FontWeight.ExtraBold, color = Color(0xFF4F46E5))
                                                }
                                                Spacer(Modifier.width(10.dp))
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(c.employeeName, maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = AppColors.TextPrimary)
                                                    Text(c.formattedClosureDate, fontSize = 11.5.sp, color = AppColors.TextSecondary)
                                                }
                                            } else {
                                                Text(
                                                    text = c.formattedClosureDate,
                                                    fontSize = 15.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = AppColors.TextPrimary,
                                                    modifier = Modifier.weight(1f),
                                                )
                                            }
                                            Box(
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(8.dp))
                                                    .background(statusBg)
                                                    .padding(horizontal = 8.dp, vertical = 3.dp),
                                            ) {
                                                Text(c.status.uppercase(Locale.US), fontSize = 10.sp, fontWeight = FontWeight.ExtraBold, color = statusFg)
                                            }
                                            Spacer(Modifier.width(6.dp))
                                            Box(
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(8.dp))
                                                    .background(Color(0xFFEEF2FF))
                                                    .padding(horizontal = 8.dp, vertical = 3.dp),
                                            ) {
                                                Text(c.totalHoursLabel, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, color = Color(0xFF4F46E5))
                                            }
                                        }
                                        Spacer(Modifier.height(8.dp))
                                        if (previewProj.isNotEmpty()) {
                                            Text(
                                                text = "$previewProj (${c.items.size} ${if (c.items.size == 1) "task" else "tasks"})",
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                fontSize = 12.5.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = AppColors.TextPrimary,
                                            )
                                            Spacer(Modifier.height(4.dp))
                                        }
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(Icons.Rounded.Schedule, contentDescription = null, modifier = Modifier.size(13.5.dp), tint = AppColors.TextSecondary)
                                            Spacer(Modifier.width(4.dp))
                                            Text(
                                                text = "${c.formattedSubmittedTime} • ${c.formattedSubmittedDate}",
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                fontSize = 11.5.sp,
                                                color = AppColors.TextSecondary,
                                                modifier = Modifier.weight(1f),
                                            )
                                            Spacer(Modifier.width(8.dp))
                                            if (lateStatus.label != "—") {
                                                Box(
                                                    modifier = Modifier
                                                        .clip(RoundedCornerShape(6.dp))
                                                        .background(lateBg)
                                                        .padding(horizontal = 7.dp, vertical = 2.5.dp),
                                                ) {
                                                    Text(lateStatus.label.uppercase(Locale.US), fontSize = 9.5.sp, fontWeight = FontWeight.ExtraBold, color = lateFg)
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
    }

    if (showEmployeeSheet) {
        MobileOptionBottomSheet(
            title = "Filter by Employee",
            allLabel = "All Employees",
            selectedValue = employeeFilter,
            options = employeeNames.map { MobileOption<String?>(it, it) },
            onDismiss = { showEmployeeSheet = false },
            onSelected = { employeeFilter = it },
        )
    }
    if (showStatusSheet) {
        MobileOptionBottomSheet(
            title = "Filter by Status",
            allLabel = "All Statuses",
            selectedValue = statusFilter,
            options = listOf("Draft", "Submitted", "Pending", "Reviewed", "Approved").map { MobileOption<String?>(it, it) },
            onDismiss = { showStatusSheet = false },
            onSelected = { statusFilter = it },
        )
    }
    if (showDatePicker) {
        AppDatePickerDialog(
            initialDate = dateFilter ?: now,
            onDismiss = { showDatePicker = false },
            onDateSelected = { dateFilter = it },
        )
    }

    detailRecord?.let { rec ->
        ClosureDetailSheet(
            initialRecord = rec,
            allClosures = closures,
            isAdmin = isAdmin,
            canApprove = isAdmin,
            canDelete = isSuperAdmin,
            api = api,
            onDismiss = { detailRecord = null },
            onEdit = { toEdit ->
                scope.launch {
                    var detail = toEdit
                    if (toEdit.id != null && toEdit.items.isEmpty()) {
                        runCatching { api.get(ApiConfig.pmsClosureById(toEdit.id)).asMapOrNull() }
                            .getOrNull()?.let { detail = ClosureRecord.fromMap(it) }
                    }
                    formTarget = ClosureFormMode.Edit(detail)
                }
            },
            onApprove = { approveClosure(it) },
            onDelete = { toDelete -> deleteConfirmRecord = toDelete },
        )
    }

    deleteConfirmRecord?.let { rec ->
        AlertDialog(
            onDismissRequest = { deleteConfirmRecord = null },
            title = { Text("Delete Closure?") },
            text = { Text("Are you sure you want to delete this closure?") },
            dismissButton = {
                TextButton(onClick = { deleteConfirmRecord = null }) { Text("Cancel") }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val toDel = rec
                        deleteConfirmRecord = null
                        scope.launch { deleteClosure(toDel) }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFE11D48)),
                ) { Text("Delete") }
            },
        )
    }

    formTarget?.let { mode ->
        val existing = (mode as? ClosureFormMode.Edit)?.record
        ClosureFormSheet(
            api = api,
            existing = existing,
            onDismiss = { formTarget = null },
            onSaved = {
                val isEdit = existing != null
                formTarget = null
                scope.launch {
                    snackbarHostState.showSnackbar(
                        if (isEdit) "Closure updated successfully" else "Closure submitted successfully",
                    )
                    loadData()
                }
            },
        )
    }
}

private sealed class ClosureFormMode {
    data object Add : ClosureFormMode()
    data class Edit(val record: ClosureRecord) : ClosureFormMode()
}

@Composable
private fun ClosureMetricCard(
    label: String,
    count: Int,
    icon: ImageVector,
    bg: Color,
    fg: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = Color.White,
        border = BorderStroke(1.dp, AppColors.BorderColor),
        modifier = modifier.height(74.dp),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(bg),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(19.dp))
            }
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text("$count", fontSize = 18.sp, fontWeight = FontWeight.Black, color = AppColors.TextPrimary)
                Spacer(Modifier.height(2.dp))
                Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 10.5.sp, fontWeight = FontWeight.Bold, color = AppColors.TextSecondary)
            }
        }
    }
}
