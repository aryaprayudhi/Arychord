package com.arychord.app.ui

import android.net.Uri
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument

@Composable
fun ArychordNav() {
    val nav = rememberNavController()
    val entry by nav.currentBackStackEntryAsState()
    val route = entry?.destination?.route.orEmpty()
    val showBar = !route.startsWith("player")

    fun goTab(r: String) {
        nav.navigate(r) {
            popUpTo("home") { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    val tabs = listOf(
        Triple("home", "Beranda", Icons.Filled.Home),
        Triple("search?q=", "Cari", Icons.Filled.Search),
        Triple("chords", "Chord", Icons.Filled.MusicNote),
        Triple("library", "Pustaka", Icons.Filled.LibraryMusic),
        Triple("settings", "Setelan", Icons.Filled.Settings)
    )

    Scaffold(
        bottomBar = {
            if (showBar) {
                NavigationBar {
                    tabs.forEach { (r, label, icon) ->
                        NavigationBarItem(
                            selected = route.startsWith(r.substringBefore("?")),
                            onClick = { goTab(r) },
                            icon = { Icon(icon, contentDescription = label) },
                            label = { Text(label) }
                        )
                    }
                }
            }
        }
    ) { pad ->
        NavHost(nav, startDestination = "home", modifier = Modifier.padding(pad)) {
            composable("home") {
                HomeScreen(
                    onSearch = { q -> nav.navigate("search?q=${Uri.encode(q)}") },
                    onOpen = { id -> nav.navigate("player/$id") },
                    onSettings = { goTab("settings") }
                )
            }
            composable(
                "search?q={q}",
                arguments = listOf(navArgument("q") { type = NavType.StringType; defaultValue = "" })
            ) { e ->
                SearchScreen(
                    initialQuery = e.arguments?.getString("q").orEmpty(),
                    onOpen = { id -> nav.navigate("player/$id") },
                    onSettings = { goTab("settings") }
                )
            }
            composable("chords") { ChordsScreen() }
            composable("library") { LibraryScreen(onOpen = { id -> nav.navigate("player/$id") }) }
            composable("settings") { SettingsScreen() }
            composable(
                "player/{videoId}",
                arguments = listOf(navArgument("videoId") { type = NavType.StringType })
            ) { PlayerScreen(onBack = { nav.popBackStack() }) }
        }
    }
}
