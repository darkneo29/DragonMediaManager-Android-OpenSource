package com.example.mediamanager.wear.ui.screens

import android.app.Activity
import android.app.RemoteInput
import android.content.ActivityNotFoundException
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Tv
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.wear.compose.material.Chip
import androidx.wear.compose.material.ChipDefaults
import androidx.wear.compose.material.Icon
import androidx.wear.compose.material.ListHeader
import androidx.wear.compose.material.MaterialTheme
import androidx.wear.compose.material.Text
import com.example.mediamanager.wear.data.repository.WearSettings
import com.example.mediamanager.wear.data.repository.WearSettingsRepository
import com.example.mediamanager.wear.ui.theme.WearPalette
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

@HiltViewModel
class FindViewModel @Inject constructor(
    settingsRepository: WearSettingsRepository
) : ViewModel() {
    val settings: StateFlow<WearSettings?> = settingsRepository.settings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
}

/**
 * "Find & Add": pick Movie/TV, then speak (existing voice flow) or type a title
 * via the system keyboard (RemoteInput), matching the iOS watch search view.
 */
@Composable
fun FindScreen(
    onVoiceSearch: (mediaType: String) -> Unit,
    onTypedSearch: (mediaType: String, query: String) -> Unit,
    viewModel: FindViewModel = hiltViewModel()
) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val movieEnabled = settings?.isRadarrConfigured == true
    val tvEnabled = settings?.isSonarrConfigured == true
    val canSearch = settings != null && (movieEnabled || tvEnabled)
    var selectedKind by rememberSaveable { mutableStateOf<String?>(null) }
    var errorMessage by rememberSaveable { mutableStateOf<String?>(null) }
    val kind = when {
        movieEnabled && tvEnabled -> selectedKind?.takeIf { it == "movie" || it == "tv" } ?: "movie"
        movieEnabled -> "movie"
        tvEnabled -> "tv"
        else -> "movie"
    }

    val keyboardLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode != Activity.RESULT_OK) return@rememberLauncherForActivityResult
        val text = result.data
            ?.let { RemoteInput.getResultsFromIntent(it) }
            ?.getCharSequence(REMOTE_INPUT_KEY)
            ?.toString()
            ?.trim()
        if (text.isNullOrEmpty()) {
            errorMessage = "No title entered"
        } else {
            errorMessage = null
            onTypedSearch(kind, text)
        }
    }

    fun launchKeyboard() {
        errorMessage = null
        val remoteInputs = arrayOf(
            RemoteInput.Builder(REMOTE_INPUT_KEY)
                .setLabel(if (kind == "movie") "Movie title" else "Show title")
                .build()
        )
        val intent = Intent(ACTION_REMOTE_INPUT).apply {
            putExtra(EXTRA_REMOTE_INPUTS, remoteInputs)
            putExtra(EXTRA_TITLE, "Type a title")
        }
        try {
            keyboardLauncher.launch(intent)
        } catch (_: ActivityNotFoundException) {
            errorMessage = "Keyboard input isn't available on this watch."
        }
    }

    WearListScreen(modifier = Modifier.fillMaxSize()) {
        item { ListHeader { Text("Find & Add") } }

        if (movieEnabled && tvEnabled) {
            item {
                Chip(
                    modifier = Modifier.fillMaxWidth(),
                    onClick = { selectedKind = if (kind == "movie") "tv" else "movie" },
                    label = { Text("Search for") },
                    secondaryLabel = { Text(if (kind == "movie") "Movies (tap to switch)" else "TV shows (tap to switch)") },
                    icon = {
                        Icon(
                            imageVector = if (kind == "movie") Icons.Default.Movie else Icons.Default.Tv,
                            contentDescription = null,
                            tint = WearPalette.Accent
                        )
                    },
                    colors = ChipDefaults.secondaryChipColors()
                )
            }
        } else if (settings == null) {
            item {
                Text(
                    text = "Loading services...",
                    style = MaterialTheme.typography.caption1,
                    color = WearPalette.SecondaryText,
                    textAlign = TextAlign.Center
                )
            }
        } else if (!movieEnabled && !tvEnabled) {
            item {
                Text(
                    text = "Configure Radarr or Sonarr on your phone",
                    style = MaterialTheme.typography.caption1,
                    color = WearPalette.SecondaryText,
                    textAlign = TextAlign.Center
                )
            }
        } else {
            item {
                Text(
                    text = if (kind == "movie") "Movies" else "TV shows",
                    style = MaterialTheme.typography.caption1,
                    color = WearPalette.SecondaryText,
                    textAlign = TextAlign.Center
                )
            }
        }

        item {
            Chip(
                modifier = Modifier.fillMaxWidth(),
                onClick = { onVoiceSearch(kind) },
                enabled = canSearch,
                label = { Text("Say a title") },
                icon = { Icon(imageVector = Icons.Default.Mic, contentDescription = null) },
                colors = ChipDefaults.primaryChipColors()
            )
        }
        item {
            Chip(
                modifier = Modifier.fillMaxWidth(),
                onClick = ::launchKeyboard,
                enabled = canSearch,
                label = { Text("Type a title") },
                icon = { Icon(imageVector = Icons.Default.Keyboard, contentDescription = null) },
                colors = ChipDefaults.secondaryChipColors()
            )
        }
        errorMessage?.let { message ->
            item {
                Text(
                    text = message,
                    style = MaterialTheme.typography.caption2,
                    color = WearPalette.Warning,
                    textAlign = TextAlign.Center
                )
            }
        }
        item {
            Text(
                text = "Results already in your library are marked.",
                style = MaterialTheme.typography.caption2,
                color = WearPalette.SecondaryText,
                textAlign = TextAlign.Center
            )
        }
    }
}

// Same constants as androidx.wear.input.RemoteInputIntentHelper, inlined to avoid a new dependency.
private const val ACTION_REMOTE_INPUT = "android.support.wearable.input.action.REMOTE_INPUT"
private const val EXTRA_REMOTE_INPUTS = "android.support.wearable.input.extra.REMOTE_INPUTS"
private const val EXTRA_TITLE = "android.support.wearable.input.extra.TITLE"
private const val REMOTE_INPUT_KEY = "find_query"
