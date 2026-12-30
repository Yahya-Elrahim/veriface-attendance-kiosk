package com.lumilac.ui.navigation

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.lumilac.ml.KioskDetectionMode
import com.lumilac.ui.screens.AdminPanelScreen
import com.lumilac.ui.screens.CameraScanScreen
import com.lumilac.ui.screens.FullPageEnrollFaceScreen
import com.lumilac.ui.screens.PersonnelDashboardScreen
import com.lumilac.ui.screens.RolePortalScreen
import com.lumilac.ui.screens.ServerSyncBatchScreen
import com.lumilac.ui.screens.SettingsScreen
import com.lumilac.ui.viewmodel.FaceRecognitionViewModel
import com.lumilac.ui.viewmodel.UserRole
import com.lumilac.util.AppLanguageProvider

sealed class Screen(val route: String, val titleKey: String, val icon: ImageVector) {
    object Portal : Screen("portal", "unified_portal", Icons.Default.Home)
    object EmployeeDashboard : Screen("employee_dashboard", "personnel_access", Icons.Default.Badge)
    object AdminPanel : Screen("admin_panel", "security_admin", Icons.Default.AdminPanelSettings)
    object Scanner : Screen("scanner", "app_name", Icons.Default.CameraAlt)
    object Settings : Screen("settings", "app_name", Icons.Default.Settings)
    object EnrollFace : Screen("enroll_face", "app_name", Icons.Default.Badge)
    object ServerSyncBatch : Screen("server_sync_batch", "app_name", Icons.Default.AdminPanelSettings)
}

@Composable
fun MainNavGraph(
    viewModel: FaceRecognitionViewModel
) {
    val navController = rememberNavController()
    val currentLanguage by viewModel.currentLanguage.collectAsState()
    val pendingDeepLinkRoute by viewModel.pendingDeepLinkRoute.collectAsState()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route

    LaunchedEffect(pendingDeepLinkRoute) {
        val target = pendingDeepLinkRoute ?: return@LaunchedEffect
        when (target) {
            "scanner" -> {
                viewModel.selectRole(UserRole.EMPLOYEE)
                navController.navigate(Screen.Scanner.route) { launchSingleTop = true }
            }
            "employee_dashboard" -> {
                viewModel.selectRole(UserRole.EMPLOYEE)
                navController.navigate(Screen.EmployeeDashboard.route) { launchSingleTop = true }
            }
            "server_sync_batch" -> {
                navController.navigate(Screen.ServerSyncBatch.route) { launchSingleTop = true }
            }
            "enroll_face" -> {
                navController.navigate(Screen.EnrollFace.route) { launchSingleTop = true }
            }
            "settings" -> {
                navController.navigate(Screen.Settings.route) { launchSingleTop = true }
            }
            "portal_admin" -> {
                navController.navigate(Screen.Portal.route) {
                    popUpTo(Screen.Portal.route) { inclusive = true }
                    launchSingleTop = true
                }
            }
        }
        if (target != "portal_admin") {
            viewModel.consumeDeepLinkRoute()
        }
    }

    AppLanguageProvider(language = currentLanguage) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
        ) {
            val isFullBleedCamera = currentRoute == Screen.Scanner.route
            val isExpandedScreen = maxWidth >= 680.dp

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .align(Alignment.Center)
                    .then(
                        if (!isFullBleedCamera && isExpandedScreen) {
                            Modifier.widthIn(max = 760.dp)
                        } else {
                            Modifier
                        }
                    )
            ) {
                Scaffold(
                    contentWindowInsets = WindowInsets(0, 0, 0, 0),
                    containerColor = MaterialTheme.colorScheme.background
                ) { innerPadding ->
                    val startDestination = remember {
                        if (viewModel.detectionMode.value == KioskDetectionMode.SMART_AUTO) {
                            Screen.Scanner.route
                        } else {
                            Screen.Portal.route
                        }
                    }
                    NavHost(
                        navController = navController,
                        startDestination = startDestination,
                        modifier = Modifier.padding(innerPadding),
                        enterTransition = {
                            slideInHorizontally(
                                initialOffsetX = { fullWidth -> fullWidth / 4 },
                                animationSpec = tween(durationMillis = 280, easing = FastOutSlowInEasing)
                            ) + fadeIn(animationSpec = tween(260))
                        },
                        exitTransition = {
                            slideOutHorizontally(
                                targetOffsetX = { fullWidth -> -fullWidth / 6 },
                                animationSpec = tween(durationMillis = 260, easing = FastOutSlowInEasing)
                            ) + fadeOut(animationSpec = tween(220))
                        },
                        popEnterTransition = {
                            slideInHorizontally(
                                initialOffsetX = { fullWidth -> -fullWidth / 6 },
                                animationSpec = tween(durationMillis = 280, easing = FastOutSlowInEasing)
                            ) + fadeIn(animationSpec = tween(260))
                        },
                        popExitTransition = {
                            slideOutHorizontally(
                                targetOffsetX = { fullWidth -> fullWidth / 4 },
                                animationSpec = tween(durationMillis = 260, easing = FastOutSlowInEasing)
                            ) + fadeOut(animationSpec = tween(220))
                        }
                    ) {
                        composable(Screen.Portal.route) {
                            RolePortalScreen(
                                viewModel = viewModel,
                                onNavigateToEmployee = { navController.navigate(Screen.EmployeeDashboard.route) },
                                onNavigateToAdmin = { navController.navigate(Screen.AdminPanel.route) }
                            )
                        }

                        composable(Screen.EmployeeDashboard.route) {
                            PersonnelDashboardScreen(
                                viewModel = viewModel,
                                onNavigateToScan = { navController.navigate(Screen.Scanner.route) },
                                onNavigateToEnroll = { navController.navigate(Screen.EnrollFace.route) },
                                onNavigateToSync = { navController.navigate(Screen.ServerSyncBatch.route) },
                                onSwitchRole = {
                                    viewModel.selectRole(UserRole.UNSELECTED)
                                    navController.navigate(Screen.Portal.route) {
                                        popUpTo(Screen.Portal.route) { inclusive = true }
                                    }
                                }
                            )
                        }

                        composable(Screen.AdminPanel.route) {
                            AdminPanelScreen(
                                viewModel = viewModel,
                                onSwitchRole = {
                                    viewModel.selectRole(UserRole.UNSELECTED)
                                    navController.navigate(Screen.Portal.route) {
                                        popUpTo(Screen.Portal.route) { inclusive = true }
                                    }
                                },
                                onNavigateToScan = { navController.navigate(Screen.Scanner.route) },
                                onNavigateToEnroll = { navController.navigate(Screen.EnrollFace.route) },
                                onNavigateToServerSync = { navController.navigate(Screen.ServerSyncBatch.route) },
                                onNavigateToSettings = { navController.navigate(Screen.Settings.route) }
                            )
                        }

                        composable(Screen.Scanner.route) {
                            val hasPreviousDestination = navController.previousBackStackEntry != null
                            CameraScanScreen(
                                viewModel = viewModel,
                                isKioskRoot = !hasPreviousDestination,
                                onNavigateBack = {
                                    if (!navController.popBackStack()) {
                                        navController.navigate(Screen.Portal.route) {
                                            launchSingleTop = true
                                        }
                                    }
                                },
                                onOpenAdmin = {
                                    navController.navigate(Screen.Portal.route) {
                                        launchSingleTop = true
                                    }
                                }
                            )
                        }

                        composable(Screen.Settings.route) {
                            SettingsScreen(
                                viewModel = viewModel,
                                onNavigateBack = { navController.popBackStack() }
                            )
                        }

                        composable(Screen.EnrollFace.route) {
                            FullPageEnrollFaceScreen(
                                viewModel = viewModel,
                                onNavigateBack = { navController.popBackStack() }
                            )
                        }

                        composable(Screen.ServerSyncBatch.route) {
                            ServerSyncBatchScreen(
                                viewModel = viewModel,
                                onNavigateBack = { navController.popBackStack() },
                                onNavigateToSettings = { navController.navigate(Screen.Settings.route) }
                            )
                        }
                    }
                }
            }
        }
    }
}
