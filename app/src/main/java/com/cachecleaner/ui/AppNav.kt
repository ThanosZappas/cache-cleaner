package com.cachecleaner.ui

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.cachecleaner.R
import com.cachecleaner.container
import com.cachecleaner.data.AppSettings
import com.cachecleaner.ui.categories.CategoriesScreen
import com.cachecleaner.ui.home.HomeScreen
import com.cachecleaner.ui.schedule.ScheduleScreen
import com.cachecleaner.ui.settings.SettingsScreen

private enum class Dest(val route: String, @StringRes val label: Int, @DrawableRes val icon: Int) {
    HOME("home", R.string.nav_home, R.drawable.ic_home),
    CATEGORIES("categories", R.string.nav_categories, R.drawable.ic_categories),
    SCHEDULE("schedule", R.string.nav_schedule, R.drawable.ic_schedule),
    SETTINGS("settings", R.string.nav_settings, R.drawable.ic_settings),
}

@Composable
fun AppNav(settings: AppSettings) {
    val container = LocalContext.current.container
    val cleanVm = viewModel { CleanViewModel(container) }
    val prefsVm = viewModel { PrefsViewModel(container) }
    val nextRun by prefsVm.nextRun.collectAsStateWithLifecycle()

    // Permissions can change in system settings while we're away.
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        container.access.refresh()
        container.shizuku.refresh()
        cleanVm.onResume()
    }

    val nav = rememberNavController()
    val entry by nav.currentBackStackEntryAsState()
    val route = entry?.destination?.route

    Scaffold(
        bottomBar = {
            NavigationBar {
                Dest.entries.forEach { dest ->
                    NavigationBarItem(
                        selected = route == dest.route,
                        onClick = {
                            nav.navigate(dest.route) {
                                popUpTo(nav.graph.findStartDestination().id) { saveState = true }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        icon = { Icon(painterResource(dest.icon), contentDescription = null) },
                        label = { Text(stringResource(dest.label)) },
                    )
                }
            }
        },
    ) { padding ->
        NavHost(
            navController = nav,
            startDestination = Dest.HOME.route,
            modifier = Modifier.padding(padding),
            enterTransition = { fadeIn(tween(220)) },
            exitTransition = { fadeOut(tween(160)) },
        ) {
            composable(Dest.HOME.route) { HomeScreen(cleanVm, nextRun) }
            composable(Dest.CATEGORIES.route) { CategoriesScreen(cleanVm) }
            composable(Dest.SCHEDULE.route) { ScheduleScreen(settings, prefsVm, nextRun) }
            composable(Dest.SETTINGS.route) { SettingsScreen(settings, prefsVm) }
        }
    }
}
