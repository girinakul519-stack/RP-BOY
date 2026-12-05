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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.DirectionsRun
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.GpsOff
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.StopCircle
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.model.AdminNotification
import com.example.data.model.NotificationType
import com.example.data.model.OfficeSettings
import com.example.ui.localization.AppStrings
import com.example.ui.theme.AlertRed
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CrimsonPrimary
import com.example.ui.theme.EmeraldActive
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.TealTertiary
import com.example.util.LocationUtils
import com.example.viewmodel.UiState

@Composable
fun NotificationsAndSettingsScreen(
    strings: AppStrings,
    notificationsState: UiState<List<AdminNotification>>,
    settings: OfficeSettings,
    onMarkRead: (String) -> Unit,
    onMarkAllRead: (List<AdminNotification>) -> Unit,
    onSendAnnouncement: (title: String, message: String, onDone: () -> Unit) -> Unit,
    onSaveSettings: (stayMinutes: Long, radiusMeters: Double, audibleAlarm: Boolean, alreadyExists: Boolean) -> Unit,
) {
    val notifications = (notificationsState as? UiState.Success)?.data.orEmpty()

    var annTitle by remember { mutableStateOf("") }
    var annBody by remember { mutableStateOf("") }

    var stayMinsText by remember(settings.stayThresholdMinutes) {
        mutableStateOf(settings.stayThresholdMinutes.toString())
    }
    var radiusText by remember(settings.radiusMeters) {
        mutableStateOf(settings.radiusMeters.toInt().toString())
    }
    var audibleAlarm by remember(settings.audibleAlarmEnabled) {
        mutableStateOf(settings.audibleAlarmEnabled)
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Surface(
                color = CrimsonPrimary,
                shape = RoundedCornerShape(bottomStart = 22.dp, bottomEnd = 22.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 20.dp, vertical = 16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = strings.notifications,
                            style = MaterialTheme.typography.headlineMedium,
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "${notifications.count { !it.read }} unread • Announcements & Long Stay Rules",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White.copy(alpha = 0.88f)
                        )
                    }
                    OutlinedButton(
                        onClick = { onMarkAllRead(notifications) },
                        border = BorderStroke(1.dp, Color.White)
                    ) {
                        Icon(Icons.Filled.DoneAll, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(strings.markAllRead, color = Color.White, style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }

        // Announcement Broadcast Card
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Campaign, contentDescription = null, tint = CrimsonPrimary)
                        Spacer(Modifier.width(8.dp))
                        Text(strings.announcements, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                    OutlinedTextField(
                        value = annTitle,
                        onValueChange = { annTitle = it },
                        label = { Text(strings.announcementTitleHint) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("announcement_title_input")
                    )
                    OutlinedTextField(
                        value = annBody,
                        onValueChange = { annBody = it },
                        label = { Text(strings.announcementBodyHint) },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth().testTag("announcement_body_input")
                    )
                    Button(
                        onClick = {
                            if (annTitle.isNotBlank() && annBody.isNotBlank()) {
                                onSendAnnouncement(annTitle, annBody) {
                                    annTitle = ""
                                    annBody = ""
                                }
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = CrimsonPrimary),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("send_announcement_button")
                    ) {
                        Text(strings.sendAnnouncement, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // Long Stay Rule Settings Card (Default 5 min, 100m radius)
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Settings, contentDescription = null, tint = CrimsonPrimary)
                        Spacer(Modifier.width(8.dp))
                        Text(strings.longStaySettings, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = stayMinsText,
                            onValueChange = { stayMinsText = it.filter(Char::isDigit).take(3) },
                            label = { Text(strings.stayDurationLabel) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = radiusText,
                            onValueChange = { radiusText = it.filter(Char::isDigit).take(4) },
                            label = { Text(strings.radiusMetersLabel) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Employee Audible Alarm on Long Stay", style = MaterialTheme.typography.bodyMedium)
                        Switch(checked = audibleAlarm, onCheckedChange = { audibleAlarm = it })
                    }
                    OutlinedButton(
                        onClick = {
                            val mins = (stayMinsText.toLongOrNull() ?: 5L).coerceIn(1L, 120L)
                            val rad = (radiusText.toDoubleOrNull() ?: 100.0).coerceIn(10.0, 5000.0)
                            onSaveSettings(mins, rad, audibleAlarm, settings.createdAt != null)
                        },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) {
                        Text(strings.saveSettings, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // Notification Feed
        if (notifications.isEmpty()) {
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Text(
                        text = strings.noDataYet,
                        modifier = Modifier.padding(24.dp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            items(notifications, key = { it.id }) { item ->
                NotificationFeedCard(
                    item = item,
                    onClick = { if (!item.read) onMarkRead(item.id) }
                )
            }
        }
    }
}

@Composable
private fun NotificationFeedCard(
    item: AdminNotification,
    onClick: () -> Unit,
) {
    val (icon, tint) = when (item.parsedType) {
        NotificationType.NEW_ACCOUNT_ACTIVATION -> Icons.Filled.PersonAdd to EmeraldActive
        NotificationType.DUTY_START -> Icons.Filled.DirectionsRun to TealTertiary
        NotificationType.DUTY_END -> Icons.Filled.StopCircle to CrimsonPrimary
        NotificationType.LONG_STAY_ALERT -> Icons.Filled.Warning to AlertRed
        NotificationType.GPS_UNAVAILABLE -> Icons.Filled.GpsOff to AmberWarning
        NotificationType.EMPLOYEE_ANNOUNCEMENT -> Icons.Filled.Notifications to CrimsonPrimary
    }
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (item.read) MaterialTheme.colorScheme.surface
            else MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.Top
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(tint.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(22.dp))
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = item.title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f)
                    )
                    item.createdAt?.toDate()?.time?.let { ts ->
                        Text(
                            text = LocationUtils.formatTime(ts),
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = JetBrainsMonoFamily,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = item.message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
