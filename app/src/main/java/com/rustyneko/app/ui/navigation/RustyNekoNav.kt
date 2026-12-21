package com.rustyneko.app.ui.navigation

import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bookmarks
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.rustyneko.app.ui.screens.details.AnimeDetailsScreen
import com.rustyneko.app.ui.screens.discover.DiscoverScreen
import com.rustyneko.app.ui.screens.home.HomeScreen
import com.rustyneko.app.ui.screens.library.LibraryScreen
import com.rustyneko.app.ui.screens.profile.ProfileScreen
import com.rustyneko.app.ui.screens.search.SearchScreen
import com.rustyneko.app.ui.screens.settings.AppearanceScreen
import com.rustyneko.app.ui.screens.settings.SettingsScreen
import com.rustyneko.app.ui.screens.statistics.StatisticsScreen
import com.rustyneko.app.ui.theme.AppMotion
import com.rustyneko.app.ui.theme.LocalAppearanceSettings
import com.rustyneko.app.ui.theme.liquidGlass
import com.rustyneko.app.domain.model.NavBarStyle

sealed class Route(val path: String) {
    data object Home : Route("home")
    data object Discover : Route("discover")
    data object Search : Route("search")
    data object Library : Route("library")
    data object Profile : Route("profile")
    data object Statistics : Route("statistics")
    data object Settings : Route("settings")
    data object Appearance : Route("appearance")
    data object AnimeDetails : Route("details/{animeId}") {
        fun create(animeId: Long): String = "details/$animeId"
    }
}

private data class TopDestination(
    val route: Route,
    val label: String,
    val icon: ImageVector,
)

private val TopDestinations = listOf(
    TopDestination(Route.Home, "Home", Icons.Rounded.Home),
    TopDestination(Route.Discover, "Discover", Icons.Rounded.Explore),
    TopDestination(Route.Search, "Search", Icons.Rounded.Search),
    TopDestination(Route.Library, "Library", Icons.Rounded.Bookmarks),
    TopDestination(Route.Profile, "Profile", Icons.Rounded.Person),
)

@Composable
fun RustyNekoAppShell(
    navController: NavHostController = rememberNavController(),
) {
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination
    val showBottomBar = TopDestinations.any { dest ->
        currentDestination?.hierarchy?.any { it.route == dest.route.path } == true
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = innerPadding.calculateBottomPadding().coerceAtMost(0.dp)),
        ) {
            val appearance = LocalAppearanceSettings.current
            val navDuration = AppMotion.duration(260, appearance)
            NavHost(
                navController = navController,
                startDestination = Route.Home.path,
                modifier = Modifier.fillMaxSize(),
                enterTransition = {
                    fadeIn(tween(navDuration)) + slideInHorizontally(tween(navDuration)) { it / 16 }
                },
                exitTransition = {
                    fadeOut(tween(navDuration))
                },
                popEnterTransition = {
                    fadeIn(tween(navDuration))
                },
                popExitTransition = {
                    fadeOut(tween(navDuration)) + slideOutHorizontally(tween(navDuration)) { it / 16 }
                },
            ) {
                composable(Route.Home.path) {
                    HomeScreen(
                        onOpenAnime = { id -> navController.navigate(Route.AnimeDetails.create(id)) },
                        onOpenDiscover = { navController.navigateTab(Route.Discover.path) },
                        onOpenLibrary = { navController.navigateTab(Route.Library.path) },
                        onOpenStatistics = { navController.navigate(Route.Statistics.path) },
                        onOpenSettings = { navController.navigate(Route.Settings.path) },
                    )
                }
                composable(Route.Discover.path) {
                    DiscoverScreen(
                        onOpenAnime = { id -> navController.navigate(Route.AnimeDetails.create(id)) },
                    )
                }
                composable(Route.Search.path) {
                    SearchScreen(
                        onOpenAnime = { id -> navController.navigate(Route.AnimeDetails.create(id)) },
                    )
                }
                composable(Route.Library.path) {
                    LibraryScreen(
                        onOpenAnime = { id -> navController.navigate(Route.AnimeDetails.create(id)) },
                        onOpenDiscover = { navController.navigateTab(Route.Discover.path) },
                    )
                }
                composable(Route.Profile.path) {
                    ProfileScreen(
                        onOpenAnime = { id -> navController.navigate(Route.AnimeDetails.create(id)) },
                        onOpenStatistics = { navController.navigate(Route.Statistics.path) },
                        onOpenSettings = { navController.navigate(Route.Settings.path) },
                    )
                }
                composable(Route.Statistics.path) {
                    StatisticsScreen(onBack = { navController.popBackStack() })
                }
                composable(Route.Settings.path) {
                    SettingsScreen(
                        onBack = { navController.popBackStack() },
                        onOpenAppearance = { navController.navigate(Route.Appearance.path) },
                    )
                }
                composable(Route.Appearance.path) {
                    AppearanceScreen(onBack = { navController.popBackStack() })
                }
                composable(
                    route = Route.AnimeDetails.path,
                    arguments = listOf(navArgument("animeId") { type = NavType.LongType }),
                ) {
                    AnimeDetailsScreen(onBack = { navController.popBackStack() })
                }
            }

            if (showBottomBar) {
                val appearance = LocalAppearanceSettings.current
                val barModifier = when (appearance.navBarStyle) {
                    NavBarStyle.FLOATING_PILL -> Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 12.dp)

                    NavBarStyle.DOCKED_BAR -> Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .padding(horizontal = 8.dp, vertical = 4.dp)

                    NavBarStyle.COMPACT_ICONS -> Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .padding(horizontal = 32.dp, vertical = 10.dp)
                }
                LiquidGlassBottomBar(
                    currentRoute = currentDestination?.route,
                    navBarStyle = appearance.navBarStyle,
                    showLabels = appearance.showNavLabels,
                    onNavigate = { path -> navController.navigateTab(path) },
                    modifier = barModifier,
                )
            }
        }
    }
}

private fun NavHostController.navigateTab(route: String) {
    navigate(route) {
        popUpTo(graph.findStartDestination().id) {
            saveState = true
        }
        launchSingleTop = true
        restoreState = true
    }
}

@Composable
private fun LiquidGlassBottomBar(
    currentRoute: String?,
    navBarStyle: NavBarStyle,
    showLabels: Boolean,
    onNavigate: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = if (navBarStyle == NavBarStyle.DOCKED_BAR) {
        androidx.compose.foundation.shape.RoundedCornerShape(18.dp)
    } else {
        CircleShape
    }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .liquidGlass(shape = shape, elevated = true, elevation = 14.dp)
            .padding(horizontal = 10.dp, vertical = if (navBarStyle == NavBarStyle.COMPACT_ICONS) 6.dp else 8.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TopDestinations.forEach { dest ->
            val selected = currentRoute == dest.route.path
            val contentColor = if (selected) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            }
            Column(
                modifier = Modifier
                    .clip(CircleShape)
                    .clickable { onNavigate(dest.route.path) }
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Icon(
                    imageVector = dest.icon,
                    contentDescription = dest.label,
                    tint = contentColor,
                    modifier = Modifier.size(if (navBarStyle == NavBarStyle.COMPACT_ICONS) 20.dp else 22.dp),
                )
                if (showLabels && navBarStyle != NavBarStyle.COMPACT_ICONS) {
                    Text(
                        text = dest.label,
                        style = MaterialTheme.typography.labelSmall,
                        color = contentColor,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                    )
                }
            }
        }
    }
}
