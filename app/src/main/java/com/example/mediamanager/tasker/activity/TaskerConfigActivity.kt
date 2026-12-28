package com.example.mediamanager.tasker.activity

import android.app.Activity
import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.mediamanager.tasker.TaskerAction
import com.example.mediamanager.tasker.helper.TaskerActionHelper
import com.example.mediamanager.tasker.model.TaskerActionInput
import com.example.mediamanager.ui.components.adaptive.AdaptiveContent
import com.example.mediamanager.ui.components.adaptive.AdaptiveExposedDropdownMenu
import com.example.mediamanager.ui.theme.MediaManagerTheme
import com.example.mediamanager.ui.util.ProvideAdaptiveWindowInfo
import com.joaomgcd.taskerpluginlibrary.config.TaskerPluginConfig
import com.joaomgcd.taskerpluginlibrary.input.TaskerInput

/**
 * Configuration Activity for the Tasker plugin.
 * This is displayed when the user adds or edits the MediaManager action in Tasker.
 */
class TaskerConfigActivity : ComponentActivity(), TaskerPluginConfig<TaskerActionInput> {

    override val context: Context get() = applicationContext

    private val taskerHelper by lazy { TaskerActionHelper(this) }

    private var currentInput: TaskerActionInput = TaskerActionInput()

    override val inputForTasker: TaskerInput<TaskerActionInput>
        get() = TaskerInput(currentInput)

    override fun assignFromInput(input: TaskerInput<TaskerActionInput>) {
        currentInput = input.regular
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Load existing input from Tasker if editing
        taskerHelper.onCreate()

        setContent {
            MediaManagerTheme {
                ProvideAdaptiveWindowInfo(activity = this@TaskerConfigActivity) {
                    TaskerConfigScreen(
                        initialInput = currentInput,
                        onSave = { updatedInput ->
                            currentInput = updatedInput
                            taskerHelper.finishForTasker()
                        },
                        onCancel = {
                            setResult(Activity.RESULT_CANCELED)
                            finish()
                        }
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TaskerConfigScreen(
    initialInput: TaskerActionInput,
    onSave: (TaskerActionInput) -> Unit,
    onCancel: () -> Unit
) {
    var selectedAction by rememberSaveable { mutableStateOf(initialInput.action ?: "") }
    var movieId by rememberSaveable { mutableStateOf(initialInput.movieId ?: "") }
    var seriesId by rememberSaveable { mutableStateOf(initialInput.seriesId ?: "") }
    var tmdbId by rememberSaveable { mutableStateOf(initialInput.tmdbId ?: "") }
    var tvdbId by rememberSaveable { mutableStateOf(initialInput.tvdbId ?: "") }
    var searchQuery by rememberSaveable { mutableStateOf(initialInput.searchQuery ?: "") }
    var qualityProfileId by rememberSaveable { mutableStateOf(initialInput.qualityProfileId ?: "") }
    var rootFolderPath by rememberSaveable { mutableStateOf(initialInput.rootFolderPath ?: "") }
    var title by rememberSaveable { mutableStateOf(initialInput.title ?: "") }
    var monitored by rememberSaveable { mutableStateOf(initialInput.monitored) }
    var searchAfterAdd by rememberSaveable { mutableStateOf(initialInput.searchAfterAdd) }

    val currentAction = TaskerAction.fromDisplayName(selectedAction)
    val canSave = isTaskerActionConfigValid(
        action = currentAction,
        movieId = movieId,
        seriesId = seriesId,
        tmdbId = tmdbId,
        tvdbId = tvdbId,
        searchQuery = searchQuery,
        qualityProfileId = qualityProfileId,
        title = title
    )

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("MediaManager Action") },
                navigationIcon = {
                    IconButton(onClick = onCancel) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Cancel")
                    }
                },
                actions = {
                    IconButton(
                        onClick = {
                            val input = TaskerActionInput(
                                action = selectedAction.takeIf { it.isNotBlank() },
                                movieId = movieId.trim().takeIf { it.isNotBlank() },
                                seriesId = seriesId.trim().takeIf { it.isNotBlank() },
                                tmdbId = tmdbId.trim().takeIf { it.isNotBlank() },
                                tvdbId = tvdbId.trim().takeIf { it.isNotBlank() },
                                searchQuery = searchQuery.trim().takeIf { it.isNotBlank() },
                                qualityProfileId = qualityProfileId.trim().takeIf { it.isNotBlank() },
                                rootFolderPath = rootFolderPath.trim().takeIf { it.isNotBlank() },
                                title = title.trim().takeIf { it.isNotBlank() },
                                monitored = monitored,
                                searchAfterAdd = searchAfterAdd
                            )
                            onSave(input)
                        },
                        enabled = canSave
                    ) {
                        Icon(Icons.Default.Check, contentDescription = "Save")
                    }
                }
            )
        }
    ) { paddingValues ->
        AdaptiveContent(
            modifier = Modifier.padding(paddingValues),
            maxWidth = 720.dp
        ) { contentModifier ->
            Column(
                modifier = contentModifier
                    .padding(16.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
            // Action Selection
            ActionDropdown(
                selectedAction = selectedAction,
                onActionSelected = { selectedAction = it }
            )

            // Show current action description
            currentAction?.let { action ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant
                    )
                ) {
                    Text(
                        text = action.description,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Dynamic input fields based on selected action
            when (currentAction) {
                TaskerAction.GET_MOVIE_INFO,
                TaskerAction.TRIGGER_MOVIE_SEARCH -> {
                    OutlinedTextField(
                        value = movieId,
                        onValueChange = { movieId = it },
                        label = { Text("Movie ID") },
                        placeholder = { Text("e.g. 42 or %movie_id") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii),
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                TaskerAction.GET_SERIES_INFO,
                TaskerAction.TRIGGER_SERIES_SEARCH -> {
                    OutlinedTextField(
                        value = seriesId,
                        onValueChange = { seriesId = it },
                        label = { Text("Series ID") },
                        placeholder = { Text("e.g. 12 or %series_id") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii),
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                TaskerAction.SEARCH_MOVIES,
                TaskerAction.SEARCH_SERIES -> {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        label = { Text("Search Query") },
                        placeholder = { Text("Title or %query") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                TaskerAction.ADD_MOVIE -> {
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text("Movie Title") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = tmdbId,
                        onValueChange = { tmdbId = it },
                        label = { Text("TMDB ID") },
                        placeholder = { Text("e.g. 603 or %tmdb_id") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = qualityProfileId,
                        onValueChange = { qualityProfileId = it },
                        label = { Text("Quality Profile ID (optional)") },
                        placeholder = { Text("Default or %profile_id") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = rootFolderPath,
                        onValueChange = { rootFolderPath = it },
                        label = { Text("Root Folder Path (optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    CheckboxRow(
                        label = "Monitored",
                        checked = monitored,
                        onCheckedChange = { monitored = it }
                    )
                    CheckboxRow(
                        label = "Search after adding",
                        checked = searchAfterAdd,
                        onCheckedChange = { searchAfterAdd = it }
                    )
                }

                TaskerAction.ADD_SERIES -> {
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text("Series Title") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = tvdbId,
                        onValueChange = { tvdbId = it },
                        label = { Text("TVDB ID") },
                        placeholder = { Text("e.g. 81189 or %tvdb_id") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = qualityProfileId,
                        onValueChange = { qualityProfileId = it },
                        label = { Text("Quality Profile ID (optional)") },
                        placeholder = { Text("Default or %profile_id") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = rootFolderPath,
                        onValueChange = { rootFolderPath = it },
                        label = { Text("Root Folder Path (optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    CheckboxRow(
                        label = "Monitored",
                        checked = monitored,
                        onCheckedChange = { monitored = it }
                    )
                    CheckboxRow(
                        label = "Search for missing episodes",
                        checked = searchAfterAdd,
                        onCheckedChange = { searchAfterAdd = it }
                    )
                }

                // Actions that don't need additional input
                TaskerAction.GET_MOVIE_COUNT,
                TaskerAction.GET_SERIES_COUNT,
                TaskerAction.GET_DOWNLOAD_QUEUE,
                TaskerAction.GET_WANTED_COUNT,
                TaskerAction.REFRESH_MOVIES,
                TaskerAction.REFRESH_SERIES,
                TaskerAction.TEST_CONNECTION,
                TaskerAction.GET_SUBTITLE_GAP_COUNT,
                TaskerAction.SEARCH_ALL_MISSING_SUBTITLES,
                TaskerAction.GET_SUBTITLE_WANTED_LIST -> {
                    Text(
                        text = "This action doesn't require additional configuration.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                null -> {
                    Text(
                        text = "Please select an action above.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ActionDropdown(
    selectedAction: String,
    onActionSelected: (String) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }

    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = { expanded = it }
    ) {
        OutlinedTextField(
            value = selectedAction.ifBlank { "Select an action" },
            onValueChange = {},
            readOnly = true,
            label = { Text("Action") },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
            modifier = Modifier
                .fillMaxWidth()
                .menuAnchor(MenuAnchorType.PrimaryNotEditable)
        )
        AdaptiveExposedDropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false }
        ) {
            // Group actions by category
            Text(
                text = "Movies",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
            )
            listOf(
                TaskerAction.GET_MOVIE_COUNT,
                TaskerAction.GET_MOVIE_INFO,
                TaskerAction.SEARCH_MOVIES,
                TaskerAction.ADD_MOVIE,
                TaskerAction.TRIGGER_MOVIE_SEARCH,
                TaskerAction.REFRESH_MOVIES
            ).forEach { action ->
                DropdownMenuItem(
                    text = { Text(action.displayName) },
                    onClick = {
                        onActionSelected(action.displayName)
                        expanded = false
                    }
                )
            }

            Text(
                text = "TV Shows",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
            )
            listOf(
                TaskerAction.GET_SERIES_COUNT,
                TaskerAction.GET_SERIES_INFO,
                TaskerAction.SEARCH_SERIES,
                TaskerAction.ADD_SERIES,
                TaskerAction.TRIGGER_SERIES_SEARCH,
                TaskerAction.REFRESH_SERIES
            ).forEach { action ->
                DropdownMenuItem(
                    text = { Text(action.displayName) },
                    onClick = {
                        onActionSelected(action.displayName)
                        expanded = false
                    }
                )
            }

            Text(
                text = "Downloads & System",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
            )
            listOf(
                TaskerAction.GET_DOWNLOAD_QUEUE,
                TaskerAction.GET_WANTED_COUNT,
                TaskerAction.TEST_CONNECTION
            ).forEach { action ->
                DropdownMenuItem(
                    text = { Text(action.displayName) },
                    onClick = {
                        onActionSelected(action.displayName)
                        expanded = false
                    }
                )
            }

            Text(
                text = "Subtitles",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
            )
            listOf(
                TaskerAction.GET_SUBTITLE_GAP_COUNT,
                TaskerAction.SEARCH_ALL_MISSING_SUBTITLES,
                TaskerAction.GET_SUBTITLE_WANTED_LIST
            ).forEach { action ->
                DropdownMenuItem(
                    text = { Text(action.displayName) },
                    onClick = {
                        onActionSelected(action.displayName)
                        expanded = false
                    }
                )
            }
        }
    }
}

@Composable
fun CheckboxRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) },
        verticalAlignment = Alignment.CenterVertically
    ) {
        Checkbox(
            checked = checked,
            onCheckedChange = onCheckedChange
        )
        Text(text = label)
    }
}

internal fun isValidTaskerIdOrVariable(raw: String): Boolean {
    val trimmed = raw.trim()
    if (trimmed.isEmpty()) return false
    return trimmed.toIntOrNull() != null || trimmed.contains('%')
}

internal fun isTaskerActionConfigValid(
    action: TaskerAction?,
    movieId: String = "",
    seriesId: String = "",
    tmdbId: String = "",
    tvdbId: String = "",
    searchQuery: String = "",
    qualityProfileId: String = "",
    title: String = ""
): Boolean {
    val validOptionalProfile = qualityProfileId.isBlank() || isValidTaskerIdOrVariable(qualityProfileId)
    return when (action) {
        null -> false
        TaskerAction.GET_MOVIE_INFO,
        TaskerAction.TRIGGER_MOVIE_SEARCH -> isValidTaskerIdOrVariable(movieId)
        TaskerAction.GET_SERIES_INFO,
        TaskerAction.TRIGGER_SERIES_SEARCH -> isValidTaskerIdOrVariable(seriesId)
        TaskerAction.SEARCH_MOVIES,
        TaskerAction.SEARCH_SERIES -> searchQuery.isNotBlank()
        TaskerAction.ADD_MOVIE -> title.isNotBlank() && isValidTaskerIdOrVariable(tmdbId) && validOptionalProfile
        TaskerAction.ADD_SERIES -> title.isNotBlank() && isValidTaskerIdOrVariable(tvdbId) && validOptionalProfile
        TaskerAction.GET_MOVIE_COUNT,
        TaskerAction.GET_SERIES_COUNT,
        TaskerAction.GET_DOWNLOAD_QUEUE,
        TaskerAction.GET_WANTED_COUNT,
        TaskerAction.REFRESH_MOVIES,
        TaskerAction.REFRESH_SERIES,
        TaskerAction.TEST_CONNECTION,
        TaskerAction.GET_SUBTITLE_GAP_COUNT,
        TaskerAction.SEARCH_ALL_MISSING_SUBTITLES,
        TaskerAction.GET_SUBTITLE_WANTED_LIST -> true
    }
}
