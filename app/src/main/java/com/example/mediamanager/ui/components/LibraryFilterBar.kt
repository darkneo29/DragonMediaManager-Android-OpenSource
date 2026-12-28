package com.example.mediamanager.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.mediamanager.ui.theme.Primary
import com.example.mediamanager.ui.theme.Spacing

@Composable
fun LibraryFilterBar(
    options: List<String>,
    selectedIndex: Int,
    onSelected: (Int) -> Unit,
    sortLabel: String? = null,
    onSortClick: (() -> Unit)? = null,
    onManageClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    LazyRow(
        modifier = modifier,
        contentPadding = PaddingValues(horizontal = Spacing.md),
        horizontalArrangement = Arrangement.spacedBy(Spacing.xs)
    ) {
        itemsIndexed(options) { index, label ->
            FilterChip(
                selected = selectedIndex == index,
                onClick = { onSelected(index) },
                label = { Text(label) },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = Primary.copy(alpha = 0.2f),
                    selectedLabelColor = Primary
                )
            )
        }
        if (sortLabel != null && onSortClick != null) item {
            AssistChip(
                onClick = onSortClick,
                label = { Text("Sort: $sortLabel") },
                leadingIcon = {
                    Icon(Icons.AutoMirrored.Filled.Sort, contentDescription = null)
                },
                colors = AssistChipDefaults.assistChipColors(leadingIconContentColor = Primary),
                border = AssistChipDefaults.assistChipBorder(enabled = true, borderWidth = 1.dp)
            )
        }
        if (onManageClick != null) {
            item {
                AssistChip(
                    onClick = onManageClick,
                    label = { Text("Manage shown") },
                    leadingIcon = { Icon(Icons.Default.Edit, contentDescription = null) }
                )
            }
        }
    }
}
