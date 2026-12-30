package com.company.hr_mobile_app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckBox
import androidx.compose.material.icons.rounded.AccessTime
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import com.company.hr_mobile_app.auth.AuthUiState
import com.company.hr_mobile_app.data.network.ApiClient
import com.company.hr_mobile_app.ui.components.AdminAttendanceView
import com.company.hr_mobile_app.ui.components.EmployeeAttendanceView
import com.company.hr_mobile_app.ui.theme.AppColors
import java.util.Date

enum class AttendanceSubSection { ATTENDANCE_LOGS, CLOSURE }

@Composable
fun AttendanceScreen(
    api: ApiClient,
    auth: AuthUiState,
    initialDate: Date = Date(),
    initialSection: AttendanceSubSection = AttendanceSubSection.ATTENDANCE_LOGS,
) {
    var section by remember { mutableStateOf(initialSection) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(AppColors.SurfaceBg),
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = Color.White,
            border = BorderStroke(1.dp, AppColors.BorderColor),
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, top = 12.dp, end = 16.dp, bottom = 2.dp),
        ) {
            Row(modifier = Modifier.padding(4.dp)) {
                AttendanceSectionTab(
                    label = "Attendance Logs",
                    icon = Icons.Rounded.AccessTime,
                    active = section == AttendanceSubSection.ATTENDANCE_LOGS,
                    onClick = { section = AttendanceSubSection.ATTENDANCE_LOGS },
                    modifier = Modifier.weight(1f),
                )
                AttendanceSectionTab(
                    label = "Closure",
                    icon = Icons.Outlined.CheckBox,
                    active = section == AttendanceSubSection.CLOSURE,
                    onClick = { section = AttendanceSubSection.CLOSURE },
                    modifier = Modifier.weight(1f),
                )
            }
        }

        Box(modifier = Modifier.weight(1f)) {
            if (section == AttendanceSubSection.CLOSURE) {
                ClosuresScreen(api = api, auth = auth, initialDate = initialDate)
            } else if (auth.isHrOrAdmin) {
                AdminAttendanceView(api = api, initialDate = initialDate)
            } else {
                EmployeeAttendanceView(api = api, auth = auth, initialDate = initialDate)
            }
        }
    }
}

@Composable
private fun AttendanceSectionTab(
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
            .padding(vertical = 9.dp, horizontal = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (active) Color.White else AppColors.SlateAction,
                modifier = Modifier.size(16.dp),
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = label,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.Bold,
                color = if (active) Color.White else AppColors.SlateAction,
            )
        }
    }
}
