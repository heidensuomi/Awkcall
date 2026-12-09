package com.awkcall.hei.app.ui

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.Call
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.foundation.layout.padding
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController

private enum class Tab(
    val route: String,
    val label: String,
    val selected: ImageVector,
    val unselected: ImageVector,
) {
    Actions("actions", "Actions", Icons.Filled.Call, Icons.Outlined.Call),
    Settings("settings", "Settings", Icons.Filled.Settings, Icons.Outlined.Settings),
    Author("author", "Author", Icons.Filled.Person, Icons.Outlined.Person),
}

private fun tabIndex(entry: NavBackStackEntry): Int =
    Tab.entries.indexOfFirst { it.route == entry.destination.route }

private fun AnimatedContentTransitionScope<NavBackStackEntry>.direction(): Int =
    if (tabIndex(targetState) >= tabIndex(initialState)) 1 else -1

@Composable
fun AwkCallApp() {
    val nav = rememberNavController()
    val backStack by nav.currentBackStackEntryAsState()
    val currentRoute = backStack?.destination?.route

    Scaffold(
        bottomBar = {
            NavigationBar {
                Tab.entries.forEach { tab ->
                    val selected = currentRoute == tab.route
                    NavigationBarItem(
                        selected = selected,
                        onClick = {
                            if (!selected) {
                                nav.navigate(tab.route) {
                                    popUpTo(nav.graph.findStartDestination().id) { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            }
                        },
                        icon = {
                            Icon(if (selected) tab.selected else tab.unselected, contentDescription = null)
                        },
                        label = { Text(tab.label) },
                    )
                }
            }
        },
    ) { inner ->
        // NavHost (navigation-compose 2.8+) drives these transitions from the back gesture's
        // progress when android:enableOnBackInvokedCallback is on, so predictive back previews
        // the screen underneath and snaps back if the gesture is cancelled.
        NavHost(
            navController = nav,
            startDestination = Tab.Actions.route,
            modifier = Modifier.padding(inner).clipToBounds(),
            enterTransition = {
                slideInHorizontally(tween(300)) { w -> direction() * w / 10 } +
                    fadeIn(tween(210, delayMillis = 90))
            },
            exitTransition = {
                slideOutHorizontally(tween(300)) { w -> -direction() * w / 10 } +
                    fadeOut(tween(90))
            },
            popEnterTransition = {
                slideInHorizontally(tween(300)) { w -> direction() * w / 10 } +
                    fadeIn(tween(210, delayMillis = 90))
            },
            popExitTransition = {
                slideOutHorizontally(tween(300)) { w -> -direction() * w / 10 } +
                    fadeOut(tween(90))
            },
        ) {
            composable(Tab.Actions.route) { ActionsScreen() }
            composable(Tab.Settings.route) { SettingsScreen() }
            composable(Tab.Author.route) { AuthorScreen() }
        }
    }
}
