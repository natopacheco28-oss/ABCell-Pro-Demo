package com.abccell.pro.demo.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.background
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.Work
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.abccell.pro.demo.bridge.AbcellCore
import com.abccell.pro.demo.ui.common.AppData
import com.abccell.pro.demo.ui.screens.CatalogScreen
import com.abccell.pro.demo.ui.screens.DashboardScreen
import com.abccell.pro.demo.ui.screens.InventoryScreen
import com.abccell.pro.demo.ui.screens.LocationsScreen
import com.abccell.pro.demo.ui.screens.NewOrderScreen
import com.abccell.pro.demo.ui.screens.OrderDetailScreen
import com.abccell.pro.demo.ui.screens.OrdersScreen
import com.abccell.pro.demo.ui.screens.ReportsScreen
import com.abccell.pro.demo.ui.screens.SettingsScreen
import com.abccell.pro.demo.ui.screens.UtilsScreen
import com.abccell.pro.demo.ui.screens.WaHistoryScreen

object Routes {
    const val DASHBOARD = "dashboard"
    const val ORDERS = "orders"
    const val ORDER_DETAIL = "orderDetail/{folio}"
    fun orderDetail(folio: Int) = "orderDetail/$folio"
    const val NEW_ORDER = "newOrder"
    const val INVENTORY = "inventory"
    const val CATALOG = "catalog"
    const val LOCATIONS = "locations"
    const val REPORTS = "reports"
    const val SETTINGS = "settings"
    const val UTILS = "utils"
    const val WA_HISTORY = "waHistory"
}

private data class BottomItem(
    val route: String,
    val label: String,
    val icon: ImageVector,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AbcellApp(innerPadding: PaddingValues) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route

    // Cargar configuración del taller (para símbolo de moneda y header).
    LaunchedEffect(Unit) {
        if (AppData.config.length() == 0) {
            AppData.config = AbcellCore.callObject("config_get")
        }
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        bottomBar = {
            BottomNav(
                items = listOf(
                    BottomItem(Routes.DASHBOARD, "Inicio", Icons.Filled.Home),
                    BottomItem(Routes.ORDERS, "Órdenes", Icons.Filled.Work),
                    BottomItem(Routes.INVENTORY, "Inventario", Icons.Filled.Inventory2),
                    BottomItem(Routes.CATALOG, "Catálogo", Icons.Filled.MenuBook),
                    BottomItem(Routes.UTILS, "Más", Icons.Filled.MoreHoriz),
                ),
                currentRoute = currentRoute,
                onNavigate = { route ->
                    if (route != currentRoute) {
                        navController.navigate(route) {
                            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                            launchSingleTop = true
                            restoreState = true
                        }
                    }
                },
            )
        },
    ) { contentPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(contentPadding),
        ) {
            TrialBanner()
            Box(modifier = Modifier.weight(1f)) {
                NavHost(
                    navController = navController,
                    startDestination = Routes.DASHBOARD,
                    modifier = Modifier.fillMaxSize(),
                ) {
                    composable(Routes.DASHBOARD) { DashboardScreen(navController) }
                    composable(Routes.ORDERS) { OrdersScreen(navController) }
                    composable(Routes.ORDER_DETAIL) { entry ->
                        val folio = entry.arguments?.getString("folio")?.toIntOrNull() ?: 0
                        OrderDetailScreen(folio = folio, navController = navController)
                    }
                    composable(Routes.NEW_ORDER) {
                        NewOrderScreen(onDone = { navController.popBackStack() })
                    }
                    composable(Routes.INVENTORY) { InventoryScreen() }
                    composable(Routes.CATALOG) { CatalogScreen() }
                    composable(Routes.LOCATIONS) { LocationsScreen() }
                    composable(Routes.REPORTS) { ReportsScreen() }
                    composable(Routes.SETTINGS) { SettingsScreen() }
                    composable(Routes.UTILS) { UtilsScreen(navController) }
                    composable(Routes.WA_HISTORY) { WaHistoryScreen(navController) }
                }
            }
        }
    }
}

@Composable
private fun BottomNav(
    items: List<BottomItem>,
    currentRoute: String?,
    onNavigate: (String) -> Unit,
) {
    NavigationBar {
        items.forEach { item ->
            val selected = currentRoute?.startsWith(item.route) == true
            NavigationBarItem(
                selected = selected,
                onClick = { onNavigate(item.route) },
                icon = { Icon(item.icon, contentDescription = item.label) },
                label = { Text(item.label) },
            )
        }
    }
}

@Composable
private fun TrialBanner() {
    val days = AppData.trial.optInt("days_left", 7)
    val text = if (days > 1) {
        "Prueba de 7 días — $days días restantes"
    } else if (days == 1) {
        "Prueba de 7 días — último día"
    } else {
        "Prueba de 7 días"
    }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.primary)
            .padding(horizontal = 16.dp, vertical = 6.dp),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onPrimary,
        )
    }
}
