package com.company.hr_mobile_app.ui.screens

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.outlined.AccessTime
import androidx.compose.material.icons.outlined.CheckBox
import androidx.compose.material.icons.outlined.EventAvailable
import androidx.compose.material.icons.outlined.FactCheck
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.NotificationsNone
import androidx.compose.material.icons.outlined.PeopleOutline
import androidx.compose.material.icons.rounded.AccessTimeFilled
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.EventAvailable
import androidx.compose.material.icons.rounded.EventNote
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.GroupAdd
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.rounded.PersonSearch
import androidx.compose.material.icons.rounded.School
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.company.hr_mobile_app.R
import com.company.hr_mobile_app.auth.AuthUiState
import com.company.hr_mobile_app.data.network.ApiClient
import com.company.hr_mobile_app.ui.theme.AppColors
import kotlinx.coroutines.launch

sealed class SubPageRoute(val title: String) {
    data object Employees : SubPageRoute("Employee Directory")
    data object Recruitment : SubPageRoute("Recruitment")
    data object Payroll : SubPageRoute("Pay-Roll")
    data object Regularizations : SubPageRoute("Regularization & Permission")
    data object Holidays : SubPageRoute("Company Holidays")
    data object Closures : SubPageRoute("Closure Management")
    data object Leaves : SubPageRoute("Leave Management")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeShell(
    api: ApiClient,
    auth: AuthUiState,
    onLogout: () -> Unit,
) {
    var currentIndex by remember { mutableIntStateOf(0) }
    var alertCount by remember { mutableIntStateOf(0) }
    var showCenterMenu by remember { mutableStateOf(false) }
    var activeSubPage by remember { mutableStateOf<SubPageRoute?>(null) }

    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val isManager = auth.isHrOrAdmin

    val subPage = activeSubPage
    if (subPage != null) {
        Scaffold(
            snackbarHost = { SnackbarHost(snackbarHostState) },
            containerColor = AppColors.SurfaceBg,
            topBar = {
                Surface(color = Color.White, shadowElevation = 1.dp) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .statusBarsPadding()
                            .height(56.dp)
                            .padding(horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        IconButton(onClick = { activeSubPage = null }) {
                            Icon(
                                Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = "Back",
                                tint = AppColors.TextPrimary,
                            )
                        }
                        Text(
                            text = subPage.title,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            color = AppColors.TextPrimary,
                        )
                    }
                }
            },
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) {
                when (subPage) {
                    SubPageRoute.Employees, SubPageRoute.Recruitment -> EmployeesScreen(api = api)
                    SubPageRoute.Payroll -> PayrollScreen(api = api)
                    SubPageRoute.Regularizations -> RegularizationScreen(api = api, auth = auth)
                    SubPageRoute.Holidays -> HolidaysScreen(api = api, auth = auth)
                    SubPageRoute.Closures -> ClosuresScreen(api = api, auth = auth)
                    SubPageRoute.Leaves -> LeavesScreen(api = api, auth = auth)
                }
            }
        }
        return
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        containerColor = AppColors.SurfaceBg,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            Surface(color = Color.White) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .height(56.dp)
                        .padding(start = 16.dp, end = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.crudex_logo),
                        contentDescription = "Crudex Logo",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.height(28.dp),
                    )
                    Spacer(Modifier.width(10.dp))
                    VerticalDivider(
                        modifier = Modifier.height(20.dp),
                        thickness = 1.dp,
                        color = Color(0xFFCBD5E1),
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = "HR Module",
                        fontSize = 15.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = AppColors.TextPrimary,
                        letterSpacing = (-0.2).sp,
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(onClick = { currentIndex = 2 }) {
                        BadgedBox(
                            badge = {
                                if (alertCount > 0) {
                                    Badge(containerColor = Color(0xFFEF4444)) {
                                        Text(
                                            text = "$alertCount",
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Color.White,
                                        )
                                    }
                                }
                            },
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.NotificationsNone,
                                contentDescription = "Pending Alerts",
                                tint = AppColors.TextPrimary,
                                modifier = Modifier.size(26.dp),
                            )
                        }
                    }
                }
            }
        },
        bottomBar = {
            CustomFooterBar(
                currentIndex = currentIndex,
                isHrOrAdmin = isManager,
                onSelectTab = { currentIndex = it },
                onTapCenterMenu = { showCenterMenu = true },
            )
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            when (currentIndex) {
                0 -> DashboardScreen(
                    api = api,
                    auth = auth,
                    onAlertCountChanged = { alertCount = it },
                    onOpenLeaves = { currentIndex = 2 },
                    onOpenAttendance = { currentIndex = 1 },
                    onOpenRegularizations = { activeSubPage = SubPageRoute.Regularizations },
                    onOpenHolidays = { activeSubPage = SubPageRoute.Holidays },
                )
                1 -> AttendanceScreen(api = api, auth = auth)
                2 -> LeavesScreen(api = api, auth = auth)
                else -> if (isManager) {
                    EmployeesScreen(api = api)
                } else {
                    MoreScreen(
                        auth = auth,
                        onOpenLeaves = { activeSubPage = SubPageRoute.Leaves },
                        onOpenRegularizations = { activeSubPage = SubPageRoute.Regularizations },
                        onOpenHolidays = { activeSubPage = SubPageRoute.Holidays },
                        onOpenClosures = { activeSubPage = SubPageRoute.Closures },
                        onOpenEmployees = { activeSubPage = SubPageRoute.Employees },
                        onOpenPayroll = { activeSubPage = SubPageRoute.Payroll },
                        onLogout = onLogout,
                    )
                }
            }
        }
    }

    if (showCenterMenu) {
        CenterMenuBottomSheet(
            auth = auth,
            onDismiss = { showCenterMenu = false },
            onSelectTab = { idx ->
                showCenterMenu = false
                currentIndex = idx
            },
            onOpenSubPage = { route ->
                showCenterMenu = false
                activeSubPage = route
            },
            onShowLmsMessage = {
                showCenterMenu = false
                scope.launch {
                    snackbarHostState.showSnackbar("LMS module synced with HR portal")
                }
            },
            onLogout = {
                showCenterMenu = false
                onLogout()
            },
        )
    }
}

@Composable
private fun CustomFooterBar(
    currentIndex: Int,
    isHrOrAdmin: Boolean,
    onSelectTab: (Int) -> Unit,
    onTapCenterMenu: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .height(82.dp),
        contentAlignment = Alignment.BottomCenter,
    ) {
        // Main white curved bar
        Surface(
            shape = RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp),
            color = Color.White,
            shadowElevation = 12.dp,
            modifier = Modifier
                .fillMaxWidth()
                .height(66.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxSize(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                FooterTabItem(
                    icon = Icons.Outlined.Home,
                    activeIcon = Icons.Rounded.Home,
                    label = "Dashboard",
                    isActive = currentIndex == 0,
                    onClick = { onSelectTab(0) },
                    modifier = Modifier.weight(1f),
                )
                FooterTabItem(
                    icon = Icons.Outlined.AccessTime,
                    activeIcon = Icons.Rounded.AccessTimeFilled,
                    label = "Attendance",
                    isActive = currentIndex == 1,
                    onClick = { onSelectTab(1) },
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(76.dp))
                FooterTabItem(
                    icon = Icons.Outlined.EventAvailable,
                    activeIcon = Icons.Rounded.EventAvailable,
                    label = "Leaves",
                    isActive = currentIndex == 2,
                    onClick = { onSelectTab(2) },
                    modifier = Modifier.weight(1f),
                )
                FooterTabItem(
                    icon = if (isHrOrAdmin) Icons.Outlined.PeopleOutline else Icons.Rounded.GridView,
                    activeIcon = if (isHrOrAdmin) Icons.Rounded.People else Icons.Rounded.GridView,
                    label = if (isHrOrAdmin) "Employees" else "More",
                    isActive = currentIndex == 3,
                    onClick = { onSelectTab(3) },
                    modifier = Modifier.weight(1f),
                )
            }
        }

        // Center elevated circular button with soft halo & red bento grid icon
        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .size(64.dp)
                .shadow(10.dp, CircleShape)
                .clip(CircleShape)
                .background(Color(0xFFF1F5F9))
                .border(4.dp, Color.White, CircleShape)
                .clickable(onClick = onTapCenterMenu),
            contentAlignment = Alignment.Center,
        ) {
            RedBentoIcon(size = 28.dp)
        }
    }
}

@Composable
private fun FooterTabItem(
    icon: ImageVector,
    activeIcon: ImageVector,
    label: String,
    isActive: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val activeColor = Color(0xFF1E6F4E)
    val inactiveColor = Color(0xFF475569)
    val barWidth by animateDpAsState(
        targetValue = if (isActive) 30.dp else 0.dp,
        animationSpec = tween(durationMillis = 200),
        label = "tabUnderline",
    )

    Column(
        modifier = modifier
            .height(66.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(
            imageVector = if (isActive) activeIcon else icon,
            contentDescription = label,
            tint = if (isActive) activeColor else inactiveColor,
            modifier = Modifier.size(23.dp),
        )
        Spacer(Modifier.height(3.dp))
        Text(
            text = label,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            fontSize = 11.sp,
            fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium,
            color = if (isActive) activeColor else inactiveColor,
        )
        Spacer(Modifier.height(4.dp))
        Box(
            modifier = Modifier
                .height(3.dp)
                .width(barWidth)
                .clip(RoundedCornerShape(2.dp))
                .background(activeColor),
        )
    }
}

@Composable
fun RedBentoIcon(size: Dp = 26.dp) {
    val red = Color(0xFFEF231A)
    val gap = size * 0.11f
    val boxW = (size - gap) / 2f

    Row(
        modifier = Modifier.size(size),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(
            modifier = Modifier.height(size),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Box(
                modifier = Modifier
                    .size(boxW, size * 0.36f)
                    .clip(RoundedCornerShape(3.dp))
                    .background(red),
            )
            Box(
                modifier = Modifier
                    .size(boxW, size * 0.52f)
                    .clip(RoundedCornerShape(3.dp))
                    .background(red),
            )
        }
        Column(
            modifier = Modifier.height(size),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Box(
                modifier = Modifier
                    .size(boxW, size * 0.52f)
                    .clip(RoundedCornerShape(3.dp))
                    .background(red),
            )
            Box(
                modifier = Modifier
                    .size(boxW, size * 0.36f)
                    .clip(RoundedCornerShape(3.dp))
                    .background(red),
            )
        }
    }
}

private data class MenuTileItem(
    val icon: ImageVector,
    val label: String,
    val color: Color,
    val bg: Color,
    val onClick: () -> Unit,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CenterMenuBottomSheet(
    auth: AuthUiState,
    onDismiss: () -> Unit,
    onSelectTab: (Int) -> Unit,
    onOpenSubPage: (SubPageRoute) -> Unit,
    onShowLmsMessage: () -> Unit,
    onLogout: () -> Unit,
) {
    val tiles = buildList {
        add(MenuTileItem(Icons.Rounded.EventNote, "Leaves", Color(0xFFE11D48), Color(0xFFFFF1F2)) { onSelectTab(2) })
        if (auth.isHrOrAdmin) {
            add(MenuTileItem(Icons.Rounded.GroupAdd, "On-Board", Color(0xFF059669), Color(0xFFECFDF5)) { onOpenSubPage(SubPageRoute.Employees) })
        }
        add(MenuTileItem(Icons.Rounded.Payments, "Pay-Roll", Color(0xFF2563EB), Color(0xFFEFF6FF)) { onOpenSubPage(SubPageRoute.Payroll) })
        if (auth.isHrOrAdmin) {
            add(MenuTileItem(Icons.Rounded.PersonSearch, "Recruitment", Color(0xFF7C3AED), Color(0xFFF5F3FF)) { onOpenSubPage(SubPageRoute.Recruitment) })
        }
        add(MenuTileItem(Icons.Rounded.School, "LMS", Color(0xFFD97706), Color(0xFFFFFBEB), onShowLmsMessage))
        add(MenuTileItem(Icons.Outlined.FactCheck, "Regularization", Color(0xFF4F46E5), Color(0xFFEEF2FF)) { onOpenSubPage(SubPageRoute.Regularizations) })
        add(MenuTileItem(Icons.Rounded.AccessTimeFilled, "Attendance", Color(0xFF0D9488), Color(0xFFF0FDFA)) { onSelectTab(1) })
        add(MenuTileItem(Icons.Rounded.CalendarMonth, "Holidays", Color(0xFF4F46E5), Color(0xFFEEF2FF)) { onOpenSubPage(SubPageRoute.Holidays) })
        add(MenuTileItem(Icons.Outlined.CheckBox, "Closure", Color(0xFF059669), Color(0xFFECFDF5)) { onOpenSubPage(SubPageRoute.Closures) })
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = Color.White,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(top = 12.dp)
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
                .padding(start = 20.dp, top = 10.dp, end = 20.dp, bottom = 22.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0xFFFEE2E2))
                        .padding(8.dp),
                ) {
                    RedBentoIcon(size = 20.dp)
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "HR Modules & Settings",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = AppColors.TextPrimary,
                    )
                    Text(
                        text = "Quick access to all HR tools",
                        fontSize = 12.sp,
                        color = AppColors.TextSecondary,
                    )
                }
            }
            Spacer(Modifier.height(18.dp))

            val rows = tiles.chunked(3)
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                rows.forEach { rowItems ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        rowItems.forEach { tile ->
                            QuickMenuTile(tile = tile, modifier = Modifier.weight(1f))
                        }
                        repeat(3 - rowItems.size) {
                            Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }

            Spacer(Modifier.height(16.dp))
            HorizontalDivider(color = AppColors.BorderColor, thickness = 1.dp)
            Spacer(Modifier.height(8.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(onClick = onLogout)
                    .padding(horizontal = 12.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    Icons.AutoMirrored.Rounded.Logout,
                    contentDescription = null,
                    tint = Color(0xFFDC2626),
                )
                Spacer(Modifier.width(14.dp))
                Text(
                    text = "Sign Out (${auth.userName})",
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Color(0xFFDC2626),
                )
            }
        }
    }
}

@Composable
private fun QuickMenuTile(tile: MenuTileItem, modifier: Modifier = Modifier) {
    Surface(
        onClick = tile.onClick,
        shape = RoundedCornerShape(14.dp),
        color = Color(0xFFF8FAFC),
        border = BorderStroke(1.dp, AppColors.BorderColor),
        modifier = modifier.height(96.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(tile.bg)
                    .padding(10.dp),
            ) {
                Icon(tile.icon, contentDescription = null, tint = tile.color, modifier = Modifier.size(22.dp))
            }
            Spacer(Modifier.height(8.dp))
            Text(
                text = tile.label,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                color = AppColors.TextPrimary,
            )
        }
    }
}
