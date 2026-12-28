package com.example.mediamanager.ui.components.tv

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.navigation.NavDestination
import com.example.mediamanager.ui.navigation.BottomNavItem
import com.example.mediamanager.ui.theme.Background

/**
 * TV-optimized scaffold that provides a fixed navigation drawer on the left side
 * with the main content area on the right.
 *
 * This scaffold is designed for 10-foot UI experience with D-pad navigation.
 * The navigation drawer is always visible for easy access with the D-pad.
 *
 * @param navItems List of navigation items to display in the drawer
 * @param currentDestination The current navigation destination for highlighting
 * @param showNavigation Whether to show the navigation drawer
 * @param onNavigate Callback when a navigation item is selected
 * @param modifier Modifier for the scaffold
 * @param content The main content composable
 */
@Composable
fun TvScaffold(
    navItems: List<BottomNavItem>,
    currentDestination: NavDestination?,
    showNavigation: Boolean,
    onNavigate: (String) -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable (Modifier) -> Unit
) {
    val horizontalPadding = TvLayout.horizontalPadding()
    val verticalPadding = TvLayout.verticalPadding()

    Row(
        modifier = modifier
            .fillMaxSize()
            .background(Background)
    ) {
        // Left navigation drawer (always visible on TV)
        if (showNavigation) {
            TvNavigationDrawer(
                navItems = navItems,
                currentDestination = currentDestination,
                onNavigate = onNavigate
            )
        }

        // Main content area
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxSize()
                .padding(
                    start = if (showNavigation) 24.dp else horizontalPadding,
                    end = horizontalPadding,
                    top = verticalPadding,
                    bottom = verticalPadding
                )
        ) {
            content(Modifier.fillMaxSize())
        }
    }
}
