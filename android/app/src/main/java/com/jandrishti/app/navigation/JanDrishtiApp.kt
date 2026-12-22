package com.jandrishti.app.navigation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Wc
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.jandrishti.app.core.designsystem.JdLavender
import com.jandrishti.app.core.designsystem.JdNavy
import com.jandrishti.app.core.designsystem.JdOrange
import com.jandrishti.app.core.designsystem.JdSlate
import com.jandrishti.app.core.designsystem.JdWhite
import com.jandrishti.app.feature.activity.ActivityScreen
import com.jandrishti.app.feature.authentication.SignInScreen
import com.jandrishti.app.feature.nearby.NearbyScreen
import com.jandrishti.app.feature.profile.ProfileScreen
import com.jandrishti.app.feature.reports.ReportIssueScreen
import com.jandrishti.app.feature.reports.SubmittedScreen
import com.jandrishti.app.feature.toilets.ToiletsScreen
import com.jandrishti.app.feature.tracking.ReportDetailScreen

private data class BottomItem(val route: String, val label: String, val icon: ImageVector)

private val bottomItems = listOf(
    BottomItem(Routes.NEARBY, "Nearby", Icons.Outlined.Home),
    BottomItem(Routes.TOILETS, "Toilets", Icons.Outlined.Wc),
    BottomItem(Routes.REPORT, "Report", Icons.Filled.Add),
    BottomItem(Routes.ACTIVITY, "Activity", Icons.Outlined.History),
    BottomItem(Routes.PROFILE, "Profile", Icons.Outlined.Person),
)

@Composable
fun JanDrishtiApp() {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val showBottomBar = currentRoute in Routes.bottomBarRoutes

    Scaffold(
        containerColor = com.jandrishti.app.core.designsystem.JdBackground,
        bottomBar = {
            if (showBottomBar) {
                JdBottomBar(navController = navController, currentRoute = currentRoute)
            }
        },
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = Routes.NEARBY,
            modifier = Modifier.padding(innerPadding),
        ) {
            composable(Routes.NEARBY) {
                NearbyScreen(
                    onOpenReport = { navController.navigate(Routes.reportDetail(it)) },
                    onOpenToilets = { navController.navigateTab(Routes.TOILETS) },
                    onNewReport = { navController.navigateTab(Routes.REPORT) },
                    onOpenProfile = { navController.navigateTab(Routes.PROFILE) },
                )
            }
            composable(Routes.TOILETS) {
                ToiletsScreen()
            }
            composable(Routes.REPORT) {
                ReportIssueScreen(
                    onBack = { navController.popBackStack() },
                    onSignIn = { navController.navigate(Routes.SIGN_IN) },
                    onOpenActivity = { navController.navigateTab(Routes.ACTIVITY) },
                    onOpenReport = { navController.navigate(Routes.reportDetail(it)) },
                    onSubmitted = { trackingCode, reportId ->
                        navController.navigate(Routes.submitted(trackingCode, reportId)) {
                            popUpTo(Routes.REPORT) { inclusive = true }
                        }
                    },
                )
            }
            composable(Routes.ACTIVITY) {
                ActivityScreen(
                    onOpenReport = { navController.navigate(Routes.reportDetail(it)) },
                    onNewReport = { navController.navigateTab(Routes.REPORT) },
                    onSignIn = { navController.navigate(Routes.SIGN_IN) },
                )
            }
            composable(Routes.PROFILE) {
                ProfileScreen(
                    onSignIn = { navController.navigate(Routes.SIGN_IN) },
                    onNewReport = { navController.navigateTab(Routes.REPORT) },
                    onOpenReport = { navController.navigate(Routes.reportDetail(it)) },
                    onOpenActivity = { navController.navigateTab(Routes.ACTIVITY) },
                )
            }
            composable(Routes.SIGN_IN) {
                SignInScreen(
                    onDone = { navController.popBackStack() },
                    onBack = { navController.popBackStack() },
                )
            }
            composable(
                route = Routes.REPORT_DETAIL,
                arguments = listOf(navArgument("reportId") { type = NavType.StringType }),
            ) {
                ReportDetailScreen(
                    onBack = { navController.popBackStack() },
                    onSignIn = { navController.navigate(Routes.SIGN_IN) },
                )
            }
            composable(
                route = Routes.SUBMITTED,
                arguments = listOf(
                    navArgument("trackingCode") { type = NavType.StringType },
                    navArgument("reportId") {
                        type = NavType.StringType
                        nullable = true
                        defaultValue = null
                    },
                ),
            ) { entry ->
                val trackingCode = entry.arguments?.getString("trackingCode").orEmpty()
                val reportId = entry.arguments?.getString("reportId")
                SubmittedScreen(
                    trackingCode = trackingCode,
                    reportId = reportId,
                    onViewStatus = { id ->
                        navController.navigate(Routes.reportDetail(id)) {
                            popUpTo(Routes.NEARBY) { inclusive = false }
                        }
                    },
                    onBackToNearby = {
                        navController.navigate(Routes.NEARBY) {
                            popUpTo(Routes.NEARBY) { inclusive = true }
                            launchSingleTop = true
                        }
                    },
                )
            }
        }
    }
}

private fun NavHostController.navigateTab(route: String) {
    navigate(route) {
        popUpTo(graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}

@Composable
private fun JdBottomBar(navController: NavHostController, currentRoute: String?) {
    NavigationBar(
        containerColor = JdWhite,
        tonalElevation = 0.dp,
    ) {
        bottomItems.forEach { item ->
            val selected = currentRoute == item.route
            NavigationBarItem(
                selected = selected,
                onClick = {
                    if (item.route != currentRoute) navController.navigateTab(item.route)
                },
                icon = {
                    if (item.route == Routes.REPORT) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(JdOrange),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(item.icon, contentDescription = item.label, tint = JdWhite)
                        }
                    } else {
                        Icon(item.icon, contentDescription = item.label)
                    }
                },
                label = { Text(item.label, style = MaterialTheme.typography.labelSmall) },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = JdNavy,
                    selectedTextColor = JdNavy,
                    indicatorColor = JdLavender,
                    unselectedIconColor = JdSlate,
                    unselectedTextColor = JdSlate,
                ),
            )
        }
    }
}
