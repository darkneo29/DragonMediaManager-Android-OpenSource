package com.example.mediamanager.ui.screens.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.example.mediamanager.data.local.datastore.TemperatureUnit
import com.example.mediamanager.data.local.datastore.UnraidDisplayPreferences
import com.example.mediamanager.data.local.datastore.UnraidPreferencesStore
import com.example.mediamanager.ui.components.adaptive.AdaptiveDropdownMenu
import com.example.mediamanager.ui.components.serverFocus
import com.example.mediamanager.ui.theme.TextSecondary
import com.example.mediamanager.ui.theme.AppTypography
import com.example.mediamanager.ui.theme.DividerColor
import com.example.mediamanager.ui.theme.Primary
import com.example.mediamanager.ui.theme.Secondary
import com.example.mediamanager.ui.theme.Spacing
import com.example.mediamanager.ui.theme.TextPrimary
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class UnraidDisplaySettingsViewModel @Inject constructor(
    private val store: UnraidPreferencesStore
) : ViewModel() {
    val preferences: StateFlow<UnraidDisplayPreferences> = store.preferences
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), UnraidDisplayPreferences())

    fun setMediaStackFirst(enabled: Boolean) = viewModelScope.launch { store.setMediaStackFirst(enabled) }
    fun setTemperatureUnit(unit: TemperatureUnit) = viewModelScope.launch { store.setTemperatureUnit(unit) }
    fun setStorageWarningPercent(percent: Int) = viewModelScope.launch { store.setStorageWarningPercent(percent) }
}

/**
 * Unraid "Display Preferences" (iOS `UnraidSettingsView`): Media Stack First, low-space warning
 * threshold and temperature unit. Placed inside the Settings "Server" section.
 */
@Composable
fun UnraidDisplaySettings(
    modifier: Modifier = Modifier,
    viewModel: UnraidDisplaySettingsViewModel = hiltViewModel()
) {
    val prefs by viewModel.preferences.collectAsStateWithLifecycle()
    Column(modifier = modifier.fillMaxWidth()) {
        HorizontalDivider(color = DividerColor)
        Text(
            "DISPLAY PREFERENCES",
            style = AppTypography.Caption,
            color = TextSecondary,
            modifier = Modifier.padding(start = Spacing.md, end = Spacing.md, top = Spacing.sm)
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .serverFocus(readOnly = false)
                .clickable { viewModel.setMediaStackFirst(!prefs.mediaStackFirst) }
                .padding(Spacing.md),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text("Media Stack First", style = AppTypography.Body, color = TextPrimary)
                Text("Show Radarr, Sonarr, etc. at the top", style = AppTypography.Caption, color = TextSecondary)
            }
            Switch(
                checked = prefs.mediaStackFirst,
                onCheckedChange = null,
                colors = SwitchDefaults.colors(checkedTrackColor = Secondary)
            )
        }
        HorizontalDivider(color = DividerColor)

        LowSpaceWarningRow(prefs.storageWarningPercent, viewModel::setStorageWarningPercent)
        HorizontalDivider(color = DividerColor)

        Column(
            modifier = Modifier.fillMaxWidth().padding(Spacing.md),
            verticalArrangement = Arrangement.spacedBy(Spacing.xs)
        ) {
            Text("Temperature Unit", style = AppTypography.Body, color = TextPrimary)
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                TemperatureUnit.entries.forEachIndexed { index, unit ->
                    SegmentedButton(
                        modifier = Modifier.serverFocus(readOnly = false),
                        selected = prefs.temperatureUnit == unit,
                        onClick = { viewModel.setTemperatureUnit(unit) },
                        shape = SegmentedButtonDefaults.itemShape(index, TemperatureUnit.entries.size),
                        colors = SegmentedButtonDefaults.colors(activeContainerColor = Primary.copy(alpha = 0.3f))
                    ) { Text(unit.label) }
                }
            }
        }
    }
}

@Composable
private fun LowSpaceWarningRow(percent: Int, onChange: (Int) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    fun label(value: Int) = if (value == 0) "Off" else "$value% free or less"
    Column(Modifier.fillMaxWidth().padding(Spacing.md), verticalArrangement = Arrangement.spacedBy(Spacing.xxs)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Low-space warning", style = AppTypography.Body, color = TextPrimary, modifier = Modifier.weight(1f))
            Box {
                Row(
                    modifier = Modifier.serverFocus(readOnly = false).clickable { expanded = true }.padding(Spacing.xs),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(label(percent), style = AppTypography.Subheadline, color = Secondary)
                    Icon(Icons.Default.ArrowDropDown, contentDescription = "Change low-space warning", tint = Secondary)
                }
                AdaptiveDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                    UnraidDisplayPreferences.WARNING_OPTIONS.forEach { option ->
                        DropdownMenuItem(
                            text = { Text(label(option)) },
                            onClick = {
                                expanded = false
                                onChange(option)
                            }
                        )
                    }
                }
            }
        }
        Text(
            "Applies to array, data disks, and cache filesystems. Critical at 5% free or less. " +
                "Warnings appear in the app when current readings are available.",
            style = AppTypography.Caption,
            color = TextSecondary
        )
    }
}
