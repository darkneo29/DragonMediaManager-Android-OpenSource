package com.example.mediamanager.ui.screens.management

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Refresh
import com.example.mediamanager.ui.components.adaptive.AdaptiveAlertDialog
import com.example.mediamanager.ui.components.adaptive.AdaptiveSupportingPaneLayout
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.mediamanager.data.local.datastore.ServiceInstance
import com.example.mediamanager.domain.model.ArrService
import com.example.mediamanager.domain.model.ArrServiceConfig
import com.example.mediamanager.domain.model.ConfigKind
import com.example.mediamanager.domain.model.ManualImportItem
import com.example.mediamanager.domain.model.RadarrCollection
import com.example.mediamanager.ui.components.adaptive.AdaptiveContent
import com.example.mediamanager.ui.theme.AppTypography
import com.example.mediamanager.ui.theme.Background
import com.example.mediamanager.ui.theme.TextPrimary
import com.example.mediamanager.ui.util.LocalMediaWindowState
import com.example.mediamanager.ui.util.MediaWindowPosture
import com.example.mediamanager.util.formatFileSize

private enum class ManagementTab(val label: String) {
    INSTANCES("Instances"),
    COLLECTIONS("Collections"),
    IMPORT("Manual import"),
    INDEXERS("Indexers"),
    CLIENTS("Download clients")
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ArrManagementScreen(
    onBackClick: () -> Unit,
    viewModel: ArrManagementViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    val snackbar = remember { SnackbarHostState() }
    val windowState = LocalMediaWindowState.current

    LaunchedEffect(state.message, state.error) {
        (state.error ?: state.message)?.let {
            snackbar.showSnackbar(it)
            viewModel.clearNotice()
        }
    }

    Scaffold(
        containerColor = Background,
        topBar = {
            TopAppBar(
                title = { Text("Radarr & Sonarr Management", style = AppTypography.Title2, color = TextPrimary) },
                navigationIcon = {
                    IconButton(onClick = onBackClick) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = TextPrimary)
                    }
                },
                actions = {
                    IconButton(onClick = viewModel::refresh) {
                        Icon(Icons.Default.Refresh, contentDescription = "Refresh", tint = TextPrimary)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Background)
            )
        },
        snackbarHost = { SnackbarHost(snackbar) }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            ScrollableTabRow(
                selectedTabIndex = selectedTab,
                containerColor = Background
            ) {
                ManagementTab.entries.forEachIndexed { index, tab ->
                    Tab(
                        selected = selectedTab == index,
                        onClick = { selectedTab = index },
                        text = { Text(tab.label) }
                    )
                }
            }
            BoxWithConstraints(Modifier.fillMaxSize()) {
                val useTwoPane = maxWidth >= 720.dp || windowState.posture != MediaWindowPosture.FLAT
                when (ManagementTab.entries[selectedTab]) {
                    ManagementTab.INSTANCES -> InstancesContent(state, viewModel, useTwoPane)
                    ManagementTab.COLLECTIONS -> AdaptiveContent(maxWidth = 1000.dp) { contentModifier ->
                        CollectionsContent(state.collections, state.isLoading, viewModel::updateCollection, contentModifier)
                    }
                    ManagementTab.IMPORT -> ImportContent(state, viewModel, useTwoPane)
                    ManagementTab.INDEXERS -> AdaptiveContent(maxWidth = 1000.dp) { contentModifier ->
                        ConfigContent(
                            kind = ConfigKind.INDEXER,
                            state = state,
                            configs = state.indexers,
                            viewModel = viewModel,
                            modifier = contentModifier
                        )
                    }
                    ManagementTab.CLIENTS -> AdaptiveContent(maxWidth = 1000.dp) { contentModifier ->
                        ConfigContent(
                            kind = ConfigKind.DOWNLOAD_CLIENT,
                            state = state,
                            configs = state.downloadClients,
                            viewModel = viewModel,
                            modifier = contentModifier
                        )
                    }
                }
                if (state.isWorking) {
                    CircularProgressIndicator(Modifier.align(Alignment.Center))
                }
            }
        }
    }
}

@Composable
private fun InstancesContent(state: ArrManagementUiState, viewModel: ArrManagementViewModel, useTwoPane: Boolean) {
    var editing by remember { mutableStateOf<Pair<ArrService, ServiceInstance?>?>(null) }
    if (useTwoPane) {
        AdaptiveSupportingPaneLayout(
            modifier = Modifier.fillMaxSize(),
            primaryWeight = 0.5f,
            supportingWeight = 0.5f,
            primaryPane = { paneModifier ->
                LazyColumn(
                    modifier = paneModifier,
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item(key = "instances-desc", contentType = "description") {
                        Text("Switch between multiple servers without re-entering credentials.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    item(key = "radarr-header", contentType = "section_header") {
                        InstanceHeader("Radarr instances") { editing = ArrService.RADARR to null }
                    }
                    items(state.radarrInstances, key = { "radarr-${it.id}" }, contentType = { "instance_card" }) { instance ->
                        InstanceCard(
                            instance = instance,
                            active = instance.id == state.activeRadarrInstanceId,
                            onSelect = { viewModel.selectInstance(ArrService.RADARR, instance.id) },
                            onEdit = { editing = ArrService.RADARR to instance },
                            onDelete = { viewModel.deleteInstance(ArrService.RADARR, instance.id) }
                        )
                    }
                }
            },
            supportingPane = { paneModifier ->
                LazyColumn(
                    modifier = paneModifier,
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item(key = "sonarr-header", contentType = "section_header") {
                        InstanceHeader("Sonarr instances") { editing = ArrService.SONARR to null }
                    }
                    items(state.sonarrInstances, key = { "sonarr-${it.id}" }, contentType = { "instance_card" }) { instance ->
                        InstanceCard(
                            instance = instance,
                            active = instance.id == state.activeSonarrInstanceId,
                            onSelect = { viewModel.selectInstance(ArrService.SONARR, instance.id) },
                            onEdit = { editing = ArrService.SONARR to instance },
                            onDelete = { viewModel.deleteInstance(ArrService.SONARR, instance.id) }
                        )
                    }
                }
            }
        )
    } else {
        AdaptiveContent(maxWidth = 1000.dp) { contentModifier ->
            LazyColumn(
                modifier = contentModifier,
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item(key = "instances-desc", contentType = "description") {
                    Text("Switch between multiple servers without re-entering credentials.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                item(key = "radarr-header", contentType = "section_header") {
                    InstanceHeader("Radarr instances") { editing = ArrService.RADARR to null }
                }
                items(state.radarrInstances, key = { "radarr-${it.id}" }, contentType = { "instance_card" }) { instance ->
                    InstanceCard(
                        instance = instance,
                        active = instance.id == state.activeRadarrInstanceId,
                        onSelect = { viewModel.selectInstance(ArrService.RADARR, instance.id) },
                        onEdit = { editing = ArrService.RADARR to instance },
                        onDelete = { viewModel.deleteInstance(ArrService.RADARR, instance.id) }
                    )
                }
                item(key = "sonarr-header", contentType = "section_header") {
                    InstanceHeader("Sonarr instances") { editing = ArrService.SONARR to null }
                }
                items(state.sonarrInstances, key = { "sonarr-${it.id}" }, contentType = { "instance_card" }) { instance ->
                    InstanceCard(
                        instance = instance,
                        active = instance.id == state.activeSonarrInstanceId,
                        onSelect = { viewModel.selectInstance(ArrService.SONARR, instance.id) },
                        onEdit = { editing = ArrService.SONARR to instance },
                        onDelete = { viewModel.deleteInstance(ArrService.SONARR, instance.id) }
                    )
                }
            }
        }
    }
    editing?.let { (service, instance) ->
        InstanceDialog(
            service = service,
            instance = instance,
            onDismiss = { editing = null },
            onSave = { name, url, key ->
                viewModel.saveInstance(service, instance?.id, name, url, key)
                editing = null
            }
        )
    }
}

@Composable
private fun InstanceHeader(title: String, onAdd: () -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text(title, style = MaterialTheme.typography.titleMedium)
        TextButton(onClick = onAdd) {
            Icon(Icons.Default.Add, contentDescription = null)
            Text("Add")
        }
    }
}

@Composable
private fun InstanceCard(
    instance: ServiceInstance,
    active: Boolean,
    onSelect: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    Card(Modifier.fillMaxWidth().clickable(onClick = onSelect)) {
        Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(instance.name, style = MaterialTheme.typography.titleMedium)
                Text(instance.url, maxLines = 1, overflow = TextOverflow.Ellipsis, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(if (active) "Active" else "Tap to activate", color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
            }
            IconButton(onClick = onEdit) { Icon(Icons.Default.Edit, contentDescription = "Edit") }
            IconButton(onClick = onDelete) { Icon(Icons.Default.Delete, contentDescription = "Delete") }
        }
    }
}

@Composable
private fun InstanceDialog(
    service: ArrService,
    instance: ServiceInstance?,
    onDismiss: () -> Unit,
    onSave: (String, String, String) -> Unit
) {
    var name by rememberSaveable(instance?.id) { mutableStateOf(instance?.name.orEmpty()) }
    var url by rememberSaveable(instance?.id) { mutableStateOf(instance?.url.orEmpty()) }
    var apiKey by rememberSaveable(instance?.id) { mutableStateOf(instance?.apiKey.orEmpty()) }
    AdaptiveAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("${if (instance == null) "Add" else "Edit"} ${service.label}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(name, { name = it }, label = { Text("Instance name") }, singleLine = true)
                OutlinedTextField(url, { url = it }, label = { Text("Server URL") }, singleLine = true)
                OutlinedTextField(
                    apiKey, { apiKey = it }, label = { Text("API key") }, singleLine = true,
                    visualTransformation = PasswordVisualTransformation()
                )
                Text("The connection is tested before saving.", style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = { TextButton(onClick = { onSave(name, url, apiKey) }) { Text("Test & save") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun CollectionsContent(
    collections: List<RadarrCollection>,
    isLoading: Boolean,
    onUpdate: (RadarrCollection) -> Unit,
    modifier: Modifier = Modifier
) {
    var editing by remember { mutableStateOf<RadarrCollection?>(null) }
    if (collections.isEmpty() && !isLoading) {
        Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("No Radarr collections found", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    } else LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        items(collections, key = { it.id }, contentType = { "collection_card" }) { collection ->
            Card(Modifier.fillMaxWidth()) {
                Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(collection.title, style = MaterialTheme.typography.titleMedium)
                        Text("${collection.movieCount} movies", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        if (collection.overview.isNotBlank()) Text(collection.overview, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                    Switch(collection.monitored, { onUpdate(collection.copy(monitored = it)) })
                    IconButton(onClick = { editing = collection }) { Icon(Icons.Default.Edit, contentDescription = "Edit") }
                }
            }
        }
    }
    editing?.let { collection ->
        CollectionDialog(collection, { editing = null }) {
            onUpdate(it)
            editing = null
        }
    }
}

@Composable
private fun CollectionDialog(collection: RadarrCollection, onDismiss: () -> Unit, onSave: (RadarrCollection) -> Unit) {
    var qualityId by rememberSaveable(collection.id) { mutableStateOf(collection.qualityProfileId.toString()) }
    var root by rememberSaveable(collection.id) { mutableStateOf(collection.rootFolderPath) }
    AdaptiveAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(collection.title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(qualityId, { qualityId = it.filter(Char::isDigit) }, label = { Text("Quality profile ID") })
                OutlinedTextField(root, { root = it }, label = { Text("Root folder") })
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(collection.copy(qualityProfileId = qualityId.toIntOrNull() ?: 0, rootFolderPath = root)) }) {
                Text("Save")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ImportContent(state: ArrManagementUiState, viewModel: ArrManagementViewModel, useTwoPane: Boolean) {
    val controls: @Composable (Modifier) -> Unit = { mod ->
        Column(mod.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            ServiceSelector(state.importService, viewModel::setImportService)
            OutlinedTextField(
                value = state.importFolder,
                onValueChange = viewModel::setImportFolder,
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Folder path on ${state.importService.label}") },
                placeholder = { Text("/downloads/complete") },
                singleLine = true
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(onClick = viewModel::scanImportFolder, enabled = !state.isWorking) { Text("Scan folder") }
                OutlinedButton(
                    onClick = viewModel::importSelected,
                    enabled = state.selectedImportPaths.isNotEmpty() && !state.isWorking
                ) { Text("Import ${state.selectedImportPaths.size} selected") }
            }
        }
    }
    val importList: @Composable (Modifier) -> Unit = { mod ->
        LazyColumn(
            modifier = mod,
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(state.imports, key = { it.path }, contentType = { "manual_import_item" }) { item ->
                ManualImportCard(item, item.path in state.selectedImportPaths) { viewModel.toggleImport(item.path) }
            }
        }
    }
    if (useTwoPane) {
        AdaptiveSupportingPaneLayout(
            modifier = Modifier.fillMaxSize(),
            primaryWeight = 0.40f,
            supportingWeight = 0.60f,
            primaryPane = { paneModifier -> controls(paneModifier.verticalScroll(rememberScrollState())) },
            supportingPane = { paneModifier -> importList(paneModifier) }
        )
    } else {
        AdaptiveContent(maxWidth = 1000.dp) { contentModifier ->
            Column(contentModifier) {
                controls(Modifier.fillMaxWidth())
                importList(Modifier.weight(1f).fillMaxWidth())
            }
        }
    }
}

@Composable
private fun ManualImportCard(item: ManualImportItem, selected: Boolean, onToggle: () -> Unit) {
    Card(Modifier.fillMaxWidth().clickable(onClick = onToggle)) {
        Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Checkbox(selected, onCheckedChange = { onToggle() })
            Column(Modifier.weight(1f)) {
                Text(item.name, style = MaterialTheme.typography.titleSmall)
                Text(
                    listOfNotNull(item.mediaTitle.takeIf(String::isNotBlank), item.quality.takeIf(String::isNotBlank), item.size.takeIf { it > 0 }?.formatFileSize()).joinToString(" • "),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (item.rejections.isNotEmpty()) Text(item.rejections.joinToString("; "), color = MaterialTheme.colorScheme.error)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ConfigContent(
    kind: ConfigKind,
    state: ArrManagementUiState,
    configs: List<ArrServiceConfig>,
    viewModel: ArrManagementViewModel,
    modifier: Modifier = Modifier
) {
    val shown = remember(configs, state.configService) {
        configs.filter { it.service == state.configService }
    }
    Column(modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.Start),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ServiceSelector(state.configService, viewModel::setConfigService)
            OutlinedButton(onClick = { viewModel.testAll(kind, state.configService) }, enabled = !state.isWorking) {
                Text("Test all")
            }
        }
        LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            items(shown, key = { "${it.service}-${it.kind}-${it.id}" }, contentType = { "config_card" }) { config ->
                ConfigCard(config, viewModel::updateConfig)
            }
        }
    }
}

@Composable
private fun ConfigCard(config: ArrServiceConfig, onUpdate: (ArrServiceConfig, Boolean, Int) -> Unit) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(config.name, style = MaterialTheme.typography.titleMedium)
                    Text(
                        listOf(config.implementation, config.protocol).filter(String::isNotBlank).joinToString(" • "),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(config.enabled, { onUpdate(config, it, config.priority) })
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Priority ${config.priority}", Modifier.weight(1f))
                OutlinedButton(onClick = { onUpdate(config, config.enabled, (config.priority - 1).coerceAtLeast(1)) }) { Text("−") }
                Spacer(Modifier.width(8.dp))
                OutlinedButton(onClick = { onUpdate(config, config.enabled, config.priority + 1) }) { Text("+") }
            }
            if (config.kind == ConfigKind.INDEXER) {
                Text(
                    listOfNotNull(
                        "RSS".takeIf { config.supportsRss },
                        "Automatic".takeIf { config.supportsAutomaticSearch },
                        "Interactive".takeIf { config.supportsInteractiveSearch }
                    ).joinToString(" • ").ifBlank { "Search modes disabled" },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ServiceSelector(selected: ArrService, onSelect: (ArrService) -> Unit) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        ArrService.entries.forEach { service ->
            FilterChip(selected == service, { onSelect(service) }, label = { Text(service.label) })
        }
    }
}
