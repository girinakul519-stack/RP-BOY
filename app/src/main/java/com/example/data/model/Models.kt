package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class EmployeeStatus {
    PENDING_ACTIVATION,
    ACTIVE,
    INACTIVE,
    SUSPENDED;

    companion object {
        fun fromString(raw: String?): EmployeeStatus =
            entries.firstOrNull { it.name == raw } ?: PENDING_ACTIVATION
    }
}

enum class AttendanceStatus {
    ON_DUTY,
    COMPLETED;

    companion object {
        fun fromString(raw: String?): AttendanceStatus =
            entries.firstOrNull { it.name == raw } ?: ON_DUTY
    }
}

enum class NotificationType {
    NEW_ACCOUNT_ACTIVATION,
    DUTY_START,
    DUTY_END,
    LONG_STAY_ALERT,
    GPS_UNAVAILABLE,
    EMPLOYEE_ANNOUNCEMENT;

    companion object {
        fun fromString(raw: String?): NotificationType =
            entries.firstOrNull { it.name == raw } ?: EMPLOYEE_ANNOUNCEMENT
    }
}

@Keep
@IgnoreExtraProperties
data class Employee(
    @DocumentId val id: String = "",
    val adminUid: String = "",
    val employeeId: String = "",
    val fullName: String = "",
    val mobileNumber: String = "",
    val workingArea: String = "",
    val routeColorHex: String = "#D91E2A",
    val passwordHash: String = "",
    val passwordSalt: String = "",
    val status: String = EmployeeStatus.PENDING_ACTIVATION.name,
    val onDuty: Boolean = false,
    val profileSelfieBase64: String? = null,
    val lastLat: Double? = null,
    val lastLng: Double? = null,
    val lastAccuracyMeters: Double? = null,
    val lastAddress: String? = null,
    @ServerTimestamp val lastLocationUpdatedAt: Timestamp? = null,
    @ServerTimestamp val activatedAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val parsedStatus: EmployeeStatus
        get() = EmployeeStatus.fromString(status)
}

@Keep
@IgnoreExtraProperties
data class AttendanceRecord(
    @DocumentId val id: String = "",
    val adminUid: String = "",
    val employeeDocId: String = "",
    val employeeId: String = "",
    val employeeName: String = "",
    val dateKey: String = "",
    val status: String = AttendanceStatus.ON_DUTY.name,
    @ServerTimestamp val startTime: Timestamp? = null,
    @ServerTimestamp val endTime: Timestamp? = null,
    val startLat: Double = 0.0,
    val startLng: Double = 0.0,
    val startAddress: String = "",
    val startSelfieBase64: String = "",
    val endLat: Double? = null,
    val endLng: Double? = null,
    val endAddress: String? = null,
    val endSelfieBase64: String? = null,
    val totalWorkingMinutes: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val parsedStatus: AttendanceStatus
        get() = AttendanceStatus.fromString(status)
}

@Keep
@IgnoreExtraProperties
data class RoutePoint(
    @DocumentId val id: String = "",
    val adminUid: String = "",
    val employeeDocId: String = "",
    val employeeId: String = "",
    val employeeName: String = "",
    val routeColorHex: String = "#D91E2A",
    val dateKey: String = "",
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
    val accuracyMeters: Double = 0.0,
    val address: String? = null,
    @ServerTimestamp val recordedAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class LongStayAlert(
    @DocumentId val id: String = "",
    val adminUid: String = "",
    val employeeDocId: String = "",
    val employeeId: String = "",
    val employeeName: String = "",
    val dateKey: String = "",
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
    val address: String = "",
    val stayDurationMinutes: Long = 5L,
    val acknowledged: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class AdminNotification(
    @DocumentId val id: String = "",
    val adminUid: String = "",
    val type: String = NotificationType.EMPLOYEE_ANNOUNCEMENT.name,
    val title: String = "",
    val message: String = "",
    val employeeId: String? = null,
    val employeeName: String? = null,
    val address: String? = null,
    val stayDurationMinutes: Long? = null,
    val read: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
) {
    val parsedType: NotificationType
        get() = NotificationType.fromString(type)
}

@Keep
@IgnoreExtraProperties
data class OfficeSettings(
    @DocumentId val id: String = "long_stay",
    val adminUid: String = "",
    val stayThresholdMinutes: Long = 5L,
    val radiusMeters: Double = 100.0,
    val audibleAlarmEnabled: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)
