package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.AttendanceRecord
import com.example.data.model.AttendanceStatus
import com.example.ui.components.SelfiePreviewDialog
import com.example.ui.localization.AppStrings
import com.example.ui.theme.CrimsonPrimary
import com.example.ui.theme.EmeraldActive
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.util.ImageUtils
import com.example.util.LocationUtils
import com.example.viewmodel.UiState

@Composable
fun AttendanceScreen(
    strings: AppStrings,
    attendanceState: UiState<List<AttendanceRecord>>,
) {
    val records = (attendanceState as? UiState.Success)?.data.orEmpty()
    var query by remember { mutableStateOf("") }
    var previewSelfie by remember { mutableStateOf<Pair<String, String>?>(null) }

    val filtered = remember(records, query) {
        val q = query.trim().lowercase()
        if (q.isEmpty()) records
        else records.filter {
            it.employeeId.lowercase().contains(q) ||
                it.employeeName.lowercase().contains(q) ||
                it.dateKey.contains(q)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        Surface(
            color = CrimsonPrimary,
            shape = RoundedCornerShape(bottomStart = 22.dp, bottomEnd = 22.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 16.dp)
            ) {
                Text(
                    text = strings.attendanceRecords,
                    style = MaterialTheme.typography.headlineMedium,
                    color = Color.White,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "${records.size} duty punches • Start & End Selfie + GPS",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White.copy(alpha = 0.88f)
                )
            }
        }

        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
            placeholder = { Text(strings.searchByEmpId) },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp)
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (filtered.isEmpty()) {
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(18.dp),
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
                items(filtered, key = { it.id }) { rec ->
                    AttendanceDetailCard(
                        record = rec,
                        strings = strings,
                        onPreviewSelfie = { title, b64 -> previewSelfie = title to b64 }
                    )
                }
            }
        }
    }

    previewSelfie?.let { (title, b64) ->
        SelfiePreviewDialog(title = title, selfieBase64 = b64) { previewSelfie = null }
    }
}

@Composable
private fun AttendanceDetailCard(
    record: AttendanceRecord,
    strings: AppStrings,
    onPreviewSelfie: (String, String) -> Unit,
) {
    val isDone = record.parsedStatus == AttendanceStatus.COMPLETED
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "${record.employeeId} • ${record.employeeName}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = record.dateKey,
                        fontFamily = JetBrainsMonoFamily,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Surface(
                    shape = CircleShape,
                    color = if (isDone) EmeraldContainer else CrimsonPrimary.copy(alpha = 0.14f)
                ) {
                    Text(
                        text = if (isDone) {
                            "${strings.totalHours}: ${LocationUtils.formatDurationMinutes(record.totalWorkingMinutes)}"
                        } else strings.onDutyBadge,
                        color = if (isDone) EmeraldActive else CrimsonPrimary,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                SelfiePunchBox(
                    label = strings.startSelfie,
                    timeText = record.startTime?.toDate()?.time?.let(LocationUtils::formatTime) ?: "—",
                    gpsText = "${record.startAddress} (${"%.4f".format(record.startLat)}, ${"%.4f".format(record.startLng)})",
                    selfieBase64 = record.startSelfieBase64,
                    onClick = {
                        if (record.startSelfieBase64.isNotBlank()) {
                            onPreviewSelfie("${record.employeeId} • ${strings.startSelfie}", record.startSelfieBase64)
                        }
                    },
                    modifier = Modifier.weight(1f)
                )
                SelfiePunchBox(
                    label = strings.endSelfie,
                    timeText = record.endTime?.toDate()?.time?.let(LocationUtils::formatTime) ?: "Active",
                    gpsText = if (record.endLat != null && record.endLng != null) {
                        "${record.endAddress ?: ""} (${"%.4f".format(record.endLat)}, ${"%.4f".format(record.endLng)})"
                    } else "On Duty",
                    selfieBase64 = record.endSelfieBase64,
                    onClick = {
                        record.endSelfieBase64?.takeIf { it.isNotBlank() }?.let { b64 ->
                            onPreviewSelfie("${record.employeeId} • ${strings.endSelfie}", b64)
                        }
                    },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun SelfiePunchBox(
    label: String,
    timeText: String,
    gpsText: String,
    selfieBase64: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val bitmap = remember(selfieBase64) { ImageUtils.decodeBase64ToImageBitmap(selfieBase64) }
    Surface(
        modifier = modifier.clickable(enabled = bitmap != null, onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1.1f)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color.White),
                contentAlignment = Alignment.Center
            ) {
                if (bitmap != null) {
                    Image(
                        bitmap = bitmap,
                        contentDescription = label,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop
                    )
                } else {
                    Icon(
                        imageVector = Icons.Filled.CameraAlt,
                        contentDescription = label,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(28.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(text = label, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.AccessTime, contentDescription = null, modifier = Modifier.size(12.dp), tint = CrimsonPrimary)
                Spacer(Modifier.width(4.dp))
                Text(text = timeText, fontFamily = JetBrainsMonoFamily, style = MaterialTheme.typography.labelSmall)
            }
            Row(verticalAlignment = Alignment.Top) {
                Icon(Icons.Filled.LocationOn, contentDescription = null, modifier = Modifier.size(12.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.width(4.dp))
                Text(
                    text = gpsText,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2
                )
            }
        }
    }
}
