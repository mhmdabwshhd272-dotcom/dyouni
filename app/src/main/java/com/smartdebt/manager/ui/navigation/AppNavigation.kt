package com.smartdebt.manager.ui.navigation

import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.NavType
import androidx.navigation.navArgument
import com.smartdebt.manager.R
import com.smartdebt.manager.ui.screens.customers.CustomersScreen
import com.smartdebt.manager.ui.screens.dashboard.DashboardScreen
import com.smartdebt.manager.ui.screens.entry.CustomerFormScreen
import com.smartdebt.manager.ui.screens.entry.TransactionFormScreen
import com.smartdebt.manager.ui.screens.entry.TransactionKind
import com.smartdebt.manager.ui.screens.receipt.ReceiptScreen
import com.smartdebt.manager.ui.screens.reports.ReportsScreen

sealed class Screen(val route: String, val titleResId: Int, val icon: androidx.compose.ui.graphics.vector.ImageVector) {
    object Dashboard : Screen("dashboard", R.string.nav_dashboard, Icons.Filled.Dashboard)
    object Customers : Screen("customers", R.string.nav_customers, Icons.Filled.People)
    object Reports : Screen("reports", R.string.nav_reports, Icons.Filled.Assessment)
    object Settings : Screen("settings", R.string.nav_settings, Icons.Filled.Settings)
}

private const val ROUTE_CUSTOMER_FORM = "customer_form?customerId={customerId}"
private const val ROUTE_DEBT_FORM = "debt_form"
private const val ROUTE_PAYMENT_FORM = "payment_form"

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppNavigation() {
    val navController = rememberNavController()
    val tabs = listOf(Screen.Dashboard, Screen.Customers, Screen.Reports, Screen.Settings)
    val backStack by navController.currentBackStackEntryAsState()
    val showBottomBar = tabs.any { t -> backStack?.destination?.hierarchy?.any { it.route == t.route } == true }

    Scaffold(
        bottomBar = {
            if (showBottomBar) {
                NavigationBar {
                    tabs.forEach { screen ->
                        NavigationBarItem(
                            icon = { Icon(screen.icon, contentDescription = null) },
                            label = { Text(stringResource(screen.titleResId)) },
                            selected = backStack?.destination?.hierarchy?.any { it.route == screen.route } == true,
                            onClick = {
                                navController.navigate(screen.route) {
                                    popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            }
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = Screen.Dashboard.route,
            modifier = Modifier.padding(innerPadding)
        ) {
            composable(Screen.Dashboard.route) {
                DashboardScreen(
                    onAddCustomer = { navController.navigate("customer_form") },
                    onAddDebt = { navController.navigate(ROUTE_DEBT_FORM) },
                    onAddPayment = { navController.navigate(ROUTE_PAYMENT_FORM) }
                )
            }
            composable(Screen.Customers.route) {
                CustomersScreen(
                    onAddCustomer = { navController.navigate("customer_form") },
                    onEditCustomer = { id -> navController.navigate("customer_form?customerId=$id") }
                )
            }
            composable(Screen.Reports.route) {
                ReportsScreen()
            }
            composable(Screen.Settings.route) {
                com.smartdebt.manager.ui.screens.settings.SettingsScreen()
            }
            composable(
                "customer_form?customerId={customerId}",
                arguments = listOf(navArgument("customerId") {
                    type = NavType.LongType
                    defaultValue = 0L
                })
            ) {
                CustomerFormScreen(onBack = { navController.popBackStack() })
            }
            composable(ROUTE_DEBT_FORM) {
                TransactionFormScreen(
                    kind = TransactionKind.DEBT,
                    onBack = { navController.popBackStack() },
                    onSaved = { id -> navController.popBackStack(); navController.navigate("receipt/$id") }
                )
            }
            composable(ROUTE_PAYMENT_FORM) {
                TransactionFormScreen(
                    kind = TransactionKind.PAYMENT,
                    onBack = { navController.popBackStack() },
                    onSaved = { id -> navController.popBackStack(); navController.navigate("receipt/$id") }
                )
            }
            composable(
                "receipt/{transactionId}",
                arguments = listOf(navArgument("transactionId") { type = NavType.LongType })
            ) {
                ReceiptScreen(onBack = { navController.popBackStack() })
            }
        }
    }
}
