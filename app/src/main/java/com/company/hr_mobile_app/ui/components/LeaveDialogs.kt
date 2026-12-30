package com.company.hr_mobile_app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AttachFile
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.rounded.AccessTime
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.company.hr_mobile_app.models.LeaveRecord
import com.company.hr_mobile_app.models.LeaveStatus
import com.company.hr_mobile_app.models.formatDisplayDate
import com.company.hr_mobile_app.models.leaveStatusStyle
import com.company.hr_mobile_app.models.metaForLeaveType
import com.company.hr_mobile_app.ui.theme.AppColors
import com.company.hr_mobile_app.utils.DateFormatCompat
import kotlinx.coroutines.launch
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LeaveDetailsSheet(
    record: LeaveRecord,
    canApprove: Boolean = false,
    canCancel: Boolean = false,
    onDismiss: () -> Unit,
    onStatusAction: (suspend (LeaveRecord, String) -> Unit)? = null,
    onCancel: (suspend (LeaveRecord) -> Unit)? = null,
) {
    val scope = rememberCoroutineScope()
    var submitting by remember { mutableStateOf(false) }

    val statusStyle = leaveStatusStyle(record.status)
    val typeMeta = metaForLeaveType(record.leaveType)
    val isPending = record.status == LeaveStatus.PENDING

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
                .heightIn(max = 680.dp)
                .navigationBarsPadding(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 10.dp, top = 4.dp, end = 16.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close", tint = AppColors.TextPrimary)
                }
                Text(
                    text = "Leave Details",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = AppColors.TextPrimary,
                    modifier = Modifier.weight(1f),
                )
            }
            HorizontalDivider(color = AppColors.BorderColor)

            Column(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
            ) {
                // Employee identity card
                Surface(
                    shape = RoundedCornerShape(14.dp),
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
                                .size(50.dp)
                                .clip(CircleShape)
                                .background(Color(0xFFDCFCE7)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(record.initials, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Color(0xFF047857))
                        }
                        Spacer(Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(record.employeeName, fontSize = 17.sp, fontWeight = FontWeight.Bold, color = AppColors.TextPrimary)
                            Spacer(Modifier.height(4.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Outlined.Badge, contentDescription = null, modifier = Modifier.size(14.dp), tint = AppColors.TextSecondary)
                                Spacer(Modifier.width(5.dp))
                                Text("Employee Code: ${record.employeeCode}", fontSize = 12.5.sp, color = AppColors.TextSecondary)
                            }
                            if (record.department.isNotEmpty()) {
                                Spacer(Modifier.height(2.dp))
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Outlined.Layers, contentDescription = null, modifier = Modifier.size(14.dp), tint = AppColors.TextSecondary)
                                    Spacer(Modifier.width(5.dp))
                                    Text(
                                        text = "Department: ${record.department}",
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        fontSize = 12.5.sp,
                                        color = AppColors.TextSecondary,
                                    )
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))

                // Leave Type & Status Banner
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(typeMeta.bgColor.copy(alpha = 0.65f))
                        .padding(horizontal = 14.dp, vertical = 11.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Rounded.CalendarToday, contentDescription = null, modifier = Modifier.size(18.dp), tint = typeMeta.accentColor)
                    Spacer(Modifier.width(10.dp))
                    Text(record.leaveType, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = AppColors.TextPrimary, modifier = Modifier.weight(1f))
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .background(statusStyle.bgColor)
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                    ) {
                        Text(statusStyle.label, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, color = statusStyle.textColor, letterSpacing = 0.3.sp)
                    }
                }
                Spacer(Modifier.height(12.dp))

                // Details list card
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = Color.White,
                    border = BorderStroke(1.dp, AppColors.BorderColor),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column {
                        LeaveDetailRow(Icons.Rounded.CalendarToday, "From Date", formatDisplayDate(record.startDateIso))
                        LeaveDetailDivider()
                        LeaveDetailRow(Icons.Rounded.CalendarToday, "To Date", formatDisplayDate(record.endDateIso))
                        LeaveDetailDivider()
                        LeaveDetailRow(Icons.Rounded.AccessTime, "Duration", record.durationLabel)
                        LeaveDetailDivider()
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.Top,
                        ) {
                            Icon(
                                Icons.Outlined.ChatBubbleOutline,
                                contentDescription = null,
                                tint = AppColors.TextSecondary,
                                modifier = Modifier.padding(top = 2.dp).size(18.dp),
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Reason", fontSize = 13.5.sp, color = AppColors.TextSecondary)
                                Spacer(Modifier.height(3.dp))
                                Text(record.reason, fontSize = 14.sp, fontWeight = FontWeight.Medium, color = AppColors.TextPrimary)
                            }
                        }
                        LeaveDetailDivider()
                        LeaveDetailRow(Icons.Rounded.CalendarToday, "Submitted On", formatDisplayDate(record.submittedIso))
                    }
                }

                if (isPending && ((canApprove && onStatusAction != null) || (canCancel && onCancel != null))) {
                    Spacer(Modifier.height(14.dp))
                    if (canApprove && onStatusAction != null) {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                            OutlinedButton(
                                onClick = {
                                    scope.launch {
                                        submitting = true
                                        try {
                                            onStatusAction(record, "Rejected")
                                            onDismiss()
                                        } finally {
                                            submitting = false
                                        }
                                    }
                                },
                                enabled = !submitting,
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFFE11D48)),
                                border = BorderStroke(1.dp, Color(0xFFFDA4AF)),
                                contentPadding = PaddingValues(vertical = 12.dp),
                                modifier = Modifier.weight(1f),
                            ) {
                                Icon(Icons.Rounded.Close, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Reject")
                            }
                            Button(
                                onClick = {
                                    scope.launch {
                                        submitting = true
                                        try {
                                            onStatusAction(record, "Approved")
                                            onDismiss()
                                        } finally {
                                            submitting = false
                                        }
                                    }
                                },
                                enabled = !submitting,
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF059669)),
                                contentPadding = PaddingValues(vertical = 12.dp),
                                modifier = Modifier.weight(1f),
                            ) {
                                Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Approve")
                            }
                        }
                    } else if (canCancel && onCancel != null) {
                        OutlinedButton(
                            onClick = {
                                scope.launch {
                                    submitting = true
                                    try {
                                        onCancel(record)
                                        onDismiss()
                                    } finally {
                                        submitting = false
                                    }
                                }
                            },
                            enabled = !submitting,
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFFE11D48)),
                            border = BorderStroke(1.dp, Color(0xFFFDA4AF)),
                            contentPadding = PaddingValues(vertical = 12.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text("Cancel Request")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LeaveDetailDivider() {
    HorizontalDivider(
        modifier = Modifier.padding(horizontal = 14.dp),
        color = Color(0xFFF1F5F9),
        thickness = 1.dp,
    )
}

@Composable
private fun LeaveDetailRow(icon: ImageVector, label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp), tint = AppColors.TextSecondary)
        Spacer(Modifier.width(12.dp))
        Text(label, fontSize = 13.5.sp, color = AppColors.TextSecondary, modifier = Modifier.weight(1f))
        Text(value, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = AppColors.TextPrimary)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LeavesOnDateSheet(
    date: Date,
    records: List<LeaveRecord>,
    onDismiss: () -> Unit,
    onSelectRecord: (LeaveRecord) -> Unit,
) {
    val formattedTitle = DateFormatCompat.formatDate(date, "d MMM yyyy")

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = Color.White,
        shape = RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 520.dp)
                .navigationBarsPadding(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 10.dp, end = 16.dp, bottom = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close", tint = AppColors.TextPrimary)
                }
                Text(
                    text = "Leaves on $formattedTitle",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = AppColors.TextPrimary,
                    modifier = Modifier.weight(1f),
                )
            }
            HorizontalDivider(color = AppColors.BorderColor)
            if (records.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(32.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text("No leaves scheduled on this date.", color = AppColors.TextSecondary)
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(records) { rec ->
                        val typeMeta = metaForLeaveType(rec.leaveType)
                        val isLopWaiver = rec.isWaiver && rec.leaveType.lowercase(Locale.US).contains("lop")
                        val pillBg = if (isLopWaiver) Color(0xFFFEF3C7) else typeMeta.bgColor
                        val pillFg = if (isLopWaiver) Color(0xFFB45309) else typeMeta.accentColor
                        val pillLabel = if (isLopWaiver) "LOP (WAIVER)" else typeMeta.displayName.uppercase(Locale.US)

                        Surface(
                            onClick = {
                                onDismiss()
                                onSelectRecord(rec)
                            },
                            shape = RoundedCornerShape(14.dp),
                            color = Color.White,
                            border = BorderStroke(1.dp, AppColors.BorderColor),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(CircleShape)
                                        .background(Color(0xFFDCFCE7)),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(rec.initials, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Color(0xFF047857))
                                }
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(rec.employeeName, maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 14.5.sp, fontWeight = FontWeight.Bold, color = AppColors.TextPrimary)
                                    if (rec.department.isNotEmpty()) {
                                        Text("Dept: ${rec.department}", maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 12.sp, color = AppColors.TextSecondary)
                                    }
                                }
                                Spacer(Modifier.width(8.dp))
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(pillBg)
                                        .padding(horizontal = 10.dp, vertical = 4.dp),
                                ) {
                                    Text(pillLabel, fontSize = 10.5.sp, fontWeight = FontWeight.ExtraBold, color = pillFg)
                                }
                                Spacer(Modifier.width(4.dp))
                                Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = AppColors.TextSecondary, modifier = Modifier.size(20.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ApplyLeaveSheet(
    balancesByType: Map<String, Pair<Int, Int>>? = null,
    onDismiss: () -> Unit,
    onSubmit: (Map<String, Any?>) -> Unit,
) {
    val leaveTypes = listOf(
        "Paid Leave",
        "Sick Leave",
        "Emergency Leave",
        "Compensatory Leave",
        "LOP (Loss Of Pay)",
    )
    val sessions = listOf("Full Day", "Session 1", "Session 2")

    var leaveType by remember { mutableStateOf("Paid Leave") }
    var startDate by remember { mutableStateOf(Date()) }
    var endDate by remember { mutableStateOf(Date()) }
    var startSession by remember { mutableStateOf("Full Day") }
    var endSession by remember { mutableStateOf("Full Day") }
    var compForDate by remember { mutableStateOf<Date?>(null) }
    var startHour by remember { mutableIntStateOf(9) }
    var startMin by remember { mutableIntStateOf(0) }
    var endHour by remember { mutableIntStateOf(18) }
    var endMin by remember { mutableIntStateOf(0) }
    var attachment by remember { mutableStateOf("") }
    var reason by remember { mutableStateOf("") }
    var validationError by remember { mutableStateOf<String?>(null) }

    var showTypeSheet by remember { mutableStateOf(false) }
    var showStartSessionSheet by remember { mutableStateOf(false) }
    var showEndSessionSheet by remember { mutableStateOf(false) }
    var showStartDatePicker by remember { mutableStateOf(false) }
    var showEndDatePicker by remember { mutableStateOf(false) }
    var showCompDatePicker by remember { mutableStateOf(false) }
    var showStartTimePicker by remember { mutableStateOf(false) }
    var showEndTimePicker by remember { mutableStateOf(false) }

    fun fmtTime(h: Int, m: Int) = String.format(Locale.US, "%02d:%02d", h, m)

    val bal = balancesByType?.get(leaveType)
    val isSick = leaveType == "Sick Leave"
    val isComp = leaveType == "Compensatory Leave"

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
                .imePadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(start = 18.dp, end = 18.dp, bottom = 20.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("APPLY FOR LEAVE", fontSize = 17.sp, fontWeight = FontWeight.ExtraBold, color = AppColors.TextPrimary)
                    Text("Add one or multiple leave requests below", fontSize = 12.sp, color = AppColors.TextSecondary)
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close")
                }
            }
            HorizontalDivider(color = AppColors.BorderColor)
            Spacer(Modifier.height(14.dp))

            // Leave Type Picker
            Surface(
                onClick = { showTypeSheet = true },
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
                        Text("LEAVE TYPE", fontSize = 11.sp, color = AppColors.TextSecondary)
                        Text(leaveType, fontSize = 14.sp, color = AppColors.TextPrimary)
                    }
                    Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = null, tint = AppColors.TextSecondary)
                }
            }

            if (bal != null) {
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text("Available Balance:", fontSize = 12.sp, color = AppColors.TextSecondary)
                    Text("${bal.first} / ${bal.second} days", fontSize = 12.5.sp, fontWeight = FontWeight.Bold, color = Color(0xFF059669))
                }
            }
            Spacer(Modifier.height(12.dp))

            // Start & End Date
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                Surface(
                    onClick = { showStartDatePicker = true },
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
                            Text("START DATE", fontSize = 10.5.sp, color = AppColors.TextSecondary)
                            Text(DateFormatCompat.formatDate(startDate, "dd-MM-yyyy"), fontSize = 13.5.sp, color = AppColors.TextPrimary)
                        }
                        Icon(Icons.Rounded.CalendarToday, contentDescription = null, modifier = Modifier.size(17.dp), tint = AppColors.TextSecondary)
                    }
                }
                Surface(
                    onClick = { showEndDatePicker = true },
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
                            Text("END DATE", fontSize = 10.5.sp, color = AppColors.TextSecondary)
                            Text(DateFormatCompat.formatDate(endDate, "dd-MM-yyyy"), fontSize = 13.5.sp, color = AppColors.TextPrimary)
                        }
                        Icon(Icons.Rounded.CalendarToday, contentDescription = null, modifier = Modifier.size(17.dp), tint = AppColors.TextSecondary)
                    }
                }
            }
            Spacer(Modifier.height(10.dp))

            // Start & End Session
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                Surface(
                    onClick = { showStartSessionSheet = true },
                    shape = RoundedCornerShape(12.dp),
                    color = AppColors.InputFill,
                    border = BorderStroke(1.dp, AppColors.InputBorder),
                    modifier = Modifier.weight(1f),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(startSession, fontSize = 13.5.sp, color = AppColors.TextPrimary, modifier = Modifier.weight(1f))
                        Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = null, tint = AppColors.TextSecondary, modifier = Modifier.size(18.dp))
                    }
                }
                Surface(
                    onClick = { showEndSessionSheet = true },
                    shape = RoundedCornerShape(12.dp),
                    color = AppColors.InputFill,
                    border = BorderStroke(1.dp, AppColors.InputBorder),
                    modifier = Modifier.weight(1f),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(endSession, fontSize = 13.5.sp, color = AppColors.TextPrimary, modifier = Modifier.weight(1f))
                        Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = null, tint = AppColors.TextSecondary, modifier = Modifier.size(18.dp))
                    }
                }
            }

            if (isComp) {
                Spacer(Modifier.height(12.dp))
                Surface(
                    onClick = { showCompDatePicker = true },
                    shape = RoundedCornerShape(12.dp),
                    color = AppColors.InputFill,
                    border = BorderStroke(1.dp, AppColors.InputBorder),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("WORKED ON DATE (COMP-OFF)", fontSize = 10.5.sp, color = AppColors.TextSecondary)
                            Text(
                                text = compForDate?.let { DateFormatCompat.formatDate(it, "dd-MM-yyyy") } ?: "Select worked date",
                                fontSize = 13.5.sp,
                                color = AppColors.TextPrimary,
                            )
                        }
                        Icon(Icons.Rounded.CalendarToday, contentDescription = null, modifier = Modifier.size(17.dp), tint = AppColors.TextSecondary)
                    }
                }
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    Surface(
                        onClick = { showStartTimePicker = true },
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
                                Text("START TIME *", fontSize = 10.5.sp, color = AppColors.TextSecondary)
                                Text(fmtTime(startHour, startMin), fontSize = 13.5.sp, color = AppColors.TextPrimary)
                            }
                            Icon(Icons.Rounded.AccessTime, contentDescription = null, modifier = Modifier.size(17.dp), tint = AppColors.TextSecondary)
                        }
                    }
                    Surface(
                        onClick = { showEndTimePicker = true },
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
                                Text("END TIME *", fontSize = 10.5.sp, color = AppColors.TextSecondary)
                                Text(fmtTime(endHour, endMin), fontSize = 13.5.sp, color = AppColors.TextPrimary)
                            }
                            Icon(Icons.Rounded.AccessTime, contentDescription = null, modifier = Modifier.size(17.dp), tint = AppColors.TextSecondary)
                        }
                    }
                }
            }

            if (isSick) {
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = attachment,
                    onValueChange = { attachment = it; validationError = null },
                    label = { Text("MEDICAL CERTIFICATE / ATTACHMENT URL *") },
                    placeholder = { Text("Required for Sick Leave (URL or doc ref)") },
                    leadingIcon = { Icon(Icons.Outlined.AttachFile, contentDescription = null, modifier = Modifier.size(18.dp)) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            Spacer(Modifier.height(12.dp))
            OutlinedTextField(
                value = reason,
                onValueChange = { reason = it; validationError = null },
                label = { Text("REASON *") },
                placeholder = { Text("Brief reason for your leave...") },
                minLines = 3,
                maxLines = 4,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth(),
            )

            if (validationError != null) {
                Spacer(Modifier.height(8.dp))
                Text(validationError!!, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFFB91C1C))
            }

            Spacer(Modifier.height(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(
                    onClick = onDismiss,
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(vertical = 14.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Text("CANCEL")
                }
                Button(
                    onClick = {
                        if (isSick && attachment.trim().isEmpty()) {
                            validationError = "Medical certificate / attachment is required for Sick Leave."
                            return@Button
                        }
                        if (reason.trim().isEmpty()) {
                            validationError = "Please enter a reason for your leave."
                            return@Button
                        }
                        val payload = linkedMapOf<String, Any?>(
                            "leaveType" to leaveType,
                            "startDate" to DateFormatCompat.formatDateIso(startDate),
                            "endDate" to DateFormatCompat.formatDateIso(endDate),
                            "startSession" to startSession,
                            "endSession" to endSession,
                            "reason" to reason.trim(),
                        )
                        if (attachment.trim().isNotEmpty()) {
                            payload["attachmentUrl"] = attachment.trim()
                        }
                        if (isComp) {
                            compForDate?.let {
                                payload["compensatoryForDate"] = DateFormatCompat.formatDateIso(it)
                            }
                            payload["compensatoryStartTime"] = "${fmtTime(startHour, startMin)}:00"
                            payload["compensatoryEndTime"] = "${fmtTime(endHour, endMin)}:00"
                        }
                        onSubmit(payload)
                    },
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = AppColors.SlateAction),
                    contentPadding = PaddingValues(vertical = 14.dp),
                    modifier = Modifier.weight(2f),
                ) {
                    Text("SUBMIT REQUEST")
                }
            }
        }
    }

    if (showTypeSheet) {
        MobileOptionBottomSheet(
            title = "Leave Type",
            includeAllOption = false,
            selectedValue = leaveType,
            options = leaveTypes.map { MobileOption<String?>(it, it) },
            onDismiss = { showTypeSheet = false },
            onSelected = { if (it != null) { leaveType = it; validationError = null } },
        )
    }
    if (showStartSessionSheet) {
        MobileOptionBottomSheet(
            title = "Start Session",
            includeAllOption = false,
            selectedValue = startSession,
            options = sessions.map { MobileOption<String?>(it, it) },
            onDismiss = { showStartSessionSheet = false },
            onSelected = { if (it != null) startSession = it },
        )
    }
    if (showEndSessionSheet) {
        MobileOptionBottomSheet(
            title = "End Session",
            includeAllOption = false,
            selectedValue = endSession,
            options = sessions.map { MobileOption<String?>(it, it) },
            onDismiss = { showEndSessionSheet = false },
            onSelected = { if (it != null) endSession = it },
        )
    }
    if (showStartDatePicker) {
        AppDatePickerDialog(
            initialDate = startDate,
            onDismiss = { showStartDatePicker = false },
            onDateSelected = {
                startDate = it
                if (endDate.before(startDate)) endDate = startDate
            },
        )
    }
    if (showEndDatePicker) {
        AppDatePickerDialog(
            initialDate = endDate,
            minDate = startDate,
            onDismiss = { showEndDatePicker = false },
            onDateSelected = { endDate = it },
        )
    }
    if (showCompDatePicker) {
        AppDatePickerDialog(
            initialDate = compForDate ?: startDate,
            onDismiss = { showCompDatePicker = false },
            onDateSelected = { compForDate = it },
        )
    }
    if (showStartTimePicker) {
        AppTimePickerDialog(startHour, startMin, onDismiss = { showStartTimePicker = false }) { h, m ->
            startHour = h; startMin = m
        }
    }
    if (showEndTimePicker) {
        AppTimePickerDialog(endHour, endMin, onDismiss = { showEndTimePicker = false }) { h, m ->
            endHour = h; endMin = m
        }
    }
}
