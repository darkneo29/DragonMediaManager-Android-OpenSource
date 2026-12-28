package com.example.mediamanager.ui.screens.server

import com.example.mediamanager.data.local.datastore.UnraidDisplayPreferences
import com.example.mediamanager.domain.model.UnraidCapabilities
import com.example.mediamanager.domain.model.UnraidDetailSnapshot
import com.example.mediamanager.domain.model.UnraidDockerContainer
import com.example.mediamanager.domain.model.UnraidServerInfo
import com.example.mediamanager.domain.model.UnraidStorage
import com.example.mediamanager.domain.model.UnraidVm

/** Container lists split for the "Media Stack" / "Other Containers" groups. */
data class ContainerGroups(
    val mediaStack: List<UnraidDockerContainer> = emptyList(),
    val other: List<UnraidDockerContainer> = emptyList(),
    val all: List<UnraidDockerContainer> = emptyList(),
    val runningCount: Int = 0
) {
    companion object {
        fun from(containers: List<UnraidDockerContainer>): ContainerGroups {
            val sorted = containers.sortedBy { it.displayName.lowercase() }
            return ContainerGroups(
                mediaStack = sorted.filter { it.isMediaStack },
                other = sorted.filterNot { it.isMediaStack },
                all = sorted,
                runningCount = sorted.count { it.state.isRunning }
            )
        }
    }
}

data class ServerUiState(
    val settingsLoaded: Boolean = false,
    val isConfigured: Boolean = false,
    val isLoading: Boolean = false,
    /** True only during user-initiated refresh (toolbar button or pull-to-refresh), not 10s background polls. */
    val isManualRefreshing: Boolean = false,
    /** Whole-request failure. Keep previously available values visibly stale. */
    val error: String? = null,
    val snapshot: UnraidDetailSnapshot? = null,
    val containerGroups: ContainerGroups = ContainerGroups(),
    val preferences: UnraidDisplayPreferences = UnraidDisplayPreferences(),
    val lastRefreshMillis: Long? = null,

    val busyContainerIds: Set<String> = emptySet(),
    val restartingContainerIds: Set<String> = emptySet(),
    val busyVmIds: Set<String> = emptySet(),
    val restartingVmIds: Set<String> = emptySet(),

    /** "Unraid command failed" alert. */
    val commandError: String? = null,
    /** "VM command accepted" alert for unverified VM state. */
    val commandNotice: String? = null,
    val successMessage: String? = null,

    val selectedContainer: UnraidDockerContainer? = null,
    val pendingForceStop: UnraidVm? = null
) {
    val systemInfo: UnraidServerInfo? get() = snapshot?.overview?.system?.value
    val storage: UnraidStorage? get() = snapshot?.overview?.storage?.value
    val containers: List<UnraidDockerContainer> get() = snapshot?.containers?.value.orEmpty()
    val vms: List<UnraidVm> get() = snapshot?.vms?.value.orEmpty()
    val capabilities: UnraidCapabilities get() = snapshot?.capabilities ?: UnraidCapabilities()
    val vmStateAvailable: Boolean get() = error == null && snapshot?.vms?.let { it.value != null && it.error == null } == true
    val containerStateAvailable: Boolean get() = error == null && snapshot?.containers?.let { it.value != null && it.error == null } == true

    fun canForceStop(vm: UnraidVm): Boolean =
        vmStateAvailable && vm in vms && vm.id !in busyVmIds && vm.state.canForceStop &&
            capabilities.vmAction("forceStop").permitsAttempt

    /** Keep a sheet open through a transient outage, but never target a removed or changed VM. */
    internal fun updatedWith(data: UnraidDetailSnapshot): ServerUiState {
        val sections = listOf(data.overview.system, data.overview.metrics, data.overview.storage,
            data.disks, data.containers, data.vms, data.parity)
        if (sections.none { it.value != null }) {
            return copy(
                isLoading = false,
                isManualRefreshing = false,
                error = sections.firstNotNullOfOrNull { it.error } ?: "Could not connect to server",
                pendingForceStop = null
            )
        }
        val next = copy(
            isLoading = false,
            isManualRefreshing = false,
            snapshot = data,
            error = null,
            containerGroups = ContainerGroups.from(data.containers.value.orEmpty()),
            lastRefreshMillis = listOfNotNull(
                lastRefreshMillis, sections.filter { it.error == null }.mapNotNull { it.updatedAt }.maxOrNull()
            ).maxOrNull(),
            selectedContainer = selectedContainer?.let { selected ->
                if (data.containers.error != null) selected
                else data.containers.value?.firstOrNull { it.id == selected.id }
            }
        )
        return if (pendingForceStop != null && !next.canForceStop(pendingForceStop)) next.copy(pendingForceStop = null) else next
    }
}
