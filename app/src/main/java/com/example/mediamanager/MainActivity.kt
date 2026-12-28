package com.example.mediamanager

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.mediamanager.ui.components.ToastHost
import com.example.mediamanager.ui.components.adaptive.AdaptiveScaffold
import com.example.mediamanager.ui.components.tv.TvScaffold
import com.example.mediamanager.ui.navigation.NavGraph
import com.example.mediamanager.ui.navigation.Screen
import com.example.mediamanager.ui.navigation.TvNavGraph
import com.example.mediamanager.ui.navigation.bottomNavItems
import com.example.mediamanager.ui.navigation.expandedNavItems
import com.example.mediamanager.ui.navigation.matchesRoute
import com.example.mediamanager.ui.navigation.moreNavItem
import com.example.mediamanager.ui.navigation.tvNavItems
import com.example.mediamanager.ui.theme.MediaManagerTheme
import com.example.mediamanager.ui.util.ProvideAdaptiveWindowInfo
import com.example.mediamanager.ui.util.NavigationType
import com.example.mediamanager.ui.util.adaptiveNavigationType
import com.example.mediamanager.ui.util.isTvDevice
import com.example.mediamanager.util.IncomingIntentRouter
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.Flow
import androidx.navigation.NavHostController
import androidx.compose.runtime.saveable.rememberSaveable
import android.content.Intent
import kotlinx.coroutines.delay

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    // Deep links delivered to the running activity (singleTask) are replayed into the nav graph.
    private val newIntents = MutableSharedFlow<Intent>(extraBufferCapacity = 4)

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )
        // Opened .mediabackup files and App Actions features become mediamanager:// deep links.
        IncomingIntentRouter.rewrite(intent)?.let { setIntent(it) }

        // Detect if this is a TV device
        val isTv = packageManager.isTvDevice()

        // Only the cold launcher start plays the branded overlay; deep links, widget taps,
        // shortcuts and configuration changes go straight to their destination.
        val showLaunchOverlay = savedInstanceState == null && intent?.action == Intent.ACTION_MAIN

        setContent {
            MediaManagerTheme {
                Box(modifier = Modifier.fillMaxSize()) {
                    // ProvideAdaptiveWindowInfo wraps ToastHost so toasts align inside hinge-safe panes.
                    ProvideAdaptiveWindowInfo(activity = this@MainActivity, isTvDevice = isTv) {
                        ToastHost {
                            if (isTv) {
                                TvMediaManagerApp(newIntents = newIntents)
                            } else {
                                MediaManagerApp(newIntents = newIntents)
                            }
                        }
                    }

                    if (showLaunchOverlay) {
                        LaunchOverlay()
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        val routed = IncomingIntentRouter.rewrite(intent) ?: intent
        setIntent(routed)
        newIntents.tryEmit(routed)
    }
}

@Composable
private fun HandleNewIntents(navController: NavHostController, newIntents: Flow<Intent>) {
    LaunchedEffect(navController, newIntents) {
        newIntents.collect { navController.handleDeepLink(it) }
    }
}

@Composable
private fun LaunchOverlay() {
    var isVisible by rememberSaveable { mutableStateOf(true) }

    LaunchedEffect(Unit) {
        delay(900)
        isVisible = false
    }

    AnimatedVisibility(
        visible = isVisible,
        exit = fadeOut(animationSpec = tween(durationMillis = 350))
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(LaunchBackgroundColor)
        ) {
            Image(
                painter = painterResource(id = R.drawable.splash_branding),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

private val LaunchBackgroundColor = Color(0xFF050810)

@Composable
fun MediaManagerApp(newIntents: Flow<Intent> = emptyFlow()) {
    val navController = rememberNavController()
    HandleNewIntents(navController, newIntents)
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination

    // Get navigation type based on window size and orientation
    val navigationType = adaptiveNavigationType()
    val isCompact = navigationType == NavigationType.BOTTOM_NAVIGATION
    val navItems = if (isCompact) bottomNavItems else expandedNavItems
    val navigationRoutes = if (isCompact) {
        Screen.compactNavigationRoutes
    } else {
        Screen.wideNavigationRoutes
    }
    val showNavigation = navigationRoutes.any { route ->
        currentDestination?.route == route
    }

    // Unfolding from Fold cover (compact) to inner display (wide) while on the compact-only
    // More hub redirects to Dashboard so the navigation rail always has a selected item.
    LaunchedEffect(isCompact, currentDestination?.route) {
        if (!isCompact && currentDestination?.route == Screen.More.route) {
            navController.navigate(Screen.Dashboard.route) {
                popUpTo(navController.graph.findStartDestination().id) {
                    saveState = false
                }
                launchSingleTop = true
                restoreState = false
            }
        }
    }

    AdaptiveScaffold(
        navigationType = navigationType,
        navItems = navItems,
        currentDestination = currentDestination,
        showNavigation = showNavigation,
        onNavigate = { route ->
            val currentRoute = currentDestination?.route
            // Re-tapping More while one of its destinations is open returns to the More list.
            if (route == Screen.More.route &&
                moreNavItem.matchesRoute(currentRoute) &&
                navController.popBackStack(Screen.More.route, inclusive = false)
            ) {
                return@AdaptiveScaffold
            }
            if (route == currentRoute) return@AdaptiveScaffold
            navController.navigate(route) {
                popUpTo(navController.graph.findStartDestination().id) {
                    saveState = true
                }
                launchSingleTop = true
                // The root is already on the stack. Restoring its saved children can reopen Settings.
                restoreState = route != Screen.Dashboard.route
            }
        }
    ) { modifier ->
        NavGraph(
            navController = navController,
            modifier = modifier
        )
    }
}

/**
 * TV-optimized version of the app.
 * Uses TvScaffold with side navigation drawer and TV-specific screens.
 */
@Composable
fun TvMediaManagerApp(newIntents: Flow<Intent> = emptyFlow()) {
    val navController = rememberNavController()
    HandleNewIntents(navController, newIntents)
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination

    // Determine if we should show the navigation (only on main tab screens)
    val showNavigation = Screen.tvRootRoutes.any { route ->
        currentDestination?.route == route
    }

    TvScaffold(
        navItems = tvNavItems,
        currentDestination = currentDestination,
        showNavigation = showNavigation,
        onNavigate = { route ->
            navController.navigate(route) {
                popUpTo(navController.graph.findStartDestination().id) {
                    saveState = true
                }
                launchSingleTop = true
                // The root is already on the stack. Restoring its saved children can reopen Settings.
                restoreState = route != Screen.Dashboard.route
            }
        }
    ) { modifier ->
        TvNavGraph(
            navController = navController,
            modifier = modifier
        )
    }
}
