package com.example.mediamanager.ui.components.tv

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavDestination
import androidx.tv.material3.Border
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.Surface
import com.example.mediamanager.ui.navigation.BottomNavItem
import com.example.mediamanager.ui.navigation.isSelected
import com.example.mediamanager.ui.theme.Secondary
import com.example.mediamanager.ui.theme.Surface as SurfaceColor
import com.example.mediamanager.ui.theme.TextMuted
import com.example.mediamanager.ui.theme.TextPrimary

/**
 * TV-optimized navigation drawer with D-pad focus support.
 * Uses a scrollable LazyColumn with compact item heights so all 9 destinations
 * remain visible and D-pad navigable even on 540dp-tall 1080p TV viewports.
 */
@Composable
fun TvNavigationDrawer(
    navItems: List<BottomNavItem>,
    currentDestination: NavDestination?,
    onNavigate: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val drawerWidth = TvLayout.navigationDrawerWidth()
    val itemWidth = drawerWidth - 24.dp

    Column(
        modifier = modifier
            .width(drawerWidth)
            .fillMaxHeight()
            .background(SurfaceColor)
            .padding(vertical = 16.dp),
        verticalArrangement = Arrangement.Top,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // App title/logo area
        Text(
            text = "Media Manager",
            fontSize = 18.sp,
            color = TextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
        )

        // Scrollable navigation items so lower items (Operations, Unraid, Settings) never clip
        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            contentPadding = PaddingValues(vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            items(navItems, key = { it.route }) { item ->
                val selected = item.isSelected(currentDestination)

                TvNavigationItem(
                    item = item,
                    selected = selected,
                    width = itemWidth,
                    onClick = { onNavigate(item.route) }
                )
            }
        }
    }
}

/**
 * Individual navigation item with TV focus support.
 */
@Composable
private fun TvNavigationItem(
    item: BottomNavItem,
    selected: Boolean,
    width: Dp,
    onClick: () -> Unit
) {
    var isFocused by remember { mutableStateOf(false) }

    val backgroundColor = when {
        selected -> Secondary.copy(alpha = 0.2f)
        isFocused -> Secondary.copy(alpha = 0.1f)
        else -> Color.Transparent
    }

    val contentColor = when {
        selected -> Secondary
        isFocused -> TextPrimary
        else -> TextMuted
    }

    Surface(
        onClick = onClick,
        modifier = Modifier
            .width(width)
            .height(44.dp)
            .onFocusChanged { isFocused = it.isFocused },
        shape = ClickableSurfaceDefaults.shape(
            shape = RoundedCornerShape(10.dp)
        ),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = backgroundColor,
            focusedContainerColor = Secondary.copy(alpha = 0.15f)
        ),
        border = ClickableSurfaceDefaults.border(
            focusedBorder = Border(
                border = BorderStroke(2.dp, Secondary),
                shape = RoundedCornerShape(10.dp)
            )
        ),
        scale = ClickableSurfaceDefaults.scale(
            focusedScale = 1.04f
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                contentDescription = item.title,
                modifier = Modifier.size(22.dp),
                tint = contentColor
            )

            Spacer(modifier = Modifier.width(12.dp))

            Text(
                text = item.title,
                fontSize = 15.sp,
                color = contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
