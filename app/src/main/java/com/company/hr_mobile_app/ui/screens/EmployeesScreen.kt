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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material.icons.outlined.Business
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.Phone
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.company.hr_mobile_app.config.ApiConfig
import com.company.hr_mobile_app.data.network.ApiClient
import com.company.hr_mobile_app.data.network.asStringOrEmpty
import com.company.hr_mobile_app.data.network.extractMapList
import com.company.hr_mobile_app.ui.theme.AppColors
import kotlinx.coroutines.launch
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EmployeesScreen(api: ApiClient) {
    var employees by remember { mutableStateOf<List<Map<String, Any?>>>(emptyList()) }
    var search by remember { mutableStateOf("") }
    var selectedDept by remember { mutableStateOf<String?>(null) }
    var isLoading by remember { mutableStateOf(true) }
    var isRefreshing by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var selectedEmployee by remember { mutableStateOf<Map<String, Any?>?>(null) }
    val scope = rememberCoroutineScope()

    suspend fun loadEmployees(refresh: Boolean = false) {
        if (!refresh) isLoading = true else isRefreshing = true
        error = null
        try {
            val data = api.get(ApiConfig.EMPLOYEES)
            employees = extractMapList(data, listOf("employees", "data", "rows"))
        } catch (e: Exception) {
            error = e.message ?: e.toString()
        } finally {
            isLoading = false
            isRefreshing = false
        }
    }

    LaunchedEffect(Unit) { loadEmployees() }

    val departments = remember(employees) {
        employees.mapNotNull { e ->
            (e["department_name"] ?: e["department"]).asStringOrEmpty().takeIf { it.isNotEmpty() }
        }.distinct().sorted()
    }

    val filtered = remember(employees, search, selectedDept) {
        val q = search.trim().lowercase(Locale.US)
        employees.filter { emp ->
            val name = (emp["full_name"] ?: emp["name"]).asStringOrEmpty().lowercase(Locale.US)
            val dept = (emp["department_name"] ?: emp["department"]).asStringOrEmpty()
            val code = (emp["empcode"] ?: emp["employee_code"] ?: emp["code"]).asStringOrEmpty().lowercase(Locale.US)
            if (selectedDept != null && dept != selectedDept) return@filter false
            if (q.isEmpty()) return@filter true
            name.contains(q) || dept.lowercase(Locale.US).contains(q) || code.contains(q)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(AppColors.SurfaceBg),
    ) {
        OutlinedTextField(
            value = search,
            onValueChange = { search = it },
            placeholder = { Text("Search employees, code, or department...") },
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = Color.White,
                unfocusedContainerColor = Color.White,
                focusedBorderColor = AppColors.PrimaryLight,
                unfocusedBorderColor = AppColors.BorderColor,
            ),
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, top = 12.dp, end = 16.dp, bottom = 8.dp),
        )

        if (departments.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                DeptChip(
                    label = "All (${employees.size})",
                    active = selectedDept == null,
                    onClick = { selectedDept = null },
                )
                departments.forEach { d ->
                    DeptChip(
                        label = d,
                        active = selectedDept == d,
                        onClick = { selectedDept = d },
                    )
                }
            }
        }

        Spacer(Modifier.height(6.dp))

        PullToRefreshBox(
            isRefreshing = isRefreshing,
            onRefresh = { scope.launch { loadEmployees(refresh = true) } },
            modifier = Modifier.weight(1f),
        ) {
            when {
                isLoading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
                error != null -> LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                ) {
                    item { Text("Error: $error", color = AppColors.TextPrimary) }
                }
                filtered.isEmpty() -> LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(24.dp),
                ) {
                    item {
                        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                            Text("No employees found", color = AppColors.TextSecondary)
                        }
                    }
                }
                else -> LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, top = 4.dp, end = 16.dp, bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(filtered) { emp ->
                        val name = (emp["full_name"] ?: emp["name"]).asStringOrEmpty().ifEmpty { "Employee" }
                        val role = (emp["designation_name"] ?: emp["designation"]).asStringOrEmpty()
                        val dept = (emp["department_name"] ?: emp["department"]).asStringOrEmpty()
                        val code = (emp["empcode"] ?: emp["employee_code"] ?: emp["code"]).asStringOrEmpty()
                        val subtitle = listOf(role, dept).filter { it.isNotEmpty() }.joinToString(" • ")

                        Surface(
                            onClick = { selectedEmployee = emp },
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
                                        .size(42.dp)
                                        .clip(CircleShape)
                                        .background(Color(0xFFDBEAFE)),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = initialsForName(name),
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = AppColors.PrimaryColor,
                                    )
                                }
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = name,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = AppColors.TextPrimary,
                                    )
                                    Spacer(Modifier.height(2.dp))
                                    Text(
                                        text = subtitle,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        fontSize = 12.5.sp,
                                        color = AppColors.TextSecondary,
                                    )
                                }
                                if (code.isNotEmpty()) {
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(Color(0xFFF1F5F9))
                                            .padding(horizontal = 8.dp, vertical = 3.dp),
                                    ) {
                                        Text(
                                            text = "#$code",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = AppColors.TextSecondary,
                                        )
                                    }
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

    selectedEmployee?.let { emp ->
        EmployeeProfileBottomSheet(
            emp = emp,
            onDismiss = { selectedEmployee = null },
        )
    }
}

@Composable
private fun DeptChip(label: String, active: Boolean, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(20.dp),
        color = if (active) AppColors.SlateAction else Color.White,
        border = BorderStroke(1.dp, if (active) AppColors.SlateAction else AppColors.BorderColor),
    ) {
        Text(
            text = label,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.Bold,
            color = if (active) Color.White else AppColors.TextPrimary,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EmployeeProfileBottomSheet(
    emp: Map<String, Any?>,
    onDismiss: () -> Unit,
) {
    val name = (emp["full_name"] ?: emp["name"]).asStringOrEmpty().ifEmpty { "Employee" }
    val code = (emp["empcode"] ?: emp["employee_code"] ?: emp["code"]).asStringOrEmpty().ifEmpty { "-" }
    val role = (emp["designation_name"] ?: emp["designation"]).asStringOrEmpty().ifEmpty { "-" }
    val dept = (emp["department_name"] ?: emp["department"]).asStringOrEmpty().ifEmpty { "-" }
    val company = (emp["company_name"] ?: emp["company"]).asStringOrEmpty().ifEmpty { "-" }
    val email = emp["email"].asStringOrEmpty().ifEmpty { "-" }
    val phone = (emp["phone"] ?: emp["mobile"]).asStringOrEmpty().ifEmpty { "-" }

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
                .padding(horizontal = 20.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .clip(CircleShape)
                    .background(Color(0xFFDBEAFE)),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = initialsForName(name),
                    fontSize = 20.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = AppColors.PrimaryColor,
                )
            }
            Spacer(Modifier.height(12.dp))
            Text(
                text = name,
                fontSize = 19.sp,
                fontWeight = FontWeight.ExtraBold,
                color = AppColors.TextPrimary,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = "$role • $dept",
                fontSize = 13.sp,
                color = AppColors.TextSecondary,
            )
            Spacer(Modifier.height(16.dp))
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = Color(0xFFF8FAFC),
                border = BorderStroke(1.dp, AppColors.BorderColor),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column {
                    ProfileRow(Icons.Outlined.Badge, "Employee Code", code)
                    HorizontalDivider(Modifier.padding(horizontal = 14.dp), color = AppColors.BorderColor)
                    ProfileRow(Icons.Outlined.Business, "Company", company)
                    HorizontalDivider(Modifier.padding(horizontal = 14.dp), color = AppColors.BorderColor)
                    ProfileRow(Icons.Outlined.Email, "Email", email)
                    HorizontalDivider(Modifier.padding(horizontal = 14.dp), color = AppColors.BorderColor)
                    ProfileRow(Icons.Outlined.Phone, "Phone", phone)
                }
            }
            Spacer(Modifier.height(12.dp))
        }
    }
}

@Composable
private fun ProfileRow(icon: ImageVector, label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = AppColors.TextSecondary, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(12.dp))
        Text(label, fontSize = 13.5.sp, color = AppColors.TextSecondary, modifier = Modifier.weight(1f))
        Text(value, fontSize = 13.5.sp, fontWeight = FontWeight.Bold, color = AppColors.TextPrimary)
    }
}

private fun initialsForName(name: String): String {
    val parts = name.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
    if (parts.isEmpty()) return "E"
    if (parts.size == 1) return parts[0][0].uppercaseChar().toString()
    return "${parts[0][0]}${parts[1][0]}".uppercase(Locale.US)
}
