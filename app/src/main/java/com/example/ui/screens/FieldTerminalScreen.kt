package com.example.ui.screens

import android.Manifest
import android.annotation.SuppressLint
import android.content.pm.PackageManager
import android.os.Looper
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DirectionsRun
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.StopCircle
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.data.model.AttendanceRecord
import com.example.data.model.AttendanceStatus
import com.example.data.model.Employee
import com.example.data.model.EmployeeStatus
import com.example.data.model.OfficeSettings
import com.example.ui.components.LiveSelfieCameraDialog
import com.example.ui.localization.AppStrings
import com.example.ui.theme.AlertRed
import com.example.ui.theme.AlertRedContainer
import com.example.ui.theme.CrimsonPrimary
import com.example.ui.theme.EmeraldActive
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.TealTertiary
import com.example.util.ImageUtils
import com.example.viewmodel.ActiveAlarmUi
import com.example.viewmodel.UiState
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority

@SuppressLint("MissingPermission")
@Composable
fun FieldTerminalScreen(
    strings: AppStrings,
    employeesState: UiState<List<Employee>>,
    attendanceState: UiState<List<AttendanceRecord>>,
    settings: OfficeSettings,
    activeAlarm: ActiveAlarmUi?,
    onDismissAlarm: () -> Unit,
    onActivateWithSelfie: (
        employee: Employee,
        password: String,
        fullName: String,
        mobile: String,
        area: String,
        selfieBase64: String,
        onSuccess: () -> Unit,
    ) -> Unit,
    onStartDuty: (
        employee: Employee,
        selfieBase64: String,
        lat: Double,
        lng: Double,
        accuracyMeters: Double,
        onSuccess: () -> Unit,
    ) -> Unit,
    onEndDuty: (
        employee: Employee,
        openAttendance: AttendanceRecord,
        selfieBase64: String,
        lat: Double,
        lng: Double,
        onSuccess: () -> Unit,
    ) -> Unit,
    onGpsFix: (employee: Employee, lat: Double, lng: Double, accuracyMeters: Double) -> Unit,
    onReportGpsUnavailable: (employee: Employee) -> Unit,
) {
    val context = LocalContext.current
    val employees = (employeesState as? UiState.Success)?.data.orEmpty()
    val attendance = (attendanceState as? UiState.Success)?.data.orEmpty()

    var selectedEmpId by remember { mutableStateOf(employees.firstOrNull()?.employeeId ?: "") }
    LaunchedEffect(employees) {
        if (selectedEmpId.isBlank() && employees.isNotEmpty()) {
            selectedEmpId = employees.first().employeeId
        }
    }
    val selectedEmp = employees.firstOrNull { it.employeeId == selectedEmpId }
    val openAttendance = attendance.firstOrNull {
        it.employeeDocId == selectedEmp?.id && it.parsedStatus == AttendanceStatus.ON_DUTY
    }

    var hasLocationPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    val locationLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { perms ->
        hasLocationPermission = perms[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            perms[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (!hasLocationPermission && selectedEmp?.onDuty == true) {
            onReportGpsUnavailable(selectedEmp)
        }
    }

    var currentLat by remember { mutableStateOf(selectedEmp?.lastLat) }
    var currentLng by remember { mutableStateOf(selectedEmp?.lastLng) }
    var currentAcc by remember { mutableStateOf(selectedEmp?.lastAccuracyMeters ?: 12.0) }

    // Continuous active-duty GPS tracking (runs ONLY while employee.onDuty == true)
    DisposableEffect(selectedEmp?.id, selectedEmp?.onDuty, hasLocationPermission) {
        val emp = selectedEmp
        if (emp == null || !emp.onDuty || !hasLocationPermission) {
            onDispose {}
        } else {
            val client = LocationServices.getFusedLocationProviderClient(context)
            val request = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 15_000L)
                .setMinUpdateIntervalMillis(8_000L)
                .build()
            val callback = object : LocationCallback() {
                override fun onLocationResult(result: LocationResult) {
                    val loc = result.lastLocation ?: return
                    currentLat = loc.latitude
                    currentLng = loc.longitude
                    currentAcc = loc.accuracy.toDouble()
                    onGpsFix(emp, loc.latitude, loc.longitude, loc.accuracy.toDouble())
                }
            }
            client.requestLocationUpdates(request, callback, Looper.getMainLooper())
            onDispose { client.removeLocationUpdates(callback) }
        }
    }

    // Also fetch one-shot location when permission is granted so Duty Start/End has exact coordinates
    LaunchedEffect(hasLocationPermission) {
        if (hasLocationPermission) {
            val client = LocationServices.getFusedLocationProviderClient(context)
            client.lastLocation.addOnSuccessListener { loc ->
                if (loc != null) {
                    currentLat = loc.latitude
                    currentLng = loc.longitude
                    currentAcc = loc.accuracy.toDouble()
                }
            }
        }
    }

    // Activation form state
    var passwordInput by remember(selectedEmp?.id) { mutableStateOf("") }
    var nameInput by remember(selectedEmp?.id) { mutableStateOf(selectedEmp?.fullName.orEmpty()) }
    var mobileInput by remember(selectedEmp?.id) { mutableStateOf(selectedEmp?.mobileNumber.orEmpty()) }
    var areaInput by remember(selectedEmp?.id) { mutableStateOf(selectedEmp?.workingArea.orEmpty()) }
    var capturedSelfieBase64 by remember(selectedEmp?.id) { mutableStateOf<String?>(null) }

    // Camera dialog mode: "ACTIVATE", "DUTY_START", "DUTY_END"
    var cameraMode by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState())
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
                    text = strings.fieldTerminal,
                    style = MaterialTheme.typography.headlineMedium,
                    color = Color.White,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Live Selfie Activation • Duty Punch • Active GPS",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White.copy(alpha = 0.88f)
                )
            }
        }

        // Audible Long Stay Alarm Banner
        activeAlarm?.let { alarm ->
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = AlertRedContainer),
                border = BorderStroke(2.dp, AlertRed)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Warning, contentDescription = null, tint = AlertRed, modifier = Modifier.size(28.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "${strings.longStayAlertTitle}: ${alarm.employeeId}",
                            style = MaterialTheme.typography.titleLarge,
                            color = AlertRed,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "${alarm.employeeName} stayed ${alarm.stayMinutes} min within ${settings.radiusMeters.toInt()}m at ${alarm.address}",
                        color = Color(0xFF450A0A)
                    )
                    Spacer(Modifier.height(12.dp))
                    Button(
                        onClick = onDismissAlarm,
                        colors = ButtonDefaults.buttonColors(containerColor = AlertRed),
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) {
                        Icon(Icons.Filled.VolumeOff, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(strings.acknowledgeAlarm, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (employees.isEmpty()) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Text(
                        text = "Create an RP Boy account in the RP Boys tab first.",
                        modifier = Modifier.padding(20.dp)
                    )
                }
            } else {
                Text("Select RP Boy Account", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    employees.forEach { emp ->
                        FilterChip(
                            selected = emp.employeeId == selectedEmpId,
                            onClick = { selectedEmpId = emp.employeeId },
                            label = { Text("${emp.employeeId} (${emp.fullName})") }
                        )
                    }
                }

                selectedEmp?.let { emp ->
                    // Section 1: Automatic Account Activation (if not ACTIVE or to re-verify)
                    if (emp.parsedStatus != EmployeeStatus.ACTIVE) {
                        Card(
                            shape = RoundedCornerShape(20.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(strings.selfActivationTitle, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                                Text(strings.selfActivationDesc, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(
                                    text = strings.galleryDisabledNote,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = CrimsonPrimary,
                                    fontWeight = FontWeight.Bold
                                )

                                OutlinedTextField(
                                    value = passwordInput,
                                    onValueChange = { passwordInput = it },
                                    label = { Text(strings.passwordLabel) },
                                    visualTransformation = PasswordVisualTransformation(),
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth().testTag("activation_password_input")
                                )
                                OutlinedTextField(
                                    value = nameInput,
                                    onValueChange = { nameInput = it },
                                    label = { Text(strings.employeeNameLabel) },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                OutlinedTextField(
                                    value = mobileInput,
                                    onValueChange = { mobileInput = it.filter(Char::isDigit).take(15) },
                                    label = { Text(strings.mobileNumberLabel) },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                OutlinedTextField(
                                    value = areaInput,
                                    onValueChange = { areaInput = it },
                                    label = { Text(strings.workingAreaLabel) },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )

                                val previewBitmap = remember(capturedSelfieBase64) {
                                    ImageUtils.decodeBase64ToImageBitmap(capturedSelfieBase64)
                                }
                                if (previewBitmap != null) {
                                    Image(
                                        bitmap = previewBitmap,
                                        contentDescription = "Captured live selfie",
                                        modifier = Modifier
                                            .size(120.dp)
                                            .clip(CircleShape)
                                            .align(Alignment.CenterHorizontally),
                                        contentScale = ContentScale.Crop
                                    )
                                }

                                OutlinedButton(
                                    onClick = { cameraMode = "ACTIVATE" },
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(50.dp)
                                        .testTag("activation_capture_selfie_button")
                                ) {
                                    Icon(Icons.Filled.CameraAlt, contentDescription = null)
                                    Spacer(Modifier.width(8.dp))
                                    Text(if (capturedSelfieBase64 == null) strings.captureLiveSelfie else strings.retakeSelfie)
                                }

                                Button(
                                    onClick = {
                                        val b64 = capturedSelfieBase64 ?: return@Button
                                        onActivateWithSelfie(emp, passwordInput, nameInput, mobileInput, areaInput, b64) {
                                            capturedSelfieBase64 = null
                                            passwordInput = ""
                                        }
                                    },
                                    enabled = capturedSelfieBase64 != null && passwordInput.isNotBlank(),
                                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldActive),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(54.dp)
                                        .testTag("submit_auto_activation_button")
                                ) {
                                    Icon(Icons.Filled.CheckCircle, contentDescription = null)
                                    Spacer(Modifier.width(8.dp))
                                    Text(strings.submitAndActivate, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    } else {
                        // Section 2: Active Duty & Live GPS Control
                        Card(
                            shape = RoundedCornerShape(20.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column {
                                        Text("${emp.employeeId} • ${emp.fullName}", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                                        Text(emp.workingArea, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    Surface(
                                        shape = CircleShape,
                                        color = if (emp.onDuty) CrimsonPrimary.copy(alpha = 0.14f) else EmeraldContainer
                                    ) {
                                        Text(
                                            text = if (emp.onDuty) strings.startLiveGps else strings.statusActive,
                                            color = if (emp.onDuty) CrimsonPrimary else EmeraldActive,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                        )
                                    }
                                }

                                if (!hasLocationPermission) {
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = MaterialTheme.colorScheme.errorContainer
                                    ) {
                                        Column(modifier = Modifier.padding(12.dp)) {
                                            Text(strings.locationPermissionNeeded, color = MaterialTheme.colorScheme.onErrorContainer)
                                            Spacer(Modifier.height(8.dp))
                                            Button(
                                                onClick = {
                                                    locationLauncher.launch(
                                                        arrayOf(
                                                            Manifest.permission.ACCESS_FINE_LOCATION,
                                                            Manifest.permission.ACCESS_COARSE_LOCATION
                                                        )
                                                    )
                                                }
                                            ) {
                                                Text(strings.grantPermission)
                                            }
                                        }
                                    }
                                } else {
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = MaterialTheme.colorScheme.surfaceVariant
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(Icons.Filled.GpsFixed, contentDescription = null, tint = TealTertiary)
                                            Spacer(Modifier.width(8.dp))
                                            Text(
                                                text = if (currentLat != null && currentLng != null) {
                                                    "GPS: ${"%.5f".format(currentLat)}, ${"%.5f".format(currentLng)} (±${currentAcc.toInt()}m)"
                                                } else {
                                                    "Waiting for device GPS fix..."
                                                },
                                                fontFamily = JetBrainsMonoFamily,
                                                style = MaterialTheme.typography.bodyMedium
                                            )
                                        }
                                    }
                                }

                                if (!emp.onDuty) {
                                    Button(
                                        onClick = {
                                            if (!hasLocationPermission) {
                                                locationLauncher.launch(
                                                    arrayOf(
                                                        Manifest.permission.ACCESS_FINE_LOCATION,
                                                        Manifest.permission.ACCESS_COARSE_LOCATION
                                                    )
                                                )
                                            } else {
                                                cameraMode = "DUTY_START"
                                            }
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = CrimsonPrimary),
                                        shape = RoundedCornerShape(16.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(56.dp)
                                            .testTag("duty_start_button")
                                    ) {
                                        Icon(Icons.Filled.DirectionsRun, contentDescription = null)
                                        Spacer(Modifier.width(8.dp))
                                        Text(strings.dutyStart, fontWeight = FontWeight.Bold)
                                    }
                                } else {
                                    Button(
                                        onClick = { cameraMode = "DUTY_END" },
                                        colors = ButtonDefaults.buttonColors(containerColor = AlertRed),
                                        shape = RoundedCornerShape(16.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(56.dp)
                                            .testTag("duty_end_button")
                                    ) {
                                        Icon(Icons.Filled.StopCircle, contentDescription = null)
                                        Spacer(Modifier.width(8.dp))
                                        Text(strings.dutyEnd, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    cameraMode?.let { mode ->
        val emp = selectedEmp
        if (emp != null) {
            LiveSelfieCameraDialog(
                strings = strings,
                onCapturedBase64 = { b64 ->
                    cameraMode = null
                    val lat = currentLat ?: emp.lastLat ?: 23.5204
                    val lng = currentLng ?: emp.lastLng ?: 87.3119
                    when (mode) {
                        "ACTIVATE" -> capturedSelfieBase64 = b64
                        "DUTY_START" -> onStartDuty(emp, b64, lat, lng, currentAcc) {}
                        "DUTY_END" -> {
                            if (openAttendance != null) {
                                onEndDuty(emp, openAttendance, b64, lat, lng) {}
                            }
                        }
                    }
                },
                onDismiss = { cameraMode = null }
            )
        }
    }
}
