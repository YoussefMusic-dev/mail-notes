package com.registry.mail

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Divider
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationDrawerItemDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.navArgument
import com.registry.mail.data.Graph
import com.registry.mail.data.Prefs
import com.registry.mail.nav.LocalRepo
import com.registry.mail.nav.R
import com.registry.mail.ui.components.AppLogo
import com.registry.mail.ui.components.DrawerController
import com.registry.mail.ui.components.LocalDrawer
import com.registry.mail.ui.screens.AddPersonScreen
import com.registry.mail.ui.screens.BackupScreen
import com.registry.mail.ui.screens.DashboardScreen
import com.registry.mail.ui.screens.ExportScreen
import com.registry.mail.ui.screens.GalleryScreen
import com.registry.mail.ui.screens.ListsScreen
import com.registry.mail.ui.screens.LoginScreen
import com.registry.mail.ui.screens.NotificationDetailsScreen
import com.registry.mail.ui.screens.NotificationFormScreen
import com.registry.mail.ui.screens.PersonProfileScreen
import com.registry.mail.ui.screens.PersonnelScreen
import com.registry.mail.ui.screens.RegistryScreen
import com.registry.mail.ui.screens.ReportsScreen
import com.registry.mail.ui.screens.SearchScreen
import com.registry.mail.ui.screens.SettingsScreen
import com.registry.mail.ui.screens.SplashScreen
import com.registry.mail.ui.theme.AppTheme
import com.registry.mail.ui.theme.Gold
import com.registry.mail.ui.theme.Navy
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class MainActivity : FragmentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { Root(this) }
    }
}

@Composable
private fun Root(activity: FragmentActivity) {
    val context = LocalContext.current
    val repo = remember { Graph.repo(context) }
    val prefs = repo.prefs
    val settings by prefs.state.collectAsState()
    var splashDone by remember { mutableStateOf(false) }
    // start locked every launch: on a fresh install this is the create-PIN screen, after that the unlock screen
    var unlocked by remember { mutableStateOf(false) }
    val lastStop = remember { longArrayOf(0L) }

    LaunchedEffect(Unit) {
        delay(1300)
        splashDone = true
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val obs = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_STOP -> lastStop[0] = System.currentTimeMillis()
                Lifecycle.Event.ON_START -> {
                    val s = prefs.current
                    val minutes = s.autoLockMinutes
                    if (s.pinSet && minutes > 0 && lastStop[0] > 0 &&
                        System.currentTimeMillis() - lastStop[0] > minutes * 60_000L
                    ) {
                        unlocked = false
                    }
                }
                else -> {}
            }
        }
        lifecycleOwner.lifecycle.addObserver(obs)
        onDispose { lifecycleOwner.lifecycle.removeObserver(obs) }
    }

    AppTheme(dark = settings.darkTheme) {
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl, LocalRepo provides repo) {
            Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
                when {
                    !splashDone -> SplashScreen(settings.appName, settings.logoPath)
                    !unlocked -> LoginScreen(
                        activity = activity,
                        prefs = prefs,
                        appName = settings.appName,
                        logoPath = settings.logoPath,
                        onUnlocked = { unlocked = true }
                    )
                    else -> MainShell(activity, prefs, onLock = { unlocked = false })
                }
            }
        }
    }
}

@Composable
private fun MainShell(activity: FragmentActivity, prefs: Prefs, onLock: () -> Unit) {
    val nav = rememberNavController()
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    val controller = remember { DrawerController(drawerState, scope) }
    val settings by prefs.state.collectAsState()
    val backStack by nav.currentBackStackEntryAsState()
    val current = backStack?.destination?.route ?: R.DASH

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            ModalDrawerSheet(drawerContainerColor = MaterialTheme.colorScheme.surface) {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .background(Navy)
                        .padding(20.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        AppLogo(54.dp, settings.logoPath)
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text(
                                settings.appName,
                                style = MaterialTheme.typography.titleMedium,
                                color = Color.White
                            )
                            Text(
                                "سجل الإشعارات والتكليفات",
                                style = MaterialTheme.typography.bodySmall,
                                color = Gold
                            )
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    DrawerItem("الرئيسية", Icons.Default.Home, current == R.DASH) {
                        controller.close(); nav.go(R.DASH)
                    }
                    DrawerItem("تسجيل إشعار جديد", Icons.Default.Add, current == R.ADD) {
                        controller.close(); nav.go(R.add())
                    }
                    DrawerItem("قاعدة البيانات", Icons.Default.Person, current == R.PERSONNEL) {
                        controller.close(); nav.go(R.PERSONNEL)
                    }
                    DrawerItem("سجل الإشعارات", Icons.Default.List, current == R.REGISTRY) {
                        controller.close(); nav.go(R.REGISTRY)
                    }
                    DrawerItem("البحث", Icons.Default.Search, current == R.SEARCH) {
                        controller.close(); nav.go(R.SEARCH)
                    }
                    DrawerItem("التقارير والإحصائيات", Icons.Default.DateRange, current == R.REPORTS) {
                        controller.close(); nav.go(R.REPORTS)
                    }
                    DrawerItem("التصدير والمشاركة", Icons.Default.Share, current == R.EXPORT) {
                        controller.close(); nav.go(R.EXPORT)
                    }
                    DrawerItem("النسخ الاحتياطي", Icons.Default.Refresh, current == R.BACKUP) {
                        controller.close(); nav.go(R.BACKUP)
                    }
                    DrawerItem("الإعدادات", Icons.Default.Settings, current == R.SETTINGS) {
                        controller.close(); nav.go(R.SETTINGS)
                    }
                    Divider(Modifier.padding(vertical = 8.dp))
                    DrawerItem("قفل التطبيق", Icons.Default.Lock, false) {
                        controller.close()
                        onLock()
                    }
                    Spacer(Modifier.height(12.dp))
                }
            }
        }
    ) {
        CompositionLocalProvider(LocalDrawer provides controller) {
            NavHost(navController = nav, startDestination = R.DASH) {
                composable(R.DASH) { DashboardScreen(nav) }
                composable(
                    R.ADD,
                    arguments = listOf(navArgument("personId") { type = NavType.LongType; defaultValue = -1L })
                ) { e ->
                    val pid = e.arguments?.getLong("personId") ?: -1L
                    NotificationFormScreen(nav, null, if (pid > 0) pid else null)
                }
                composable(R.EDIT, arguments = listOf(navArgument("id") { type = NavType.LongType })) { e ->
                    NotificationFormScreen(nav, e.arguments?.getLong("id"))
                }
                composable(R.PERSONNEL) { PersonnelScreen(nav) }
                composable(R.PERSON_NEW) { AddPersonScreen(nav, null) }
                composable(R.PERSON_EDIT, arguments = listOf(navArgument("id") { type = NavType.LongType })) { e ->
                    AddPersonScreen(nav, e.arguments?.getLong("id"))
                }
                composable(R.PERSON, arguments = listOf(navArgument("id") { type = NavType.LongType })) { e ->
                    PersonProfileScreen(nav, e.arguments?.getLong("id") ?: 0L)
                }
                composable(R.REGISTRY) { RegistryScreen(nav) }
                composable(R.NOTIF, arguments = listOf(navArgument("id") { type = NavType.LongType })) { e ->
                    NotificationDetailsScreen(nav, e.arguments?.getLong("id") ?: 0L)
                }
                composable(
                    R.GALLERY,
                    arguments = listOf(
                        navArgument("id") { type = NavType.LongType },
                        navArgument("index") { type = NavType.IntType; defaultValue = 0 }
                    )
                ) { e ->
                    GalleryScreen(nav, e.arguments?.getLong("id") ?: 0L, e.arguments?.getInt("index") ?: 0)
                }
                composable(R.SEARCH) { SearchScreen(nav) }
                composable(R.REPORTS) { ReportsScreen(nav) }
                composable(R.EXPORT) { ExportScreen(nav) }
                composable(R.BACKUP) { BackupScreen(nav) }
                composable(R.SETTINGS) { SettingsScreen(nav, activity) }
                composable(R.LISTS) { ListsScreen(nav) }
            }
        }
    }
}

@Composable
private fun DrawerItem(label: String, icon: ImageVector, selected: Boolean, onClick: () -> Unit) {
    NavigationDrawerItem(
        label = { Text(label, style = MaterialTheme.typography.bodyLarge) },
        icon = { Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp)) },
        selected = selected,
        onClick = onClick,
        colors = NavigationDrawerItemDefaults.colors(
            selectedContainerColor = Navy,
            selectedTextColor = Color.White,
            selectedIconColor = Color.White,
            unselectedTextColor = MaterialTheme.colorScheme.onSurface,
            unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant
        ),
        modifier = Modifier.padding(horizontal = 10.dp, vertical = 1.dp)
    )
}

private fun androidx.navigation.NavHostController.go(route: String) {
    try {
        navigate(route) {
            popUpTo(R.DASH) { inclusive = false }
            launchSingleTop = true
        }
    } catch (t: Throwable) {
        navigate(route) { launchSingleTop = true }
    }
}

