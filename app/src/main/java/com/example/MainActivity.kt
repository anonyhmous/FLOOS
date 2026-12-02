package com.example

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.ui.BotViewModel
import com.example.ui.screens.AiScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.LogScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.StrategyScreen
import com.example.ui.theme.EmperorBotTheme
import com.example.ui.theme.GoldBright
import com.example.ui.theme.GoldContainer
import com.example.ui.theme.NavyAbyss
import com.example.ui.theme.NavyDeep
import com.example.ui.theme.TextSecondary

sealed class NavTab(val route: String, val label: String, val icon: ImageVector) {
    data object Home : NavTab("dashboard", "الرئيسية", Icons.Default.Home)
    data object Strategy : NavTab("strategy", "الاستراتيجية", Icons.Default.Tune)
    data object Ai : NavTab("ai", "الذكاء", Icons.Default.AutoAwesome)
    data object Log : NavTab("log", "السجل", Icons.Default.ReceiptLong)
    data object Settings : NavTab("settings", "الإعدادات", Icons.Default.Settings)
}

class MainActivity : ComponentActivity() {

    private val viewModel: BotViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                EmperorBotTheme {
                    EmperorBotApp(viewModel = viewModel)
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        viewModel.refreshPermissions()
    }
}

@Composable
fun EmperorBotApp(viewModel: BotViewModel) {
    val context = LocalContext.current
    val navController = rememberNavController()
    val backStack by navController.currentBackStackEntryAsState()
    val currentRoute = backStack?.destination?.route ?: NavTab.Home.route

    val runtime by viewModel.runtimeState.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val recentLogs by viewModel.recentFiveLogs.collectAsStateWithLifecycle()
    val allLogs by viewModel.allLogs.collectAsStateWithLifecycle()
    val lessons by viewModel.lessons.collectAsStateWithLifecycle()
    val arms by viewModel.experimentArms.collectAsStateWithLifecycle()
    val maskedGemini by viewModel.maskedGeminiKey.collectAsStateWithLifecycle()
    val maskedClaude by viewModel.maskedClaudeKey.collectAsStateWithLifecycle()
    val hasAnyKey by viewModel.hasAnyAiKey.collectAsStateWithLifecycle()
    val testStatus by viewModel.connectionTestStatus.collectAsStateWithLifecycle()
    val isTesting by viewModel.isTestingConnection.collectAsStateWithLifecycle()
    val uiMessage by viewModel.uiMessage.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }

    val notifLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { }

    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    LaunchedEffect(uiMessage) {
        val msg = uiMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearMessage()
        }
    }

    val tabs = listOf(NavTab.Home, NavTab.Strategy, NavTab.Ai, NavTab.Log, NavTab.Settings)

    fun navigateTab(route: String) {
        if (currentRoute != route) {
            navController.navigate(route) {
                popUpTo(NavTab.Home.route) { saveState = true }
                launchSingleTop = true
                restoreState = true
            }
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            containerColor = NavyAbyss,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            bottomBar = {
                if (!useRail) {
                    NavigationBar(
                        containerColor = NavyDeep,
                        windowInsets = WindowInsets.navigationBars
                    ) {
                        tabs.forEach { tab ->
                            NavigationBarItem(
                                selected = currentRoute == tab.route,
                                onClick = { navigateTab(tab.route) },
                                icon = { Icon(tab.icon, contentDescription = tab.label) },
                                label = { Text(tab.label) },
                                modifier = Modifier.testTag("nav_tab_${tab.route}"),
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = GoldBright,
                                    selectedTextColor = GoldBright,
                                    indicatorColor = GoldContainer,
                                    unselectedIconColor = TextSecondary,
                                    unselectedTextColor = TextSecondary
                                )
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
                    NavigationRail(containerColor = NavyDeep) {
                        tabs.forEach { tab ->
                            NavigationRailItem(
                                selected = currentRoute == tab.route,
                                onClick = { navigateTab(tab.route) },
                                icon = { Icon(tab.icon, contentDescription = tab.label) },
                                label = { Text(tab.label) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = GoldBright,
                                    selectedTextColor = GoldBright,
                                    indicatorColor = GoldContainer,
                                    unselectedIconColor = TextSecondary,
                                    unselectedTextColor = TextSecondary
                                )
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f)) {
                    NavHost(
                        navController = navController,
                        startDestination = NavTab.Home.route
                    ) {
                        composable(NavTab.Home.route) {
                            DashboardScreen(
                                runtime = runtime,
                                settings = settings,
                                hasAnyAiKey = hasAnyKey,
                                recentLogs = recentLogs,
                                onToggleStartStop = { viewModel.toggleStartStop() },
                                onOpenAccessibility = { viewModel.openAccessibilitySettings(context) },
                                onOpenOverlay = { viewModel.openOverlaySettings(context) },
                                onNavigateToAi = { navigateTab(NavTab.Ai.route) }
                            )
                        }
                        composable(NavTab.Strategy.route) {
                            StrategyScreen(
                                settings = settings,
                                onUpdateSettings = { viewModel.updateSettings(it) }
                            )
                        }
                        composable(NavTab.Ai.route) {
                            AiScreen(
                                settings = settings,
                                runtime = runtime,
                                maskedGeminiKey = maskedGemini,
                                maskedClaudeKey = maskedClaude,
                                isTesting = isTesting,
                                connectionTestStatus = testStatus,
                                lessons = lessons,
                                experimentArms = arms,
                                onSelectProvider = { viewModel.setAiProvider(it) },
                                onUpdateSettings = { viewModel.updateSettings(it) },
                                onSaveGeminiKey = { viewModel.saveGeminiKey(it) },
                                onSaveClaudeKey = { viewModel.saveClaudeKey(it) },
                                onTestConnection = { viewModel.testAiConnection() },
                                onRunReviewNow = { viewModel.runManualAiReview() },
                                onClearMemory = { viewModel.clearMemory() }
                            )
                        }
                        composable(NavTab.Log.route) {
                            LogScreen(
                                logs = allLogs,
                                onCopyLogs = { viewModel.copyLogsToClipboard(context, it) },
                                onShareLogs = { viewModel.shareLogs(context, it) },
                                onClearLogs = { viewModel.clearLogs() }
                            )
                        }
                        composable(NavTab.Settings.route) {
                            SettingsScreen(
                                settings = settings,
                                onUpdateSettings = { viewModel.updateSettings(it) },
                                onAddPackage = { viewModel.addAllowedPackage(it) },
                                onRemovePackage = { viewModel.removeAllowedPackage(it) },
                                onExportSettings = { viewModel.exportSettingsToClipboard(context) },
                                onImportSettings = { viewModel.importSettingsFromJson(it) }
                            )
                        }
                    }
                }
            }
        }
    }
}
