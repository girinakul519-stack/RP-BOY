package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.LockReset
import androidx.compose.material.icons.filled.PauseCircle
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.data.model.Employee
import com.example.data.model.EmployeeStatus
import com.example.ui.components.EmployeeAvatar
import com.example.ui.components.EmployeeStatusPill
import com.example.ui.components.SelfiePreviewDialog
import com.example.ui.components.parseColorSafe
import com.example.ui.localization.AppStrings
import com.example.ui.theme.CrimsonPrimary
import com.example.ui.theme.EmployeeRoutePalette
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.viewmodel.UiState

@Composable
fun EmployeesScreen(
    strings: AppStrings,
    employeesState: UiState<List<Employee>>,
    onCreateEmployee: (
        existing: List<Employee>,
        fullName: String,
        mobile: String,
        password: String,
        area: String,
        colorHex: String,
        onSuccess: (String) -> Unit,
    ) -> Unit,
    onUpdateStatus: (employeeDocId: String, EmployeeStatus) -> Unit,
    onResetPassword: (employeeDocId: String, newPassword: String, onDone: () -> Unit) -> Unit,
    onUpdateDetails: (employeeDocId: String, name: String, mobile: String, area: String, onDone: () -> Unit) -> Unit,
) {
    val employees = (employeesState as? UiState.Success)?.data.orEmpty()
    var searchQuery by remember { mutableStateOf("") }
    var statusFilter by remember { mutableStateOf<EmployeeStatus?>(null) }
    var showCreateDialog by remember { mutableStateOf(false) }
    var resetTarget by remember { mutableStateOf<Employee?>(null) }
    var editTarget by remember { mutableStateOf<Employee?>(null) }
    var selfiePreview by remember { mutableStateOf<Pair<String, String>?>(null) }

    val filtered = remember(employees, searchQuery, statusFilter) {
        employees.filter { emp ->
            val matchesFilter = statusFilter == null || emp.parsedStatus == statusFilter
            val q = searchQuery.trim().lowercase()
            val matchesQuery = q.isEmpty() ||
                emp.employeeId.lowercase().contains(q) ||
                emp.fullName.lowercase().contains(q) ||
                emp.workingArea.lowercase().contains(q)
            matchesFilter && matchesQuery
        }
    }

    Scaffold(
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { showCreateDialog = true },
                containerColor = CrimsonPrimary,
                contentColor = Color.White,
                icon = { Icon(Icons.Filled.Add, contentDescription = null) },
                text = { Text(strings.createEmployee, fontWeight = FontWeight.Bold) },
                modifier = Modifier.testTag("create_employee_fab")
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(bottom = padding.calculateBottomPadding())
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
                        text = strings.employeeManagement,
                        style = MaterialTheme.typography.headlineMedium,
                        color = Color.White,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "${employees.size} RP Boys • Auto ID & Permanent Route Colour",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White.copy(alpha = 0.86f)
                    )
                }
            }

            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                placeholder = { Text(strings.searchByEmpId) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp)
                    .testTag("employee_search_input")
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = statusFilter == null,
                    onClick = { statusFilter = null },
                    label = { Text("All (${employees.size})") }
                )
                EmployeeStatus.entries.forEach { st ->
                    val label = when (st) {
                        EmployeeStatus.ACTIVE -> strings.statusActive
                        EmployeeStatus.PENDING_ACTIVATION -> strings.statusPending
                        EmployeeStatus.INACTIVE -> strings.statusInactive
                        EmployeeStatus.SUSPENDED -> strings.statusSuspended
                    }
                    FilterChip(
                        selected = statusFilter == st,
                        onClick = { statusFilter = if (statusFilter == st) null else st },
                        label = { Text(label) }
                    )
                }
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 92.dp),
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
                                style = MaterialTheme.typography.bodyLarge,
                                modifier = Modifier.padding(24.dp)
                            )
                        }
                    }
                } else {
                    items(filtered, key = { it.id }) { emp ->
                        EmployeeAccountCard(
                            employee = emp,
                            strings = strings,
                            onViewSelfie = {
                                emp.profileSelfieBase64?.let { b64 ->
                                    selfiePreview = "${emp.employeeId} • ${emp.fullName}" to b64
                                }
                            },
                            onUpdateStatus = { st -> onUpdateStatus(emp.id, st) },
                            onResetPasswordClick = { resetTarget = emp },
                            onEditClick = { editTarget = emp }
                        )
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        CreateEmployeeDialog(
            strings = strings,
            existing = employees,
            onDismiss = { showCreateDialog = false },
            onCreate = { name, mobile, pass, area, color ->
                onCreateEmployee(employees, name, mobile, pass, area, color) {
                    showCreateDialog = false
                }
            }
        )
    }

    resetTarget?.let { emp ->
        ResetPasswordDialog(
            employee = emp,
            strings = strings,
            onDismiss = { resetTarget = null },
            onConfirm = { newPass ->
                onResetPassword(emp.id, newPass) { resetTarget = null }
            }
        )
    }

    editTarget?.let { emp ->
        EditEmployeeDialog(
            employee = emp,
            strings = strings,
            onDismiss = { editTarget = null },
            onConfirm = { name, mobile, area ->
                onUpdateDetails(emp.id, name, mobile, area) { editTarget = null }
            }
        )
    }

    selfiePreview?.let { (title, base64) ->
        SelfiePreviewDialog(title = title, selfieBase64 = base64) {
            selfiePreview = null
        }
    }
}

@Composable
private fun EmployeeAccountCard(
    employee: Employee,
    strings: AppStrings,
    onViewSelfie: () -> Unit,
    onUpdateStatus: (EmployeeStatus) -> Unit,
    onResetPasswordClick: () -> Unit,
    onEditClick: () -> Unit,
) {
    val routeColor = parseColorSafe(employee.routeColorHex)
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("employee_card_${employee.employeeId}"),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                EmployeeAvatar(
                    name = employee.fullName,
                    selfieBase64 = employee.profileSelfieBase64,
                    routeColorHex = employee.routeColorHex,
                    size = 56.dp,
                    onClick = if (employee.profileSelfieBase64 != null) onViewSelfie else null
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = routeColor.copy(alpha = 0.14f)
                        ) {
                            Text(
                                text = employee.employeeId,
                                fontFamily = JetBrainsMonoFamily,
                                color = routeColor,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        EmployeeStatusPill(status = employee.parsedStatus, strings = strings)
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = employee.fullName,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Filled.Phone,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = employee.mobileNumber,
                    fontFamily = JetBrainsMonoFamily,
                    style = MaterialTheme.typography.bodyMedium
                )
                Spacer(modifier = Modifier.width(16.dp))
                Icon(
                    Icons.Filled.Place,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                    tint = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = employee.workingArea,
                    style = MaterialTheme.typography.bodyMedium
                )
            }

            Spacer(modifier = Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (employee.parsedStatus != EmployeeStatus.ACTIVE) {
                    OutlinedButton(
                        onClick = { onUpdateStatus(EmployeeStatus.ACTIVE) },
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
                    ) {
                        Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(strings.activate, style = MaterialTheme.typography.labelSmall)
                    }
                } else {
                    OutlinedButton(
                        onClick = { onUpdateStatus(EmployeeStatus.INACTIVE) },
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
                    ) {
                        Icon(Icons.Filled.PauseCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(strings.deactivate, style = MaterialTheme.typography.labelSmall)
                    }
                }

                if (employee.parsedStatus != EmployeeStatus.SUSPENDED) {
                    OutlinedButton(
                        onClick = { onUpdateStatus(EmployeeStatus.SUSPENDED) },
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
                    ) {
                        Icon(Icons.Filled.Block, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(strings.suspend, style = MaterialTheme.typography.labelSmall)
                    }
                }

                OutlinedButton(
                    onClick = onResetPasswordClick,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Icon(Icons.Filled.LockReset, contentDescription = strings.resetPassword, modifier = Modifier.size(16.dp))
                }
                OutlinedButton(
                    onClick = onEditClick,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Icon(Icons.Filled.Edit, contentDescription = "Edit", modifier = Modifier.size(16.dp))
                }
            }
        }
    }
}

@Composable
private fun CreateEmployeeDialog(
    strings: AppStrings,
    existing: List<Employee>,
    onDismiss: () -> Unit,
    onCreate: (name: String, mobile: String, pass: String, area: String, colorHex: String) -> Unit,
) {
    val nextNum = (existing.mapNotNull { it.employeeId.removePrefix("RP-").toIntOrNull() }.maxOrNull() ?: 1000) + 1
    val previewId = "RP-$nextNum"
    val usedColors = existing.map { it.routeColorHex.uppercase() }.toSet()
    val defaultColor = EmployeeRoutePalette.firstOrNull { it.uppercase() !in usedColors }
        ?: EmployeeRoutePalette[existing.size % EmployeeRoutePalette.size]

    var fullName by remember { mutableStateOf("") }
    var mobile by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var area by remember { mutableStateOf("") }
    var selectedColor by remember { mutableStateOf(defaultColor) }
    var validationError by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(strings.createEmployee, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(strings.employeeIdLabel, style = MaterialTheme.typography.bodyMedium)
                        Text(
                            text = previewId,
                            fontFamily = JetBrainsMonoFamily,
                            fontWeight = FontWeight.Bold,
                            color = CrimsonPrimary
                        )
                    }
                }
                OutlinedTextField(
                    value = fullName,
                    onValueChange = { fullName = it },
                    label = { Text(strings.employeeNameLabel) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("create_emp_name")
                )
                OutlinedTextField(
                    value = mobile,
                    onValueChange = { mobile = it.filter { ch -> ch.isDigit() }.take(15) },
                    label = { Text(strings.mobileNumberLabel) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("create_emp_mobile")
                )
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text(strings.passwordLabel) },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("create_emp_password")
                )
                OutlinedTextField(
                    value = area,
                    onValueChange = { area = it },
                    label = { Text(strings.workingAreaLabel) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("create_emp_area")
                )
                Text(strings.routeColorLabel, style = MaterialTheme.typography.labelLarge)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    EmployeeRoutePalette.forEach { hex ->
                        val color = parseColorSafe(hex)
                        val isSelected = selectedColor == hex
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .background(color)
                                .border(
                                    width = if (isSelected) 3.dp else 1.dp,
                                    color = if (isSelected) Color.Black else Color.White,
                                    shape = CircleShape
                                )
                                .clickable { selectedColor = hex }
                        )
                    }
                }
                if (validationError != null) {
                    Text(
                        text = validationError!!,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (fullName.trim().length < 2 || mobile.trim().length < 10 || password.trim().length < 4 || area.trim().length < 2) {
                        validationError = "Enter valid name, 10+ digit mobile, 4+ char password, and working area."
                    } else {
                        onCreate(fullName, mobile, password, area, selectedColor)
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = CrimsonPrimary),
                modifier = Modifier.testTag("confirm_create_employee")
            ) {
                Text(strings.saveAccount)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun ResetPasswordDialog(
    employee: Employee,
    strings: AppStrings,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    var newPassword by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("${strings.resetPassword}: ${employee.employeeId}") },
        text = {
            OutlinedTextField(
                value = newPassword,
                onValueChange = { newPassword = it },
                label = { Text(strings.passwordLabel) },
                visualTransformation = PasswordVisualTransformation(),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            Button(
                onClick = { if (newPassword.trim().length >= 4) onConfirm(newPassword) },
                colors = ButtonDefaults.buttonColors(containerColor = CrimsonPrimary)
            ) {
                Text(strings.resetPassword)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun EditEmployeeDialog(
    employee: Employee,
    strings: AppStrings,
    onDismiss: () -> Unit,
    onConfirm: (String, String, String) -> Unit,
) {
    var name by remember { mutableStateOf(employee.fullName) }
    var mobile by remember { mutableStateOf(employee.mobileNumber) }
    var area by remember { mutableStateOf(employee.workingArea) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("${employee.employeeId} • Edit") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text(strings.employeeNameLabel) })
                OutlinedTextField(value = mobile, onValueChange = { mobile = it }, label = { Text(strings.mobileNumberLabel) })
                OutlinedTextField(value = area, onValueChange = { area = it }, label = { Text(strings.workingAreaLabel) })
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(name, mobile, area) },
                colors = ButtonDefaults.buttonColors(containerColor = CrimsonPrimary)
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
