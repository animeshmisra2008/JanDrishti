package com.jandrishti.app.navigation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddAPhoto
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Wc
import androidx.compose.material.icons.outlined.AddAPhoto
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Wc
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.jandrishti.app.feature.activity.ActivityScreen
import com.jandrishti.app.feature.authentication.SignInScreen
import com.jandrishti.app.feature.nearby.NearbyScreen
import com.jandrishti.app.feature.profile.ProfileScreen
import com.jandrishti.app.feature.reports.ReportIssueScreen
import com.jandrishti.app.feature.reports.SubmittedScreen
import com.jandrishti.app.feature.toilets.ToiletsScreen
import com.jandrishti.app.feature.tracking.ReportDetailScreen

private data class BottomItem(
    val route: String,
    val label: String,
    val icon: ImageVector,
    val selectedIcon: ImageVector,
)

private val bottomItems = listOf(
    BottomItem(Routes.NEARBY, "Nearby", Icons.Outlined.Explore, Icons.Filled.Explore),
    BottomItem(Routes.TOILETS, "Toilets", Icons.Outlined.Wc, Icons.Filled.Wc),
    BottomItem(Routes.REPORT, "Report", Icons.Outlined.AddAPhoto, Icons.Filled.AddAPhoto),
    BottomItem(Routes.ACTIVITY, "Activity", Icons.Outlined.History, Icons.Filled.History),
    BottomItem(Routes.PROFILE, "Profile", Icons.Outlined.Person, Icons.Filled.Person),
)

@Composable
fun JanDrishtiApp() {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val showBottomBar = currentRoute in Routes.bottomBarRoutes

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        bottomBar = {
            if (showBottomBar) {
                JdBottomBar(navController = navController, currentRoute = currentRoute)
            }
        },
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = Routes.NEARBY,
            modifier = Modifier
                .padding(innerPadding)
                .consumeWindowInsets(innerPadding),
        ) {
            composable(Routes.NEARBY) {
                NearbyScreen(
                    onOpenReport = { navController.navigate(Routes.reportDetail(it)) },
                    onOpenToilets = { navController.navigateTab(Routes.TOILETS) },
                    onNewReport = { navController.navigateTab(Routes.REPORT) },
                    onOpenProfile = { navController.navigateTab(Routes.PROFILE) },
                    onSignIn = { navController.navigate(Routes.SIGN_IN) },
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
    Column {
        HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant)
        NavigationBar(
            containerColor = MaterialTheme.colorScheme.surface,
            tonalElevation = 0.dp,
        ) {
            bottomItems.forEach { item ->
                val selected = currentRoute == item.route
                val isReport = item.route == Routes.REPORT
                NavigationBarItem(
                    selected = selected,
                    onClick = {
                        if (item.route != currentRoute) navController.navigateTab(item.route)
                    },
                    icon = {
                        if (isReport) {
                            Box(
                                modifier = Modifier
                                    .width(52.dp)
                                    .height(32.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(MaterialTheme.colorScheme.tertiary),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = if (selected) item.selectedIcon else item.icon,
                                    contentDescription = item.label,
                                    tint = MaterialTheme.colorScheme.onTertiary,
                                )
                            }
                        } else {
                            Icon(
                                imageVector = if (selected) item.selectedIcon else item.icon,
                                contentDescription = item.label,
                            )
                        }
                    },
                    label = {
                        Text(
                            text = item.label,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (selected || isReport) FontWeight.Bold else FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = if (isReport) MaterialTheme.colorScheme.onTertiary else MaterialTheme.colorScheme.onPrimaryContainer,
                        selectedTextColor = if (isReport) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onPrimaryContainer,
                        indicatorColor = if (isReport) Color.Transparent else MaterialTheme.colorScheme.primaryContainer,
                        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        unselectedTextColor = if (isReport) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant,
                    ),
                )
            }
        }
    }
}
