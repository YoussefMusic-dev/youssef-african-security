package com.african.security.ui

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationDrawerItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.african.security.AppContainer
import com.african.security.core.Dates
import com.african.security.core.Permissions
import com.african.security.core.Serials
import com.african.security.data.LocationStats
import com.african.security.ui.components.AsmsTopBar
import com.african.security.ui.components.LogoMark
import com.african.security.ui.components.OwnershipBadge
import com.african.security.ui.screens.ImportPersonsScreen
import com.african.security.ui.screens.AccessScreen
import com.african.security.ui.screens.DashboardScreen
import com.african.security.ui.screens.IncidentsScreen
import com.african.security.ui.screens.LocationsScreen
import com.african.security.ui.screens.LoginScreen
import com.african.security.ui.screens.PersonDetailScreen
import com.african.security.ui.screens.PersonsScreen
import com.african.security.ui.screens.ReportsScreen
import com.african.security.ui.screens.SettingsScreen
import com.african.security.ui.screens.UsersScreen
import com.african.security.ui.screens.VehiclesScreen
import com.african.security.ui.screens.VisitorsScreen
import com.african.security.ui.theme.GoldSoft
import com.african.security.ui.theme.Muted
import com.african.security.ui.theme.Navy
import com.african.security.ui.theme.NavyDark
import com.african.security.ui.theme.NavySoft
import com.african.security.ui.theme.PageBackground
import com.journeyapps.barcodescanner.ScanContract
import com.journeyapps.barcodescanner.ScanIntentResult
import com.journeyapps.barcodescanner.ScanOptions
import kotlinx.coroutines.launch

val LocalContainer = staticCompositionLocalOf<AppContainer> { error("AppContainer غير متوفر") }

/** إشعار قصير يظهر أسفل الشاشة من أي مكان. */
val LocalNotify = staticCompositionLocalOf<(String) -> Unit> { {} }

/** كل شاشات التطبيق. */
sealed interface Screen {
    val title: String

    data object Dashboard : Screen {
        override val title = "لوحة المعلومات"
    }

    data object Locations : Screen {
        override val title = "المواقع"
    }

    data object Persons : Screen {
        override val title = "الأشخاص المسجلون"
    }

    data object Vehicles : Screen {
        override val title = "المركبات"
    }

    data object Visitors : Screen {
        override val title = "الزوار"
    }

    data object Access : Screen {
        override val title = "سجلات الدخول والخروج"
    }

    data object Incidents : Screen {
        override val title = "بلاغات الأمن"
    }

    data object Import : Screen {
        override val title = "استيراد من Excel"
    }

    data object Reports : Screen {
        override val title = "التقارير والتصدير"
    }

    data object Users : Screen {
        override val title = "المستخدمون"
    }

    data object Settings : Screen {
        override val title = "الإعدادات"
    }

    data class PersonDetail(val personId: Long) : Screen {
        override val title = "بيانات الشخص"
    }
}

/** ماسح QR يعمل بدون إنترنت عبر كاميرا الجهاز. */
@Composable
fun rememberQrScanner(onResult: (String) -> Unit): () -> Unit {
    val context = LocalContext.current
    val launcher = rememberLauncherForActivityResult(ScanContract()) { result: ScanIntentResult ->
        val contents = result.contents
        if (!contents.isNullOrBlank()) onResult(contents)
    }
    val options = remember {
        ScanOptions().apply {
            setDesiredBarcodeFormats("QR_CODE")
            setPrompt("وجّه الكاميرا نحو رمز QR")
            setBeepEnabled(false)
            setOrientationLocked(false)
        }
    }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) launcher.launch(options)
    }
    return {
        val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
            PackageManager.PERMISSION_GRANTED
        if (granted) launcher.launch(options) else permission.launch(Manifest.permission.CAMERA)
    }
}

@Composable
fun AppRoot(container: AppContainer) {
    var booted by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        runCatching { container.repo.ensureSeedUser() }
        runCatching { container.repo.ensureSeedLocation() }
        runCatching { container.repo.markExpiredPersons() }
        if (!container.session.requireLogin) {
            runCatching { container.repo.adminUser() }.getOrNull()?.let { container.session.signIn(it) }
        }
        booted = true
    }

    CompositionLocalProvider(LocalContainer provides container, LocalNotify provides { }) {
        when {
            !booted -> SplashScreen()
            container.session.user == null -> LoginScreen()
            else -> MainShell()
        }
    }
}

@Composable
private fun SplashScreen() {
    Box(
        Modifier
            .fillMaxSize()
            .background(NavyDark),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            LogoMark(132.dp)
            Spacer(Modifier.height(18.dp))
            Text(
                "شركة الأمن والحراسة الأفريقية",
                color = Color.White,
                style = MaterialTheme.typography.titleMedium
            )
            Spacer(Modifier.height(6.dp))
            Text("نظام إدارة الأمن", color = GoldSoft, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
private fun MainShell() {
    val container = LocalContainer.current
    val session = container.session
    val scope = rememberCoroutineScope()
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    var screen by remember { mutableStateOf<Screen>(Screen.Dashboard) }
    var focusId by remember { mutableStateOf<Long?>(null) }
    var message by remember { mutableStateOf<String?>(null) }
    var pendingLocation by remember { mutableStateOf<Long?>(null) }
    var pendingCreatePerson by remember { mutableStateOf(false) }
    var pendingCreateLocation by remember { mutableStateOf(false) }
    var pendingCreateVehicle by remember { mutableStateOf(false) }
    var pendingCreateVisitor by remember { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }
    val stats by container.repo.locationStats().collectAsStateWithLifecycle(initialValue = emptyList())

    val scan = rememberQrScanner { contents ->
        val serial = Serials.parseQrPayload(contents)
        scope.launch {
            val person = serial?.let { container.repo.personBySerial(it) }
            if (person != null) {
                screen = Screen.PersonDetail(person.id)
            } else {
                message = "لا يوجد سجل مطابق لهذا الرمز"
            }
        }
    }

    LaunchedEffect(message) {
        message?.let {
            snackbarHostState.showSnackbar(it)
            message = null
        }
    }

    BackHandler(enabled = screen is Screen.PersonDetail) {
        screen = Screen.Persons
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            DrawerContent(
                current = screen,
                stats = stats,
                onSelect = { selected ->
                    screen = selected
                    focusId = null
                    scope.launch { drawerState.close() }
                },
                showSignOut = session.requireLogin,
                onSignOut = {
                    session.signOut()
                }
            )
        }
    ) {
        CompositionLocalProvider(LocalNotify provides { text -> message = text }) {
        Scaffold(
            containerColor = PageBackground,
            topBar = {
                AsmsTopBar(
                    title = screen.title,
                    subtitle = session.displayName,
                    onMenu = { scope.launch { drawerState.open() } },
                    onBack = if (screen is Screen.PersonDetail) ({ screen = Screen.Persons }) else null,
                    actions = {
                        TextButton(onClick = scan) {
                            Text("مسح QR", color = GoldSoft, style = MaterialTheme.typography.labelMedium)
                        }
                        if (session.requireLogin) {
                            IconButton(onClick = { session.signOut() }) {
                                Text("خروج", color = Color.White, style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                )
            },
            snackbarHost = { SnackbarHost(snackbarHostState) }
        ) { padding ->
            Box(
                Modifier
                    .padding(padding)
                    .fillMaxSize()
            ) {
                when (val current = screen) {
                    is Screen.Dashboard -> DashboardScreen(
                        onOpenPerson = { screen = Screen.PersonDetail(it) },
                        onOpenKind = { kind, id ->
                            focusId = id
                            screen = when (kind) {
                                com.african.security.core.SearchKind.VEHICLE -> Screen.Vehicles
                                com.african.security.core.SearchKind.VISITOR -> Screen.Visitors
                                com.african.security.core.SearchKind.ACCESS -> Screen.Access
                                com.african.security.core.SearchKind.INCIDENT -> Screen.Incidents
                                com.african.security.core.SearchKind.PERSON -> Screen.PersonDetail(id)
                            }
                        },
                        onOpenLocation = { locationId ->
                            focusId = null
                            pendingLocation = locationId
                            screen = Screen.Persons
                        },
                        onAddPerson = {
                            pendingCreatePerson = true
                            screen = Screen.Persons
                        },
                        onOpenPersons = {
                            pendingCreatePerson = false
                            screen = Screen.Persons
                        },
                        onAddLocation = {
                            pendingCreateLocation = true
                            screen = Screen.Locations
                        },
                        onAddVehicle = {
                            pendingCreateVehicle = true
                            screen = Screen.Vehicles
                        },
                        onAddVisitor = {
                            pendingCreateVisitor = true
                            screen = Screen.Visitors
                        }
                    )

                    is Screen.PersonDetail -> PersonDetailScreen(
                        personId = current.personId,
                        onBack = { screen = Screen.Persons },
                        onEdit = { id ->
                            focusId = id
                            screen = Screen.Persons
                        }
                    )

                    is Screen.Locations -> LocationsScreen(
                        startCreating = pendingCreateLocation,
                        onStartCreatingHandled = { pendingCreateLocation = false }
                    )
                    is Screen.Persons -> PersonsScreen(
                        focusId = focusId,
                        onOpenPerson = { screen = Screen.PersonDetail(it) },
                        initialLocation = pendingLocation,
                        startCreating = pendingCreatePerson,
                        onStartCreatingHandled = { pendingCreatePerson = false }
                    )
                    is Screen.Vehicles -> VehiclesScreen(
                        focusId = focusId,
                        startCreating = pendingCreateVehicle,
                        onStartCreatingHandled = { pendingCreateVehicle = false }
                    )
                    is Screen.Visitors -> VisitorsScreen(
                        focusId = focusId,
                        startCreating = pendingCreateVisitor,
                        onStartCreatingHandled = { pendingCreateVisitor = false }
                    )
                    is Screen.Access -> AccessScreen(focusId = focusId)
                    is Screen.Incidents -> IncidentsScreen(focusId = focusId)
                    is Screen.Import -> ImportPersonsScreen(
                        defaultLocation = null,
                        onClose = { screen = Screen.Persons },
                        onDone = {
                            message = it
                            screen = Screen.Persons
                        }
                    )
                    is Screen.Reports -> ReportsScreen(onOpenImport = { screen = Screen.Import })
                    is Screen.Users -> UsersScreen()
                    is Screen.Settings -> SettingsScreen()
                }
            }
        }
        }
    }
}

@Composable
private fun DrawerContent(
    current: Screen,
    stats: List<LocationStats>,
    onSelect: (Screen) -> Unit,
    showSignOut: Boolean,
    onSignOut: () -> Unit
) {
    val container = LocalContainer.current
    val session = container.session
    val arabic = session.arabicDigits
    val role = session.role
    val items = buildList {
        add(Triple("dashboard", "لوحة المعلومات", Screen.Dashboard))
        add(Triple("locations", "المواقع", Screen.Locations))
        add(Triple("persons", "الأشخاص المسجلون", Screen.Persons))
        add(Triple("import", "استيراد من Excel", Screen.Import))
        add(Triple("vehicles", "المركبات", Screen.Vehicles))
        add(Triple("visitors", "الزوار", Screen.Visitors))
        add(Triple("access", "سجلات الدخول", Screen.Access))
        add(Triple("incidents", "بلاغات الأمن", Screen.Incidents))
        add(Triple("reports", "التقارير والتصدير", Screen.Reports))
        add(Triple("users", "المستخدمون", Screen.Users))
        add(Triple("settings", "الإعدادات", Screen.Settings))
    }.filter { Permissions.canOpen(role, it.first) }

    ModalDrawerSheet(drawerContainerColor = NavyDark) {
        Column(Modifier.fillMaxSize()) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 18.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                LogoMark(52.dp)
                Spacer(Modifier.width(10.dp))
                Column {
                    Text(
                        "شركة الأمن والحراسة الأفريقية",
                        color = Color.White,
                        style = MaterialTheme.typography.titleSmall
                    )
                    Text("نظام إدارة الأمن", color = GoldSoft, style = MaterialTheme.typography.bodySmall)
                }
            }
            HorizontalDivider(color = NavySoft)
            LazyColumn(Modifier.weight(1f)) {
                items(items) { item ->
                    val selected = when (item.third) {
                        is Screen.Dashboard -> current is Screen.Dashboard
                        is Screen.Locations -> current is Screen.Locations
                        is Screen.Persons -> current is Screen.Persons || current is Screen.PersonDetail
                        is Screen.Vehicles -> current is Screen.Vehicles
                        is Screen.Visitors -> current is Screen.Visitors
                        is Screen.Access -> current is Screen.Access
                        is Screen.Incidents -> current is Screen.Incidents
                        is Screen.Import -> current is Screen.Import
                        is Screen.Reports -> current is Screen.Reports
                        is Screen.Users -> current is Screen.Users
                        is Screen.Settings -> current is Screen.Settings
                        else -> false
                    }
                    NavigationDrawerItem(
                        label = {
                            Text(
                                item.second,
                                color = if (selected) NavyDark else Color.White,
                                style = MaterialTheme.typography.bodySmall
                            )
                        },
                        selected = selected,
                        onClick = { onSelect(item.third) },
                        shape = RoundedCornerShape(10.dp),
                        colors = NavigationDrawerItemDefaults.colors(
                            selectedContainerColor = GoldSoft,
                            unselectedContainerColor = Color.Transparent
                        ),
                        modifier = Modifier
                            .padding(horizontal = 12.dp, vertical = 1.dp)
                            .height(44.dp)
                    )
                }
                item {
                    Spacer(Modifier.height(10.dp))
                    HorizontalDivider(color = NavySoft)
                    Text(
                        "المواقع وعدد السجلات",
                        color = GoldSoft,
                        style = MaterialTheme.typography.labelMedium,
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp)
                    )
                }
                items(stats) { stat ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            stat.name,
                            color = Color.White,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.weight(1f),
                            maxLines = 1
                        )
                        Text(
                            Dates.formatNumber(stat.total.toLong(), arabic),
                            color = GoldSoft,
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                }
            }
            HorizontalDivider(color = NavySoft)
            Column(
                Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                OwnershipBadge()
                Spacer(Modifier.height(8.dp))
                Text(session.displayName, color = Color.White, style = MaterialTheme.typography.bodySmall)
                Text(role.labelAr, color = Muted, style = MaterialTheme.typography.labelSmall)
                if (showSignOut) {
                    TextButton(onClick = onSignOut) {
                        Text("تسجيل الخروج", color = GoldSoft, style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }
    }
}
