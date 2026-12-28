package com.example.mediamanager.ui.screens.dashboard

import android.content.Context
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.mediamanager.domain.library.LibraryAnswer
import com.example.mediamanager.domain.library.LibraryAssistant
import com.example.mediamanager.domain.library.LibraryHit
import com.example.mediamanager.ui.components.adaptive.AdaptiveSupportingPaneLayout
import com.example.mediamanager.ui.components.rememberPosterImageRequest
import com.example.mediamanager.ui.screens.library.LibraryWarning
import com.example.mediamanager.ui.theme.*
import com.example.mediamanager.ui.util.LocalMediaWindowState
import com.example.mediamanager.ui.util.MediaWindowPosture
import com.example.mediamanager.util.formatFileSize
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

internal suspend fun readPosterText(context: Context, uri: Uri): List<Pair<String, Int>> =
    withContext(Dispatchers.IO) {
        val image = InputImage.fromFilePath(context, uri)
        TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS).use { reader ->
            reader.process(image).await().textBlocks.flatMap { block ->
                block.lines.map { it.text to (it.boundingBox?.height() ?: 0) }
            }
        }
    }

@Composable
internal fun LibraryAssistantScreen(
    state: HomeUiState,
    actions: HomeActions,
    retry: () -> Unit,
    initialQuery: String = "",
    close: () -> Unit
) {
    BackHandler(onBack = close)
    var query by rememberSaveable(initialQuery) { mutableStateOf(initialQuery) }
    var scanning by remember { mutableStateOf(false) }
    var hint by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val picker = rememberLauncherForActivityResult(PickVisualMedia()) { uri ->
        if (uri != null) scope.launch {
            scanning = true
            try {
                val lines = readPosterText(context, uri)
                val suggestion = withContext(Dispatchers.Default) {
                    LibraryAssistant.posterQuery(lines,
                        state.movies.asSequence().map { it.title } + state.series.asSequence().map { it.title })
                }
                if (suggestion != null) query = suggestion
                hint = if (suggestion == null) "No readable title found. Try another image."
                    else "Suggested from the image. Edit the search if needed."
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                hint = "Could not read this image. Choose another poster or type a title."
            } finally {
                scanning = false
            }
        }
    }
    val answer by produceState<LibraryAnswer?>(null, query, state.movies, state.series, state.isInitialLoad) {
        value = null
        if (state.isInitialLoad && !state.hasData) return@produceState
        if (query.isNotEmpty()) delay(160)
        value = withContext(Dispatchers.Default) { LibraryAssistant.search(query, state.movies, state.series) }
    }

    val controls: @Composable () -> Unit = {
        Column(Modifier.fillMaxWidth().padding(Spacing.md), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = close) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back", tint = TextPrimary) }
                Text("Library Assistant", style = AppTypography.Title1, color = TextPrimary)
            }
            OutlinedTextField(
                value = query,
                onValueChange = { query = it.take(500); hint = null },
                modifier = Modifier.fillMaxWidth(),
                enabled = !scanning,
                placeholder = { Text("Search titles, plots or genres") },
                singleLine = true,
                trailingIcon = {
                    if (query.isNotEmpty()) IconButton(onClick = { query = ""; hint = null }) {
                        Icon(Icons.Default.Close, "Clear search")
                    }
                }
            )
            LazyRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                items(listOf("Missing movies", "Complete shows", "Recently added", "Largest", "Unmonitored")) { example ->
                    SuggestionChip(onClick = { query = example; hint = null }, enabled = !scanning, label = { Text(example) })
                }
            }
            TextButton(enabled = !scanning, onClick = { picker.launch(PickVisualMediaRequest(PickVisualMedia.ImageOnly)) }) {
                Icon(Icons.Default.PhotoLibrary, null)
                Spacer(Modifier.width(Spacing.sm))
                Text(if (scanning) "Reading image…" else "Read a poster or screenshot")
            }
            Text(hint ?: "Search and image text recognition run on this device. Only titles in your library are shown.",
                style = AppTypography.Caption, color = TextSecondary)
            state.error?.let { LibraryWarning(it, state.isRefreshing, retry) }
        }
    }
    val posture = LocalMediaWindowState.current.posture
    BoxWithConstraints(Modifier.fillMaxSize().imePadding().background(Background)) {
        if (maxWidth >= 760.dp || posture != MediaWindowPosture.FLAT) {
            val controlsPane: @Composable (Modifier) -> Unit = { modifier ->
                Column(modifier.verticalScroll(rememberScrollState())) { controls() }
            }
            val resultsPane: @Composable (Modifier) -> Unit = { modifier ->
                AssistantResults(answer, actions, modifier)
            }
            val tabletop = posture == MediaWindowPosture.TABLETOP
            AdaptiveSupportingPaneLayout(
                primaryPane = if (tabletop) resultsPane else controlsPane,
                supportingPane = if (tabletop) controlsPane else resultsPane,
                primaryWeight = 0.45f, supportingWeight = 0.55f,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            AssistantResults(answer, actions, Modifier.fillMaxSize(), controls)
        }
    }
}

@Composable
private fun AssistantResults(
    answer: LibraryAnswer?, actions: HomeActions, modifier: Modifier, controls: (@Composable () -> Unit)? = null
) {
    LazyColumn(modifier, contentPadding = PaddingValues(bottom = Spacing.xl)) {
        if (controls != null) item(key = "controls") { controls() }
        item(key = "summary") {
            val label = when {
                answer == null -> "Searching…"
                answer.hits.isEmpty() -> "No matching titles"
                else -> buildList {
                    if (answer.movieCount > 0) add(if (answer.movieCount == 1) "1 movie" else "${answer.movieCount} movies")
                    if (answer.showCount > 0) add(if (answer.showCount == 1) "1 show" else "${answer.showCount} shows")
                    if (answer.totalBytes > 0) add(answer.totalBytes.formatFileSize())
                    if (answer.movieCount + answer.showCount > answer.hits.size) add("Showing first ${answer.hits.size}")
                }.joinToString(" · ")
            }
            Text(label, Modifier.padding(Spacing.md), style = AppTypography.Headline, color = Secondary)
        }
        items(answer?.hits.orEmpty(), key = { "${it.movie}-${it.id}" }) { hit ->
            AssistantRow(hit) {
                if (hit.movie) actions.onMovieClick(hit.id) else actions.onSeriesClick(hit.id)
            }
        }
    }
}

@Composable
private fun AssistantRow(hit: LibraryHit, open: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = open).padding(horizontal = Spacing.md, vertical = Spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.md)
    ) {
        Box(Modifier.size(46.dp, 68.dp).clip(RoundedCornerShape(6.dp)).background(CardBackground),
            contentAlignment = Alignment.Center) {
            Icon(if (hit.movie) Icons.Default.Movie else Icons.Default.Tv, null, tint = TextMuted)
            if (hit.poster != null) AsyncImage(rememberPosterImageRequest(hit.poster, 138, 204), null,
                Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        }
        Column {
            Text(hit.title, style = AppTypography.Headline, color = TextPrimary, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(listOfNotNull(if (hit.movie) "Movie" else "TV", hit.year.takeIf { it > 0 }?.toString(),
                hit.availability, hit.bytes.takeIf { it > 0 }?.formatFileSize()).joinToString(" · "),
                style = AppTypography.Caption, color = TextSecondary)
        }
    }
}
