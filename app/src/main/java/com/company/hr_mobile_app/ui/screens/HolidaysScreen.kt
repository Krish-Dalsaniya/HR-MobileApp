package com.company.hr_mobile_app.ui.screens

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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.company.hr_mobile_app.auth.AuthUiState
import com.company.hr_mobile_app.config.ApiConfig
import com.company.hr_mobile_app.data.network.ApiClient
import com.company.hr_mobile_app.data.network.extractMapList
import com.company.hr_mobile_app.models.HolidayRecord
import com.company.hr_mobile_app.models.HolidayType
import com.company.hr_mobile_app.ui.components.AppDatePickerDialog
import com.company.hr_mobile_app.ui.components.MobileOption
import com.company.hr_mobile_app.ui.components.MobileOptionBottomSheet
import com.company.hr_mobile_app.ui.theme.AppColors
import com.company.hr_mobile_app.utils.DateFormatCompat
import kotlinx.coroutines.launch
import java.util.Calendar
import java.util.Date

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HolidaysScreen(
    api: ApiClient,
    auth: AuthUiState,
    initialYear: Int = Calendar.getInstance().get(Calendar.YEAR),
) {
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val isManager = auth.isHrOrAdmin

    var selectedYear by remember { mutableIntStateOf(initialYear) }
    var typeFilter by remember { mutableStateOf<HolidayType?>(null) }
    var isLoading by remember { mutableStateOf(true) }
    var isRefreshing by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var holidays by remember { mutableStateOf<List<HolidayRecord>>(emptyList()) }

    var showYearSheet by remember { mutableStateOf(false) }
    var formTarget by remember { mutableStateOf<HolidayFormMode?>(null) }
    var deleteTarget by remember { mutableStateOf<HolidayRecord?>(null) }

    val yearOptions = remember {
        val current = Calendar.getInstance().get(Calendar.YEAR)
        (current - 2..current + 2).toList()
    }

    suspend fun loadHolidays(refresh: Boolean = false) {
        if (!refresh) isLoading = true else isRefreshing = true
        error = null
        try {
            val res = api.get(ApiConfig.HOLIDAYS, queryParams = mapOf("year" to "$selectedYear"))
            val rows = extractMapList(res, listOf("data", "holidays", "rows"))
            holidays = rows.map { HolidayRecord.fromMap(it) }.sortedBy { it.dateIso }
        } catch (e: Exception) {
            error = e.message ?: e.toString()
        } finally {
            isLoading = false
            isRefreshing = false
        }
    }

    LaunchedEffect(selectedYear) { loadHolidays() }

    val filtered = remember(holidays, typeFilter) {
        holidays.filter { h -> typeFilter == null || h.type == typeFilter }
    }
    val grouped = remember(filtered) {
        filtered.groupBy { it.monthYearUpper }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        containerColor = AppColors.SurfaceBg,
    ) { _ ->
        PullToRefreshBox(
            isRefreshing = isRefreshing,
            onRefresh = { scope.launch { loadHolidays(refresh = true) } },
            modifier = Modifier.fillMaxSize(),
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, top = 14.dp, end = 16.dp, bottom = 28.dp),
            ) {
                item {
                    Row(verticalAlignment = Alignment.Top) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color(0xFFEEF2FF))
                                .padding(1.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Rounded.CalendarMonth, contentDescription = null, tint = Color(0xFF4F46E5), modifier = Modifier.size(24.dp))
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Company Holidays",
                                fontSize = 20.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = AppColors.TextPrimary,
                                letterSpacing = (-0.3).sp,
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = if (isManager) {
                                    "Manage the company's official holiday roaster"
                                } else {
                                    "View the company's official holiday roaster"
                                },
                                fontSize = 12.5.sp,
                                color = AppColors.TextSecondary,
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Surface(
                            onClick = { showYearSheet = true },
                            shape = RoundedCornerShape(12.dp),
                            color = Color.White,
                            border = BorderStroke(1.dp, AppColors.BorderColor),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text("$selectedYear", fontSize = 13.5.sp, fontWeight = FontWeight.ExtraBold, color = AppColors.TextPrimary)
                                Spacer(Modifier.width(4.dp))
                                Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = null, tint = AppColors.TextSecondary, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                    Spacer(Modifier.height(14.dp))

                    if (isManager) {
                        Button(
                            onClick = { formTarget = HolidayFormMode.Add },
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = AppColors.SlateAction),
                            contentPadding = PaddingValues(vertical = 13.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Add Holiday", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        }
                        Spacer(Modifier.height(12.dp))
                    }

                    Row(modifier = Modifier.horizontalScroll(rememberScrollState())) {
                        TypeFilterChip(
                            label = "All (${holidays.size})",
                            active = typeFilter == null,
                            onClick = { typeFilter = null },
                        )
                        Spacer(Modifier.width(8.dp))
                        HolidayType.entries.forEach { t ->
                            val count = holidays.count { it.type == t }
                            TypeFilterChip(
                                label = "${t.apiValue} ($count)",
                                active = typeFilter == t,
                                activeColor = t.accentColor,
                                onClick = { typeFilter = if (typeFilter == t) null else t },
                            )
                            Spacer(Modifier.width(8.dp))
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
                            Column(
                                modifier = Modifier.padding(20.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Text(error!!, textAlign = TextAlign.Center)
                                Spacer(Modifier.height(12.dp))
                                OutlinedButton(onClick = { scope.launch { loadHolidays() } }) {
                                    Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Retry")
                                }
                            }
                        }
                    }
                    filtered.isEmpty() -> item {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = Color.White,
                            border = BorderStroke(1.dp, AppColors.BorderColor),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Box(Modifier.fillMaxWidth().padding(28.dp), contentAlignment = Alignment.Center) {
                                Text(
                                    "No holidays defined for $selectedYear.",
                                    textAlign = TextAlign.Center,
                                    color = AppColors.TextSecondary,
                                )
                            }
                        }
                    }
                    else -> {
                        grouped.forEach { (monthYear, monthHolidays) ->
                            item(key = monthYear) {
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = Color.White,
                                    border = BorderStroke(1.dp, AppColors.BorderColor),
                                    shadowElevation = 2.dp,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(bottom = 16.dp),
                                ) {
                                    Column {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .background(Color(0xFF1F2937))
                                                .padding(horizontal = 16.dp, vertical = 11.dp),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Text(
                                                text = monthYear,
                                                color = Color.White,
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.ExtraBold,
                                                letterSpacing = 2.2.sp,
                                            )
                                        }
                                        Column(modifier = Modifier.padding(14.dp)) {
                                            monthHolidays.forEachIndexed { idx, h ->
                                                val isLast = idx == monthHolidays.lastIndex
                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(bottom = if (isLast) 0.dp else 12.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                ) {
                                                    Column(
                                                        modifier = Modifier
                                                            .size(46.dp)
                                                            .clip(RoundedCornerShape(10.dp))
                                                            .background(h.type.bgColor),
                                                        horizontalAlignment = Alignment.CenterHorizontally,
                                                        verticalArrangement = Arrangement.Center,
                                                    ) {
                                                        Text(h.weekdayShort, fontSize = 10.sp, fontWeight = FontWeight.Bold, color = h.type.accentColor)
                                                        Text(h.dayPadded, fontSize = 15.sp, fontWeight = FontWeight.Black, color = h.type.accentColor)
                                                    }
                                                    Spacer(Modifier.width(14.dp))
                                                    Column(modifier = Modifier.weight(1f)) {
                                                        Text(
                                                            text = h.name,
                                                            maxLines = 2,
                                                            overflow = TextOverflow.Ellipsis,
                                                            fontSize = 13.5.sp,
                                                            fontWeight = FontWeight.Bold,
                                                            color = AppColors.TextPrimary,
                                                        )
                                                        Spacer(Modifier.height(2.dp))
                                                        Text(
                                                            text = h.type.apiValue,
                                                            fontSize = 10.sp,
                                                            fontWeight = FontWeight.ExtraBold,
                                                            color = Color(0xFF94A3B8),
                                                            letterSpacing = 0.8.sp,
                                                        )
                                                    }
                                                    if (isManager) {
                                                        Box(
                                                            modifier = Modifier
                                                                .size(34.dp)
                                                                .clip(CircleShapeCompat)
                                                                .background(Color(0xFFEEF2FF))
                                                                .clickable { formTarget = HolidayFormMode.Edit(h) },
                                                            contentAlignment = Alignment.Center,
                                                        ) {
                                                            Icon(Icons.Outlined.Edit, contentDescription = "Edit Holiday", tint = Color(0xFF6366F1), modifier = Modifier.size(18.dp))
                                                        }
                                                        Spacer(Modifier.width(6.dp))
                                                        Box(
                                                            modifier = Modifier
                                                                .size(34.dp)
                                                                .clip(CircleShapeCompat)
                                                                .background(Color(0xFFFFF1F2))
                                                                .clickable { deleteTarget = h },
                                                            contentAlignment = Alignment.Center,
                                                        ) {
                                                            Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete Holiday", tint = Color(0xFFF43F5E), modifier = Modifier.size(18.dp))
                                                        }
                                                    }
                                                }
                                                if (!isLast) {
                                                    HorizontalDivider(color = Color(0xFFF1F5F9), modifier = Modifier.padding(bottom = 12.dp))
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

    if (showYearSheet) {
        MobileOptionBottomSheet(
            title = "Select Year",
            includeAllOption = false,
            selectedValue = selectedYear,
            options = yearOptions.map { MobileOption<Int?>(it, "$it") },
            onDismiss = { showYearSheet = false },
            onSelected = { val next = it ?: Calendar.getInstance().get(Calendar.YEAR); selectedYear = next },
        )
    }

    formTarget?.let { mode ->
        HolidayFormBottomSheet(
            api = api,
            selectedYear = selectedYear,
            existing = (mode as? HolidayFormMode.Edit)?.holiday,
            onDismiss = { formTarget = null },
            onSaved = { isEdit ->
                formTarget = null
                scope.launch {
                    snackbarHostState.showSnackbar(
                        if (isEdit) "Holiday updated successfully!" else "Holiday added successfully!",
                    )
                    loadHolidays()
                }
            },
        )
    }

    deleteTarget?.let { h ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text("Are you sure?") },
            text = { Text("You want to delete \"${h.name}\"?") },
            dismissButton = {
                TextButton(onClick = { deleteTarget = null }) { Text("Cancel") }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val toDelete = h
                        deleteTarget = null
                        scope.launch {
                            try {
                                api.delete(ApiConfig.holidayById(toDelete.id))
                                snackbarHostState.showSnackbar("Holiday deleted successfully")
                                loadHolidays()
                            } catch (e: Exception) {
                                snackbarHostState.showSnackbar(e.message ?: e.toString())
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFE11D48)),
                ) {
                    Text("Yes, delete it!")
                }
            },
        )
    }
}

private val CircleShapeCompat = RoundedCornerShape(50)

private sealed class HolidayFormMode {
    data object Add : HolidayFormMode()
    data class Edit(val holiday: HolidayRecord) : HolidayFormMode()
}

@Composable
private fun TypeFilterChip(
    label: String,
    active: Boolean,
    activeColor: Color = AppColors.SlateAction,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(20.dp),
        color = if (active) activeColor else Color.White,
        border = BorderStroke(1.dp, if (active) activeColor else AppColors.BorderColor),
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HolidayFormBottomSheet(
    api: ApiClient,
    selectedYear: Int,
    existing: HolidayRecord?,
    onDismiss: () -> Unit,
    onSaved: (isEdit: Boolean) -> Unit,
) {
    val scope = rememberCoroutineScope()
    val isEdit = existing != null
    var name by remember { mutableStateOf(existing?.name ?: "") }
    var pickedDate by remember {
        mutableStateOf(
            existing?.date ?: Calendar.getInstance().apply {
                set(Calendar.YEAR, selectedYear)
            }.time,
        )
    }
    var selectedType by remember { mutableStateOf(existing?.type ?: HolidayType.NATIONAL) }
    var formError by remember { mutableStateOf<String?>(null) }
    var submitting by remember { mutableStateOf(false) }
    var showDatePicker by remember { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = Color.White,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(start = 18.dp, end = 18.dp, bottom = 20.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isEdit) "Edit Holiday" else "Add Holiday",
                        fontSize = 17.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = AppColors.TextPrimary,
                    )
                    Text(
                        text = if (isEdit) {
                            "Update company off day details"
                        } else {
                            "Add a company off day to the $selectedYear roaster"
                        },
                        fontSize = 12.sp,
                        color = AppColors.TextSecondary,
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close")
                }
            }
            HorizontalDivider(color = AppColors.BorderColor)
            Spacer(Modifier.height(14.dp))

            OutlinedTextField(
                value = name,
                onValueChange = { name = it; formError = null },
                label = { Text("Holiday Name *") },
                placeholder = { Text("e.g. Diwali, Christmas") },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(12.dp))

            Surface(
                onClick = { showDatePicker = true },
                shape = RoundedCornerShape(12.dp),
                color = AppColors.InputFill,
                border = BorderStroke(1.dp, AppColors.InputBorder),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Date *", fontSize = 11.sp, color = AppColors.TextSecondary)
                        Text(DateFormatCompat.formatDate(pickedDate, "dd-MM-yyyy"), fontSize = 13.5.sp, color = AppColors.TextPrimary)
                    }
                    Icon(Icons.Rounded.CalendarToday, contentDescription = null, modifier = Modifier.size(17.dp), tint = AppColors.TextSecondary)
                }
            }
            Spacer(Modifier.height(12.dp))

            Text("Type", fontSize = 12.5.sp, fontWeight = FontWeight.Bold, color = AppColors.TextPrimary)
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                HolidayType.entries.forEach { t ->
                    val active = selectedType == t
                    Surface(
                        onClick = { selectedType = t },
                        shape = RoundedCornerShape(12.dp),
                        color = if (active) AppColors.SlateAction else Color.White,
                        border = BorderStroke(1.dp, if (active) AppColors.SlateAction else AppColors.BorderColor),
                        modifier = Modifier.weight(1f),
                    ) {
                        Box(
                            modifier = Modifier.padding(vertical = 10.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = t.apiValue,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = if (active) Color.White else AppColors.TextPrimary,
                            )
                        }
                    }
                }
            }

            if (formError != null) {
                Spacer(Modifier.height(10.dp))
                Text(formError!!, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFFB91C1C))
            }

            Spacer(Modifier.height(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(
                    onClick = onDismiss,
                    enabled = !submitting,
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(vertical = 14.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Text("Cancel")
                }
                Button(
                    onClick = {
                        val trimmed = name.trim()
                        if (trimmed.isEmpty()) {
                            formError = "Please enter holiday name."
                            return@Button
                        }
                        submitting = true
                        val body = mapOf(
                            "name" to trimmed,
                            "date" to DateFormatCompat.formatDateIso(pickedDate),
                            "type" to selectedType.apiValue,
                        )
                        scope.launch {
                            try {
                                if (isEdit) {
                                    api.put(ApiConfig.holidayById(existing!!.id), body = body)
                                } else {
                                    api.post(ApiConfig.HOLIDAYS, body = body)
                                }
                                onSaved(isEdit)
                            } catch (e: Exception) {
                                submitting = false
                                formError = e.message ?: e.toString()
                            }
                        }
                    },
                    enabled = !submitting,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = AppColors.SlateAction),
                    contentPadding = PaddingValues(vertical = 14.dp),
                    modifier = Modifier.weight(2f),
                ) {
                    if (submitting) {
                        CircularProgressIndicator(strokeWidth = 2.dp, color = Color.White, modifier = Modifier.size(18.dp))
                    } else {
                        Text(if (isEdit) "Update" else "Add")
                    }
                }
            }
        }
    }

    if (showDatePicker) {
        AppDatePickerDialog(
            initialDate = pickedDate,
            onDismiss = { showDatePicker = false },
            onDateSelected = { pickedDate = it; formError = null },
        )
    }
}
