package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Search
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.R
import com.example.data.model.Employee
import com.example.data.model.LongStayAlert
import com.example.data.model.OfficeSettings
import com.example.data.model.RoutePoint
import com.example.ui.components.parseColorSafe
import com.example.ui.localization.AppStrings
import com.example.ui.theme.AlertRed
import com.example.ui.theme.AlertRedContainer
import com.example.ui.theme.CrimsonPrimary
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.TealTertiary
import com.example.util.LocationUtils
import com.example.viewmodel.UiState
import com.google.android.gms.maps.model.CameraPosition
import com.google.android.gms.maps.model.LatLng
import com.google.maps.android.compose.Circle
import com.google.maps.android.compose.GoogleMap
import com.google.maps.android.compose.Marker
import com.google.maps.android.compose.MarkerState
import com.google.maps.android.compose.Polyline
import com.google.maps.android.compose.rememberCameraPositionState

@Composable
fun LiveTrackingScreen(
    strings: AppStrings,
    employeesState: UiState<List<Employee>>,
    routePointsState: UiState<List<RoutePoint>>,
    longStayState: UiState<List<LongStayAlert>>,
    settings: OfficeSettings,
    onAcknowledgeLongStay: (String) -> Unit,
) {
    val employees = (employeesState as? UiState.Success)?.data.orEmpty()
    val allPoints = (routePointsState as? UiState.Success)?.data.orEmpty()
    val longStays = (longStayState as? UiState.Success)?.data.orEmpty()

    var searchEmpId by remember { mutableStateOf("") }
    var selectedEmployeeId by remember { mutableStateOf<String?>(null) }
    var showHistorical by remember { mutableStateOf(false) }
    val todayKey = remember { LocationUtils.todayDateKey() }
    val availableDates = remember(allPoints) {
        (listOf(todayKey) + allPoints.map { it.dateKey }.distinct()).distinct().sortedDescending()
    }
    var selectedDateKey by remember(todayKey) { mutableStateOf(todayKey) }

    val hasMapsApiKey = remember {
        BuildConfig.MAPS_API_KEY.isNotBlank() &&
            BuildConfig.MAPS_API_KEY != "YOUR_GOOGLE_MAPS_API_KEY"
    }
    var useInteractiveCanvas by remember(hasMapsApiKey) { mutableStateOf(!hasMapsApiKey) }

    val matchingEmployees = remember(employees, searchEmpId, selectedEmployeeId, showHistorical) {
        val q = searchEmpId.trim().lowercase()
        employees.filter { emp ->
            val dutyOk = showHistorical || emp.onDuty
            val idOk = selectedEmployeeId == null || emp.employeeId == selectedEmployeeId
            val searchOk = q.isEmpty() || emp.employeeId.lowercase().contains(q) || emp.fullName.lowercase().contains(q)
            dutyOk && idOk && searchOk
        }
    }

    val filteredPoints = remember(allPoints, selectedDateKey, selectedEmployeeId, searchEmpId, showHistorical, employees) {
        val allowedEmpIds = employees
            .filter { emp ->
                (showHistorical || emp.onDuty) &&
                    (selectedEmployeeId == null || emp.employeeId == selectedEmployeeId) &&
                    (searchEmpId.isBlank() || emp.employeeId.contains(searchEmpId.trim(), ignoreCase = true))
            }
            .map { it.employeeId }
            .toSet()

        allPoints.filter { pt ->
            pt.employeeId in allowedEmpIds && (!showHistorical || pt.dateKey == selectedDateKey)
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
                    .padding(horizontal = 20.dp, vertical = 14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = strings.liveGpsTracking,
                            style = MaterialTheme.typography.headlineMedium,
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Radius ${settings.radiusMeters.toInt()}m • Stay > ${settings.stayThresholdMinutes}m Alert",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White.copy(alpha = 0.88f)
                        )
                    }
                    if (hasMapsApiKey) {
                        OutlinedButton(
                            onClick = { useInteractiveCanvas = !useInteractiveCanvas },
                            border = BorderStroke(1.dp, Color.White)
                        ) {
                            Icon(
                                if (useInteractiveCanvas) Icons.Filled.Map else Icons.Filled.GpsFixed,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(if (useInteractiveCanvas) "Google Map" else "Canvas", color = Color.White)
                        }
                    }
                }
            }
        }

        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
            OutlinedTextField(
                value = searchEmpId,
                onValueChange = { searchEmpId = it },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                placeholder = { Text(strings.searchByEmpId) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("map_search_employee_id")
            )

            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = !showHistorical,
                    onClick = { showHistorical = false },
                    leadingIcon = { Icon(Icons.Filled.GpsFixed, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    label = { Text(strings.liveRoutes) }
                )
                FilterChip(
                    selected = showHistorical,
                    onClick = { showHistorical = true },
                    leadingIcon = { Icon(Icons.Filled.History, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    label = { Text(strings.historicalRoutes) }
                )
                if (showHistorical) {
                    availableDates.forEach { d ->
                        FilterChip(
                            selected = selectedDateKey == d,
                            onClick = { selectedDateKey = d },
                            label = { Text(d) }
                        )
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = selectedEmployeeId == null,
                    onClick = { selectedEmployeeId = null },
                    label = { Text("All RP Boys") }
                )
                employees.forEach { emp ->
                    val routeColor = parseColorSafe(emp.routeColorHex)
                    FilterChip(
                        selected = selectedEmployeeId == emp.employeeId,
                        onClick = {
                            selectedEmployeeId = if (selectedEmployeeId == emp.employeeId) null else emp.employeeId
                        },
                        leadingIcon = {
                            Box(
                                modifier = Modifier
                                    .size(10.dp)
                                    .clip(CircleShape)
                                    .background(routeColor)
                            )
                        },
                        label = { Text(emp.employeeId) }
                    )
                }
            }
        }

        // Map Viewport
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .height(265.dp)
                .padding(horizontal = 16.dp),
            shape = RoundedCornerShape(20.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
        ) {
            if (!useInteractiveCanvas && hasMapsApiKey) {
                GoogleMapsLiveViewport(
                    employees = matchingEmployees,
                    routePoints = filteredPoints,
                    longStays = longStays.filter { !it.acknowledged },
                    radiusMeters = settings.radiusMeters
                )
            } else {
                VectorRouteCanvasViewport(
                    employees = matchingEmployees,
                    routePoints = filteredPoints,
                    hasMapsApiKey = hasMapsApiKey
                )
            }
        }

        // Tracked Employees & Long Stay Alert Details
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            val activeAlerts = longStays.filter { !it.acknowledged }
            if (activeAlerts.isNotEmpty()) {
                items(activeAlerts, key = { "ls_${it.id}" }) { alert ->
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = AlertRedContainer),
                        border = BorderStroke(1.dp, AlertRed)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Filled.Warning, contentDescription = null, tint = AlertRed)
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${alert.employeeId} • ${alert.employeeName}",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = AlertRed,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "${alert.address} • ${alert.stayDurationMinutes} min stay",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = Color(0xFF450A0A)
                                )
                            }
                            Button(
                                onClick = { onAcknowledgeLongStay(alert.id) },
                                colors = ButtonDefaults.buttonColors(containerColor = AlertRed),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                            ) {
                                Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Ack")
                            }
                        }
                    }
                }
            }

            items(matchingEmployees, key = { "trk_${it.id}" }) { emp ->
                val color = parseColorSafe(emp.routeColorHex)
                val empPointsCount = filteredPoints.count { it.employeeId == emp.employeeId }
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(14.dp)
                                .clip(CircleShape)
                                .background(color)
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
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                Text(
                                    text = "${strings.lastUpdate}: ${
                                        emp.lastLocationUpdatedAt?.toDate()?.time?.let(LocationUtils::formatTime) ?: "—"
                                    }",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontFamily = JetBrainsMonoFamily,
                                    color = TealTertiary
                                )
                                Text(
                                    text = "${strings.gpsAccuracy}: ±${(emp.lastAccuracyMeters ?: 0.0).toInt()}m • $empPointsCount pts",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontFamily = JetBrainsMonoFamily,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GoogleMapsLiveViewport(
    employees: List<Employee>,
    routePoints: List<RoutePoint>,
    longStays: List<LongStayAlert>,
    radiusMeters: Double,
) {
    val defaultLatLng = employees.firstOrNull { it.lastLat != null && it.lastLng != null }?.let {
        LatLng(it.lastLat!!, it.lastLng!!)
    } ?: routePoints.lastOrNull()?.let {
        LatLng(it.latitude, it.longitude)
    } ?: LatLng(23.5204, 87.3119)

    val cameraState = rememberCameraPositionState {
        position = CameraPosition.fromLatLngZoom(defaultLatLng, 14f)
    }

    GoogleMap(
        modifier = Modifier.fillMaxSize(),
        cameraPositionState = cameraState
    ) {
        val grouped = routePoints.groupBy { it.employeeId }
        grouped.forEach { (_, pts) ->
            if (pts.size >= 2) {
                val color = parseColorSafe(pts.first().routeColorHex)
                Polyline(
                    points = pts.map { LatLng(it.latitude, it.longitude) },
                    color = color,
                    width = 10f
                )
            }
        }
        employees.forEach { emp ->
            val lat = emp.lastLat
            val lng = emp.lastLng
            if (lat != null && lng != null) {
                val pos = LatLng(lat, lng)
                val markerState = remember(emp.id, lat, lng) { MarkerState(position = pos) }
                Marker(
                    state = markerState,
                    title = "${emp.employeeId} • ${emp.fullName}",
                    snippet = "${emp.lastAddress ?: emp.workingArea} (±${(emp.lastAccuracyMeters ?: 0.0).toInt()}m)"
                )
            }
        }
        longStays.forEach { alert ->
            Circle(
                center = LatLng(alert.latitude, alert.longitude),
                radius = radiusMeters,
                strokeColor = AlertRed,
                fillColor = AlertRed.copy(alpha = 0.18f),
                strokeWidth = 3f
            )
        }
    }
}

@Composable
private fun VectorRouteCanvasViewport(
    employees: List<Employee>,
    routePoints: List<RoutePoint>,
    hasMapsApiKey: Boolean,
) {
    val allCoords = buildList {
        routePoints.forEach { add(it.latitude to it.longitude) }
        employees.forEach { if (it.lastLat != null && it.lastLng != null) add(it.lastLat to it.lastLng) }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFFF9F6F6))
    ) {
        if (allCoords.isEmpty()) {
            Column(
                modifier = Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_empty_state_route_1796495574495),
                    contentDescription = "Empty Route Map",
                    modifier = Modifier.size(130.dp),
                    contentScale = ContentScale.Fit
                )
                Text(
                    text = "Start Duty in RP Boy Field Mode to stream live GPS routes",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            val minLat = allCoords.minOf { it.first }
            val maxLat = allCoords.maxOf { it.first }
            val minLng = allCoords.minOf { it.second }
            val maxLng = allCoords.maxOf { it.second }
            val latSpan = (maxLat - minLat).coerceAtLeast(0.002)
            val lngSpan = (maxLng - minLng).coerceAtLeast(0.002)

            Canvas(modifier = Modifier.fillMaxSize().padding(24.dp)) {
                val gridSteps = 6
                for (i in 0..gridSteps) {
                    val x = size.width * i / gridSteps
                    val y = size.height * i / gridSteps
                    drawLine(Color(0xFFEBDCDC), Offset(x, 0f), Offset(x, size.height), strokeWidth = 1.5f)
                    drawLine(Color(0xFFEBDCDC), Offset(0f, y), Offset(size.width, y), strokeWidth = 1.5f)
                }

                fun toOffset(lat: Double, lng: Double): Offset {
                    val nx = ((lng - minLng) / lngSpan).toFloat().coerceIn(0f, 1f)
                    val ny = (1f - ((lat - minLat) / latSpan).toFloat()).coerceIn(0f, 1f)
                    return Offset(nx * size.width, ny * size.height)
                }

                routePoints.groupBy { it.employeeId }.forEach { (_, pts) ->
                    val routeColor = parseColorSafe(pts.first().routeColorHex)
                    if (pts.size >= 2) {
                        val path = Path()
                        pts.forEachIndexed { idx, pt ->
                            val o = toOffset(pt.latitude, pt.longitude)
                            if (idx == 0) path.moveTo(o.x, o.y) else path.lineTo(o.x, o.y)
                        }
                        drawPath(
                            path = path,
                            color = routeColor,
                            style = Stroke(width = 7f, cap = StrokeCap.Round)
                        )
                    }
                }

                employees.forEach { emp ->
                    val lat = emp.lastLat
                    val lng = emp.lastLng
                    if (lat != null && lng != null) {
                        val center = toOffset(lat, lng)
                        val color = parseColorSafe(emp.routeColorHex)
                        drawCircle(color.copy(alpha = 0.22f), radius = 28f, center = center)
                        drawCircle(Color.White, radius = 14f, center = center)
                        drawCircle(color, radius = 10f, center = center)
                    }
                }
            }
        }

        if (!hasMapsApiKey) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = Color.White.copy(alpha = 0.92f),
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(10.dp)
            ) {
                Text(
                    text = "Route Canvas Mode • Add MAPS_API_KEY in Secrets for Google Maps tiles",
                    style = MaterialTheme.typography.labelSmall,
                    color = CrimsonPrimary,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                )
            }
        }
    }
}
