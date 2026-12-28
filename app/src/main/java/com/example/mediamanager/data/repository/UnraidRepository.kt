package com.example.mediamanager.data.repository

import com.example.mediamanager.data.local.datastore.SettingsDataStore
import com.example.mediamanager.data.remote.api.UnraidApiService
import com.example.mediamanager.data.remote.api.UnraidConnection
import com.example.mediamanager.data.remote.api.UnraidException
import com.example.mediamanager.data.remote.api.UnraidGraphQLClient
import com.example.mediamanager.data.remote.api.UnraidQueries
import com.example.mediamanager.data.remote.dto.UnraidApiVersionResponse
import com.example.mediamanager.data.remote.dto.UnraidArrayData
import com.example.mediamanager.data.remote.dto.UnraidContainerSummaryResponse
import com.example.mediamanager.data.remote.dto.UnraidDisksResponse
import com.example.mediamanager.data.remote.dto.UnraidDockerActionResponse
import com.example.mediamanager.data.remote.dto.UnraidDockerData
import com.example.mediamanager.data.remote.dto.UnraidHardwareResponse
import com.example.mediamanager.data.remote.dto.UnraidLogsResponse
import com.example.mediamanager.data.remote.dto.UnraidMetricsResponse
import com.example.mediamanager.data.remote.dto.UnraidParityResponse
import com.example.mediamanager.data.remote.dto.UnraidPermissionsResponse
import com.example.mediamanager.data.remote.dto.UnraidSchemaResponse
import com.example.mediamanager.data.remote.dto.UnraidStorageResponse
import com.example.mediamanager.data.remote.dto.UnraidSystemInfoData
import com.example.mediamanager.data.remote.dto.UnraidVmActionResponse
import com.example.mediamanager.data.remote.dto.UnraidVmsResponse
import com.example.mediamanager.domain.mapper.UnraidMapper.toDomain
import com.example.mediamanager.domain.mapper.UnraidSectionParser
import com.example.mediamanager.domain.model.ServerStatus
import com.example.mediamanager.domain.model.UnraidArray
import com.example.mediamanager.domain.model.UnraidCapabilities
import com.example.mediamanager.domain.model.UnraidConnectionInfo
import com.example.mediamanager.domain.model.UnraidContainer
import com.example.mediamanager.domain.model.UnraidContainerLogs
import com.example.mediamanager.domain.model.UnraidContainerStats
import com.example.mediamanager.domain.model.UnraidContainerSummary
import com.example.mediamanager.domain.model.UnraidDetailSnapshot
import com.example.mediamanager.domain.model.UnraidOverview
import com.example.mediamanager.domain.model.UnraidParityCheck
import com.example.mediamanager.domain.model.UnraidSection
import com.example.mediamanager.domain.model.UnraidSystemInfo
import com.example.mediamanager.domain.model.UnraidVmAction
import com.example.mediamanager.domain.model.UnraidVmCommandResult
import com.example.mediamanager.domain.model.UnraidVmState
import com.example.mediamanager.util.Resource
import com.google.gson.Gson
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import java.lang.reflect.Type
import java.util.Collections
import javax.inject.Inject
import javax.inject.Singleton

interface UnraidRepository {
    suspend fun testConnection(baseUrl: String, apiKey: String): Resource<Boolean>
    suspend fun getSystemInfo(): Resource<UnraidSystemInfo>
    suspend fun getArrayStatus(): Resource<UnraidArray>
    suspend fun getContainers(): Resource<List<UnraidContainer>>
    suspend fun getFullServerStatus(): Resource<ServerStatus>
    suspend fun startContainer(containerId: String): Resource<Boolean>
    suspend fun stopContainer(containerId: String): Resource<Boolean>
    suspend fun restartContainer(containerId: String): Resource<Boolean>

    // Section-based API (iOS parity)

    /** Tests credentials with the hardware query and returns the hostname and Unraid version. */
    suspend fun testConnectionDetailed(baseUrl: String, apiKey: String): Resource<UnraidConnectionInfo>

    /** Hardware, metrics, storage and container summary, each with an independent TTL cache. */
    suspend fun fetchOverview(forceRefresh: Boolean = false, includeContainers: Boolean = true): Resource<UnraidOverview>

    /** Everything the Server screen needs. Section failures keep their last good value. */
    suspend fun fetchDetails(forceRefresh: Boolean = false): Resource<UnraidDetailSnapshot>

    suspend fun fetchCapabilities(forceRefresh: Boolean = false): Resource<UnraidCapabilities>

    /** Most recent 200 log lines for a container. */
    suspend fun fetchContainerLogs(containerId: String, forceRefresh: Boolean = false): UnraidSection<UnraidContainerLogs>

    /** Live resource metrics via the GraphQL websocket subscription. Cold; cancel to close. */
    fun containerStats(containerId: String): Flow<UnraidContainerStats>

    suspend fun resumeContainer(containerId: String): Resource<Boolean>

    /** Runs a VM mutation and polls until the expected state is observed (or reports it unverified). */
    suspend fun vmCommand(vmId: String, action: UnraidVmAction): Resource<UnraidVmCommandResult>

    suspend fun invalidateCache()
}

@Singleton
class UnraidRepositoryImpl @Inject constructor(
    private val settingsDataStore: SettingsDataStore,
    private val okHttpClient: OkHttpClient,
    private val gson: Gson
) : UnraidRepository {

    /** Section TTLs in seconds (iOS `RefreshInterval`). */
    object RefreshInterval {
        const val HARDWARE = 300L
        const val METRICS = 10L
        const val STORAGE = 30L
        const val CONTAINERS = 15L
        const val VMS = 15L
        const val DISKS = 120L
        const val CAPABILITIES = 600L
        const val PARITY = 30L
        const val LOGS = 5L
    }

    private val cacheScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    internal val readCache = UnraidReadCache(cacheScope)
    private val graphQL = UnraidGraphQLClient(okHttpClient, gson) { connection, seconds ->
        cacheScope.launch { readCache.recordRateLimit(connection, seconds) }
    }

    @Volatile private var capabilityState: Pair<UnraidConnection, UnraidCapabilities>? = null
    private val absentRestart: MutableSet<UnraidConnection> = Collections.synchronizedSet(mutableSetOf())
    private val activeCommands: MutableSet<String> = Collections.synchronizedSet(mutableSetOf())

    internal var verificationAttempts = 30
    internal var verificationIntervalMillis = 2_000L

    // MARK: - Connection

    private suspend fun requestContext(): UnraidConnection {
        val settings = settingsDataStore.apiSettings.first()
        if (!settings.isUnraidConfigured) throw UnraidException.NotConfigured()
        return UnraidConnection(UnraidGraphQLClient.graphQLUrl(settings.unraidUrl), settings.unraidApiKey.trim())
    }

    private suspend fun <T> execute(
        context: UnraidConnection,
        query: String,
        type: Type,
        variables: Map<String, Any?> = emptyMap(),
        timeoutSeconds: Long = 15
    ): T = graphQL.execute(context, query, type, variables, timeoutSeconds)

    private suspend inline fun <reified T> execute(
        context: UnraidConnection,
        query: String,
        variables: Map<String, Any?> = emptyMap(),
        timeoutSeconds: Long = 15
    ): T = execute(context, query, T::class.java, variables, timeoutSeconds)

    /**
     * Reads one section through the TTL cache. Failures return the last good value with the error
     * attached; only caller cancellation propagates.
     */
    private suspend fun <T> readSection(
        name: String,
        query: String,
        type: Class<T>,
        ttlSeconds: Long,
        force: Boolean,
        context: UnraidConnection,
        variables: Map<String, Any?> = emptyMap(),
        cache: UnraidReadCache = readCache,
        validate: (T) -> Unit = {}
    ): UnraidSection<T> {
        return try {
            val payload = cache.get(name, context, ttlSeconds * 1000, force) {
                // Validate nullable GraphQL resolvers before replacing the last good reading.
                execute<T>(context, query, type, variables).also(validate)
            }
            @Suppress("UNCHECKED_CAST")
            UnraidSection(value = payload.value as T, updatedAt = payload.updatedAt)
        } catch (e: Exception) {
            if (e is CancellationException && !currentCoroutineContext().isActive) throw e
            val previous = cache.previous(name, context)
            @Suppress("UNCHECKED_CAST")
            UnraidSection(
                value = previous?.value as T?,
                updatedAt = previous?.updatedAt,
                error = if (e is CancellationException) "Request was interrupted. Refresh to retry." else errorMessage(e),
                connectionUnavailable = UnraidGraphQLClient.isConnectivityFailure(e)
            )
        }
    }

    private fun errorMessage(e: Throwable, fallback: String = "Request failed"): String = e.message ?: fallback

    private inline fun <T> resource(block: () -> T): Resource<T> = try {
        Resource.Success(block())
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Resource.Error(errorMessage(e))
    }

    // MARK: - Sections

    override suspend fun testConnectionDetailed(baseUrl: String, apiKey: String): Resource<UnraidConnectionInfo> =
        resource {
            val context = UnraidConnection(UnraidGraphQLClient.graphQLUrl(baseUrl), apiKey.trim())
            val response: UnraidHardwareResponse = execute(context, UnraidQueries.HARDWARE)
            val info = response.info ?: throw UnraidException.ConnectionFailed()
            UnraidConnectionInfo(
                hostname = info.os?.hostname ?: "Unknown",
                version = response.vars?.version ?: "Unknown",
                // The draft can refer to a different server. Do not evict the current server's
                // readings or install the draft's permissions until it has actually been saved.
                capabilities = capabilities(context, force = true, cache = UnraidReadCache(cacheScope))
            )
        }

    override suspend fun fetchOverview(forceRefresh: Boolean, includeContainers: Boolean): Resource<UnraidOverview> =
        resource { overview(requestContext(), forceRefresh, includeContainers) }

    private suspend fun overview(
        context: UnraidConnection,
        force: Boolean,
        includeContainers: Boolean
    ): UnraidOverview =
        coroutineScope {
            val hardware = async {
                readSection("hardware", UnraidQueries.HARDWARE, UnraidHardwareResponse::class.java, RefreshInterval.HARDWARE, force, context) {
                    if (it.info == null) throw UnraidException.FeatureUnavailable("Hardware information unavailable.")
                }
            }
            val metrics = async {
                readSection("metrics", UnraidQueries.METRICS, UnraidMetricsResponse::class.java, RefreshInterval.METRICS, force, context) {
                    if (it.metrics?.cpu?.percentTotal == null && it.metrics?.memory?.total == null) {
                        throw UnraidException.FeatureUnavailable("Metrics are not available from this server.")
                    }
                }
            }
            val storage = async {
                readSection("storage", UnraidQueries.STORAGE, UnraidStorageResponse::class.java, RefreshInterval.STORAGE, force, context) {
                    if (it.array == null) throw UnraidException.FeatureUnavailable("Array information unavailable.")
                }
            }
            val containers = async {
                if (!includeContainers) UnraidSection()
                else readSection(
                    "containerSummary", UnraidQueries.CONTAINER_SUMMARY, UnraidContainerSummaryResponse::class.java,
                    RefreshInterval.CONTAINERS, force, context
                ) { response ->
                    validateWorkloads("Docker", response.docker?.containers) { it.id }
                }.map { response ->
                    response.docker?.containers.orEmpty().map {
                        UnraidContainerSummary(it.id.orEmpty(), com.example.mediamanager.domain.model.UnraidContainerState.fromApi(it.state))
                    }
                }
            }
            val h = hardware.await()
            val m = metrics.await()
            val s = storage.await()
            val currentMetrics = if (m.error == null) m.value?.metrics else null
            val metricSection = m.mapNotNull { UnraidSectionParser.metrics(it.metrics) }
            UnraidOverview(
                system = h.map { UnraidSectionParser.systemInfo(it, currentMetrics) },
                metrics = metricSection,
                storage = s.mapNotNull { response -> response.array?.let { UnraidSectionParser.storage(it.state, it.capacity) } },
                containers = containers.await()
            )
        }

    override suspend fun fetchCapabilities(forceRefresh: Boolean): Resource<UnraidCapabilities> =
        resource { capabilities(requestContext(), forceRefresh) }

    private suspend fun capabilities(
        context: UnraidConnection,
        force: Boolean,
        cache: UnraidReadCache = readCache
    ): UnraidCapabilities = coroutineScope {
        val schema = async {
            readSection(
                "schema", UnraidQueries.SCHEMA, UnraidSchemaResponse::class.java,
                RefreshInterval.CAPABILITIES, force, context, cache = cache
            )
        }
        val permissions = async {
            readSection(
                "permissions", UnraidQueries.PERMISSIONS, UnraidPermissionsResponse::class.java,
                RefreshInterval.CAPABILITIES, force, context, cache = cache
            )
        }
        val s = schema.await()
        val p = permissions.await()
        val issues = mutableListOf<String>()
        s.error?.let { issues += "Schema discovery: $it" }
        p.error?.let { issues += "Permission discovery: $it" }
        val parsedSchema = if (s.error == null) UnraidSectionParser.schema(s.value?.schema) else null
        var apiVersion: String? = null
        if (parsedSchema?.supports("CoreVersions", "api") != false) {
            val version = readSection(
                "apiVersion", UnraidQueries.API_VERSION, UnraidApiVersionResponse::class.java,
                RefreshInterval.CAPABILITIES, force, context, cache = cache
            )
            apiVersion = version.value?.info?.versions?.core?.api
            version.error?.let { issues += "API version: $it" }
        }
        val result = UnraidCapabilities(
            schema = parsedSchema,
            identity = if (p.error == null) UnraidSectionParser.identity(p.value?.me) else null,
            apiVersion = apiVersion,
            issues = issues
        )
        if (cache === readCache) {
            if (force || parsedSchema?.supports("DockerMutations", "restart") == true) absentRestart.remove(context)
            capabilityState = context to result
        }
        result
    }

    override suspend fun fetchDetails(forceRefresh: Boolean): Resource<UnraidDetailSnapshot> = resource {
        val context = requestContext()
        coroutineScope {
            // Capacity changes faster than inventory and must survive a failed disk resolver.
            val overview = async { overview(context, forceRefresh, includeContainers = false) }
            val disks = async {
                readSection("disks", UnraidQueries.DISKS, UnraidDisksResponse::class.java, RefreshInterval.DISKS, forceRefresh, context) {
                    if (it.array?.disks == null && it.array?.parities == null && it.array?.caches == null && it.array?.boot == null) {
                        throw UnraidException.FeatureUnavailable("Disk inventory unavailable.")
                    }
                }
            }
            val containers = async {
                readSection("containers", UnraidQueries.CONTAINERS, UnraidDockerData::class.java, RefreshInterval.CONTAINERS, forceRefresh, context) { response ->
                    validateWorkloads("Docker", response.docker?.containers) { it.id }
                }
            }
            val vms = async {
                readSection("vms", UnraidQueries.VMS, UnraidVmsResponse::class.java, RefreshInterval.VMS, forceRefresh, context) { response ->
                    validateWorkloads("VM", response.vms?.domains) { it.id ?: it.uuid }
                }
            }
            val caps = async { capabilities(context, forceRefresh) }
            val capabilities = caps.await()
            val parityDeferred = async { parity(capabilities, forceRefresh, context) }
            val c = containers.await().map { data -> data.docker?.containers.orEmpty().map(UnraidSectionParser::container) }
            val disksRaw = disks.await()
            val vmSection = vms.await().mapNotNull { response -> response.vms?.domains?.map(UnraidSectionParser::vm) }
            UnraidDetailSnapshot(
                overview = overview.await().copy(
                    containers = c.map { list -> list.map { UnraidContainerSummary(it.id, it.state) } }
                ),
                disks = disksRaw.mapNotNull { response -> response.array?.let(UnraidSectionParser::array) },
                containers = c,
                vms = vmSection,
                parity = parityDeferred.await(),
                capabilities = capabilities
            )
        }
    }

    /** Empty is valid. Missing or ambiguous identities cannot safely back actionable Compose rows. */
    private fun <T : Any> validateWorkloads(service: String, rows: List<T?>?, id: (T) -> String?) {
        if (rows == null) {
            val list = if (service == "VM") "domain" else "container"
            throw UnraidException.FeatureUnavailable("$service service did not return a $list list.")
        }
        val seen = mutableSetOf<String>()
        for (row in rows) {
            val key = row?.let(id)
            if (key.isNullOrBlank() || !seen.add(key)) {
                throw UnraidException.FeatureUnavailable("$service returned a missing or duplicate ID.")
            }
        }
    }

    private suspend fun parity(capabilities: UnraidCapabilities, force: Boolean, context: UnraidConnection): UnraidSection<UnraidParityCheck> {
        val access = capabilities.access(resource = "ARRAY", type = "UnraidArray", field = "parityCheckStatus")
        if (!access.permitsAttempt) return UnraidSection.unavailable(access.explanation ?: "Parity status unavailable")
        return readSection("parity", UnraidQueries.PARITY, UnraidParityResponse::class.java, RefreshInterval.PARITY, force, context)
            .mapNotNull { response -> response.array?.parityCheckStatus?.let(UnraidSectionParser::parity) }
    }

    override suspend fun fetchContainerLogs(containerId: String, forceRefresh: Boolean): UnraidSection<UnraidContainerLogs> {
        return try {
            val context = requestContext()
            val caps = capabilities(context, false)
            val access = caps.access(resource = "DOCKER", type = "Docker", field = "logs")
            if (!access.permitsAttempt) return UnraidSection.unavailable(access.explanation ?: "Logs unavailable")
            readSection(
                "logs:$containerId", UnraidQueries.LOGS, UnraidLogsResponse::class.java, RefreshInterval.LOGS,
                forceRefresh, context, mapOf("id" to containerId)
            ) { response ->
                val logs = response.docker?.logs
                if (logs?.lines == null) throw UnraidException.FeatureUnavailable("The server did not return log lines.")
                if (!UnraidSectionParser.sameContainer(logs.containerId.orEmpty(), containerId)) {
                    throw UnraidException.InvalidResponse()
                }
            }.mapNotNull { response -> response.docker?.logs?.let(UnraidSectionParser::logs) }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            UnraidSection(error = errorMessage(e))
        }
    }

    override fun containerStats(containerId: String): Flow<UnraidContainerStats> = flow {
        val context = requestContext()
        val caps = capabilities(context, false)
        val access = caps.access(resource = "DOCKER", type = "Subscription", field = "dockerContainerStats")
        if (!access.permitsAttempt) throw UnraidException.FeatureUnavailable(access.explanation ?: "Metrics unavailable")
        containerStatsFlow(okHttpClient, gson, context, containerId).collect { emit(it) }
    }

    // MARK: - Docker commands

    private suspend fun invalidateDockerState() = readCache.invalidate(setOf("containers", "containerSummary"))

    private suspend fun dockerCommand(id: String, action: String, operation: suspend (UnraidConnection) -> Unit): Resource<Boolean> =
        resource {
            val context = requestContext()
            capabilityState?.takeIf { it.first == context }?.second?.let { caps ->
                val access = caps.dockerAction(action)
                if (!access.permitsAttempt) throw UnraidException.FeatureUnavailable(access.explanation ?: "Command unavailable")
            }
            val key = "${context.url}|docker:$id"
            if (!activeCommands.add(key)) throw UnraidException.CommandInProgress()
            try {
                operation(context)
            } finally {
                activeCommands.remove(key)
            }
            true
        }

    private suspend fun performDockerAction(action: String, id: String, context: UnraidConnection) {
        invalidateDockerState()
        try {
            val response = execute<UnraidDockerActionResponse>(
                context, UnraidQueries.dockerAction(action), mapOf("id" to id), timeoutSeconds = 120
            )
            val result = response.docker?.result ?: throw UnraidException.NoData()
            if (!UnraidSectionParser.sameContainer(result.id.orEmpty(), id)) throw UnraidException.InvalidResponse()
        } finally {
            invalidateDockerState()
        }
    }

    override suspend fun startContainer(containerId: String): Resource<Boolean> =
        dockerCommand(containerId, "start") { performDockerAction("start", containerId, it) }

    override suspend fun resumeContainer(containerId: String): Resource<Boolean> =
        dockerCommand(containerId, "unpause") { performDockerAction("unpause", containerId, it) }

    override suspend fun stopContainer(containerId: String): Resource<Boolean> =
        dockerCommand(containerId, "stop") { performDockerAction("stop", containerId, it) }

    override suspend fun restartContainer(containerId: String): Resource<Boolean> =
        dockerCommand(containerId, "restart") { context ->
            val schema = capabilityState?.takeIf { it.first == context }?.second?.schema
            val hasNativeRestart = schema?.supports("DockerMutations", "restart")
            if (context !in absentRestart && hasNativeRestart != false) {
                try {
                    performDockerAction("restart", containerId, context)
                    return@dockerCommand
                } catch (e: UnraidException.GraphQL) {
                    if (!UnraidQueries.isMissingRestartField(e.detail)) throw e
                    absentRestart.add(context)
                }
            }
            // Once the stop is issued, navigating away must not strand the container.
            // Both bounded calls use the same immutable endpoint and key.
            withContext(NonCancellable) {
                performDockerAction("stop", containerId, context)
                try {
                    performDockerAction("start", containerId, context)
                } catch (e: Exception) {
                    throw UnraidException.FeatureUnavailable("Container stopped, but could not be started again: ${errorMessage(e)}")
                }
            }
        }

    // MARK: - VM commands

    override suspend fun vmCommand(vmId: String, action: UnraidVmAction): Resource<UnraidVmCommandResult> = resource {
        val context = requestContext()
        capabilityState?.takeIf { it.first == context }?.second?.let { caps ->
            val access = caps.vmAction(action.field)
            if (!access.permitsAttempt) throw UnraidException.FeatureUnavailable(access.explanation ?: "Command unavailable")
        }
        val key = "${context.url}|vm:$vmId"
        if (!activeCommands.add(key)) throw UnraidException.CommandInProgress()
        try {
            readCache.invalidate(setOf("vms"))
            UnraidVmCommandRunner.run(
                action = action,
                attempts = verificationAttempts,
                intervalMillis = verificationIntervalMillis,
                mutate = {
                    execute<UnraidVmActionResponse>(context, UnraidQueries.vmAction(action.field), mapOf("id" to vmId), timeoutSeconds = 120)
                        .vm?.result
                },
                readState = { currentVmState(vmId, context) }
            )
        } finally {
            readCache.invalidate(setOf("vms"))
            activeCommands.remove(key)
        }
    }

    /** Bypasses cached status while checking command completion. */
    private suspend fun currentVmState(id: String, context: UnraidConnection): UnraidVmState {
        val response: UnraidVmsResponse = execute(context, UnraidQueries.VERIFY_VM, timeoutSeconds = 5)
        val vm = response.vms?.domains?.firstOrNull { it.id == id || it.uuid == id }
            ?: throw UnraidException.FeatureUnavailable("The VM is no longer present in the server's domain list.")
        return UnraidVmState.fromApi(vm.state)
    }

    override suspend fun invalidateCache() {
        readCache.invalidate()
        capabilityState = null
        absentRestart.clear()
    }

    // MARK: - Legacy API (dashboard, car, operations, Tasker)
    // Routed through UnraidGraphQLClient so URL normalization (/graphql deduplication, trimming),
    // Origin header, error handling, and thread-safety match the section API.

    override suspend fun testConnection(baseUrl: String, apiKey: String): Resource<Boolean> {
        if (baseUrl.isBlank() || apiKey.isBlank()) {
            return Resource.Error("Invalid configuration")
        }
        return try {
            val context = UnraidConnection(UnraidGraphQLClient.graphQLUrl(baseUrl), apiKey.trim())
            val data: UnraidSystemInfoData = execute(context, UnraidApiService.QUERY_SYSTEM_INFO)
            if (data.info != null) {
                Resource.Success(true)
            } else {
                Resource.Error("Unable to connect to Unraid")
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Resource.Error(e.message ?: "Connection failed")
        }
    }

    override suspend fun getSystemInfo(): Resource<UnraidSystemInfo> {
        return try {
            getSystemInfo(requestContext())
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Resource.Error(e.message ?: "Failed to fetch system info")
        }
    }

    private suspend fun getSystemInfo(context: UnraidConnection): Resource<UnraidSystemInfo> {
        return try {
            val data: UnraidSystemInfoData = execute(context, UnraidApiService.QUERY_SYSTEM_INFO)
            data.info?.let {
                Resource.Success(it.toDomain())
            } ?: Resource.Error("No system info available")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Resource.Error(e.message ?: "Failed to fetch system info")
        }
    }

    override suspend fun getArrayStatus(): Resource<UnraidArray> {
        return try {
            getArrayStatus(requestContext())
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Resource.Error(e.message ?: "Failed to fetch array status")
        }
    }

    private suspend fun getArrayStatus(context: UnraidConnection): Resource<UnraidArray> {
        return try {
            val data: UnraidArrayData = execute(context, UnraidApiService.QUERY_ARRAY_STATUS)
            data.array?.let {
                Resource.Success(it.toDomain())
            } ?: Resource.Error("No array info available")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Resource.Error(e.message ?: "Failed to fetch array status")
        }
    }

    override suspend fun getContainers(): Resource<List<UnraidContainer>> {
        return try {
            getContainers(requestContext())
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Resource.Error(e.message ?: "Failed to fetch containers")
        }
    }

    private suspend fun getContainers(context: UnraidConnection): Resource<List<UnraidContainer>> {
        return try {
            val data: UnraidDockerData = execute(context, UnraidApiService.QUERY_DOCKER_CONTAINERS)
            val containers = data.docker?.containers?.map { it.toDomain() } ?: emptyList()
            Resource.Success(containers)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Resource.Error(e.message ?: "Failed to fetch containers")
        }
    }

    override suspend fun getFullServerStatus(): Resource<ServerStatus> {
        return try {
            val context = requestContext()

            // Fetch all data in parallel using a single resolved connection snapshot
            coroutineScope {
                val systemInfoDeferred = async { getSystemInfo(context) }
                val arrayDeferred = async { getArrayStatus(context) }
                val containersDeferred = async { getContainers(context) }

                val systemInfoResult = systemInfoDeferred.await()
                val arrayResult = arrayDeferred.await()
                val containersResult = containersDeferred.await()
                val systemInfo = (systemInfoResult as? Resource.Success)?.data
                val array = (arrayResult as? Resource.Success)?.data
                val containers = (containersResult as? Resource.Success)?.data ?: emptyList()

                if (
                    systemInfoResult is Resource.Error &&
                    arrayResult is Resource.Error &&
                    containersResult is Resource.Error
                ) {
                    return@coroutineScope Resource.Error(
                        systemInfoResult.message ?: arrayResult.message
                        ?: containersResult.message ?: "Unraid did not respond"
                    )
                }

                Resource.Success(
                    ServerStatus(
                        systemInfo = systemInfo,
                        array = array,
                        containers = containers
                    )
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Resource.Error(e.message ?: "Failed to fetch server status")
        }
    }
}
