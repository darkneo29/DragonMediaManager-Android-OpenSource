package com.example.mediamanager.data.remote.api

import com.example.mediamanager.data.remote.dto.GraphQLRequest
import com.example.mediamanager.data.remote.dto.GraphQLResponse
import com.example.mediamanager.data.remote.dto.UnraidArrayData
import com.example.mediamanager.data.remote.dto.UnraidDockerData
import com.example.mediamanager.data.remote.dto.UnraidDockerMutationData
import com.example.mediamanager.data.remote.dto.UnraidSystemInfoData
import retrofit2.http.Body
import retrofit2.http.POST

/**
 * Unraid GraphQL API service for server management.
 * Authentication: x-api-key header
 */
interface UnraidApiService {

    @POST("graphql")
    suspend fun getSystemInfo(@Body request: GraphQLRequest): GraphQLResponse<UnraidSystemInfoData>

    @POST("graphql")
    suspend fun getArrayStatus(@Body request: GraphQLRequest): GraphQLResponse<UnraidArrayData>

    @POST("graphql")
    suspend fun getDockerContainers(@Body request: GraphQLRequest): GraphQLResponse<UnraidDockerData>

    @POST("graphql")
    suspend fun executeDockerAction(@Body request: GraphQLRequest): GraphQLResponse<UnraidDockerMutationData>

    companion object {
        // GraphQL queries for Unraid 7.2+
        val QUERY_SYSTEM_INFO = """
            query {
                info {
                    os {
                        hostname
                        platform
                        distro
                        release
                        uptime
                    }
                    cpu {
                        manufacturer
                        brand
                        cores
                        threads
                        speed
                    }
                    memory {
                        layout {
                            size
                            type
                            clockSpeed
                        }
                    }
                    baseboard {
                        manufacturer
                        model
                    }
                }
            }
        """.trimIndent()

        val QUERY_ARRAY_STATUS = """
            query {
                array {
                    state
                    capacity {
                        kilobytes {
                            total
                            used
                            free
                        }
                    }
                    parities {
                        name
                        size
                        status
                    }
                    disks {
                        name
                        device
                        size
                        temp
                        status
                    }
                }
            }
        """.trimIndent()

        val QUERY_DOCKER_CONTAINERS = """
            query {
                docker {
                    containers {
                        id
                        names
                        image
                        state
                        status
                        autoStart
                    }
                }
            }
        """.trimIndent()

        // Docker container mutations for Unraid 7.2+
        // Note: Only start and stop are available. Restart requires stop + start.
        // Uses GraphQL variables to prevent injection attacks.
        private val MUTATION_DOCKER_START = """
            mutation(${'$'}id: String!) {
                docker {
                    start(id: ${'$'}id) {
                        id
                        names
                        state
                        status
                    }
                }
            }
        """.trimIndent()

        private val MUTATION_DOCKER_STOP = """
            mutation(${'$'}id: String!) {
                docker {
                    stop(id: ${'$'}id) {
                        id
                        names
                        state
                        status
                    }
                }
            }
        """.trimIndent()

        fun createDockerStartRequest(containerId: String): GraphQLRequest {
            return GraphQLRequest(
                query = MUTATION_DOCKER_START,
                variables = mapOf("id" to containerId)
            )
        }

        fun createDockerStopRequest(containerId: String): GraphQLRequest {
            return GraphQLRequest(
                query = MUTATION_DOCKER_STOP,
                variables = mapOf("id" to containerId)
            )
        }
    }
}

/**
 * Section queries and mutations used by the Server screen.
 * Copied verbatim from the iOS app (Services/UnraidSections.swift, UnraidService.swift, UnraidVMCommands.swift).
 */
object UnraidQueries {
    const val HARDWARE = "query Hardware { vars { version } info { os { hostname uptime } cpu { brand cores } } }"
    const val METRICS = "query Metrics { metrics { cpu { percentTotal } memory { total used free available percentTotal } } }"
    const val STORAGE = "query Storage { array { state capacity { kilobytes { total used free } } } }"
    const val CONTAINER_SUMMARY = "query ContainerSummary { docker { containers { id state } } }"
    const val SCHEMA = "query Capabilities { __schema { types { name fields { name } } } }"
    const val PERMISSIONS = "query Permissions { me { roles permissions { resource actions } } }"
    const val API_VERSION = "query ApiVersion { info { versions { core { api } } } }"
    const val PARITY = "query Parity { array { parityCheckStatus { status date duration speed errors progress running paused } } }"
    const val LOGS = "query ContainerLogs(\$id: PrefixedID!) { docker { logs(id: \$id, tail: 200) { containerId lines { timestamp message } cursor } } }"
    const val STATS = "subscription ContainerStats { dockerContainerStats { id cpuPercent memUsage memPercent netIO blockIO } }"

    private const val DISK_FIELDS = "id name size fsSize fsUsed fsFree status temp type device"
    const val ARRAY_FIELDS = "array { state capacity { kilobytes { total used free } } " +
        "disks { $DISK_FIELDS } caches { $DISK_FIELDS } parities { $DISK_FIELDS } boot { $DISK_FIELDS } }"
    const val DOCKER_FIELDS = "docker { containers { id names image state status autoStart } }"
    const val VM_FIELDS = "vms { domains { id name state } }"

    const val DISKS = "query Disks { $ARRAY_FIELDS }"
    const val CONTAINERS = "query Containers { $DOCKER_FIELDS }"
    const val VMS = "query VMs { $VM_FIELDS }"
    const val VERIFY_VM = "query VerifyVM { $VM_FIELDS }"

    fun dockerAction(action: String): String =
        "mutation(\$id: PrefixedID!) { docker { result: $action(id: \$id) { id state status } } }"

    fun vmAction(action: String): String =
        "mutation VMCommand(\$id: PrefixedID!) { vm { result: $action(id: \$id) } }"

    fun isMissingRestartField(message: String): Boolean =
        message.contains("Cannot query field \"restart\" on type \"DockerMutations\"")
}
