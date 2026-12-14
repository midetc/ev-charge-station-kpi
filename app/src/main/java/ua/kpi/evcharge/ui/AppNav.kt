package ua.kpi.evcharge.ui

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import ua.kpi.evcharge.ui.screens.HistoryScreen
import ua.kpi.evcharge.ui.screens.MapScreen
import ua.kpi.evcharge.ui.screens.StationDetailScreen
import ua.kpi.evcharge.ui.screens.StationsScreen
import ua.kpi.evcharge.ui.screens.StatsScreen

@Composable
fun AppNav(viewModel: EvViewModel) {
    val nav = rememberNavController()
    val snackbar = remember { SnackbarHostState() }
    val message by viewModel.message.collectAsState()
    val backStack by nav.currentBackStackEntryAsState()
    val route = backStack?.destination?.route
    val tabs = listOf(
        "stations" to "Станції",
        "map" to "Мапа",
        "history" to "Історія",
        "stats" to "Статистика"
    )

    LaunchedEffect(message) {
        val text = message ?: return@LaunchedEffect
        snackbar.showSnackbar(text)
        viewModel.clearMessage()
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        bottomBar = {
            if (route in tabs.map { it.first }) {
                NavigationBar {
                    tabs.forEach { (path, title) ->
                        NavigationBarItem(
                            selected = route == path,
                            onClick = {
                                nav.navigate(path) {
                                    popUpTo("stations") { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            label = { Text(title) },
                            icon = { Text(title.take(1)) }
                        )
                    }
                }
            }
        }
    ) { padding ->
        NavHost(
            navController = nav,
            startDestination = "stations",
            modifier = Modifier.padding(padding)
        ) {
            composable("stations") {
                StationsScreen(viewModel) { id -> nav.navigate("station/$id") }
            }
            composable("map") {
                MapScreen(viewModel) { id -> nav.navigate("station/$id") }
            }
            composable("history") { HistoryScreen(viewModel) }
            composable("stats") { StatsScreen(viewModel) }
            composable(
                route = "station/{id}",
                arguments = listOf(navArgument("id") { type = NavType.LongType })
            ) { entry ->
                val id = entry.arguments?.getLong("id") ?: return@composable
                StationDetailScreen(id, viewModel) { nav.popBackStack() }
            }
        }
    }
}
