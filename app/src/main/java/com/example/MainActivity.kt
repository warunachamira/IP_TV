package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.PlaylistPlay
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.example.ui.AboutRoute
import com.example.ui.AboutScreen
import com.example.ui.ChannelsRoute
import com.example.ui.ChannelsScreen
import com.example.ui.IptvViewModel
import com.example.ui.IptvViewModelFactory
import com.example.ui.LocalChannelsRoute
import com.example.ui.PlayerRoute
import com.example.ui.PlayerScreen
import com.example.ui.PlaylistsRoute
import com.example.ui.PlaylistsScreen
import androidx.compose.foundation.background
import com.example.ui.theme.MyApplicationTheme
import androidx.compose.ui.platform.LocalContext

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MyApplicationTheme {
                MainScreen()
            }
        }
    }
}

@Composable
fun MainScreen() {
    val navController = rememberNavController()
    val context = LocalContext.current
    val viewModel: IptvViewModel = viewModel(factory = IptvViewModelFactory(context))

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination

    // Determine if we show bottom bar
    val showBottomBar = currentDestination?.route?.let { currentRoute ->
        currentRoute.contains("ChannelsRoute") || 
        currentRoute.contains("LocalChannelsRoute") || 
        currentRoute.contains("PlaylistsRoute") ||
        currentRoute.contains("AboutRoute")
    } ?: true

    Scaffold(
        bottomBar = {
            if (showBottomBar) {
                NavigationBar(
                    containerColor = Color(0xFF211F26),
                    tonalElevation = 0.dp,
                    modifier = Modifier.background(Color(0xFF211F26))
                ) {
                    NavigationBarItem(
                        selected = currentDestination?.hierarchy?.any { it.route?.contains("LocalChannelsRoute") == true } == true,
                        onClick = {
                            navController.navigate(LocalChannelsRoute) {
                                popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        icon = { Icon(Icons.Default.Tv, contentDescription = null) },
                        label = { Text("Local TV") }
                    )
                    NavigationBarItem(
                        selected = currentDestination?.hierarchy?.any { it.route?.contains("ChannelsRoute") == true } == true,
                        onClick = {
                            navController.navigate(ChannelsRoute) {
                                popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        icon = { Icon(Icons.Default.List, contentDescription = null) },
                        label = { Text("All Channels") }
                    )
                    NavigationBarItem(
                        selected = currentDestination?.hierarchy?.any { it.route?.contains("PlaylistsRoute") == true } == true,
                        onClick = {
                            navController.navigate(PlaylistsRoute) {
                                popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        icon = { Icon(Icons.Default.PlaylistPlay, contentDescription = null) },
                        label = { Text("Playlists") }
                    )
                    NavigationBarItem(
                        selected = currentDestination?.hierarchy?.any { it.route?.contains("AboutRoute") == true } == true,
                        onClick = {
                            navController.navigate(AboutRoute) {
                                popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        icon = { Icon(Icons.Default.Info, contentDescription = null) },
                        label = { Text("About") }
                    )
                }
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = LocalChannelsRoute,
            modifier = Modifier.padding(innerPadding)
        ) {
            composable<LocalChannelsRoute> {
                ChannelsScreen(
                    viewModel = viewModel,
                    onNavigateToPlayer = { url, name ->
                        navController.navigate(PlayerRoute(url, name))
                    },
                    onNavigateToPlaylists = {
                        navController.navigate(PlaylistsRoute) {
                            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                            launchSingleTop = true
                            restoreState = true
                        }
                    },
                    title = "Local Channels",
                    isLocalOnly = true
                )
            }
            composable<ChannelsRoute> {
                ChannelsScreen(
                    viewModel = viewModel,
                    onNavigateToPlayer = { url, name ->
                        navController.navigate(PlayerRoute(url, name))
                    },
                    onNavigateToPlaylists = {
                        navController.navigate(PlaylistsRoute) {
                            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                            launchSingleTop = true
                            restoreState = true
                        }
                    },
                    title = "All Channels",
                    isLocalOnly = false
                )
            }
            composable<PlaylistsRoute> {
                PlaylistsScreen(viewModel = viewModel)
            }
            composable<AboutRoute> {
                AboutScreen()
            }
            composable<PlayerRoute> { backStackEntry ->
                val args = backStackEntry.toRoute<PlayerRoute>()
                
                PlayerScreen(
                    initialStreamUrl = args.streamUrl,
                    initialChannelName = args.channelName,
                    viewModel = viewModel,
                    onNavigateUp = { navController.navigateUp() }
                )
            }
        }
    }
}
