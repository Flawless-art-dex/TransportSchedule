package com.example.transportschedule.ui

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.foundation.layout.padding
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import androidx.navigation.NavDestination.Companion.hierarchy
import com.example.transportschedule.AppContainer

object Routes {
    const val AUTH = "auth"
    const val HOME = "home"
    const val FAVORITES = "favorites"
    const val SETTINGS = "settings"
    const val STOP = "stop/{id}"
    const val ROUTE = "route/{id}"
    fun stop(id: Int) = "stop/$id"
    fun route(id: Int) = "route/$id"
}

private data class NavItem(val route: String, val label: String, val icon: ImageVector)

private val navItems = listOf(
    NavItem(Routes.HOME, "Главная", Icons.Default.Home),
    NavItem(Routes.FAVORITES, "Избранное", Icons.Default.Favorite),
    NavItem(Routes.SETTINGS, "Настройки", Icons.Default.Settings)
)

@Composable
fun AppNav(container: AppContainer) {
    val nav = rememberNavController()
    val start = remember { if (container.session.userId.value > 0) Routes.HOME else Routes.AUTH }
    val backStack by nav.currentBackStackEntryAsState()
    val destination = backStack?.destination
    val showBar = navItems.any { item -> destination?.hierarchy?.any { it.route == item.route } == true }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        bottomBar = {
            if (showBar) {
                NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                    navItems.forEach { item ->
                        NavigationBarItem(
                            selected = destination?.hierarchy?.any { it.route == item.route } == true,
                            onClick = {
                                nav.navigate(item.route) {
                                    popUpTo(nav.graph.findStartDestination().id) { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            colors = NavigationBarItemDefaults.colors(indicatorColor = MaterialTheme.colorScheme.primaryContainer),
                            icon = { Icon(item.icon, contentDescription = item.label) },
                            label = { Text(item.label) }
                        )
                    }
                }
            }
        }
    ) { padding ->
        NavHost(nav, startDestination = start, modifier = Modifier.padding(padding)) {
            composable(Routes.AUTH) {
                AuthScreen(container) {
                    nav.navigate(Routes.HOME) { popUpTo(Routes.AUTH) { inclusive = true } }
                }
            }
            composable(Routes.HOME) {
                HomeScreen(
                    container,
                    onStop = { nav.navigate(Routes.stop(it)) },
                    onRoute = { nav.navigate(Routes.route(it)) }
                )
            }
            composable(Routes.FAVORITES) {
                FavoritesScreen(
                    container,
                    onStop = { nav.navigate(Routes.stop(it)) },
                    onRoute = { nav.navigate(Routes.route(it)) }
                )
            }
            composable(Routes.SETTINGS) {
                SettingsScreen(container) {
                    nav.navigate(Routes.AUTH) { popUpTo(0) { inclusive = true } }
                }
            }
            composable(Routes.STOP, arguments = listOf(navArgument("id") { type = NavType.IntType })) { entry ->
                StopScreen(
                    container, entry.arguments?.getInt("id") ?: 0,
                    onBack = { nav.popBackStack() },
                    onRoute = { nav.navigate(Routes.route(it)) }
                )
            }
            composable(Routes.ROUTE, arguments = listOf(navArgument("id") { type = NavType.IntType })) { entry ->
                RouteScreen(
                    container, entry.arguments?.getInt("id") ?: 0,
                    onBack = { nav.popBackStack() },
                    onOpenStop = { nav.navigate(Routes.stop(it)) }
                )
            }
        }
    }
}
