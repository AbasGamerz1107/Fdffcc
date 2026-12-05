package com.example.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Cable
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.outlined.AutoFixHigh
import androidx.compose.material.icons.outlined.Cable
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.material.icons.outlined.Warning
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.R
import com.example.ui.components.StatusBadgePill
import com.example.ui.screens.ConnectionScreen
import com.example.ui.screens.DtcScreen
import com.example.ui.screens.LiveDataScreen
import com.example.ui.screens.RenewEcmScreen
import com.example.ui.screens.TerminalHistoryScreen
import com.example.ui.theme.HondaScanTheme

object ScannerRoutes {
    const val ROUTE_CONNECTION = "connection"
    const val ROUTE_LIVE_DATA = "live_data"
    const val ROUTE_DTC = "dtc"
    const val ROUTE_RENEW_ECM = "renew_ecm"
    const val ROUTE_TERMINAL = "terminal"
}

private data class NavDestinationItem(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String,
)

private val navItems = listOf(
    NavDestinationItem(
        route = ScannerRoutes.ROUTE_CONNECTION,
        labelRes = R.string.nav_connection,
        selectedIcon = Icons.Filled.Cable,
        unselectedIcon = Icons.Outlined.Cable,
        testTag = "nav_connection_tab",
    ),
    NavDestinationItem(
        route = ScannerRoutes.ROUTE_LIVE_DATA,
        labelRes = R.string.nav_live_data,
        selectedIcon = Icons.Filled.Speed,
        unselectedIcon = Icons.Outlined.Speed,
        testTag = "nav_live_data_tab",
    ),
    NavDestinationItem(
        route = ScannerRoutes.ROUTE_DTC,
        labelRes = R.string.nav_dtc,
        selectedIcon = Icons.Filled.Warning,
        unselectedIcon = Icons.Outlined.Warning,
        testTag = "nav_dtc_tab",
    ),
    NavDestinationItem(
        route = ScannerRoutes.ROUTE_RENEW_ECM,
        labelRes = R.string.nav_renew_ecm,
        selectedIcon = Icons.Filled.AutoFixHigh,
        unselectedIcon = Icons.Outlined.AutoFixHigh,
        testTag = "nav_renew_ecm_tab",
    ),
    NavDestinationItem(
        route = ScannerRoutes.ROUTE_TERMINAL,
        labelRes = R.string.nav_terminal,
        selectedIcon = Icons.Filled.Terminal,
        unselectedIcon = Icons.Outlined.Terminal,
        testTag = "nav_terminal_tab",
    ),
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HondaScannerApp(
    viewModel: ScannerViewModel,
    onRequestDarkThemeChange: ((Boolean) -> Unit)? = null,
) {
    var darkTheme by rememberSaveable { mutableStateOf(true) }
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: ScannerRoutes.ROUTE_CONNECTION

    fun navigateTo(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    HondaScanTheme(darkTheme = darkTheme) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useNavRail = maxWidth >= 600.dp

            Scaffold(
                modifier = Modifier.fillMaxSize(),
                contentWindowInsets = WindowInsets.safeDrawing,
                topBar = {
                    TopAppBar(
                        title = {
                            Text(
                                text = stringResource(id = R.string.app_name),
                                style = MaterialTheme.typography.headlineSmall,
                            )
                        },
                        actions = {
                            StatusBadgePill(
                                stage = uiState.connectionStage,
                                isPolling = uiState.isLivePolling,
                                modifier = Modifier.padding(end = 4.dp),
                            )
                            IconButton(
                                onClick = {
                                    darkTheme = !darkTheme
                                    onRequestDarkThemeChange?.invoke(darkTheme)
                                },
                                modifier = Modifier.testTag("theme_toggle_button"),
                            ) {
                                Icon(
                                    imageVector = if (darkTheme) Icons.Filled.LightMode else Icons.Filled.DarkMode,
                                    contentDescription = if (darkTheme) "Mode Terang" else "Mode Gelap",
                                )
                            }
                        },
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = MaterialTheme.colorScheme.background,
                            titleContentColor = MaterialTheme.colorScheme.onBackground,
                        ),
                    )
                },
                bottomBar = {
                    if (!useNavRail) {
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surface,
                        ) {
                            navItems.forEach { item ->
                                val selected = currentRoute == item.route
                                val label = stringResource(id = item.labelRes)
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { navigateTo(item.route) },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                            contentDescription = label,
                                        )
                                    },
                                    label = { Text(label) },
                                    modifier = Modifier.testTag(item.testTag),
                                )
                            }
                        }
                    }
                },
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                ) {
                    if (useNavRail) {
                        NavigationRail(
                            containerColor = MaterialTheme.colorScheme.surface,
                        ) {
                            navItems.forEach { item ->
                                val selected = currentRoute == item.route
                                val label = stringResource(id = item.labelRes)
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { navigateTo(item.route) },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                            contentDescription = label,
                                        )
                                    },
                                    label = { Text(label) },
                                    modifier = Modifier.testTag(item.testTag),
                                )
                            }
                        }
                    }

                    Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                        NavHost(
                            navController = navController,
                            startDestination = ScannerRoutes.ROUTE_CONNECTION,
                        ) {
                            composable(ScannerRoutes.ROUTE_CONNECTION) {
                                ConnectionScreen(
                                    uiState = uiState,
                                    onScanUsb = viewModel::scanUsbDevices,
                                    onSelectDevice = viewModel::selectDevice,
                                    onRequestPermission = viewModel::requestUsbPermission,
                                    onSelectModel = viewModel::selectBikeModel,
                                    onSelectBaudRate = viewModel::selectBaudRate,
                                    onConnectEcu = viewModel::connectEcu,
                                    onDisconnectEcu = viewModel::disconnectEcu,
                                )
                            }
                            composable(ScannerRoutes.ROUTE_LIVE_DATA) {
                                LiveDataScreen(
                                    uiState = uiState,
                                    onTogglePolling = viewModel::toggleLivePolling,
                                    onSelectPollingInterval = viewModel::setPollingInterval,
                                    onSaveSnapshot = viewModel::saveCurrentSnapshot,
                                    onGoToConnection = { navigateTo(ScannerRoutes.ROUTE_CONNECTION) },
                                )
                            }
                            composable(ScannerRoutes.ROUTE_DTC) {
                                DtcScreen(
                                    uiState = uiState,
                                    onReadDtc = viewModel::readDtcs,
                                    onClearDtc = viewModel::clearDtcs,
                                    onSearchChange = viewModel::updateDtcSearchQuery,
                                )
                            }
                            composable(ScannerRoutes.ROUTE_RENEW_ECM) {
                                RenewEcmScreen(
                                    uiState = uiState,
                                    onSelectVendor = viewModel::selectRenewVendor,
                                    onSelectMode = viewModel::selectRenewMode,
                                    onReadEcmId = viewModel::readEcmIdInRenewMenu,
                                    onManualHexInputChange = viewModel::updateManualHexInput,
                                    onConvertManualHex = viewModel::convertManualHexToKeyTag9,
                                    onClearManualHex = viewModel::clearManualHexConversion,
                                    onSelectKeylessSpec = viewModel::selectKeylessSpec,
                                    onRunPreCheck = viewModel::runRenewPreCheck,
                                    onStartRenew = viewModel::startEcmRenew,
                                    onResetRenewStatus = viewModel::resetRenewStatus,
                                    onGoToConnection = { navigateTo(ScannerRoutes.ROUTE_CONNECTION) },
                                )
                            }
                            composable(ScannerRoutes.ROUTE_TERMINAL) {
                                TerminalHistoryScreen(
                                    uiState = uiState,
                                    onSendCustomHex = viewModel::sendCustomHex,
                                    onSendQuickCommand = viewModel::sendQuickCommand,
                                    onClearHexLogs = viewModel::clearHexLogs,
                                    onDeleteSnapshot = viewModel::deleteSnapshot,
                                    onClearSnapshots = viewModel::clearAllSnapshots,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
