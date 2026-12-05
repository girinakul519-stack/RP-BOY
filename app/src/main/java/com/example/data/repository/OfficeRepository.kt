package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.data.model.AdminNotification
import com.example.data.model.AttendanceRecord
import com.example.data.model.AttendanceStatus
import com.example.data.model.Employee
import com.example.data.model.EmployeeStatus
import com.example.data.model.LongStayAlert
import com.example.data.model.NotificationType
import com.example.data.model.OfficeSettings
import com.example.data.model.RoutePoint
import com.example.ui.theme.EmployeeRoutePalette
import com.example.util.LocationUtils
import com.example.util.SecurityUtils
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class OfficeRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        val uid = auth.currentUser?.uid
        check(!uid.isNullOrBlank()) { "User must be signed in with Google before accessing Firestore." }
        return uid
    }

    private fun officeRef(adminUid: String) = db.collection("offices").document(adminUid)

    private fun <T> observeSubcollection(
        adminUid: String,
        collectionName: String,
        queryBuilder: (Query) -> Query = { it },
        mapper: (List<DocumentSnapshot>) -> List<T>,
    ): Flow<List<T>> = flow {
        val signedUid = requireUserId()
        check(adminUid.isNotBlank()) { "adminUid must not be blank" }
        val path = "offices/$adminUid/$collectionName"
        val query = queryBuilder(officeRef(adminUid).collection(collectionName))
        emitAll(
            query.snapshots()
                .map { snapshot -> mapper(snapshot.documents) }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == signedUid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeEmployees(adminUid: String): Flow<List<Employee>> =
        observeSubcollection(adminUid, "employees") { docs ->
            docs.mapNotNull {
                it.toObject(Employee::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }.sortedBy { it.employeeId }
        }

    fun observeAttendance(adminUid: String): Flow<List<AttendanceRecord>> =
        observeSubcollection(
            adminUid,
            "attendance",
            queryBuilder = { it.orderBy("createdAt", Query.Direction.DESCENDING).limit(200) }
        ) { docs ->
            docs.mapNotNull {
                it.toObject(AttendanceRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }
        }

    fun observeRoutePoints(adminUid: String): Flow<List<RoutePoint>> =
        observeSubcollection(
            adminUid,
            "route_points",
            queryBuilder = { it.orderBy("recordedAt", Query.Direction.ASCENDING).limit(1000) }
        ) { docs ->
            docs.mapNotNull {
                it.toObject(RoutePoint::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }
        }

    fun observeLongStayAlerts(adminUid: String): Flow<List<LongStayAlert>> =
        observeSubcollection(
            adminUid,
            "long_stay_alerts",
            queryBuilder = { it.orderBy("createdAt", Query.Direction.DESCENDING).limit(150) }
        ) { docs ->
            docs.mapNotNull {
                it.toObject(LongStayAlert::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }
        }

    fun observeNotifications(adminUid: String): Flow<List<AdminNotification>> =
        observeSubcollection(
            adminUid,
            "notifications",
            queryBuilder = { it.orderBy("createdAt", Query.Direction.DESCENDING).limit(150) }
        ) { docs ->
            docs.mapNotNull {
                it.toObject(AdminNotification::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }
        }

    fun observeOfficeSettings(adminUid: String): Flow<OfficeSettings> = flow {
        val signedUid = requireUserId()
        val docRef = officeRef(adminUid).collection("settings").document("long_stay")
        emitAll(
            docRef.snapshots()
                .map { snapshot ->
                    snapshot.toObject(
                        OfficeSettings::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ) ?: OfficeSettings(adminUid = adminUid)
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == signedUid) {
                        handleFirestoreError(exceptionToLog, OperationType.GET, docRef.path)
                    }
                    throw error
                }
        )
    }

    suspend fun createEmployee(
        adminUid: String,
        existingEmployees: List<Employee>,
        fullName: String,
        mobileNumber: String,
        password: String,
        workingArea: String,
        routeColorHex: String?,
    ): Result<String> {
        val cleanName = fullName.trim()
        val cleanMobile = mobileNumber.trim()
        val cleanArea = workingArea.trim()
        if (cleanName.length !in 2..80) {
            return Result.failure(IllegalArgumentException("Name must be 2 to 80 characters."))
        }
        if (cleanMobile.length !in 10..15) {
            return Result.failure(IllegalArgumentException("Mobile number must be 10 to 15 digits."))
        }
        if (password.trim().length < 4) {
            return Result.failure(IllegalArgumentException("Password must be at least 4 characters."))
        }
        if (cleanArea.length !in 2..120) {
            return Result.failure(IllegalArgumentException("Working area must be 2 to 120 characters."))
        }

        val maxNum = existingEmployees.mapNotNull { emp ->
            emp.employeeId.removePrefix("RP-").toIntOrNull()
        }.maxOrNull() ?: 1000
        val generatedId = "RP-${maxNum + 1}"

        val usedColors = existingEmployees.map { it.routeColorHex.uppercase() }.toSet()
        val chosenColor = routeColorHex?.takeIf { it.startsWith("#") }
            ?: EmployeeRoutePalette.firstOrNull { it.uppercase() !in usedColors }
            ?: EmployeeRoutePalette[existingEmployees.size % EmployeeRoutePalette.size]

        val salt = SecurityUtils.generateSalt()
        val hash = SecurityUtils.hashPassword(password.trim(), salt)

        val docRef = officeRef(adminUid).collection("employees").document()
        return try {
            val uid = requireUserId()
            check(uid == adminUid) { "Admin session mismatch." }
            val payload = mapOf(
                "adminUid" to adminUid,
                "employeeId" to generatedId,
                "fullName" to cleanName,
                "mobileNumber" to cleanMobile,
                "workingArea" to cleanArea,
                "routeColorHex" to chosenColor,
                "passwordHash" to hash,
                "passwordSalt" to salt,
                "status" to EmployeeStatus.PENDING_ACTIVATION.name,
                "onDuty" to false,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            docRef.set(payload).await()
            Result.success(generatedId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun updateEmployeeStatus(
        adminUid: String,
        employeeDocId: String,
        newStatus: EmployeeStatus,
    ): Result<Unit> {
        val docRef = officeRef(adminUid).collection("employees").document(employeeDocId)
        return try {
            requireUserId()
            val updates = mutableMapOf<String, Any>(
                "status" to newStatus.name,
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            if (newStatus != EmployeeStatus.ACTIVE) {
                updates["onDuty"] = false
            }
            docRef.update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun resetEmployeePassword(
        adminUid: String,
        employeeDocId: String,
        newPassword: String,
    ): Result<Unit> {
        if (newPassword.trim().length < 4) {
            return Result.failure(IllegalArgumentException("Password must be at least 4 characters."))
        }
        val salt = SecurityUtils.generateSalt()
        val hash = SecurityUtils.hashPassword(newPassword.trim(), salt)
        val docRef = officeRef(adminUid).collection("employees").document(employeeDocId)
        return try {
            requireUserId()
            docRef.update(
                mapOf(
                    "passwordHash" to hash,
                    "passwordSalt" to salt,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun updateEmployeeDetails(
        adminUid: String,
        employeeDocId: String,
        fullName: String,
        mobileNumber: String,
        workingArea: String,
    ): Result<Unit> {
        val cleanName = fullName.trim()
        val cleanMobile = mobileNumber.trim()
        val cleanArea = workingArea.trim()
        if (cleanName.length !in 2..80 || cleanMobile.length !in 10..15 || cleanArea.length !in 2..120) {
            return Result.failure(IllegalArgumentException("Please enter valid name, mobile, and working area."))
        }
        val docRef = officeRef(adminUid).collection("employees").document(employeeDocId)
        return try {
            requireUserId()
            docRef.update(
                mapOf(
                    "fullName" to cleanName,
                    "mobileNumber" to cleanMobile,
                    "workingArea" to cleanArea,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun activateEmployeeWithLiveSelfie(
        adminUid: String,
        employee: Employee,
        passwordInput: String,
        fullName: String,
        mobileNumber: String,
        workingArea: String,
        selfieBase64: String,
    ): Result<Unit> {
        val cleanName = fullName.trim()
        val cleanMobile = mobileNumber.trim()
        val cleanArea = workingArea.trim()
        if (!SecurityUtils.verifyPassword(passwordInput.trim(), employee.passwordSalt, employee.passwordHash)) {
            return Result.failure(IllegalArgumentException("Incorrect password for ${employee.employeeId}."))
        }
        if (cleanName.length !in 2..80) {
            return Result.failure(IllegalArgumentException("Name must be 2 to 80 characters."))
        }
        if (cleanMobile.length !in 10..15) {
            return Result.failure(IllegalArgumentException("Valid mobile number is required."))
        }
        if (cleanArea.length !in 2..120) {
            return Result.failure(IllegalArgumentException("Working area is required."))
        }
        if (selfieBase64.isBlank() || selfieBase64.length > 150000) {
            return Result.failure(IllegalArgumentException("Fresh live selfie capture is required."))
        }
        if (employee.parsedStatus == EmployeeStatus.SUSPENDED) {
            return Result.failure(IllegalStateException("Account is suspended. Contact Admin."))
        }

        val empRef = officeRef(adminUid).collection("employees").document(employee.id)
        val notifRef = officeRef(adminUid).collection("notifications").document()
        return try {
            requireUserId()
            val batch = db.batch()
            batch.update(
                empRef,
                mapOf(
                    "fullName" to cleanName,
                    "mobileNumber" to cleanMobile,
                    "workingArea" to cleanArea,
                    "profileSelfieBase64" to selfieBase64,
                    "status" to EmployeeStatus.ACTIVE.name,
                    "activatedAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
            batch.set(
                notifRef,
                mapOf(
                    "adminUid" to adminUid,
                    "type" to NotificationType.NEW_ACCOUNT_ACTIVATION.name,
                    "title" to "Account Activated: ${employee.employeeId}",
                    "message" to "$cleanName (${employee.employeeId}) completed live selfie verification and auto-activated in $cleanArea.",
                    "employeeId" to employee.employeeId,
                    "employeeName" to cleanName,
                    "address" to cleanArea,
                    "read" to false,
                    "createdAt" to FieldValue.serverTimestamp(),
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, empRef.path)
            Result.failure(e)
        }
    }

    suspend fun startDuty(
        adminUid: String,
        employee: Employee,
        selfieBase64: String,
        lat: Double,
        lng: Double,
        accuracyMeters: Double,
        address: String,
    ): Result<String> {
        if (employee.parsedStatus != EmployeeStatus.ACTIVE) {
            return Result.failure(IllegalStateException("Employee must be ACTIVE before starting duty."))
        }
        if (selfieBase64.isBlank()) {
            return Result.failure(IllegalArgumentException("Live duty start selfie is required."))
        }
        val dateKey = LocationUtils.todayDateKey()
        val safeAddress = address.ifBlank { "$lat, $lng" }.take(200)
        val attRef = officeRef(adminUid).collection("attendance").document()
        val empRef = officeRef(adminUid).collection("employees").document(employee.id)
        val pointRef = officeRef(adminUid).collection("route_points").document()
        val notifRef = officeRef(adminUid).collection("notifications").document()
        return try {
            requireUserId()
            val batch = db.batch()
            batch.set(
                attRef,
                mapOf(
                    "adminUid" to adminUid,
                    "employeeDocId" to employee.id,
                    "employeeId" to employee.employeeId,
                    "employeeName" to employee.fullName,
                    "dateKey" to dateKey,
                    "status" to AttendanceStatus.ON_DUTY.name,
                    "startTime" to FieldValue.serverTimestamp(),
                    "startLat" to lat,
                    "startLng" to lng,
                    "startAddress" to safeAddress,
                    "startSelfieBase64" to selfieBase64,
                    "totalWorkingMinutes" to 0L,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
            batch.update(
                empRef,
                mapOf(
                    "onDuty" to true,
                    "lastLat" to lat,
                    "lastLng" to lng,
                    "lastAccuracyMeters" to accuracyMeters,
                    "lastAddress" to safeAddress,
                    "lastLocationUpdatedAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
            batch.set(
                pointRef,
                mapOf(
                    "adminUid" to adminUid,
                    "employeeDocId" to employee.id,
                    "employeeId" to employee.employeeId,
                    "employeeName" to employee.fullName,
                    "routeColorHex" to employee.routeColorHex,
                    "dateKey" to dateKey,
                    "latitude" to lat,
                    "longitude" to lng,
                    "accuracyMeters" to accuracyMeters,
                    "address" to safeAddress,
                    "recordedAt" to FieldValue.serverTimestamp(),
                    "createdAt" to FieldValue.serverTimestamp(),
                )
            )
            batch.set(
                notifRef,
                mapOf(
                    "adminUid" to adminUid,
                    "type" to NotificationType.DUTY_START.name,
                    "title" to "Duty Started: ${employee.employeeId}",
                    "message" to "${employee.fullName} started duty at $safeAddress.",
                    "employeeId" to employee.employeeId,
                    "employeeName" to employee.fullName,
                    "address" to safeAddress,
                    "read" to false,
                    "createdAt" to FieldValue.serverTimestamp(),
                )
            )
            batch.commit().await()
            Result.success(attRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, attRef.path)
            Result.failure(e)
        }
    }

    suspend fun endDuty(
        adminUid: String,
        employee: Employee,
        openAttendance: AttendanceRecord,
        selfieBase64: String,
        lat: Double,
        lng: Double,
        address: String,
    ): Result<Unit> {
        if (selfieBase64.isBlank()) {
            return Result.failure(IllegalArgumentException("Live duty end selfie is required."))
        }
        val startMillis = openAttendance.startTime?.toDate()?.time ?: System.currentTimeMillis()
        val workedMinutes = ((System.currentTimeMillis() - startMillis) / 60_000L).coerceIn(1L, 1440L)
        val safeAddress = address.ifBlank { "$lat, $lng" }.take(200)

        val attRef = officeRef(adminUid).collection("attendance").document(openAttendance.id)
        val empRef = officeRef(adminUid).collection("employees").document(employee.id)
        val notifRef = officeRef(adminUid).collection("notifications").document()
        return try {
            requireUserId()
            val batch = db.batch()
            batch.update(
                attRef,
                mapOf(
                    "status" to AttendanceStatus.COMPLETED.name,
                    "endTime" to FieldValue.serverTimestamp(),
                    "endLat" to lat,
                    "endLng" to lng,
                    "endAddress" to safeAddress,
                    "endSelfieBase64" to selfieBase64,
                    "totalWorkingMinutes" to workedMinutes,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
            batch.update(
                empRef,
                mapOf(
                    "onDuty" to false,
                    "lastLat" to lat,
                    "lastLng" to lng,
                    "lastAddress" to safeAddress,
                    "lastLocationUpdatedAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
            batch.set(
                notifRef,
                mapOf(
                    "adminUid" to adminUid,
                    "type" to NotificationType.DUTY_END.name,
                    "title" to "Duty Ended: ${employee.employeeId}",
                    "message" to "${employee.fullName} completed duty (${LocationUtils.formatDurationMinutes(workedMinutes)}) at $safeAddress.",
                    "employeeId" to employee.employeeId,
                    "employeeName" to employee.fullName,
                    "address" to safeAddress,
                    "read" to false,
                    "createdAt" to FieldValue.serverTimestamp(),
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, attRef.path)
            Result.failure(e)
        }
    }

    suspend fun recordLiveGpsPoint(
        adminUid: String,
        employee: Employee,
        lat: Double,
        lng: Double,
        accuracyMeters: Double,
        address: String,
    ): Result<Unit> {
        if (!employee.onDuty) {
            return Result.success(Unit) // Track only during active duty
        }
        val dateKey = LocationUtils.todayDateKey()
        val safeAddress = address.ifBlank { "$lat, $lng" }.take(200)
        val empRef = officeRef(adminUid).collection("employees").document(employee.id)
        val pointRef = officeRef(adminUid).collection("route_points").document()
        return try {
            requireUserId()
            val batch = db.batch()
            batch.update(
                empRef,
                mapOf(
                    "lastLat" to lat,
                    "lastLng" to lng,
                    "lastAccuracyMeters" to accuracyMeters,
                    "lastAddress" to safeAddress,
                    "lastLocationUpdatedAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
            batch.set(
                pointRef,
                mapOf(
                    "adminUid" to adminUid,
                    "employeeDocId" to employee.id,
                    "employeeId" to employee.employeeId,
                    "employeeName" to employee.fullName,
                    "routeColorHex" to employee.routeColorHex,
                    "dateKey" to dateKey,
                    "latitude" to lat,
                    "longitude" to lng,
                    "accuracyMeters" to accuracyMeters,
                    "address" to safeAddress,
                    "recordedAt" to FieldValue.serverTimestamp(),
                    "createdAt" to FieldValue.serverTimestamp(),
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, pointRef.path)
            Result.failure(e)
        }
    }

    suspend fun triggerLongStayAlert(
        adminUid: String,
        employee: Employee,
        lat: Double,
        lng: Double,
        address: String,
        stayMinutes: Long,
    ): Result<String> {
        val safeAddress = address.ifBlank { "$lat, $lng" }.take(200)
        val clampedMinutes = stayMinutes.coerceIn(1L, 1440L)
        val dateKey = LocationUtils.todayDateKey()
        val alertRef = officeRef(adminUid).collection("long_stay_alerts").document()
        val notifRef = officeRef(adminUid).collection("notifications").document()
        return try {
            requireUserId()
            val batch = db.batch()
            batch.set(
                alertRef,
                mapOf(
                    "adminUid" to adminUid,
                    "employeeDocId" to employee.id,
                    "employeeId" to employee.employeeId,
                    "employeeName" to employee.fullName,
                    "dateKey" to dateKey,
                    "latitude" to lat,
                    "longitude" to lng,
                    "address" to safeAddress,
                    "stayDurationMinutes" to clampedMinutes,
                    "acknowledged" to false,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
            batch.set(
                notifRef,
                mapOf(
                    "adminUid" to adminUid,
                    "type" to NotificationType.LONG_STAY_ALERT.name,
                    "title" to "Long Stay: ${employee.employeeId} • ${employee.fullName}",
                    "message" to "Stayed ${clampedMinutes}m at $safeAddress",
                    "employeeId" to employee.employeeId,
                    "employeeName" to employee.fullName,
                    "address" to safeAddress,
                    "stayDurationMinutes" to clampedMinutes,
                    "read" to false,
                    "createdAt" to FieldValue.serverTimestamp(),
                )
            )
            batch.commit().await()
            Result.success(alertRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, alertRef.path)
            Result.failure(e)
        }
    }

    suspend fun acknowledgeLongStayAlert(adminUid: String, alertId: String): Result<Unit> {
        val docRef = officeRef(adminUid).collection("long_stay_alerts").document(alertId)
        return try {
            requireUserId()
            docRef.update(
                mapOf(
                    "acknowledged" to true,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun reportGpsUnavailable(adminUid: String, employee: Employee): Result<Unit> {
        val notifRef = officeRef(adminUid).collection("notifications").document()
        return try {
            requireUserId()
            notifRef.set(
                mapOf(
                    "adminUid" to adminUid,
                    "type" to NotificationType.GPS_UNAVAILABLE.name,
                    "title" to "GPS Unavailable: ${employee.employeeId}",
                    "message" to "GPS signal or location permission unavailable for ${employee.fullName} during duty.",
                    "employeeId" to employee.employeeId,
                    "employeeName" to employee.fullName,
                    "read" to false,
                    "createdAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, notifRef.path)
            Result.failure(e)
        }
    }

    suspend fun sendAnnouncement(adminUid: String, title: String, message: String): Result<Unit> {
        val cleanTitle = title.trim()
        val cleanMsg = message.trim()
        if (cleanTitle.isEmpty() || cleanMsg.isEmpty()) {
            return Result.failure(IllegalArgumentException("Title and message are required."))
        }
        val notifRef = officeRef(adminUid).collection("notifications").document()
        return try {
            requireUserId()
            notifRef.set(
                mapOf(
                    "adminUid" to adminUid,
                    "type" to NotificationType.EMPLOYEE_ANNOUNCEMENT.name,
                    "title" to cleanTitle.take(120),
                    "message" to cleanMsg.take(500),
                    "read" to false,
                    "createdAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, notifRef.path)
            Result.failure(e)
        }
    }

    suspend fun markNotificationRead(adminUid: String, notificationId: String): Result<Unit> {
        val docRef = officeRef(adminUid).collection("notifications").document(notificationId)
        return try {
            requireUserId()
            docRef.update(mapOf("read" to true)).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun markAllNotificationsRead(adminUid: String, unreadIds: List<String>): Result<Unit> {
        if (unreadIds.isEmpty()) return Result.success(Unit)
        return try {
            requireUserId()
            val batch = db.batch()
            unreadIds.take(400).forEach { id ->
                batch.update(officeRef(adminUid).collection("notifications").document(id), mapOf("read" to true))
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "offices/$adminUid/notifications")
            Result.failure(e)
        }
    }

    suspend fun saveOfficeSettings(
        adminUid: String,
        stayThresholdMinutes: Long,
        radiusMeters: Double,
        audibleAlarmEnabled: Boolean,
        alreadyExists: Boolean,
    ): Result<Unit> {
        val clampedMins = stayThresholdMinutes.coerceIn(1L, 120L)
        val clampedRadius = radiusMeters.coerceIn(10.0, 5000.0)
        val docRef = officeRef(adminUid).collection("settings").document("long_stay")
        return try {
            requireUserId()
            if (alreadyExists) {
                docRef.update(
                    mapOf(
                        "stayThresholdMinutes" to clampedMins,
                        "radiusMeters" to clampedRadius,
                        "audibleAlarmEnabled" to audibleAlarmEnabled,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "adminUid" to adminUid,
                        "stayThresholdMinutes" to clampedMins,
                        "radiusMeters" to clampedRadius,
                        "audibleAlarmEnabled" to audibleAlarmEnabled,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docRef.path)
            Result.failure(e)
        }
    }
}
