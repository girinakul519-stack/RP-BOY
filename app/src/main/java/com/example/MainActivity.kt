package com.example

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.auth.GoogleAuthHelper
import com.example.data.preferences.LanguagePreferences
import com.example.data.repository.OfficeRepository
import com.example.ui.localization.AppLanguage
import com.example.ui.localization.stringsFor
import com.example.ui.screens.AttendanceScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.EmployeesScreen
import com.example.ui.screens.FieldTerminalScreen
import com.example.ui.screens.LiveTrackingScreen
import com.example.ui.screens.NotificationsAndSettingsScreen
import com.example.ui.screens.ReportsScreen
import com.example.ui.theme.CrimsonPrimary
import com.example.ui.theme.RpBoyAdminTheme
import com.example.util.AlarmAndNotificationHelper
import com.example.viewmodel.AdminViewModel
import com.example.viewmodel.UiState
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable

@Serializable data object DashboardRoute
@Serializable data object EmployeesRoute
@Serializable data object LiveMapRoute
@Serializable data object ReportsRoute
@Serializable data object NotificationsRoute
@Serializable data object AttendanceRoute
@Serializable data object FieldTerminalRoute

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        AlarmAndNotificationHelper.ensureChannel(this)
        setContent {
            RpBoyAppRoot()
        }
    }
}

@Composable
fun RpBoyAppRoot() {
    val context = LocalContext.current
    val languagePrefs = remember(context) { LanguagePreferences(context.applicationContext) }
    val preAuthLang by languagePrefs.languageFlow.collectAsStateWithLifecycle(initialValue = AppLanguage.EN)
    val scope = rememberCoroutineScope()

    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    if (user == null) {
        RpBoyAdminTheme(useBengaliFont = preAuthLang == AppLanguage.BN) {
            AuthScreen(
                language = preAuthLang,
                strings = stringsFor(preAuthLang),
                onToggleLanguage = {
                    val next = if (preAuthLang == AppLanguage.EN) AppLanguage.BN else AppLanguage.EN
                    scope.launch { languagePrefs.setLanguage(next) }
                },
                onAuthSuccess = { currentUser = Firebase.auth.currentUser }
            )
        }
    } else {
        key(user.uid) {
            AuthenticatedAdminShell(currentUserId = user.uid)
        }
    }
}

@Composable
private fun AuthenticatedAdminShell(currentUserId: String) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val viewModel: AdminViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                AdminViewModel(
                    repository = OfficeRepository(db),
                    languagePreferences = LanguagePreferences(app),
                    currentUserId = currentUserId
                )
            }
        }
    )

    val language by viewModel.language.collectAsStateWithLifecycle()
    val strings = remember(language) { stringsFor(language) }
    val employeesState by viewModel.employeesState.collectAsStateWithLifecycle()
    val attendanceState by viewModel.attendanceState.collectAsStateWithLifecycle()
    val routePointsState by viewModel.routePointsState.collectAsStateWithLifecycle()
    val longStayState by viewModel.longStayAlertsState.collectAsStateWithLifecycle()
    val notificationsState by viewModel.notificationsState.collectAsStateWithLifecycle()
    val settings by viewModel.settingsState.collectAsStateWithLifecycle()
    val bannerMessage by viewModel.bannerMessage.collectAsStateWithLifecycle()
    val activeAlarm by viewModel.activeAlarm.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(bannerMessage) {
        bannerMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.clearBanner()
        }
    }

    // Request POST_NOTIFICATIONS on Android 13+ once authenticated
    val notifPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) {}
    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    // Bridge real-time Firestore notifications to Android NotificationManager
    LaunchedEffect(notificationsState) {
        val list = (notificationsState as? UiState.Success)?.data
        if (list != null) {
            viewModel.syncNotificationsToSystem(context, list)
        }
    }

    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDest = navBackStackEntry?.destination

    val topDestinations = remember(strings) {
        listOf(
            Triple(DashboardRoute, strings.navDashboard, Icons.Filled.Dashboard),
            Triple(EmployeesRoute, strings.navEmployees, Icons.Filled.Badge),
            Triple(LiveMapRoute, strings.navLiveMap, Icons.Filled.GpsFixed),
            Triple(ReportsRoute, strings.navReports, Icons.Filled.Assessment),
            Triple(NotificationsRoute, strings.notifications, Icons.Filled.Notifications),
        )
    }

    RpBoyAdminTheme(useBengaliFont = language == AppLanguage.BN) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useRail = maxWidth >= 600.dp

            Scaffold(
                snackbarHost = { SnackbarHost(snackbarHostState) },
                contentWindowInsets = WindowInsets(0, 0, 0, 0),
                bottomBar = {
                    if (!useRail) {
                        NavigationBar {
                            topDestinations.forEach { (route, label, icon) ->
                                val selected = currentDest?.hierarchy?.any { it.hasRoute(route::class) } == true
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = {
                                        navController.navigate(route) {
                                            popUpTo(DashboardRoute) { saveState = true }
                                            launchSingleTop = true
                                            restoreState = true
                                        }
                                    },
                                    icon = { Icon(icon, contentDescription = label) },
                                    label = {
                                        Text(
                                            text = label,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = CrimsonPrimary,
                                        selectedTextColor = CrimsonPrimary
                                    ),
                                    modifier = Modifier.testTag("nav_${route::class.simpleName}")
                                )
                            }
                        }
                    }
                }
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    if (useRail) {
                        NavigationRail {
                            topDestinations.forEach { (route, label, icon) ->
                                val selected = currentDest?.hierarchy?.any { it.hasRoute(route::class) } == true
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = {
                                        navController.navigate(route) {
                                            popUpTo(DashboardRoute) { saveState = true }
                                            launchSingleTop = true
                                            restoreState = true
                                        }
                                    },
                                    icon = { Icon(icon, contentDescription = label) },
                                    label = { Text(label, maxLines = 1) }
                                )
                            }
                        }
                    }

                    NavHost(
                        navController = navController,
                        startDestination = DashboardRoute,
                        modifier = Modifier.weight(1f)
                    ) {
                        composable<DashboardRoute> {
                            DashboardScreen(
                                language = language,
                                strings = strings,
                                employeesState = employeesState,
                                attendanceState = attendanceState,
                                notificationsState = notificationsState,
                                longStayState = longStayState,
                                onToggleLanguage = { viewModel.toggleLanguage() },
                                onSignOut = {
                                    GoogleAuthHelper.signOut(credentialManager, scope)
                                },
                                onOpenEmployees = { navController.navigate(EmployeesRoute) },
                                onOpenLiveMap = { navController.navigate(LiveMapRoute) },
                                onOpenAttendance = { navController.navigate(AttendanceRoute) },
                                onOpenNotifications = { navController.navigate(NotificationsRoute) },
                                onOpenReports = { navController.navigate(ReportsRoute) },
                                onOpenFieldTerminal = { navController.navigate(FieldTerminalRoute) },
                            )
                        }

                        composable<EmployeesRoute> {
                            EmployeesScreen(
                                strings = strings,
                                employeesState = employeesState,
                                onCreateEmployee = { existing, name, mobile, pass, area, color, onDone ->
                                    viewModel.createEmployee(existing, name, mobile, pass, area, color, onDone)
                                },
                                onUpdateStatus = { docId, status ->
                                    viewModel.updateEmployeeStatus(docId, status)
                                },
                                onResetPassword = { docId, newPass, onDone ->
                                    viewModel.resetEmployeePassword(docId, newPass, onDone)
                                },
                                onUpdateDetails = { docId, name, mobile, area, onDone ->
                                    viewModel.updateEmployeeDetails(docId, name, mobile, area, onDone)
                                }
                            )
                        }

                        composable<LiveMapRoute> {
                            LiveTrackingScreen(
                                strings = strings,
                                employeesState = employeesState,
                                routePointsState = routePointsState,
                                longStayState = longStayState,
                                settings = settings,
                                onAcknowledgeLongStay = { alertId ->
                                    viewModel.acknowledgeLongStayAlert(alertId)
                                }
                            )
                        }

                        composable<AttendanceRoute> {
                            BackHandler { navController.popBackStack() }
                            AttendanceScreen(
                                strings = strings,
                                attendanceState = attendanceState
                            )
                        }

                        composable<ReportsRoute> {
                            ReportsScreen(
                                strings = strings,
                                employeesState = employeesState,
                                attendanceState = attendanceState,
                                routePointsState = routePointsState,
                                longStayState = longStayState
                            )
                        }

                        composable<NotificationsRoute> {
                            NotificationsAndSettingsScreen(
                                strings = strings,
                                notificationsState = notificationsState,
                                settings = settings,
                                onMarkRead = { viewModel.markNotificationRead(it) },
                                onMarkAllRead = { viewModel.markAllNotificationsRead(it) },
                                onSendAnnouncement = { title, msg, onDone ->
                                    viewModel.sendAnnouncement(title, msg, onDone)
                                },
                                onSaveSettings = { mins, rad, audible, exists ->
                                    viewModel.saveLongStaySettings(mins, rad, audible, exists)
                                }
                            )
                        }

                        composable<FieldTerminalRoute> {
                            BackHandler { navController.popBackStack() }
                            FieldTerminalScreen(
                                strings = strings,
                                employeesState = employeesState,
                                attendanceState = attendanceState,
                                settings = settings,
                                activeAlarm = activeAlarm,
                                onDismissAlarm = { viewModel.dismissAudibleAlarm() },
                                onActivateWithSelfie = { emp, pass, name, mobile, area, b64, onDone ->
                                    viewModel.activateEmployeeWithLiveSelfie(emp, pass, name, mobile, area, b64, onDone)
                                },
                                onStartDuty = { emp, b64, lat, lng, acc, onDone ->
                                    viewModel.startDuty(context, emp, b64, lat, lng, acc, onDone)
                                },
                                onEndDuty = { emp, openAtt, b64, lat, lng, onDone ->
                                    viewModel.endDuty(context, emp, openAtt, b64, lat, lng, onDone)
                                },
                                onGpsFix = { emp, lat, lng, acc ->
                                    viewModel.processActiveDutyGpsFix(context, emp, lat, lng, acc)
                                },
                                onReportGpsUnavailable = { emp ->
                                    viewModel.reportGpsUnavailable(emp)
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}
