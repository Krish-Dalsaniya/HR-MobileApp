package com.company.hr_mobile_app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.rounded.AccessTime
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedIconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.company.hr_mobile_app.config.ApiConfig
import com.company.hr_mobile_app.data.network.ApiClient
import com.company.hr_mobile_app.data.network.asMapOrNull
import com.company.hr_mobile_app.data.network.extractMapList
import com.company.hr_mobile_app.models.ClosureProjectOption
import com.company.hr_mobile_app.models.ClosureRecord
import com.company.hr_mobile_app.models.computeClosureLateStatus
import com.company.hr_mobile_app.models.kDefaultClosurePhases
import com.company.hr_mobile_app.ui.theme.AppColors
import com.company.hr_mobile_app.utils.DateFormatCompat
import kotlinx.coroutines.launch
import java.util.Date
import java.util.Locale
import kotlin.math.roundToLong

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ClosureDetailSheet(
    initialRecord: ClosureRecord,
    allClosures: List<ClosureRecord>,
    isAdmin: Boolean,
    canApprove: Boolean,
    canDelete: Boolean,
    api: ApiClient,
    onDismiss: () -> Unit,
    onEdit: (ClosureRecord) -> Unit,
    onApprove: suspend (ClosureRecord) -> Unit,
    onDelete: suspend (ClosureRecord) -> Unit,
) {
    val scope = rememberCoroutineScope()
    var record by remember(initialRecord) { mutableStateOf(initialRecord) }
    var loadingDetail by remember { mutableStateOf(false) }
    var submitting by remember { mutableStateOf(false) }

    LaunchedEffect(initialRecord.id) {
        val id = initialRecord.id ?: return@LaunchedEffect
        loadingDetail = true
        try {
            val res = api.get(ApiConfig.pmsClosureById(id)).asMapOrNull()
            if (res != null) {
                record = ClosureRecord.fromMap(res)
            }
        } catch (_: Exception) {
        } finally {
            loadingDetail = false
        }
    }

    val lateStatus = computeClosureLateStatus(record, allClosures)
    val isApproved = record.status.equals("approved", ignoreCase = true)
    val statusBg = if (isApproved) Color(0xFFDCFCE7) else Color(0xFFFEF3C7)
    val statusFg = if (isApproved) Color(0xFF15803D) else Color(0xFFB45309)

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
                .heightIn(max = 700.dp)
                .navigationBarsPadding(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 10.dp, top = 4.dp, end = 12.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close")
                }
                Text(
                    text = "Closure Details",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = AppColors.TextPrimary,
                    modifier = Modifier.weight(1f),
                )
                TextButton(
                    onClick = {
                        onDismiss()
                        onEdit(record)
                    },
                    enabled = !submitting,
                ) {
                    Icon(Icons.Outlined.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Edit")
                }
            }
            HorizontalDivider(color = AppColors.BorderColor)
            if (loadingDetail) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }

            Column(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                // Summary Banner
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = Color(0xFFF8FAFC),
                    border = BorderStroke(1.dp, AppColors.BorderColor),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(Color(0xFFEEF2FF))
                                    .padding(9.dp),
                            ) {
                                Icon(Icons.Outlined.Description, contentDescription = null, tint = Color(0xFF4F46E5), modifier = Modifier.size(20.dp))
                            }
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Closure Summary", fontSize = 15.sp, fontWeight = FontWeight.ExtraBold, color = AppColors.TextPrimary)
                                Text(record.formattedLongDate, fontSize = 11.5.sp, color = AppColors.TextSecondary)
                            }
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(statusBg)
                                    .padding(horizontal = 10.dp, vertical = 4.dp),
                            ) {
                                Text(record.status.uppercase(Locale.US), fontSize = 10.5.sp, fontWeight = FontWeight.ExtraBold, color = statusFg)
                            }
                        }
                        Spacer(Modifier.height(12.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            ClosureMetaTile("TOTAL TIME", record.totalHoursLabel, modifier = Modifier.weight(1f))
                            ClosureMetaTile(
                                label = "SUBMITTED",
                                value = "${record.formattedSubmittedTime} • ${record.formattedSubmittedDate}",
                                badgeText = lateStatus.label,
                                badgeBg = when {
                                    lateStatus.isInTime -> Color(0xFFDCFCE7)
                                    lateStatus.isWaived -> Color(0xFFFEF3C7)
                                    else -> Color(0xFFFFE4E6)
                                },
                                badgeFg = when {
                                    lateStatus.isInTime -> Color(0xFF15803D)
                                    lateStatus.isWaived -> Color(0xFFB45309)
                                    else -> Color(0xFFE11D48)
                                },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }

                if (isAdmin) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = Color.White,
                        border = BorderStroke(1.dp, AppColors.BorderColor),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFFEEF2FF)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(record.initials, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold, color = Color(0xFF4F46E5))
                            }
                            Spacer(Modifier.width(10.dp))
                            Column {
                                Text(record.employeeName, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = AppColors.TextPrimary)
                                Text("Employee", fontSize = 11.5.sp, color = AppColors.TextSecondary)
                            }
                        }
                    }
                }

                if (record.remarks.isNotEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = Color(0xFFF8FAFC),
                        border = BorderStroke(1.dp, AppColors.BorderColor),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text("ADDITIONAL REMARKS", fontSize = 10.5.sp, fontWeight = FontWeight.ExtraBold, color = AppColors.TextSecondary, letterSpacing = 0.7.sp)
                            Spacer(Modifier.height(4.dp))
                            Text(record.remarks, fontSize = 13.sp, color = AppColors.TextPrimary)
                        }
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "TASK BREAKDOWN",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = AppColors.TextSecondary,
                        letterSpacing = 0.8.sp,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = "${record.items.size} ${if (record.items.size == 1) "Project Entry" else "Project Entries"}",
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = AppColors.TextSecondary,
                    )
                }

                if (record.items.isEmpty()) {
                    Text("No task items recorded.", color = AppColors.TextSecondary, modifier = Modifier.padding(vertical = 12.dp))
                } else {
                    record.items.forEach { item ->
                        val hoursLabel = if (item.hoursSpent == item.hoursSpent.roundToLong().toDouble()) {
                            "${item.hoursSpent.toInt()} hrs"
                        } else {
                            String.format(Locale.US, "%.1f hrs", item.hoursSpent)
                        }
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = Color.White,
                            border = BorderStroke(1.dp, AppColors.BorderColor),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    if (item.projectName.isNotEmpty() || item.projectId.isNotEmpty()) {
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(Color(0xFFF1F5F9))
                                                .padding(horizontal = 8.dp, vertical = 4.dp),
                                        ) {
                                            Text(
                                                text = item.projectName.ifEmpty { item.projectId },
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = AppColors.TextPrimary,
                                            )
                                        }
                                    }
                                    if (item.projectPhase.isNotEmpty()) {
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(Color(0xFFDBEAFE))
                                                .padding(horizontal = 8.dp, vertical = 4.dp),
                                        ) {
                                            Text(item.projectPhase, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color(0xFF1D4ED8))
                                        }
                                    }
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(Color(0xFFEEF2FF))
                                            .padding(horizontal = 8.dp, vertical = 4.dp),
                                    ) {
                                        Text(hoursLabel, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, color = Color(0xFF4F46E5))
                                    }
                                }
                                if (item.taskTitle.isNotEmpty() && item.taskTitle != item.taskDescription.trim()) {
                                    Spacer(Modifier.height(8.dp))
                                    Text(item.taskTitle, fontSize = 13.5.sp, fontWeight = FontWeight.ExtraBold, color = AppColors.TextPrimary)
                                }
                                Spacer(Modifier.height(8.dp))
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(Color(0xFFF8FAFC))
                                        .padding(11.dp),
                                ) {
                                    Text(
                                        text = item.plainDescription.ifEmpty { "No task description provided." },
                                        fontSize = 13.sp,
                                        lineHeight = 19.sp,
                                        color = AppColors.TextPrimary,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if ((canApprove && !isApproved) || canDelete) {
                HorizontalDivider(color = AppColors.BorderColor)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, top = 12.dp, end = 16.dp, bottom = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (canDelete) {
                        OutlinedButton(
                            onClick = {
                                scope.launch {
                                    submitting = true
                                    try {
                                        onDelete(record)
                                        onDismiss()
                                    } finally {
                                        submitting = false
                                    }
                                }
                            },
                            enabled = !submitting,
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFFE11D48)),
                            border = BorderStroke(1.dp, Color(0xFFFECDD3)),
                        ) {
                            Icon(Icons.Outlined.Delete, contentDescription = null, modifier = Modifier.size(17.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Delete")
                        }
                    }
                    Spacer(Modifier.weight(1f))
                    if (canApprove && !isApproved) {
                        Button(
                            onClick = {
                                scope.launch {
                                    submitting = true
                                    try {
                                        onApprove(record)
                                        onDismiss()
                                    } finally {
                                        submitting = false
                                    }
                                }
                            },
                            enabled = !submitting,
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF059669)),
                            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 12.dp),
                        ) {
                            Icon(Icons.Outlined.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Approve Closure")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ClosureMetaTile(
    label: String,
    value: String,
    badgeText: String? = null,
    badgeBg: Color? = null,
    badgeFg: Color? = null,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = Color.White,
        border = BorderStroke(1.dp, AppColors.BorderColor),
        modifier = modifier,
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Text(label, fontSize = 9.5.sp, fontWeight = FontWeight.ExtraBold, color = AppColors.TextSecondary, letterSpacing = 0.6.sp)
            Spacer(Modifier.height(3.dp))
            Text(value, fontSize = 12.5.sp, fontWeight = FontWeight.ExtraBold, color = AppColors.TextPrimary)
            if (!badgeText.isNullOrEmpty() && badgeBg != null && badgeFg != null) {
                Spacer(Modifier.height(4.dp))
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(badgeBg)
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                ) {
                    Text(badgeText, fontSize = 9.5.sp, fontWeight = FontWeight.ExtraBold, color = badgeFg)
                }
            }
        }
    }
}

private class DraftClosureEntry(
    initialProjectId: String = "",
    initialProjectLabel: String = "",
    initialPhase: String = "",
    initialDescription: String = "",
    initialHours: String = "",
) {
    var projectId by mutableStateOf(initialProjectId)
    var projectLabel by mutableStateOf(initialProjectLabel)
    var phase by mutableStateOf(initialPhase)
    var description by mutableStateOf(initialDescription)
    var hours by mutableStateOf(initialHours)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ClosureFormSheet(
    api: ApiClient,
    existing: ClosureRecord? = null,
    onDismiss: () -> Unit,
    onSaved: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val isEdit = existing != null
    var closureDate by remember {
        mutableStateOf(
            existing?.let { DateFormatCompat.parseIsoDate(it.closureDateIso) } ?: Date(),
        )
    }
    val status = remember(existing) {
        existing?.status?.takeIf { it.isNotEmpty() } ?: "Submitted"
    }
    val entries = remember(existing) {
        mutableStateListOf<DraftClosureEntry>().apply {
            if (existing != null && existing.items.isNotEmpty()) {
                existing.items.forEach { itItem ->
                    add(
                        DraftClosureEntry(
                            initialProjectId = itItem.projectId,
                            initialProjectLabel = itItem.projectName.ifEmpty { itItem.projectId },
                            initialPhase = itItem.projectPhase,
                            initialDescription = itItem.plainDescription,
                            initialHours = if (itItem.hoursSpent > 0) "${itItem.hoursSpent}" else "",
                        ),
                    )
                }
            } else {
                add(DraftClosureEntry())
            }
        }
    }
    val phases = remember(existing) {
        mutableStateListOf<String>().apply {
            addAll(kDefaultClosurePhases)
            existing?.items?.forEach { item ->
                if (item.projectPhase.isNotEmpty() && !contains(item.projectPhase)) {
                    add(item.projectPhase)
                }
            }
        }
    }

    var projects by remember { mutableStateOf<List<ClosureProjectOption>>(emptyList()) }
    var loadingProjects by remember { mutableStateOf(true) }
    var submitting by remember { mutableStateOf(false) }
    var formError by remember { mutableStateOf<String?>(null) }

    var showDatePicker by remember { mutableStateOf(false) }
    var projectPickerIndex by remember { mutableStateOf<Int?>(null) }
    var phasePickerIndex by remember { mutableStateOf<Int?>(null) }
    var customPhaseIndex by remember { mutableStateOf<Int?>(null) }

    LaunchedEffect(Unit) {
        try {
            val res = api.get(ApiConfig.PMS_PROJECTS, queryParams = mapOf("limit" to "500"))
            val rows = extractMapList(res, listOf("data", "projects", "rows"))
            projects = rows.map { ClosureProjectOption.fromMap(it) }
        } catch (_: Exception) {
        } finally {
            loadingProjects = false
        }
    }

    val totalHours = entries.sumOf { it.hours.trim().toDoubleOrNull() ?: 0.0 }
    val totalStr = if (totalHours == totalHours.roundToLong().toDouble()) {
        "${totalHours.toInt()}"
    } else {
        String.format(Locale.US, "%.1f", totalHours)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = Color.White,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 720.dp)
                .imePadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(start = 18.dp, end = 18.dp, bottom = 22.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isEdit) "Edit Daily Closure" else "Daily Closure",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = AppColors.TextPrimary,
                    )
                    Text(
                        text = if (isEdit) {
                            "Update tasks and hours recorded for this closure"
                        } else {
                            "Record tasks completed during the day"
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

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    onClick = { showDatePicker = true },
                    shape = RoundedCornerShape(12.dp),
                    color = AppColors.InputFill,
                    border = BorderStroke(1.dp, AppColors.InputBorder),
                    modifier = Modifier.weight(1f),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Closure Date *", fontSize = 11.sp, color = AppColors.TextSecondary)
                            Text(DateFormatCompat.formatDate(closureDate, "dd-MM-yyyy"), fontSize = 13.5.sp, color = AppColors.TextPrimary)
                        }
                        Icon(Icons.Rounded.CalendarToday, contentDescription = null, modifier = Modifier.size(17.dp), tint = AppColors.TextSecondary)
                    }
                }
                Spacer(Modifier.width(10.dp))
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color(0xFFEEF2FF),
                    border = BorderStroke(1.dp, Color(0xFFE0E7FF)),
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text("TOTAL HOURS", fontSize = 9.5.sp, fontWeight = FontWeight.ExtraBold, color = Color(0xFF4F46E5))
                        Text("$totalStr hrs", fontSize = 15.sp, fontWeight = FontWeight.Black, color = Color(0xFF4F46E5))
                    }
                }
            }
            Spacer(Modifier.height(14.dp))

            entries.forEachIndexed { idx, entry ->
                val matchedProj = projects.firstOrNull { it.value == entry.projectId }
                val projectDisplay = matchedProj?.label ?: when {
                    entry.projectLabel.isNotEmpty() -> entry.projectLabel
                    loadingProjects -> "Loading projects..."
                    else -> "Select Project..."
                }

                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = Color(0xFFF8FAFC),
                    border = BorderStroke(1.dp, AppColors.BorderColor),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 12.dp),
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "TASK ${idx + 1}",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color(0xFF4F46E5),
                                letterSpacing = 0.7.sp,
                                modifier = Modifier.weight(1f),
                            )
                            if (entries.size > 1) {
                                IconButton(
                                    onClick = { entries.removeAt(idx) },
                                    modifier = Modifier.size(24.dp),
                                ) {
                                    Icon(Icons.Rounded.Close, contentDescription = "Remove", tint = Color(0xFFE11D48), modifier = Modifier.size(18.dp))
                                }
                            }
                        }

                        Surface(
                            onClick = { if (projects.isNotEmpty()) projectPickerIndex = idx },
                            shape = RoundedCornerShape(12.dp),
                            color = Color.White,
                            border = BorderStroke(1.dp, AppColors.InputBorder),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Team Office Project *", fontSize = 11.sp, color = AppColors.TextSecondary)
                                    Text(projectDisplay, maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 13.5.sp, color = AppColors.TextPrimary)
                                }
                                Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = null, tint = AppColors.TextSecondary)
                            }
                        }

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Surface(
                                onClick = { phasePickerIndex = idx },
                                shape = RoundedCornerShape(12.dp),
                                color = Color.White,
                                border = BorderStroke(1.dp, AppColors.InputBorder),
                                modifier = Modifier.weight(1f),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("Phase", fontSize = 11.sp, color = AppColors.TextSecondary)
                                        Text(
                                            text = entry.phase.ifEmpty { "Select phase..." },
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            fontSize = 13.5.sp,
                                            color = AppColors.TextPrimary,
                                        )
                                    }
                                    Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = null, tint = AppColors.TextSecondary)
                                }
                            }
                            Spacer(Modifier.width(8.dp))
                            OutlinedIconButton(onClick = { customPhaseIndex = idx }) {
                                Icon(Icons.Rounded.Add, contentDescription = "Add Custom Phase", modifier = Modifier.size(18.dp))
                            }
                        }

                        OutlinedTextField(
                            value = entry.description,
                            onValueChange = { entry.description = it; formError = null },
                            label = { Text("Task Description *") },
                            placeholder = { Text("Describe work completed on this project...") },
                            minLines = 3,
                            maxLines = 4,
                            shape = RoundedCornerShape(12.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = Color.White,
                                unfocusedContainerColor = Color.White,
                            ),
                            modifier = Modifier.fillMaxWidth(),
                        )

                        OutlinedTextField(
                            value = entry.hours,
                            onValueChange = { entry.hours = it; formError = null },
                            label = { Text("Hours Spent *") },
                            placeholder = { Text("e.g. 4.5") },
                            leadingIcon = { Icon(Icons.Rounded.AccessTime, contentDescription = null, modifier = Modifier.size(18.dp)) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = Color.White,
                                unfocusedContainerColor = Color.White,
                            ),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }

            OutlinedButton(
                onClick = { entries.add(DraftClosureEntry()) },
                shape = RoundedCornerShape(12.dp),
                contentPadding = PaddingValues(vertical = 12.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Add Task Entry")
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
                        for (i in entries.indices) {
                            val e = entries[i]
                            if (e.projectId.isEmpty() && projects.isNotEmpty()) {
                                formError = "Please select a Team Office project for Task ${i + 1}."
                                return@Button
                            }
                            if (e.description.trim().isEmpty()) {
                                formError = "Please provide a task description for Task ${i + 1}."
                                return@Button
                            }
                            val hrs = e.hours.trim().toDoubleOrNull() ?: 0.0
                            if (hrs <= 0) {
                                formError = "Please enter valid hours spent for Task ${i + 1}."
                                return@Button
                            }
                        }
                        submitting = true
                        val payload = mapOf(
                            "closure_date" to DateFormatCompat.formatDateIso(closureDate),
                            "remarks" to (existing?.remarks ?: ""),
                            "status" to status,
                            "items" to entries.map { e ->
                                mapOf(
                                    "project_id" to e.projectId,
                                    "project_phase" to e.phase.ifEmpty { null },
                                    "task_description" to e.description.trim(),
                                    "hours_spent" to (e.hours.trim().toDoubleOrNull() ?: 0.0),
                                )
                            },
                        )
                        scope.launch {
                            try {
                                if (isEdit && existing?.id != null) {
                                    api.put(ApiConfig.pmsClosureById(existing.id), body = payload)
                                } else {
                                    api.post(ApiConfig.PMS_CLOSURES, body = payload)
                                }
                                onSaved()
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
                        Text(if (isEdit) "Update Closure" else "Submit Closure")
                    }
                }
            }
        }
    }

    if (showDatePicker) {
        AppDatePickerDialog(
            initialDate = closureDate,
            onDismiss = { showDatePicker = false },
            onDateSelected = { closureDate = it },
        )
    }

    projectPickerIndex?.let { idx ->
        MobileOptionBottomSheet(
            title = "Select Project",
            includeAllOption = false,
            selectedValue = entries.getOrNull(idx)?.projectId,
            options = projects.map { MobileOption<String?>(it.value, it.label) },
            onDismiss = { projectPickerIndex = null },
            onSelected = { valStr ->
                if (valStr != null) {
                    val chosen = projects.firstOrNull { it.value == valStr }
                    if (chosen != null) {
                        entries[idx].projectId = chosen.value
                        entries[idx].projectLabel = chosen.label
                        formError = null
                    }
                }
            },
        )
    }

    phasePickerIndex?.let { idx ->
        MobileOptionBottomSheet(
            title = "Select Phase",
            includeAllOption = false,
            selectedValue = entries.getOrNull(idx)?.phase,
            options = phases.map { MobileOption<String?>(it, it) },
            onDismiss = { phasePickerIndex = null },
            onSelected = { ph ->
                if (ph != null) entries[idx].phase = ph
            },
        )
    }

    customPhaseIndex?.let { idx ->
        var customName by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { customPhaseIndex = null },
            title = { Text("Add Phase") },
            text = {
                OutlinedTextField(
                    value = customName,
                    onValueChange = { customName = it },
                    placeholder = { Text("Enter phase name...") },
                    singleLine = true,
                )
            },
            dismissButton = {
                TextButton(onClick = { customPhaseIndex = null }) { Text("Cancel") }
            },
            confirmButton = {
                Button(onClick = {
                    val added = customName.trim()
                    if (added.isNotEmpty()) {
                        if (!phases.contains(added)) phases.add(added)
                        entries[idx].phase = added
                    }
                    customPhaseIndex = null
                }) { Text("Add") }
            },
        )
    }
}
