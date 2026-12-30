package com.company.hr_mobile_app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.outlined.CheckBox
import androidx.compose.material.icons.outlined.FactCheck
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.EventNote
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.company.hr_mobile_app.auth.AuthUiState
import com.company.hr_mobile_app.ui.theme.AppColors

@Composable
fun MoreScreen(
    auth: AuthUiState,
    onOpenLeaves: () -> Unit,
    onOpenRegularizations: () -> Unit,
    onOpenHolidays: () -> Unit,
    onOpenClosures: () -> Unit,
    onOpenEmployees: () -> Unit,
    onOpenPayroll: () -> Unit,
    onLogout: () -> Unit,
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(AppColors.SurfaceBg),
        contentPadding = PaddingValues(16.dp),
    ) {
        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = Color.White,
                border = BorderStroke(0.8.dp, AppColors.BorderColor),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(AppColors.PrimaryColor.copy(alpha = 0.12f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = auth.userName.firstOrNull()?.uppercaseChar()?.toString() ?: "U",
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            color = AppColors.PrimaryColor,
                        )
                    }
                    Spacer(Modifier.width(14.dp))
                    Column {
                        Text(
                            text = auth.userName,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = AppColors.TextPrimary,
                        )
                        Text(
                            text = auth.userRole,
                            fontSize = 13.sp,
                            color = AppColors.TextSecondary,
                        )
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
            Text(
                text = "HR Modules",
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                color = AppColors.TextSecondary,
            )
            Spacer(Modifier.height(8.dp))
        }

        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = Color.White,
                border = BorderStroke(0.8.dp, AppColors.BorderColor),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column {
                    MoreModuleRow(
                        icon = Icons.Rounded.EventNote,
                        iconTint = Color(0xFFE11D48),
                        title = "Leave Management",
                        subtitle = "Apply for leave & view leave history",
                        onClick = onOpenLeaves,
                    )
                    HorizontalDivider(color = AppColors.BorderColor, thickness = 0.8.dp)
                    MoreModuleRow(
                        icon = Icons.Outlined.FactCheck,
                        iconTint = Color(0xFF4F46E5),
                        title = "Regularization & Permission",
                        subtitle = "On Duty, Waiver, Regularization & Out of Office",
                        onClick = onOpenRegularizations,
                    )
                    HorizontalDivider(color = AppColors.BorderColor, thickness = 0.8.dp)
                    MoreModuleRow(
                        icon = Icons.Rounded.CalendarMonth,
                        iconTint = Color(0xFF4F46E5),
                        title = "Company Holidays",
                        subtitle = "View & manage official holiday roaster",
                        onClick = onOpenHolidays,
                    )
                    HorizontalDivider(color = AppColors.BorderColor, thickness = 0.8.dp)
                    MoreModuleRow(
                        icon = Icons.Outlined.CheckBox,
                        iconTint = Color(0xFF059669),
                        title = "Closure Management",
                        subtitle = "Daily work reporting & closure tracking",
                        onClick = onOpenClosures,
                    )
                    if (auth.isHrOrAdmin) {
                        HorizontalDivider(color = AppColors.BorderColor, thickness = 0.8.dp)
                        MoreModuleRow(
                            icon = Icons.Rounded.People,
                            iconTint = Color(0xFF2563EB),
                            title = "Employee Directory",
                            subtitle = "Search employees & departments",
                            onClick = onOpenEmployees,
                        )
                    }
                    HorizontalDivider(color = AppColors.BorderColor, thickness = 0.8.dp)
                    MoreModuleRow(
                        icon = Icons.Rounded.ReceiptLong,
                        iconTint = Color(0xFF059669),
                        title = "Payroll & Payslips",
                        subtitle = "View monthly payroll summaries",
                        onClick = onOpenPayroll,
                    )
                }
            }
            Spacer(Modifier.height(20.dp))
        }

        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = Color.White,
                border = BorderStroke(0.8.dp, AppColors.BorderColor),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .clickable(onClick = onLogout),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        Icons.AutoMirrored.Rounded.Logout,
                        contentDescription = null,
                        tint = Color(0xFFDC2626),
                    )
                    Spacer(Modifier.width(14.dp))
                    Text(
                        text = "Sign Out",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color(0xFFDC2626),
                    )
                }
            }
        }
    }
}

@Composable
private fun MoreModuleRow(
    icon: ImageVector,
    iconTint: Color,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
                color = AppColors.TextPrimary,
            )
            Text(
                text = subtitle,
                fontSize = 12.5.sp,
                color = AppColors.TextSecondary,
            )
        }
        Icon(
            Icons.Rounded.ChevronRight,
            contentDescription = null,
            tint = AppColors.TextSecondary,
        )
    }
}
