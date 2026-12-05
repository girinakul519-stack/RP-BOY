package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.CameraFront
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DirectionsRun
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.PersonOff
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.AdminNotification
import com.example.data.model.AttendanceRecord
import com.example.data.model.Employee
import com.example.data.model.EmployeeStatus
import com.example.data.model.LongStayAlert
import com.example.ui.components.EmployeeAvatar
import com.example.ui.components.KpiMetricCard
import com.example.ui.components.LanguageToggleChip
import com.example.ui.localization.AppLanguage
import com.example.ui.localization.AppStrings
import com.example.ui.theme.AlertRed
import com.example.ui.theme.AlertRedContainer
import com.example.ui.theme.CrimsonDark
import com.example.ui.theme.CrimsonPrimary
import com.example.ui.theme.EmeraldActive
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.SlateOffline
import com.example.ui.theme.TealTertiary
import com.example.util.LocationUtils
import com.example.viewmodel.UiState

@Composable
fun DashboardScreen(
    language: AppLanguage,
    strings: AppStrings,
    employeesState: UiState<List<Employee>>,
    attendanceState: UiState<List<AttendanceRecord>>,
    notificationsState: UiState<List<AdminNotification>>,
    longStayState: UiState<List<LongStayAlert>>,
    onToggleLanguage: () -> Unit,
    onSignOut: () -> Unit,
    onOpenEmployees: () -> Unit,
    onOpenLiveMap: () -> Unit,
    onOpenAttendance: () -> Unit,
    onOpenNotifications: () -> Unit,
    onOpenReports: () -> Unit,
    onOpenFieldTerminal: () -> Unit,
) {
    val employees = (employeesState as? UiState.Success)?.data.orEmpty()
    val attendance = (attendanceState as? UiState.Success)?.data.orEmpty()
    val notifications = (notificationsState as? UiState.Success)?.data.orEmpty()
    val longStays = (longStayState as? UiState.Success)?.data.orEmpty()

    val totalCount = employees.size
    val activeCount = employees.count { it.parsedStatus == EmployeeStatus.ACTIVE }
    val onDutyList = employees.filter { it.onDuty }
    val onDutyCount = onDutyList.size
    val offlineCount = (totalCount - onDutyCount).coerceAtLeast(0)
    val unreadNotifications = notifications.count { !it.read }
    val unackLongStays = longStays.filter { !it.acknowledged }
    val todayKey = LocationUtils.todayDateKey()
    val todayAttendanceCount = attendance.count { it.dateKey == todayKey }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(bottom = 24.dp)
    ) {
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(listOf(CrimsonPrimary, CrimsonDark)),
                        shape = RoundedCornerShape(bottomStart = 28.dp, bottomEnd = 28.dp)
                    )
                    .statusBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 18.dp)
            ) {
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = strings.appTitle,
                                style = MaterialTheme.typography.headlineMedium,
                                color = Color.White,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "${strings.brandTagline} • ${strings.ownerLabel}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color.White.copy(alpha = 0.88f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            LanguageToggleChip(language = language, onToggle = onToggleLanguage)
                            Spacer(modifier = Modifier.width(4.dp))
                            IconButton(
                                onClick = onOpenNotifications,
                                modifier = Modifier.testTag("dashboard_notifications_icon")
                            ) {
                                BadgedBox(
                                    badge = {
                                        if (unreadNotifications > 0) {
                                            Badge(containerColor = Color.White, contentColor = CrimsonPrimary) {
                                                Text(unreadNotifications.toString())
                                            }
                                        }
                                    }
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Notifications,
                                        contentDescription = strings.notifications,
                                        tint = Color.White
                                    )
                                }
                            }
                            IconButton(
                                onClick = onSignOut,
                                modifier = Modifier.testTag("sign_out_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.Logout,
                                    contentDescription = strings.signOut,
                                    tint = Color.White
                                )
                            }
                        }
                    }
                }
            }
        }

        if (employeesState is UiState.Loading) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = CrimsonPrimary)
                }
            }
        }

        if (employeesState is UiState.Error) {
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.errorContainer,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp)
                ) {
                    Text(
                        text = employeesState.message,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            }
        }

        if (unackLongStays.isNotEmpty()) {
            item {
                val latest = unackLongStays.first()
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                        .clickable(onClick = onOpenLiveMap),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = AlertRedContainer),
                    border = BorderStroke(1.5.dp, AlertRed)
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Warning,
                            contentDescription = strings.longStayAlertTitle,
                            tint = AlertRed,
                            modifier = Modifier.size(30.dp)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${strings.longStayAlertTitle} (${unackLongStays.size})",
                                style = MaterialTheme.typography.titleMedium,
                                color = AlertRed,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "${latest.employeeId} • ${latest.employeeName} • ${latest.stayDurationMinutes}m at ${latest.address}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color(0xFF450A0A)
                            )
                        }
                    }
                }
            }
        }

        item {
            Spacer(modifier = Modifier.height(14.dp))
            Column(
                modifier = Modifier.padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    KpiMetricCard(
                        title = strings.totalRpBoys,
                        value = totalCount.toString(),
                        icon = Icons.Filled.Groups,
                        accentColor = CrimsonPrimary,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("kpi_total_employees"),
                        onClick = onOpenEmployees
                    )
                    KpiMetricCard(
                        title = strings.activeEmployees,
                        value = activeCount.toString(),
                        icon = Icons.Filled.CheckCircle,
                        accentColor = EmeraldActive,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("kpi_active_employees"),
                        onClick = onOpenEmployees
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    KpiMetricCard(
                        title = strings.employeesOnDuty,
                        value = onDutyCount.toString(),
                        icon = Icons.Filled.DirectionsRun,
                        accentColor = TealTertiary,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("kpi_on_duty_employees"),
                        onClick = onOpenLiveMap
                    )
                    KpiMetricCard(
                        title = strings.employeesOffline,
                        value = offlineCount.toString(),
                        icon = Icons.Filled.PersonOff,
                        accentColor = SlateOffline,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("kpi_offline_employees"),
                        onClick = onOpenEmployees
                    )
                }
            }
        }

        item {
            Spacer(modifier = Modifier.height(20.dp))
            Text(
                text = strings.quickActions,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 16.dp)
            )
            Spacer(modifier = Modifier.height(10.dp))
            Column(
                modifier = Modifier.padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    QuickActionTile(
                        title = strings.dailyAttendance,
                        subtitle = "$todayAttendanceCount today",
                        icon = Icons.Filled.Schedule,
                        onClick = onOpenAttendance,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("quick_daily_attendance")
                    )
                    QuickActionTile(
                        title = strings.liveGpsTracking,
                        subtitle = "$onDutyCount live",
                        icon = Icons.Filled.GpsFixed,
                        onClick = onOpenLiveMap,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("quick_live_gps")
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    QuickActionTile(
                        title = strings.notifications,
                        subtitle = "$unreadNotifications unread",
                        icon = Icons.Filled.Notifications,
                        onClick = onOpenNotifications,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("quick_notifications")
                    )
                    QuickActionTile(
                        title = strings.dailyWorkReports,
                        subtitle = "PDF & Excel",
                        icon = Icons.Filled.Assessment,
                        onClick = onOpenReports,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("quick_reports")
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    QuickActionTile(
                        title = strings.employeeManagement,
                        subtitle = "$totalCount RP Boys",
                        icon = Icons.Filled.Badge,
                        onClick = onOpenEmployees,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("quick_employees")
                    )
                    QuickActionTile(
                        title = strings.fieldTerminal,
                        subtitle = "Selfie & Duty",
                        icon = Icons.Filled.CameraFront,
                        onClick = onOpenFieldTerminal,
                        highlight = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("quick_field_terminal")
                    )
                }
            }
        }

        item {
            Spacer(modifier = Modifier.height(22.dp))
            Text(
                text = "${strings.employeesOnDuty} (${onDutyList.size})",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
            )
        }

        if (onDutyList.isEmpty()) {
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Text(
                        text = strings.noDataYet,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(20.dp)
                    )
                }
            }
        } else {
            items(onDutyList, key = { it.id }) { emp ->
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 5.dp)
                        .clickable(onClick = onOpenLiveMap),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        EmployeeAvatar(
                            name = emp.fullName,
                            selfieBase64 = emp.profileSelfieBase64,
                            routeColorHex = emp.routeColorHex
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${emp.employeeId} • ${emp.fullName}",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = emp.lastAddress ?: emp.workingArea,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            emp.lastLocationUpdatedAt?.toDate()?.time?.let { ts ->
                                Text(
                                    text = "${strings.lastUpdate}: ${LocationUtils.formatTime(ts)} • ±${(emp.lastAccuracyMeters ?: 0.0).toInt()}m",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontFamily = JetBrainsMonoFamily,
                                    color = TealTertiary
                                )
                            }
                        }
                        Surface(shape = CircleShape, color = CrimsonPrimary.copy(alpha = 0.12f)) {
                            Text(
                                text = strings.onDutyBadge,
                                color = CrimsonPrimary,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickActionTile(
    title: String,
    subtitle: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    highlight: Boolean = false,
) {
    Card(
        modifier = modifier
            .height(92.dp)
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (highlight) CrimsonPrimary else MaterialTheme.colorScheme.surface
        ),
        border = if (highlight) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        elevation = CardDefaults.cardElevation(defaultElevation = if (highlight) 3.dp else 1.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(
                        if (highlight) Color.White.copy(alpha = 0.2f)
                        else MaterialTheme.colorScheme.primaryContainer
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = if (highlight) Color.White else CrimsonPrimary,
                    modifier = Modifier.size(24.dp)
                )
            }
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = if (highlight) Color.White else MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (highlight) Color.White.copy(alpha = 0.88f)
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
