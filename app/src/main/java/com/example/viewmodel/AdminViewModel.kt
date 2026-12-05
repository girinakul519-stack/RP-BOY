package com.example.viewmodel

import android.content.Context
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.AdminNotification
import com.example.data.model.AttendanceRecord
import com.example.data.model.Employee
import com.example.data.model.EmployeeStatus
import com.example.data.model.LongStayAlert
import com.example.data.model.OfficeSettings
import com.example.data.model.RoutePoint
import com.example.data.preferences.LanguagePreferences
import com.example.data.repository.OfficeRepository
import com.example.ui.localization.AppLanguage
import com.example.util.AlarmAndNotificationHelper
import com.example.util.LocationUtils
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

data class StopAnchor(
    val lat: Double,
    val lng: Double,
    val sinceMillis: Long,
    val alertSentForCurrentStop: Boolean = false,
)

data class ActiveAlarmUi(
    val employeeId: String,
    val employeeName: String,
    val address: String,
    val stayMinutes: Long,
)

class AdminViewModel(
    private val repository: OfficeRepository,
    private val languagePreferences: LanguagePreferences,
    val currentUserId: String,
) : ViewModel() {

    private val stopAnchors = mutableMapOf<String, StopAnchor>()
    private val seenNotificationIds = mutableSetOf<String>()
    private var initialNotificationsLoaded = false

    val language: StateFlow<AppLanguage> = languagePreferences.languageFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), AppLanguage.EN)

    val employeesState: StateFlow<UiState<List<Employee>>> =
        repository.observeEmployees(currentUserId).toUiState("employees")

    val attendanceState: StateFlow<UiState<List<AttendanceRecord>>> =
        repository.observeAttendance(currentUserId).toUiState("attendance")

    val routePointsState: StateFlow<UiState<List<RoutePoint>>> =
        repository.observeRoutePoints(currentUserId).toUiState("route points")

    val longStayAlertsState: StateFlow<UiState<List<LongStayAlert>>> =
        repository.observeLongStayAlerts(currentUserId).toUiState("long stay alerts")

    val notificationsState: StateFlow<UiState<List<AdminNotification>>> =
        repository.observeNotifications(currentUserId).toUiState("notifications")

    val settingsState: StateFlow<OfficeSettings> =
        repository.observeOfficeSettings(currentUserId)
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                Log.w(TAG, "Error observing office settings", firestoreError ?: error)
                emit(OfficeSettings(adminUid = currentUserId))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = OfficeSettings(adminUid = currentUserId)
            )

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _bannerMessage = MutableStateFlow<String?>(null)
    val bannerMessage: StateFlow<String?> = _bannerMessage.asStateFlow()

    private val _activeAlarm = MutableStateFlow<ActiveAlarmUi?>(null)
    val activeAlarm: StateFlow<ActiveAlarmUi?> = _activeAlarm.asStateFlow()

    private fun <T> Flow<List<T>>.toUiState(label: String): StateFlow<UiState<List<T>>> =
        this.map<List<T>, UiState<List<T>>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing $label", rootError)
                emit(UiState.Error(rootError.message ?: "Failed to load $label"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = UiState.Loading
            )

    fun toggleLanguage() {
        viewModelScope.launch {
            val next = if (language.value == AppLanguage.EN) AppLanguage.BN else AppLanguage.EN
            languagePreferences.setLanguage(next)
        }
    }

    fun clearBanner() {
        _bannerMessage.value = null
    }

    fun syncNotificationsToSystem(context: Context, list: List<AdminNotification>) {
        if (!initialNotificationsLoaded) {
            list.forEach { seenNotificationIds.add(it.id) }
            initialNotificationsLoaded = true
            return
        }
        list.filter { !it.read && it.id !in seenNotificationIds }.forEach { notif ->
            seenNotificationIds.add(notif.id)
            AlarmAndNotificationHelper.showSystemNotification(
                context = context,
                notificationId = notif.id.hashCode(),
                title = notif.title,
                body = notif.message
            )
        }
    }

    fun createEmployee(
        existing: List<Employee>,
        fullName: String,
        mobileNumber: String,
        password: String,
        workingArea: String,
        routeColorHex: String?,
        onSuccess: (String) -> Unit,
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.createEmployee(
                adminUid = currentUserId,
                existingEmployees = existing,
                fullName = fullName,
                mobileNumber = mobileNumber,
                password = password,
                workingArea = workingArea,
                routeColorHex = routeColorHex,
            )
            _isBusy.value = false
            res.onSuccess { generatedId ->
                _bannerMessage.value = "Created $generatedId. Ready for live selfie activation."
                onSuccess(generatedId)
            }.onFailure { err ->
                _bannerMessage.value = err.message ?: "Failed to create employee"
            }
        }
    }

    fun updateEmployeeStatus(employeeDocId: String, status: EmployeeStatus) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.updateEmployeeStatus(currentUserId, employeeDocId, status)
            _isBusy.value = false
            res.onSuccess {
                _bannerMessage.value = "Status updated to ${status.name}"
            }.onFailure { err ->
                _bannerMessage.value = err.message ?: "Failed to update status"
            }
        }
    }

    fun resetEmployeePassword(employeeDocId: String, newPassword: String, onDone: () -> Unit) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.resetEmployeePassword(currentUserId, employeeDocId, newPassword)
            _isBusy.value = false
            res.onSuccess {
                _bannerMessage.value = "Password updated successfully."
                onDone()
            }.onFailure { err ->
                _bannerMessage.value = err.message ?: "Failed to reset password"
            }
        }
    }

    fun updateEmployeeDetails(
        employeeDocId: String,
        fullName: String,
        mobileNumber: String,
        workingArea: String,
        onDone: () -> Unit,
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.updateEmployeeDetails(
                currentUserId, employeeDocId, fullName, mobileNumber, workingArea
            )
            _isBusy.value = false
            res.onSuccess {
                _bannerMessage.value = "Employee details saved."
                onDone()
            }.onFailure { err ->
                _bannerMessage.value = err.message ?: "Failed to update details"
            }
        }
    }

    fun activateEmployeeWithLiveSelfie(
        employee: Employee,
        passwordInput: String,
        fullName: String,
        mobileNumber: String,
        workingArea: String,
        selfieBase64: String,
        onSuccess: () -> Unit,
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.activateEmployeeWithLiveSelfie(
                adminUid = currentUserId,
                employee = employee,
                passwordInput = passwordInput,
                fullName = fullName,
                mobileNumber = mobileNumber,
                workingArea = workingArea,
                selfieBase64 = selfieBase64,
            )
            _isBusy.value = false
            res.onSuccess {
                _bannerMessage.value = "${employee.employeeId} activated automatically! Admin notified."
                onSuccess()
            }.onFailure { err ->
                _bannerMessage.value = err.message ?: "Activation failed"
            }
        }
    }

    fun startDuty(
        context: Context,
        employee: Employee,
        selfieBase64: String,
        lat: Double,
        lng: Double,
        accuracyMeters: Double,
        onSuccess: () -> Unit,
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val address = LocationUtils.resolveAddress(context, lat, lng)
            val res = repository.startDuty(
                adminUid = currentUserId,
                employee = employee,
                selfieBase64 = selfieBase64,
                lat = lat,
                lng = lng,
                accuracyMeters = accuracyMeters,
                address = address,
            )
            _isBusy.value = false
            res.onSuccess {
                stopAnchors[employee.id] = StopAnchor(
                    lat = lat,
                    lng = lng,
                    sinceMillis = System.currentTimeMillis(),
                    alertSentForCurrentStop = false
                )
                _bannerMessage.value = "Duty started for ${employee.employeeId}. Live GPS active."
                onSuccess()
            }.onFailure { err ->
                _bannerMessage.value = err.message ?: "Failed to start duty"
            }
        }
    }

    fun endDuty(
        context: Context,
        employee: Employee,
        openAttendance: AttendanceRecord,
        selfieBase64: String,
        lat: Double,
        lng: Double,
        onSuccess: () -> Unit,
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val address = LocationUtils.resolveAddress(context, lat, lng)
            val res = repository.endDuty(
                adminUid = currentUserId,
                employee = employee,
                openAttendance = openAttendance,
                selfieBase64 = selfieBase64,
                lat = lat,
                lng = lng,
                address = address,
            )
            _isBusy.value = false
            res.onSuccess {
                stopAnchors.remove(employee.id)
                AlarmAndNotificationHelper.stopAudibleAlarm()
                _activeAlarm.value = null
                _bannerMessage.value = "Duty ended for ${employee.employeeId}. GPS tracking stopped."
                onSuccess()
            }.onFailure { err ->
                _bannerMessage.value = err.message ?: "Failed to end duty"
            }
        }
    }

    fun processActiveDutyGpsFix(
        context: Context,
        employee: Employee,
        lat: Double,
        lng: Double,
        accuracyMeters: Double,
        simulatedElapsedMinutesOverride: Long? = null,
    ) {
        if (!employee.onDuty) return
        viewModelScope.launch {
            val address = LocationUtils.resolveAddress(context, lat, lng)
            repository.recordLiveGpsPoint(
                adminUid = currentUserId,
                employee = employee,
                lat = lat,
                lng = lng,
                accuracyMeters = accuracyMeters,
                address = address,
            )

            val settings = settingsState.value
            val now = System.currentTimeMillis()
            val anchor = stopAnchors[employee.id]
            if (anchor == null) {
                stopAnchors[employee.id] = StopAnchor(lat, lng, now, false)
                return@launch
            }
            val dist = LocationUtils.distanceMeters(anchor.lat, anchor.lng, lat, lng)
            if (dist > settings.radiusMeters) {
                stopAnchors[employee.id] = StopAnchor(lat, lng, now, false)
            } else {
                val stayMinutes = simulatedElapsedMinutesOverride ?: ((now - anchor.sinceMillis) / 60_000L)
                if (stayMinutes >= settings.stayThresholdMinutes && !anchor.alertSentForCurrentStop) {
                    stopAnchors[employee.id] = anchor.copy(alertSentForCurrentStop = true)
                    repository.triggerLongStayAlert(
                        adminUid = currentUserId,
                        employee = employee,
                        lat = lat,
                        lng = lng,
                        address = address,
                        stayMinutes = stayMinutes.coerceAtLeast(settings.stayThresholdMinutes),
                    )
                    if (settings.audibleAlarmEnabled) {
                        AlarmAndNotificationHelper.startAudibleAlarm(context)
                    }
                    _activeAlarm.value = ActiveAlarmUi(
                        employeeId = employee.employeeId,
                        employeeName = employee.fullName,
                        address = address,
                        stayMinutes = stayMinutes.coerceAtLeast(settings.stayThresholdMinutes),
                    )
                }
            }
        }
    }

    fun dismissAudibleAlarm() {
        AlarmAndNotificationHelper.stopAudibleAlarm()
        _activeAlarm.value = null
    }

    fun reportGpsUnavailable(employee: Employee) {
        viewModelScope.launch {
            repository.reportGpsUnavailable(currentUserId, employee)
            _bannerMessage.value = "GPS unavailable alert sent for ${employee.employeeId}"
        }
    }

    fun sendAnnouncement(title: String, message: String, onDone: () -> Unit) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.sendAnnouncement(currentUserId, title, message)
            _isBusy.value = false
            res.onSuccess {
                _bannerMessage.value = "Announcement broadcasted to all RP Boys."
                onDone()
            }.onFailure { err ->
                _bannerMessage.value = err.message ?: "Failed to send announcement"
            }
        }
    }

    fun markNotificationRead(notificationId: String) {
        viewModelScope.launch {
            repository.markNotificationRead(currentUserId, notificationId)
        }
    }

    fun markAllNotificationsRead(notifications: List<AdminNotification>) {
        viewModelScope.launch {
            val unread = notifications.filter { !it.read }.map { it.id }
            repository.markAllNotificationsRead(currentUserId, unread)
        }
    }

    fun acknowledgeLongStayAlert(alertId: String) {
        viewModelScope.launch {
            repository.acknowledgeLongStayAlert(currentUserId, alertId)
        }
    }

    fun saveLongStaySettings(
        stayMinutes: Long,
        radiusMeters: Double,
        audibleAlarmEnabled: Boolean,
        alreadyExists: Boolean,
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.saveOfficeSettings(
                adminUid = currentUserId,
                stayThresholdMinutes = stayMinutes,
                radiusMeters = radiusMeters,
                audibleAlarmEnabled = audibleAlarmEnabled,
                alreadyExists = alreadyExists,
            )
            _isBusy.value = false
            res.onSuccess {
                _bannerMessage.value = "Long Stay configuration saved."
            }.onFailure { err ->
                _bannerMessage.value = err.message ?: "Failed to save settings"
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        AlarmAndNotificationHelper.stopAudibleAlarm()
    }

    private companion object {
        const val TAG = "AdminViewModel"
    }
}
