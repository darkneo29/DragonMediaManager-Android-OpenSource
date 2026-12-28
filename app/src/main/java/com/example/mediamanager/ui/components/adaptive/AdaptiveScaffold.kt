package com.example.mediamanager.ui.components.adaptive

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationDrawerItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavDestination
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import com.example.mediamanager.ui.navigation.BottomNavItem
import com.example.mediamanager.ui.navigation.isSelected
import com.example.mediamanager.ui.theme.LocalNavigationChromeWidthDp
import com.example.mediamanager.ui.theme.Primary
import com.example.mediamanager.ui.theme.Background
import com.example.mediamanager.ui.theme.Secondary
import com.example.mediamanager.ui.theme.Surface
import com.example.mediamanager.ui.theme.TextMuted
import com.example.mediamanager.ui.components.tv.TvNavigationDrawer
import com.example.mediamanager.ui.util.NavigationType

/**
 * Adaptive scaffold that switches between bottom navigation and navigation rail
 * based on the navigation type (determined by screen width).
 *
 * - Compact width (phones): Uses bottom navigation bar
 * - Medium/Expanded width (tablets, foldables): Uses navigation rail on the side
 */
@Composable
fun AdaptiveScaffold(
    navigationType: NavigationType,
    navItems: List<BottomNavItem>,
    currentDestination: NavDestination?,
    showNavigation: Boolean,
    onNavigate: (String) -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable (Modifier) -> Unit
) {
    val chromeWidthDp = if (!showNavigation) {
        0f
    } else {
        when (navigationType) {
            NavigationType.NAVIGATION_RAIL -> 80f
            NavigationType.PERMANENT_NAVIGATION_DRAWER -> 184f
            else -> 0f
        }
    }

    CompositionLocalProvider(LocalNavigationChromeWidthDp provides chromeWidthDp) {
        // Keep the NavHost at one composition location across fold and resize transitions.
        // Replacing the whole scaffold loses destination-local state, including search drafts.
        Scaffold(
            modifier = modifier.fillMaxSize(),
            containerColor = Background,
            contentWindowInsets = WindowInsets(0),
            bottomBar = {
                if (showNavigation && navigationType == NavigationType.BOTTOM_NAVIGATION) {
                    AdaptiveBottomNavigationBar(
                        navItems = navItems,
                        currentDestination = currentDestination,
                        onNavigate = onNavigate
                    )
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .consumeWindowInsets(innerPadding)
            ) {
                if (showNavigation) {
                    when (navigationType) {
                        NavigationType.BOTTOM_NAVIGATION -> Unit
                        NavigationType.NAVIGATION_RAIL -> AdaptiveNavigationRail(
                            navItems = navItems, currentDestination = currentDestination, onNavigate = onNavigate
                        )
                        NavigationType.PERMANENT_NAVIGATION_DRAWER -> PermanentNavigationSidebar(
                            navItems = navItems, currentDestination = currentDestination, onNavigate = onNavigate
                        )
                        NavigationType.TV_NAVIGATION_DRAWER -> TvNavigationDrawer(
                            navItems = navItems, currentDestination = currentDestination, onNavigate = onNavigate
                        )
                    }
                }
                val contentModifier = if (chromeWidthDp > 0f) {
                    Modifier.weight(1f).consumeWindowInsets(WindowInsets.safeDrawing.only(WindowInsetsSides.Start))
                } else Modifier.weight(1f)
                content(contentModifier)
            }
        }
    }
}

/** iOS tab bar parity: selected pill is Primary @ 0.2, selected icon/label cyan, unselected muted. */
private val NavIndicatorColor = Primary.copy(alpha = 0.2f)

/**
 * Maps full bottom-bar titles to shorter versions for narrow Fold cover displays.
 */
private val shortLabels = mapOf(
    "Discover" to "Find",
    "TV Shows" to "TV"
)

@Composable
private fun AdaptiveBottomNavigationBar(
    navItems: List<BottomNavItem>,
    currentDestination: NavDestination?,
    onNavigate: (String) -> Unit
) {
    BottomNavigationSegment(
        navItems = navItems,
        currentDestination = currentDestination,
        onNavigate = onNavigate
    )
}

@Composable
private fun BottomNavigationSegment(
    navItems: List<BottomNavItem>,
    currentDestination: NavDestination?,
    onNavigate: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    BoxWithConstraints(
        modifier = modifier.fillMaxWidth()
    ) {
        val availableWidthDp = maxWidth
        val itemCount = navItems.size.coerceAtLeast(1)

        // Calculate width per item in dp
        val widthPerItemDp = availableWidthDp / itemCount

        // Determine if we need compressed labels (when each item gets less than ~55dp)
        // Also check if screen is narrow overall (less than 400dp total)
        val useShortLabels = remember(widthPerItemDp, availableWidthDp) {
            widthPerItemDp < 64.dp
        }

        // Calculate adaptive font size based on available width (always >= 9.5sp for legibility)
        val adaptiveFontSize = remember(widthPerItemDp) {
            when {
                widthPerItemDp < 55.dp -> 9.5.sp
                widthPerItemDp > 70.dp -> 11.sp
                else -> 10.sp
            }
        }

        NavigationBar(
            containerColor = Surface
        ) {
            navItems.forEach { item ->
                val selected = item.isSelected(currentDestination)

                val displayLabel = if (useShortLabels) {
                    shortLabels[item.title] ?: item.title
                } else {
                    item.title
                }

                NavigationBarItem(
                    selected = selected,
                    onClick = { onNavigate(item.route) },
                    icon = {
                        Icon(
                            imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                            contentDescription = item.title
                        )
                    },
                    label = {
                        Text(
                            text = displayLabel,
                            fontSize = adaptiveFontSize,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center,
                            softWrap = false
                        )
                    },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = Secondary,
                        selectedTextColor = Secondary,
                        unselectedIconColor = TextMuted,
                        unselectedTextColor = TextMuted,
                        indicatorColor = NavIndicatorColor
                    )
                )
            }
        }
    }
}

@Composable
private fun AdaptiveNavigationRail(
    navItems: List<BottomNavItem>,
    currentDestination: NavDestination?,
    onNavigate: (String) -> Unit
) {
    NavigationRail(
        containerColor = Surface
    ) {
        Column(
            modifier = Modifier
                .weight(1f, fill = false)
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
        navItems.forEach { item ->
            val selected = item.isSelected(currentDestination)

            NavigationRailItem(
                selected = selected,
                onClick = { onNavigate(item.route) },
                icon = {
                    Icon(
                        imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                        contentDescription = item.title
                    )
                },
                label = {
                    Text(
                        text = item.title,
                        fontSize = 10.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        softWrap = false
                    )
                },
                colors = NavigationRailItemDefaults.colors(
                    selectedIconColor = Secondary,
                    selectedTextColor = Secondary,
                    unselectedIconColor = TextMuted,
                    unselectedTextColor = TextMuted,
                    indicatorColor = NavIndicatorColor
                )
            )
        }
        }
    }
}

@Composable
private fun PermanentNavigationSidebar(
    navItems: List<BottomNavItem>,
    currentDestination: NavDestination?,
    onNavigate: (String) -> Unit
) {
    Column(
        modifier = Modifier
            .width(184.dp)
            .fillMaxHeight()
            .background(Surface)
            .windowInsetsPadding(
                WindowInsets.safeDrawing.only(WindowInsetsSides.Vertical + WindowInsetsSides.Start)
            )
            .padding(horizontal = 12.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(80.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Default.Movie,
                contentDescription = null,
                tint = Secondary,
                modifier = Modifier.size(32.dp)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = "MEDIA",
                color = TextMuted,
                fontSize = 12.sp
            )
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            items(navItems, key = { it.route }) { item ->
                val selected = item.isSelected(currentDestination)

                NavigationDrawerItem(
                    label = {
                        Text(
                            text = item.title,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    selected = selected,
                    onClick = { onNavigate(item.route) },
                    icon = {
                        Icon(
                            imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                            contentDescription = null
                        )
                    },
                    colors = NavigationDrawerItemDefaults.colors(
                        selectedContainerColor = NavIndicatorColor,
                        selectedIconColor = Secondary,
                        selectedTextColor = Secondary,
                        unselectedIconColor = TextMuted,
                        unselectedTextColor = TextMuted
                    )
                )
            }
        }
    }
}
