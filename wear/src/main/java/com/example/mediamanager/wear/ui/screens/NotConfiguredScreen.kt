package com.example.mediamanager.wear.ui.screens

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.wear.compose.material.*
import com.example.mediamanager.wear.data.repository.WearSettingsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class NotConfiguredViewModel @Inject constructor(
    settingsRepository: WearSettingsRepository
) : ViewModel() {
    private val _isConfigured = MutableStateFlow(false)
    val isConfigured: StateFlow<Boolean> = _isConfigured

    init {
        viewModelScope.launch {
            settingsRepository.settings.collect { settings ->
                _isConfigured.value = settings.isConfigured
            }
        }
    }
}

@Composable
fun NotConfiguredScreen(
    onConfigured: () -> Unit,
    viewModel: NotConfiguredViewModel = hiltViewModel()
) {
    val isConfigured by viewModel.isConfigured.collectAsStateWithLifecycle()

    LaunchedEffect(isConfigured) {
        if (isConfigured) {
            onConfigured()
        }
    }

    WearListScreen(
        modifier = Modifier.fillMaxSize(),
    ) {
        item {
            Icon(
                imageVector = Icons.Default.PhoneAndroid,
                contentDescription = null,
                modifier = Modifier.size(32.dp),
                tint = MaterialTheme.colors.primary
            )
        }
        item {
            Text(
                text = "Waiting for phone",
                textAlign = TextAlign.Center,
                style = MaterialTheme.typography.title3
            )
        }
        item {
            Text(
                text = "Save a server in Media Manager on your paired phone.",
                textAlign = TextAlign.Center,
                style = MaterialTheme.typography.body2
            )
        }
    }
}
