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
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.smartdebt.manager.R
import com.smartdebt.manager.ui.screens.customer.CustomerStatementScreen
import com.smartdebt.manager.ui.screens.customers.CustomersScreen
import com.smartdebt.manager.ui.screens.dashboard.DashboardScreen
import com.smartdebt.manager.ui.screens.entry.CustomerFormScreen
import com.smartdebt.manager.ui.screens.entry.TransactionFormScreen
import com.smartdebt.manager.ui.screens.entry.TransactionKind
import com.smartdebt.manager.ui.screens.receipt.ReceiptScreen
import com.smartdebt.manager.ui.screens.reports.ReportsScreen
import com.smartdebt.manager.ui.screens.settings.SettingsScreen

sealed class Screen(
    val route: String,
    val titleResId: Int,
    val icon: androidx.compose.ui.graphics.vector.ImageVector
) {
    object Dashboard : Screen("dashboard", R.string.nav_dashboard, Icons.Filled.Dashboard)
    object Customers : Screen("customers", R.string.nav_customers, Icons.Filled.People)
    object Reports : Screen("reports", R.string.nav_reports, Icons.Filled.Assessment)
    object Settings : Screen("settings", R.string.nav_settings, Icons.Filled.Settings)
}

private const val ROUTE_CUSTOMER_FORM = "customer_form?customerId={customerId}"
private const val ROUTE_CUSTOMER_STATEMENT = "customer/{customerId}"
private const val ROUTE_DEBT_FORM = "debt_form?customerId={customerId}"
private const val ROUTE_PAYMENT_FORM = "payment_form?customerId={customerId}"
private const val ROUTE_RECEIPT = "receipt/{transactionId}"

private val optionalCustomerId = listOf(
    navArgument("customerId") {
        type = NavType.LongType
        defaultValue = 0L
    }
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppNavigation() {
    val navController = rememberNavController()
    val tabs = listOf(Screen.Dashboard, Screen.Customers, Screen.Reports, Screen.Settings)
    val backStack by navController.currentBackStackEntryAsState()
    val showBottomBar = tabs.any { tab ->
        backStack?.destination?.hierarchy?.any { it.route == tab.route } == true
    }

    Scaffold(
        bottomBar = {
            if (showBottomBar) {
                NavigationBar {
                    tabs.forEach { screen ->
                        NavigationBarItem(
                            icon = { Icon(screen.icon, contentDescription = null) },
                            label = { Text(stringResource(screen.titleResId)) },
                            selected = backStack?.destination?.hierarchy
                                ?.any { it.route == screen.route } == true,
                            onClick = {
                                navController.navigate(screen.route) {
                                    popUpTo(navController.graph.findStartDestination().id) {
                                        saveState = true
                                    }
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
                    onAddDebt = { navController.navigate("debt_form") },
                    onAddPayment = { navController.navigate("payment_form") }
                )
            }

            composable(Screen.Customers.route) {
                CustomersScreen(
                    onAddCustomer = { navController.navigate("customer_form") },
                    onOpenCustomer = { id -> navController.navigate("customer/$id") }
                )
            }

            composable(Screen.Reports.route) { ReportsScreen() }

            composable(Screen.Settings.route) { SettingsScreen() }

            composable(ROUTE_CUSTOMER_FORM, arguments = optionalCustomerId) {
                CustomerFormScreen(onBack = { navController.popBackStack() })
            }

            composable(ROUTE_CUSTOMER_STATEMENT) {
                CustomerStatementScreen(
                    onBack = { navController.popBackStack() },
                    onEdit = { id -> navController.navigate("customer_form?customerId=$id") },
                    onAddDebt = { id -> navController.navigate("debt_form?customerId=$id") },
                    onAddPayment = { id -> navController.navigate("payment_form?customerId=$id") },
                    onOpenReceipt = { id -> navController.navigate("receipt/$id") }
                )
            }

            composable(ROUTE_DEBT_FORM, arguments = optionalCustomerId) {
                TransactionFormScreen(
                    kind = TransactionKind.DEBT,
                    onBack = { navController.popBackStack() },
                    onSaved = { id ->
                        navController.popBackStack()
                        navController.navigate("receipt/$id")
                    }
                )
            }

            composable(ROUTE_PAYMENT_FORM, arguments = optionalCustomerId) {
                TransactionFormScreen(
                    kind = TransactionKind.PAYMENT,
                    onBack = { navController.popBackStack() },
                    onSaved = { id ->
                        navController.popBackStack()
                        navController.navigate("receipt/$id")
                    }
                )
            }

            composable(
                ROUTE_RECEIPT,
                arguments = listOf(navArgument("transactionId") { type = NavType.LongType })
            ) {
                ReceiptScreen(onBack = { navController.popBackStack() })
            }
        }
    }
}
