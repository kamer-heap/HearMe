@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.hearme.app.ui

import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.hearme.app.HearMeApp
import com.hearme.app.R
import com.hearme.app.ui.diagnostics.SoundCheckScreen
import com.hearme.app.ui.history.HistoryScreen
import com.hearme.app.ui.home.HomeScreen
import com.hearme.app.ui.settings.ContactsScreen
import com.hearme.app.ui.settings.HelpScreen
import com.hearme.app.ui.settings.SettingsScreen
import com.hearme.app.ui.sounds.AddSoundWizard
import com.hearme.app.ui.sounds.SoundsScreen
import com.hearme.app.ui.talk.TalkScreen
import kotlinx.coroutines.flow.MutableStateFlow

/** ViewModel with access to the app container. */
@Composable
inline fun <reified VM : ViewModel> appViewModel(crossinline create: (HearMeApp) -> VM): VM {
    val app = LocalContext.current.applicationContext as HearMeApp
    return viewModel(factory = viewModelFactory { initializer { create(app) } })
}

object Routes {
    const val HOME = "home"
    const val TALK = "talk?tab={tab}"
    const val SOUNDS = "sounds"
    const val SETTINGS = "settings"
    const val HISTORY = "history"
    const val ADD_SOUND = "add_sound"
    const val CONTACTS = "contacts"
    const val HELP = "help"
    const val SOUND_CHECK = "sound_check"
    fun talk(tab: Int = 0) = "talk?tab=$tab"
}

private data class Tab(val route: String, val nav: String, val label: Int, val icon: androidx.compose.ui.graphics.vector.ImageVector)

/** Four bottom tabs (Hick's law, Material 3 recommends 3-5). */
private val tabs = listOf(
    Tab(Routes.HOME, Routes.HOME, R.string.tab_home, Icons.Filled.Home),
    Tab(Routes.TALK, Routes.talk(0), R.string.tab_talk, Icons.Filled.Chat),
    Tab(Routes.SOUNDS, Routes.SOUNDS, R.string.tab_sounds, Icons.Filled.GraphicEq),
    Tab(Routes.SETTINGS, Routes.SETTINGS, R.string.tab_settings, Icons.Filled.Settings),
)

fun NavHostController.goTab(route: String) = navigate(route) {
    popUpTo(graph.findStartDestination().id) { saveState = true }
    launchSingleTop = true
    restoreState = true
}

@Composable
fun MainNav(pendingRoute: MutableStateFlow<String?>) {
    val nav = rememberNavController()
    val entry by nav.currentBackStackEntryAsState()
    val current = entry?.destination?.route
    val showBar = tabs.any { it.route == current }

    val pending by pendingRoute.collectAsStateWithLifecycle()
    LaunchedEffect(pending) {
        pending?.let { nav.navigate(it); pendingRoute.value = null }
    }

    Scaffold(
        bottomBar = {
            if (showBar) {
                NavigationBar {
                    tabs.forEach { t ->
                        NavigationBarItem(
                            selected = current == t.route,
                            onClick = { nav.goTab(t.nav) },
                            icon = { Icon(t.icon, contentDescription = null) },
                            label = { Text(stringResource(t.label)) }, // labels always shown (no icon-only tabs)
                            alwaysShowLabel = true,
                        )
                    }
                }
            }
        },
    ) { inner ->
        NavHost(nav, startDestination = Routes.HOME, modifier = Modifier.padding(inner).consumeWindowInsets(inner)) {
            composable(Routes.HOME) {
                HomeScreen(
                    onOpenTalk = { tab -> nav.goTab(Routes.talk(tab)) },
                    onOpenHistory = { nav.navigate(Routes.HISTORY) },
                    onOpenSounds = { nav.goTab(Routes.SOUNDS) },
                    onOpenSettings = { nav.goTab(Routes.SETTINGS) },
                    onOpenSoundCheck = { nav.navigate(Routes.SOUND_CHECK) },
                    onOpenContacts = { nav.navigate(Routes.CONTACTS) },
                )
            }
            composable(Routes.TALK, arguments = listOf(navArgument("tab") { type = NavType.IntType; defaultValue = 0 })) { e ->
                TalkScreen(startTab = e.arguments?.getInt("tab") ?: 0)
            }
            composable(Routes.SOUNDS) {
                SoundsScreen(onAddSound = { nav.navigate(Routes.ADD_SOUND) }, onOpenSoundCheck = { nav.navigate(Routes.SOUND_CHECK) })
            }
            composable(Routes.SETTINGS) {
                SettingsScreen(
                    onOpenContacts = { nav.navigate(Routes.CONTACTS) },
                    onOpenHistory = { nav.navigate(Routes.HISTORY) },
                    onOpenHelp = { nav.navigate(Routes.HELP) },
                    onOpenSoundCheck = { nav.navigate(Routes.SOUND_CHECK) },
                )
            }
            composable(Routes.HISTORY) { HistoryScreen(onBack = { nav.popBackStack() }) }
            composable(Routes.ADD_SOUND) { AddSoundWizard(onClose = { nav.popBackStack() }) }
            composable(Routes.CONTACTS) { ContactsScreen(onBack = { nav.popBackStack() }) }
            composable(Routes.HELP) { HelpScreen(onBack = { nav.popBackStack() }) }
            composable(Routes.SOUND_CHECK) { SoundCheckScreen(onBack = { nav.popBackStack() }) }
        }
    }
}
