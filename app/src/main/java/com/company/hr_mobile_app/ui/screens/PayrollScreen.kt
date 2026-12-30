package com.company.hr_mobile_app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.company.hr_mobile_app.config.ApiConfig
import com.company.hr_mobile_app.data.network.ApiClient
import com.company.hr_mobile_app.data.network.asStringOrEmpty
import com.company.hr_mobile_app.data.network.extractMapList
import com.company.hr_mobile_app.ui.theme.AppColors
import com.company.hr_mobile_app.utils.DateFormatCompat
import kotlinx.coroutines.launch
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PayrollScreen(api: ApiClient) {
    var payrolls by remember { mutableStateOf<List<Map<String, Any?>>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }
    var isRefreshing by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var selectedPayslip by remember { mutableStateOf<Map<String, Any?>?>(null) }
    val scope = rememberCoroutineScope()

    suspend fun loadPayrolls(refresh: Boolean = false) {
        if (!refresh) isLoading = true else isRefreshing = true
        error = null
        try {
            val data = api.get(ApiConfig.PAYROLLS)
            payrolls = extractMapList(data, listOf("payrolls", "data", "rows"))
        } catch (e: Exception) {
            error = e.message ?: e.toString()
        } finally {
            isLoading = false
            isRefreshing = false
        }
    }

    LaunchedEffect(Unit) { loadPayrolls() }

    val latest = payrolls.firstOrNull()
    val latestNet = (latest?.get("net_salary") ?: latest?.get("net_pay")).asStringOrEmpty().ifEmpty { "-" }

    PullToRefreshBox(
        isRefreshing = isRefreshing,
        onRefresh = { scope.launch { loadPayrolls(refresh = true) } },
        modifier = Modifier
            .fillMaxSize()
            .background(AppColors.SurfaceBg),
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, top = 14.dp, end = 16.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            when {
                isLoading -> item {
                    Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }
                error != null -> item {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = Color.White,
                        border = BorderStroke(0.8.dp, AppColors.BorderColor),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("Error: $error", modifier = Modifier.padding(16.dp))
                    }
                }
                payrolls.isEmpty() -> item {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = Color.White,
                        border = BorderStroke(0.8.dp, AppColors.BorderColor),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                            Text("No payroll records found", color = AppColors.TextSecondary)
                        }
                    }
                }
                else -> {
                    if (latest != null) {
                        item {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(20.dp))
                                    .background(
                                        Brush.linearGradient(
                                            listOf(Color(0xFF0F172A), Color(0xFF1E3A8A)),
                                        ),
                                    )
                                    .padding(18.dp),
                            ) {
                                Column {
                                    Text(
                                        text = "Latest Payslip • ${formatMonthYear(latest)}",
                                        fontSize = 12.5.sp,
                                        color = Color.White.copy(alpha = 0.78f),
                                    )
                                    Spacer(Modifier.height(6.dp))
                                    Text(
                                        text = latestNet,
                                        fontSize = 28.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = Color.White,
                                    )
                                }
                            }
                            Spacer(Modifier.height(4.dp))
                        }
                    }

                    items(payrolls) { item ->
                        val title = formatMonthYear(item)
                        val net = (item["net_salary"] ?: item["net_pay"]).asStringOrEmpty().ifEmpty { "-" }
                        val status = item["status"].asStringOrEmpty().ifEmpty { "Processed" }
                        val isPaid = status.equals("paid", ignoreCase = true) ||
                            status.equals("processed", ignoreCase = true)

                        Surface(
                            onClick = { selectedPayslip = item },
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
                                        .background(Color(0xFFEEF2FF))
                                        .padding(10.dp),
                                ) {
                                    Icon(
                                        Icons.Rounded.ReceiptLong,
                                        contentDescription = null,
                                        tint = Color(0xFF4F46E5),
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = title,
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = AppColors.TextPrimary,
                                    )
                                    Spacer(Modifier.height(2.dp))
                                    Text(
                                        text = "Net Pay: $net",
                                        fontSize = 12.5.sp,
                                        color = AppColors.TextSecondary,
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(if (isPaid) Color(0xFFDCFCE7) else Color(0xFFFEF3C7))
                                        .padding(horizontal = 9.dp, vertical = 4.dp),
                                ) {
                                    Text(
                                        text = status.uppercase(Locale.US),
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = if (isPaid) Color(0xFF047857) else Color(0xFFB45309),
                                    )
                                }
                                Spacer(Modifier.width(4.dp))
                                Icon(
                                    Icons.Rounded.ChevronRight,
                                    contentDescription = null,
                                    tint = Color(0xFF94A3B8),
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    selectedPayslip?.let { item ->
        PayslipBottomSheet(item = item, onDismiss = { selectedPayslip = null })
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PayslipBottomSheet(
    item: Map<String, Any?>,
    onDismiss: () -> Unit,
) {
    val title = formatMonthYear(item)
    val net = (item["net_salary"] ?: item["net_pay"]).asStringOrEmpty().ifEmpty { "-" }
    val basic = (item["basic_salary"] ?: item["basic"]).asStringOrEmpty().ifEmpty { "-" }
    val gross = (item["gross_salary"] ?: item["gross_pay"]).asStringOrEmpty().ifEmpty { "-" }
    val deductions = (item["deductions"] ?: item["total_deductions"]).asStringOrEmpty().ifEmpty { "-" }
    val status = item["status"].asStringOrEmpty().ifEmpty { "Processed" }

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
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 10.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = title,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = AppColors.TextPrimary,
                    modifier = Modifier.weight(1f),
                )
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close")
                }
            }
            HorizontalDivider(color = AppColors.BorderColor)
            Spacer(Modifier.height(14.dp))
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = Color(0xFFECFDF5),
                border = BorderStroke(1.dp, Color(0xFFD1FAE5)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text("Net Take-Home Pay", fontSize = 12.5.sp, color = Color(0xFF047857))
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = net,
                        fontSize = 24.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color(0xFF047857),
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = Color(0xFFF8FAFC),
                border = BorderStroke(1.dp, AppColors.BorderColor),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column {
                    PayslipRow("Basic Pay", basic)
                    HorizontalDivider(Modifier.padding(horizontal = 14.dp), color = AppColors.BorderColor)
                    PayslipRow("Gross Pay", gross)
                    HorizontalDivider(Modifier.padding(horizontal = 14.dp), color = AppColors.BorderColor)
                    PayslipRow("Deductions", deductions)
                    HorizontalDivider(Modifier.padding(horizontal = 14.dp), color = AppColors.BorderColor)
                    PayslipRow("Status", status)
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun PayslipRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 12.dp),
    ) {
        Text(label, fontSize = 13.5.sp, color = AppColors.TextSecondary, modifier = Modifier.weight(1f))
        Text(value, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = AppColors.TextPrimary)
    }
}

private fun formatMonthYear(item: Map<String, Any?>): String {
    val m = item["month"]?.toString()?.toIntOrNull()
    val y = item["year"]?.toString()?.toIntOrNull()
    if (m != null && y != null && m in 1..12) {
        val cal = DateFormatCompat.calendarOf(y, m, 1)
        return DateFormatCompat.formatDate(cal.time, "MMMM yyyy")
    }
    return "Payslip ${item["month"] ?: ""}/${item["year"] ?: ""}"
}
