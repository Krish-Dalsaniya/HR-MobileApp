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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material.icons.outlined.StopCircle
import androidx.compose.material.icons.rounded.AccessTime
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.PlayArrow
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.company.hr_mobile_app.data.network.ApiClient
import com.company.hr_mobile_app.models.OooVehicleType
import com.company.hr_mobile_app.models.RegularizationRecord
import com.company.hr_mobile_app.models.RegularizationType
import com.company.hr_mobile_app.models.parseVehicleType
import com.company.hr_mobile_app.service.LocationPermissionRequiredException
import com.company.hr_mobile_app.service.LocationService
import com.company.hr_mobile_app.ui.theme.AppColors
import com.company.hr_mobile_app.utils.DateFormatCompat
import kotlinx.coroutines.launch
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RegularizationDetailSheet(
    record: RegularizationRecord,
    isManager: Boolean,
    canWithdraw: Boolean,
    onDismiss: () -> Unit,
    api: ApiClient? = null,
    isOwnTrip: Boolean = false,
    onStatusAction: (suspend (RegularizationRecord, String, String) -> Unit)? = null,
    onWithdraw: (suspend (RegularizationRecord) -> Unit)? = null,
    onStartJourney: (suspend (RegularizationRecord) -> Unit)? = null,
    onEndJourney: (suspend (RegularizationRecord) -> Unit)? = null,
) {
    val scope = rememberCoroutineScope()
    var remarks by remember { mutableStateOf("") }
    var submitting by remember { mutableStateOf(false) }
    var showMapSheet by remember { mutableStateOf(false) }

    val badgeText = if (record.isOutOfOffice) record.journeyStatus else record.status
    val (statusBg, statusFg) = if (record.isOutOfOffice) {
        when (record.journeyStatus.lowercase(Locale.US)) {
            "completed" -> Color(0xFFDCFCE7) to Color(0xFF15803D)
            "in progress" -> Color(0xFFDBEAFE) to Color(0xFF1D4ED8)
            "auto-ended" -> Color(0xFFFEF3C7) to Color(0xFFB45309)
            else -> Color(0xFFF1F5F9) to Color(0xFF475569)
        }
    } else {
        when {
            record.isApproved -> Color(0xFFDCFCE7) to Color(0xFF15803D)
            record.isRejected -> Color(0xFFFFE4E6) to Color(0xFFE11D48)
            else -> Color(0xFFFEF3C7) to Color(0xFFB45309)
        }
    }

    val showApprovalControls = isManager && record.isPending && !record.isOutOfOffice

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
                .imePadding()
                .navigationBarsPadding(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 10.dp, top = 4.dp, end = 16.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close")
                }
                Text("Request Details", fontSize = 18.sp, fontWeight = FontWeight.ExtraBold, color = AppColors.TextPrimary, modifier = Modifier.weight(1f))
            }
            HorizontalDivider(color = AppColors.BorderColor)

            Column(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                // Employee Header
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = Color(0xFFF8FAFC),
                    border = BorderStroke(1.dp, AppColors.BorderColor),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(record.type.bgColor),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(record.initials, fontSize = 14.sp, fontWeight = FontWeight.ExtraBold, color = record.type.textColor)
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(record.employeeName, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = AppColors.TextPrimary)
                            if (record.employeeEmail.isNotEmpty()) {
                                Text(record.employeeEmail, fontSize = 12.sp, color = AppColors.TextSecondary)
                            }
                        }
                    }
                }

                // Type & Status Banner
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(record.type.bgColor.copy(alpha = 0.45f))
                        .padding(horizontal = 14.dp, vertical = 11.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(record.type.bgColor)
                            .padding(horizontal = 9.dp, vertical = 4.dp),
                    ) {
                        Text(record.type.apiValue.uppercase(Locale.US), fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, color = record.type.textColor)
                    }
                    Spacer(Modifier.weight(1f))
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(statusBg)
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                    ) {
                        Text(badgeText.uppercase(Locale.US), fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, color = statusFg)
                    }
                }

                // Details Card
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = Color.White,
                    border = BorderStroke(1.dp, AppColors.BorderColor),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column {
                        if (record.isOnDuty && !record.endDateIso.isNullOrEmpty() && record.endDateIso != record.requestDateIso) {
                            RegInfoRow("From Date", fmtRegDisplayDate(record.requestDateIso))
                            RegRowDivider()
                            RegInfoRow("To Date", fmtRegDisplayDate(record.endDateIso))
                        } else {
                            RegInfoRow("Date", fmtRegDisplayDate(record.requestDateIso))
                        }
                        RegRowDivider()
                        RegInfoRow(if (record.isOnDuty) "From - To Time" else "Time", record.timeRangeLabel)
                        RegRowDivider()
                        RegInfoRow("No. of Hours", record.totalHoursLabel)

                        if (record.isOutOfOffice) {
                            RegRowDivider()
                            RegInfoRow(
                                label = "Journey Status",
                                value = record.journeyStatus,
                                valueColor = when {
                                    record.isInProgressJourney -> Color(0xFF1D4ED8)
                                    record.journeyStatus == "Auto-Ended" -> Color(0xFFB45309)
                                    else -> Color(0xFF0F766E)
                                },
                            )
                            if (record.startDestination.isNotEmpty()) {
                                RegRowDivider()
                                RegInfoRow("Start Destination", record.startDestination)
                            }
                            if (record.finalDestination.isNotEmpty()) {
                                RegRowDivider()
                                RegInfoRow("Final Destination", record.finalDestination)
                            }
                            if (record.startAddress.isNotEmpty()) {
                                RegRowDivider()
                                RegInfoRow("Start GPS", record.startAddress)
                            }
                            if (record.endAddress.isNotEmpty()) {
                                RegRowDivider()
                                RegInfoRow("End GPS", record.endAddress)
                            }
                            if (record.vehicleType.isNotEmpty()) {
                                RegRowDivider()
                                RegInfoRow(
                                    "Vehicle",
                                    if (record.ratePerKm != null) {
                                        String.format(Locale.US, "%s (₹%.2f/km)", record.vehicleTypeLabel, record.ratePerKm)
                                    } else {
                                        record.vehicleTypeLabel
                                    },
                                )
                            }
                            if (record.distanceKm != null) {
                                RegRowDivider()
                                RegInfoRow("Distance", String.format(Locale.US, "%.2f km", record.distanceKm))
                            }
                            if (record.reimbursementAmount != null) {
                                RegRowDivider()
                                RegInfoRow("Reimb.", String.format(Locale.US, "₹%.2f", record.reimbursementAmount))
                            }
                        }

                        RegRowDivider()
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                        ) {
                            Text(
                                text = if (record.isOutOfOffice) "Purpose" else "Reason",
                                fontSize = 13.sp,
                                color = AppColors.TextSecondary,
                                modifier = Modifier.width(106.dp),
                            )
                            Text(
                                text = record.reason,
                                textAlign = TextAlign.End,
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = AppColors.TextPrimary,
                                modifier = Modifier.weight(1f),
                            )
                        }

                        if (record.isOutOfOffice && record.assignedBy.isNotEmpty()) {
                            RegRowDivider()
                            RegInfoRow("Assigned By", record.assignedBy)
                        }
                        if (record.submittedIso.isNotEmpty()) {
                            RegRowDivider()
                            RegInfoRow("Submitted On", record.formattedSubmittedDate)
                        }
                        if (record.rejectionReason.isNotEmpty()) {
                            RegRowDivider()
                            RegInfoRow(
                                label = "Note",
                                value = record.rejectionReason,
                                valueColor = if (record.isRejected) Color(0xFFE11D48) else Color(0xFF059669),
                            )
                        }
                        if (record.reviewedByName.isNotEmpty()) {
                            RegRowDivider()
                            RegInfoRow("Reviewed By", record.reviewedByName)
                        }
                    }
                }

                if (record.isOutOfOffice && record.hasGpsCoordinates) {
                    OutlinedButton(
                        onClick = { showMapSheet = true },
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFF0F766E)),
                        border = BorderStroke(1.dp, Color(0xFF99F6E4)),
                        contentPadding = PaddingValues(vertical = 12.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(Icons.Outlined.Map, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("View Route Map")
                    }
                }

                if (record.isPlannedJourney && onStartJourney != null) {
                    Button(
                        onClick = {
                            scope.launch {
                                submitting = true
                                try {
                                    onStartJourney(record)
                                    onDismiss()
                                } finally {
                                    submitting = false
                                }
                            }
                        },
                        enabled = !submitting,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0F766E)),
                        contentPadding = PaddingValues(vertical = 14.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (submitting) "Capturing GPS..." else "Start Journey (Capture GPS)")
                    }
                }

                if (record.isInProgressJourney && onEndJourney != null) {
                    Button(
                        onClick = {
                            scope.launch {
                                submitting = true
                                try {
                                    onEndJourney(record)
                                    onDismiss()
                                } finally {
                                    submitting = false
                                }
                            }
                        },
                        enabled = !submitting,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFE11D48)),
                        contentPadding = PaddingValues(vertical = 14.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(Icons.Outlined.StopCircle, contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (submitting) "Capturing GPS..." else "End Journey (Capture GPS)")
                    }
                }

                if (showApprovalControls && onStatusAction != null) {
                    OutlinedTextField(
                        value = remarks,
                        onValueChange = { remarks = it },
                        label = { Text("Remarks (Optional)") },
                        placeholder = { Text("Enter remarks...") },
                        maxLines = 2,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            onClick = {
                                scope.launch {
                                    submitting = true
                                    try {
                                        onStatusAction(record, "Rejected", remarks.trim())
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
                            contentPadding = PaddingValues(vertical = 13.dp),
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
                                        onStatusAction(record, "Approved", remarks.trim())
                                        onDismiss()
                                    } finally {
                                        submitting = false
                                    }
                                }
                            },
                            enabled = !submitting,
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF059669)),
                            contentPadding = PaddingValues(vertical = 13.dp),
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Accept")
                        }
                    }
                }

                if (canWithdraw && onWithdraw != null) {
                    OutlinedButton(
                        onClick = {
                            scope.launch {
                                submitting = true
                                try {
                                    onWithdraw(record)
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
                        Icon(Icons.Outlined.DeleteOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (record.isPending) "Withdraw Request" else "Delete Request")
                    }
                }
            }
        }
    }

    if (showMapSheet) {
        JourneyMapSheet(
            record = record,
            onDismiss = { showMapSheet = false },
            api = api,
            isManagerView = isManager,
            isOwnTrip = isOwnTrip,
        )
    }
}

@Composable
private fun RegRowDivider() {
    HorizontalDivider(
        modifier = Modifier.padding(horizontal = 14.dp),
        color = Color(0xFFF1F5F9),
        thickness = 1.dp,
    )
}

@Composable
private fun RegInfoRow(
    label: String,
    value: String,
    valueColor: Color = AppColors.TextPrimary,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Text(label, fontSize = 13.sp, color = AppColors.TextSecondary, modifier = Modifier.width(120.dp))
        Spacer(Modifier.width(12.dp))
        Text(
            text = value,
            textAlign = TextAlign.End,
            fontSize = 13.5.sp,
            fontWeight = FontWeight.Bold,
            color = valueColor,
            modifier = Modifier.weight(1f),
        )
    }
}

private fun fmtRegDisplayDate(iso: String): String {
    val d = DateFormatCompat.parseIsoDate(iso) ?: return iso.ifEmpty { "-" }
    return DateFormatCompat.formatDate(d, "d MMM yyyy")
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ApplyRegularizationSheet(
    initialType: RegularizationType = RegularizationType.ON_DUTY,
    availableTypes: List<RegularizationType> = listOf(
        RegularizationType.ON_DUTY,
        RegularizationType.WAIVER,
        RegularizationType.REGULARIZATION,
    ),
    employeeNames: List<String> = emptyList(),
    onRequestLocationPermission: () -> Unit = {},
    onDismiss: () -> Unit,
    onSubmit: (Map<String, Any?>) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val types = availableTypes.ifEmpty {
        listOf(RegularizationType.ON_DUTY, RegularizationType.WAIVER, RegularizationType.REGULARIZATION)
    }
    var selectedType by remember {
        mutableStateOf(if (types.contains(initialType)) initialType else types.first())
    }
    var requestDate by remember { mutableStateOf(Date()) }
    var endDate by remember { mutableStateOf(Date()) }
    var fromHour by remember { mutableIntStateOf(9) }
    var fromMin by remember { mutableIntStateOf(0) }
    var toHour by remember { mutableIntStateOf(10) }
    var toMin by remember { mutableIntStateOf(0) }
    var reason by remember { mutableStateOf("") }
    var assignedBy by remember { mutableStateOf("") }
    var startDest by remember { mutableStateOf("") }
    var finalDest by remember { mutableStateOf("") }
    var selectedVehicleType by remember { mutableStateOf<OooVehicleType?>(null) }
    var capturingStartGps by remember { mutableStateOf(false) }
    var validationError by remember { mutableStateOf<String?>(null) }

    var showReqDatePicker by remember { mutableStateOf(false) }
    var showEndDatePicker by remember { mutableStateOf(false) }
    var showFromTimePicker by remember { mutableStateOf(false) }
    var showToTimePicker by remember { mutableStateOf(false) }
    var showAssignedBySheet by remember { mutableStateOf(false) }
    var showVehicleSheet by remember { mutableStateOf(false) }

    fun fmtTime(h: Int, m: Int) = String.format(Locale.US, "%02d:%02d", h, m)

    val isOnDuty = selectedType == RegularizationType.ON_DUTY
    val isOutOfOffice = selectedType == RegularizationType.OUT_OF_OFFICE
    val diffMins = (toHour * 60 + toMin) - (fromHour * 60 + fromMin)
    val oooExceedsLimit = isOutOfOffice && diffMins > 240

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
                    Text(
                        text = "Apply Regularization / Permission",
                        fontSize = 17.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = AppColors.TextPrimary,
                    )
                    Text(
                        text = if (types.size == 1 && types.first() == RegularizationType.OUT_OF_OFFICE) {
                            "Submit an Out of Office permission request"
                        } else {
                            "On Duty, Waiver, or Regularization request"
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

            Text("Request Type", fontSize = 12.5.sp, fontWeight = FontWeight.Bold, color = AppColors.TextPrimary)
            Spacer(Modifier.height(8.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                types.forEach { t ->
                    val active = selectedType == t
                    Surface(
                        onClick = { selectedType = t; validationError = null },
                        shape = RoundedCornerShape(12.dp),
                        color = if (active) AppColors.SlateAction else Color.White,
                        border = BorderStroke(1.dp, if (active) AppColors.SlateAction else AppColors.BorderColor),
                    ) {
                        Text(
                            text = t.apiValue,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (active) Color.White else AppColors.TextPrimary,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                        )
                    }
                }
            }
            Spacer(Modifier.height(14.dp))

            if (!isOutOfOffice) {
                if (isOnDuty) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        Surface(
                            onClick = { showReqDatePicker = true },
                            shape = RoundedCornerShape(12.dp),
                            color = AppColors.InputFill,
                            border = BorderStroke(1.dp, AppColors.InputBorder),
                            modifier = Modifier.weight(1f),
                        ) {
                            Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("From Date", fontSize = 11.sp, color = AppColors.TextSecondary)
                                    Text(DateFormatCompat.formatDate(requestDate, "dd-MM-yyyy"), fontSize = 13.5.sp)
                                }
                                Icon(Icons.Rounded.CalendarToday, contentDescription = null, modifier = Modifier.size(17.dp))
                            }
                        }
                        Surface(
                            onClick = { showEndDatePicker = true },
                            shape = RoundedCornerShape(12.dp),
                            color = AppColors.InputFill,
                            border = BorderStroke(1.dp, AppColors.InputBorder),
                            modifier = Modifier.weight(1f),
                        ) {
                            Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("To Date", fontSize = 11.sp, color = AppColors.TextSecondary)
                                    Text(DateFormatCompat.formatDate(endDate, "dd-MM-yyyy"), fontSize = 13.5.sp)
                                }
                                Icon(Icons.Rounded.CalendarToday, contentDescription = null, modifier = Modifier.size(17.dp))
                            }
                        }
                    }
                } else {
                    Surface(
                        onClick = { showReqDatePicker = true },
                        shape = RoundedCornerShape(12.dp),
                        color = AppColors.InputFill,
                        border = BorderStroke(1.dp, AppColors.InputBorder),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Date", fontSize = 11.sp, color = AppColors.TextSecondary)
                                Text(DateFormatCompat.formatDate(requestDate, "dd-MM-yyyy"), fontSize = 13.5.sp)
                            }
                            Icon(Icons.Rounded.CalendarToday, contentDescription = null, modifier = Modifier.size(17.dp))
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    Surface(
                        onClick = { showFromTimePicker = true },
                        shape = RoundedCornerShape(12.dp),
                        color = AppColors.InputFill,
                        border = BorderStroke(1.dp, AppColors.InputBorder),
                        modifier = Modifier.weight(1f),
                    ) {
                        Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(if (isOnDuty) "From Time" else "Time From", fontSize = 11.sp, color = AppColors.TextSecondary)
                                Text(fmtTime(fromHour, fromMin), fontSize = 13.5.sp)
                            }
                            Icon(Icons.Rounded.AccessTime, contentDescription = null, modifier = Modifier.size(17.dp))
                        }
                    }
                    Surface(
                        onClick = { showToTimePicker = true },
                        shape = RoundedCornerShape(12.dp),
                        color = AppColors.InputFill,
                        border = BorderStroke(1.dp, AppColors.InputBorder),
                        modifier = Modifier.weight(1f),
                    ) {
                        Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(if (isOnDuty) "To Time" else "Time To", fontSize = 11.sp, color = AppColors.TextSecondary)
                                Text(fmtTime(toHour, toMin), fontSize = 13.5.sp)
                            }
                            Icon(Icons.Rounded.AccessTime, contentDescription = null, modifier = Modifier.size(17.dp))
                        }
                    }
                }
            }

            if (isOutOfOffice) {
                OutlinedTextField(
                    value = startDest,
                    onValueChange = { startDest = it; validationError = null },
                    label = { Text("Start Destination *") },
                    placeholder = { Text("e.g. Crudex Office") },
                    trailingIcon = {
                        IconButton(
                            onClick = {
                                if (capturingStartGps) return@IconButton
                                scope.launch {
                                    capturingStartGps = true
                                    try {
                                        val loc = LocationService.captureCurrentLocation(context)
                                        startDest = loc.address
                                    } catch (_: LocationPermissionRequiredException) {
                                        onRequestLocationPermission()
                                        validationError = "Please allow location permission and try again."
                                    } catch (e: Exception) {
                                        validationError = e.message ?: e.toString()
                                    } finally {
                                        capturingStartGps = false
                                    }
                                }
                            },
                        ) {
                            if (capturingStartGps) {
                                CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(16.dp))
                            } else {
                                Icon(Icons.Rounded.MyLocation, contentDescription = "Use current GPS location", modifier = Modifier.size(18.dp))
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = finalDest,
                    onValueChange = { finalDest = it; validationError = null },
                    label = { Text("Final Destination *") },
                    placeholder = { Text("e.g. HDFC Bank / Client Site") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            if (oooExceedsLimit) {
                Spacer(Modifier.height(10.dp))
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color(0xFFFEF3C7),
                    border = BorderStroke(1.dp, Color(0xFFFCD34D)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = "Warning: Only 4 hours is allowed for Out of Office.",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFFB45309),
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                    )
                }
            }

            Spacer(Modifier.height(12.dp))
            OutlinedTextField(
                value = reason,
                onValueChange = { reason = it; validationError = null },
                label = { Text(if (isOutOfOffice) "Purpose *" else "Reason *") },
                placeholder = {
                    Text(if (isOutOfOffice) "Enter purpose for Out of Office..." else "Enter reason for request...")
                },
                maxLines = 2,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth(),
            )

            if (isOutOfOffice) {
                Spacer(Modifier.height(12.dp))
                Surface(
                    onClick = { showVehicleSheet = true },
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
                            Text("Vehicle Type *", fontSize = 11.sp, color = AppColors.TextSecondary)
                            Text(
                                text = selectedVehicleType?.pickerLabel ?: "Select vehicle type...",
                                fontSize = 13.5.sp,
                                color = if (selectedVehicleType == null) AppColors.TextSecondary else AppColors.TextPrimary,
                            )
                        }
                        Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = null, tint = AppColors.TextSecondary)
                    }
                }
                Spacer(Modifier.height(12.dp))
                if (employeeNames.isNotEmpty()) {
                    Surface(
                        onClick = { showAssignedBySheet = true },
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
                                Text("Assigned By", fontSize = 11.sp, color = AppColors.TextSecondary)
                                Text(
                                    text = assignedBy.ifEmpty { "Select employee..." },
                                    fontSize = 13.5.sp,
                                    color = if (assignedBy.isEmpty()) AppColors.TextSecondary else AppColors.TextPrimary,
                                )
                            }
                            Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = null, tint = AppColors.TextSecondary)
                        }
                    }
                } else {
                    OutlinedTextField(
                        value = assignedBy,
                        onValueChange = { assignedBy = it },
                        label = { Text("Assigned By") },
                        placeholder = { Text("Enter assigned by name...") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }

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
                    Text("Cancel")
                }
                Button(
                    onClick = {
                        if (isOutOfOffice) {
                            if (startDest.trim().isEmpty()) {
                                validationError = "Please enter Start Destination."
                                return@Button
                            }
                            if (finalDest.trim().isEmpty()) {
                                validationError = "Please enter Final Destination."
                                return@Button
                            }
                            if (selectedVehicleType == null) {
                                validationError = "Please select a Vehicle Type."
                                return@Button
                            }
                        }
                        if (reason.trim().isEmpty()) {
                            validationError = if (isOutOfOffice) "Please enter a purpose." else "Please enter a reason."
                            return@Button
                        }
                        if (!isOutOfOffice && diffMins <= 0) {
                            validationError = "To Time must be after From Time."
                            return@Button
                        }
                        val payload = if (isOutOfOffice) {
                            buildMap<String, Any?> {
                                put("request_type", selectedType.apiValue)
                                put("start_destination", startDest.trim())
                                put("final_destination", finalDest.trim())
                                put("vehicle_type", selectedVehicleType!!.apiValue)
                                put("reason", reason.trim())
                                if (assignedBy.trim().isNotEmpty()) put("assigned_by", assignedBy.trim())
                            }
                        } else {
                            mapOf(
                                "request_type" to selectedType.apiValue,
                                "request_date" to DateFormatCompat.formatDateIso(requestDate),
                                "end_date" to if (isOnDuty) DateFormatCompat.formatDateIso(endDate) else null,
                                "time_from" to fmtTime(fromHour, fromMin),
                                "time_to" to fmtTime(toHour, toMin),
                                "reason" to reason.trim(),
                            )
                        }
                        onSubmit(payload)
                    },
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = AppColors.SlateAction),
                    contentPadding = PaddingValues(vertical = 14.dp),
                    modifier = Modifier.weight(2f),
                ) {
                    Text("Submit Request")
                }
            }
        }
    }

    if (showReqDatePicker) {
        AppDatePickerDialog(requestDate, onDismiss = { showReqDatePicker = false }) { picked ->
            requestDate = picked
            if (endDate.before(requestDate)) endDate = requestDate
        }
    }
    if (showEndDatePicker) {
        AppDatePickerDialog(endDate, minDate = requestDate, onDismiss = { showEndDatePicker = false }) { endDate = it }
    }
    if (showFromTimePicker) {
        AppTimePickerDialog(fromHour, fromMin, onDismiss = { showFromTimePicker = false }) { h, m ->
            fromHour = h; fromMin = m; validationError = null
        }
    }
    if (showToTimePicker) {
        AppTimePickerDialog(toHour, toMin, onDismiss = { showToTimePicker = false }) { h, m ->
            toHour = h; toMin = m; validationError = null
        }
    }
    if (showAssignedBySheet) {
        MobileOptionBottomSheet(
            title = "Assigned By",
            includeAllOption = false,
            selectedValue = assignedBy.trim().ifEmpty { null },
            options = employeeNames.map { MobileOption<String?>(it, it) },
            onDismiss = { showAssignedBySheet = false },
            onSelected = { assignedBy = it ?: "" },
        )
    }
    if (showVehicleSheet) {
        MobileOptionBottomSheet(
            title = "Vehicle Type",
            includeAllOption = false,
            selectedValue = selectedVehicleType?.apiValue,
            options = OooVehicleType.entries.map { MobileOption<String?>(it.apiValue, it.pickerLabel) },
            onDismiss = { showVehicleSheet = false },
            onSelected = { key ->
                selectedVehicleType = parseVehicleType(key)
                validationError = null
            },
        )
    }
}
