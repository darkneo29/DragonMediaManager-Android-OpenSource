package com.example.mediamanager.wear.ui.screens

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Mic
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.wear.compose.material.*

@Composable
fun SearchScreen(
    mediaType: String,
    onSearchSubmit: (String) -> Unit,
    onNavigateHome: () -> Unit
) {
    var hasLaunched by rememberSaveable { mutableStateOf(false) }
    var errorMessage by rememberSaveable { mutableStateOf<String?>(null) }

    val voiceLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        when (result.resultCode) {
            Activity.RESULT_OK -> {
                val spokenText = result.data
                    ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                    ?.firstOrNull()
                if (!spokenText.isNullOrBlank()) {
                    errorMessage = null
                    onSearchSubmit(spokenText.trim())
                } else {
                    errorMessage = "No speech detected. Try again."
                }
            }
            Activity.RESULT_CANCELED -> {
                errorMessage = "Voice search canceled."
            }
            else -> {
                errorMessage = "Voice recognition failed. Try again."
            }
        }
    }

    fun launchVoiceRecognition() {
        errorMessage = null
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(
                RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
            )
            putExtra(
                RecognizerIntent.EXTRA_PROMPT,
                if (mediaType == "movie") "Search for a movie" else "Search for a TV show"
            )
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, false)
        }
        try {
            voiceLauncher.launch(intent)
        } catch (_: ActivityNotFoundException) {
            errorMessage = "Voice input isn't available on this watch."
        }
    }

    LaunchedEffect(Unit) {
        if (!hasLaunched) {
            hasLaunched = true
            launchVoiceRecognition()
        }
    }

    WearListScreen(
        modifier = Modifier.fillMaxSize(),
    ) {
        item {
            ListHeader {
                Text(
                    text = if (mediaType == "movie") "Movie search" else "TV search",
                    textAlign = TextAlign.Center
                )
            }
        }
        item {
            Text(
                text = errorMessage
                    ?: if (mediaType == "movie") "Say a movie name..." else "Say a show name...",
                textAlign = TextAlign.Center,
                style = MaterialTheme.typography.body1
            )
        }
        item {
            Chip(
                modifier = Modifier.fillMaxWidth(),
                onClick = { launchVoiceRecognition() },
                label = { Text(if (errorMessage == null) "Speak title" else "Speak again") },
                icon = {
                    Icon(
                        imageVector = Icons.Default.Mic,
                        contentDescription = null
                    )
                },
                colors = ChipDefaults.primaryChipColors()
            )
        }
        item {
            Chip(
                modifier = Modifier.fillMaxWidth(),
                onClick = onNavigateHome,
                label = { Text("Home") },
                icon = {
                    Icon(
                        imageVector = Icons.Default.Home,
                        contentDescription = null
                    )
                },
                colors = ChipDefaults.secondaryChipColors()
            )
        }
    }
}
