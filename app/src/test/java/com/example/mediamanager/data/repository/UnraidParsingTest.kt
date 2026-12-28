package com.example.mediamanager.data.repository

import com.example.mediamanager.data.remote.api.UnraidConnection
import com.example.mediamanager.data.remote.api.UnraidException
import com.example.mediamanager.data.remote.dto.UnraidContainerLogsDto
import com.example.mediamanager.data.remote.dto.UnraidLogLineDto
import com.example.mediamanager.data.remote.api.UnraidGraphQLClient
import com.example.mediamanager.data.remote.dto.UnraidDisksResponse
import com.example.mediamanager.data.remote.dto.UnraidHardwareResponse
import com.example.mediamanager.data.remote.dto.UnraidMetricsResponse
import com.example.mediamanager.domain.mapper.UnraidSectionParser
import com.example.mediamanager.domain.model.ServerMetric
import com.example.mediamanager.domain.model.StorageWarningLevel
import com.example.mediamanager.domain.model.UnraidAccess
import com.example.mediamanager.domain.model.UnraidArrayState
import com.example.mediamanager.domain.model.UnraidCapabilities
import com.example.mediamanager.domain.model.UnraidCapacity
import com.example.mediamanager.domain.model.UnraidContainerState
import com.example.mediamanager.domain.model.UnraidContainerSummary
import com.example.mediamanager.domain.model.UnraidDiskStatus
import com.example.mediamanager.domain.model.UnraidDiskType
import com.example.mediamanager.domain.model.UnraidDockerContainer
import com.example.mediamanager.domain.model.UnraidIdentity
import com.example.mediamanager.domain.model.UnraidOverview
import com.example.mediamanager.domain.model.UnraidPermission
import com.example.mediamanager.domain.model.UnraidSchema
import com.example.mediamanager.domain.model.UnraidSection
import com.example.mediamanager.domain.model.UnraidStorage
import com.example.mediamanager.ui.screens.server.ContainerGroups
import com.example.mediamanager.ui.screens.server.ServerHealthSummary
import com.google.gson.Gson
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.time.Instant

class UnraidParsingTest {
    private val gson = Gson()

    @Test fun graphQLUrlNormalisation() {
        assertEquals("http://tower.local/graphql", UnraidGraphQLClient.graphQLUrl(" http://tower.local ").toString())
        assertEquals("https://tower.local:8443/graphql", UnraidGraphQLClient.graphQLUrl("https://tower.local:8443/graphql/").toString())
        assertEquals("http://10.0.0.2/unraid/graphql", UnraidGraphQLClient.graphQLUrl("http://10.0.0.2/unraid//").toString())
        listOf("ftp://tower", "tower.local", "http://user:pw@tower", "http://tower?x=1", "http://tower#frag").forEach {
            try {
                UnraidGraphQLClient.graphQLUrl(it)
                fail("$it should be rejected")
            } catch (_: UnraidException.InvalidUrl) {}
        }
    }

    @Test fun retryAfterParsing() {
        assertEquals(30.0, UnraidGraphQLClient.retryAfterSeconds(null, 0), 0.0)
        assertEquals(12.0, UnraidGraphQLClient.retryAfterSeconds("12", 0), 0.0)
        assertEquals(1.0, UnraidGraphQLClient.retryAfterSeconds("0", 0), 0.0)
        val now = Instant.parse("2026-01-01T00:00:00Z").toEpochMilli()
        assertEquals(60.0, UnraidGraphQLClient.retryAfterSeconds("Thu, 01 Jan 2026 00:01:00 GMT", now), 0.5)
    }

    @Test fun hardwareAndMetricsParsing() {
        val hardware = gson.fromJson(
            """{"vars":{"version":"7.2.0"},"info":{"os":{"hostname":"Tower","uptime":"2026-01-01T00:00:00.000Z"},"cpu":{"brand":"Ryzen 7 2700","cores":8}}}""",
            UnraidHardwareResponse::class.java
        )
        val metrics = gson.fromJson(
            """{"metrics":{"cpu":{"percentTotal":123.4},"memory":{"total":"1000","used":800,"free":"200","available":"600","percentTotal":null}}}""",
            UnraidMetricsResponse::class.java
        ).metrics
        val now = Instant.parse("2026-01-03T05:00:00Z").toEpochMilli()
        val info = UnraidSectionParser.systemInfo(hardware, metrics, now)
        assertEquals("Tower", info.hostname)
        assertEquals("7.2.0", info.version)
        assertEquals(8, info.cpu.cores)
        assertEquals(100.0, info.cpu.usage!!, 0.0)
        assertEquals("2d 5h", info.formattedUptime)
        // (total - available) / total when the API percentage is missing.
        assertEquals(40.0, info.memory.usagePercentage, 0.001)
    }

    @Test fun legacyUptimeFormats() {
        assertEquals(1234L, UnraidSectionParser.uptimeSeconds("1234", 0))
        assertEquals(5 * 86400L + 3 * 3600 + 42 * 60 + 15, UnraidSectionParser.uptimeSeconds("5 days, 3:42:15", 0))
    }

    @Test fun diskInventoryParsing() {
        val response = gson.fromJson(
            """{"array":{"state":"STARTED","capacity":{"kilobytes":{"total":"3000","used":"1000","free":"2000"}},
              "parities":[{"id":"p","name":"parity","size":"4000","status":"DISK_OK","temp":34}],
              "disks":[{"id":"d1","name":"disk1","size":2000,"fsSize":"2000","fsUsed":"1500","fsFree":"500","status":"DISK_SPUN_DOWN","temp":null},
                       {"id":"d2","name":"disk2","size":"1000","fsSize":"1000","fsUsed":"900","fsFree":"500","status":"DISK_NP_DSBL"}],
              "caches":[{"id":"c","name":"cache","size":"500","status":"DISK_OK","temp":41.7}],
              "boot":{"id":"b","name":"flash","size":"32","status":"DISK_OK"}}}""",
            UnraidDisksResponse::class.java
        )
        val storage = UnraidSectionParser.array(response.array!!)
        assertEquals(UnraidArrayState.STARTED, storage.state)
        assertEquals(UnraidCapacity(3_000_000, 1_000_000, 2_000_000), storage.capacity)
        assertEquals(
            listOf(UnraidDiskType.PARITY, UnraidDiskType.DATA, UnraidDiskType.DATA, UnraidDiskType.CACHE, UnraidDiskType.FLASH),
            storage.disks.map { it.type }
        )
        val disk1 = storage.disks[1]
        assertEquals(UnraidDiskStatus.SPUN_DOWN, disk1.status)
        assertEquals(UnraidCapacity(2_000_000, 1_500_000, 500_000), disk1.filesystemCapacity)
        // Inconsistent readings (used + free > total) are rejected, not shown as healthy.
        assertNull(storage.disks[2].filesystemCapacity)
        assertEquals(UnraidDiskStatus.DISABLED, storage.disks[2].status)
        assertEquals(41, storage.disks[3].temperature)
    }

    @Test fun storageFallsBackToDataDiskTotals() {
        val storage = UnraidSectionParser.storage("STOPPED", null)
        assertEquals(UnraidArrayState.STOPPED, storage.state)
        assertEquals(0L, storage.capacity.total)
        assertEquals(UnraidArrayState.UNKNOWN, UnraidArrayState.fromApi("weird"))
    }

    @Test fun lowSpaceWarnings() {
        val capacity = UnraidCapacity(total = 100, used = 92, free = 8)
        assertEquals(StorageWarningLevel.LOW, capacity.warningLevel(10))
        assertNull(capacity.warningLevel(5))
        assertNull(capacity.warningLevel(0))
        assertNull(capacity.warningLevel(10, current = false))
        assertEquals(StorageWarningLevel.CRITICAL, UnraidCapacity(100, 96, 4).warningLevel(10))
        assertEquals(StorageWarningLevel.CRITICAL, UnraidCapacity(100, 97, 3).warningLevel(3))
        assertFalse(UnraidCapacity(100, 90, 20).isUsable)
    }

    @Test fun capabilityAccess() {
        val schema = UnraidSchema(mapOf("DockerMutations" to setOf("start", "stop"), "VmMutations" to setOf("start")))
        val admin = UnraidCapabilities(schema, UnraidIdentity(listOf("ADMIN"), null))
        assertEquals(UnraidAccess.ALLOWED, admin.dockerAction("start"))
        // No native restart: allowed through stop + start.
        assertEquals(UnraidAccess.ALLOWED, admin.dockerAction("restart"))
        assertEquals(UnraidAccess.UNSUPPORTED, admin.vmAction("pause"))

        val viewer = UnraidCapabilities(schema, UnraidIdentity(listOf("VIEWER"), emptyList()))
        assertEquals(UnraidAccess.DENIED, viewer.dockerAction("start"))
        assertEquals(UnraidAccess.ALLOWED, viewer.access("DOCKER", type = "DockerMutations", field = "start"))

        val custom = UnraidCapabilities(null, UnraidIdentity(listOf("OPERATOR"), emptyList()))
        assertEquals(UnraidAccess.UNKNOWN, custom.vmAction("stop"))
        val granted = UnraidCapabilities(null, UnraidIdentity(listOf("GUEST"), listOf(UnraidPermission("VMS", listOf("UPDATE_ANY")))))
        assertEquals(UnraidAccess.ALLOWED, granted.vmAction("forceStop"))
        assertEquals(UnraidAccess.UNKNOWN, UnraidCapabilities().dockerAction("stop"))
    }

    @Test fun containerGroupingAndIcons() {
        fun c(name: String, state: UnraidContainerState) = UnraidDockerContainer(name, "/$name", "img", state, "", true)
        val groups = ContainerGroups.from(
            listOf(c("sonarr", UnraidContainerState.RUNNING), c("nginx", UnraidContainerState.EXITED), c("Radarr", UnraidContainerState.RUNNING))
        )
        assertEquals(listOf("Radarr", "sonarr"), groups.mediaStack.map { it.displayName })
        assertEquals(listOf("nginx"), groups.other.map { it.displayName })
        assertEquals(2, groups.runningCount)
        assertEquals(com.example.mediamanager.domain.model.ContainerIconKind.NETWORK, groups.other.single().iconKind)
        assertEquals(UnraidContainerState.PAUSED, UnraidContainerState.fromApi("PAUSED"))
    }

    @Test fun temperatureText() {
        assertEquals("45°C", ServerMetric.temperatureText(45.9))
        assertEquals("113°F", ServerMetric.temperatureText(45.0, fahrenheit = true))
        assertEquals("Unavailable", ServerMetric.temperatureText(Double.NaN))
    }

    @Test fun healthSummaryNeverReportsUnavailableAsHealthy() {
        val overview = UnraidOverview(
            system = UnraidSection(error = "boom"),
            metrics = UnraidSection(error = "nope"),
            storage = UnraidSection(UnraidStorage(UnraidArrayState.STARTED, UnraidCapacity(100, 96, 4)), updatedAt = 1, error = "stale"),
            containers = UnraidSection(listOf(UnraidContainerSummary("a", UnraidContainerState.RUNNING), UnraidContainerSummary("b", UnraidContainerState.EXITED)))
        )
        val summary = ServerHealthSummary.from(overview, thresholdPercent = 10)
        assertFalse(summary.hasError)
        assertTrue(summary.isVisible)
        assertEquals(listOf("System: boom", "Metrics: nope", "Storage: stale"), summary.sectionErrors)
        // Storage readings are stale, so no low-space warning is raised.
        assertNull(summary.warningLevel)
        assertEquals(1, summary.runningContainers)
        assertTrue(summary.containersKnown)
        assertEquals(StorageWarningLevel.CRITICAL, summary.copy(storageCurrent = true).warningLevel)

        val empty = ServerHealthSummary.from(
            UnraidOverview(UnraidSection(), UnraidSection(), UnraidSection(), UnraidSection(error = "x", connectionUnavailable = true)),
            10
        )
        assertTrue(empty.hasError)
        assertFalse(empty.isVisible)
    }

    @Test fun originKeepsIpv6BracketsAndNonDefaultPort() {
        val url = UnraidGraphQLClient.graphQLUrl("https://[::1]:8443/prefix")
        val connection = UnraidConnection(url, "sample")
        assertEquals("https://[::1]:8443", connection.origin)
        assertFalse(connection.toString().contains("sample"))
    }

    @Test fun matchingContainerRejectsOtherPrefixedServers() {
        assertTrue(UnraidSectionParser.sameContainer("plex", "server:plex"))
        assertTrue(UnraidSectionParser.sameContainer("server:plex", "plex"))
        assertFalse(UnraidSectionParser.sameContainer("first:plex", "second:plex"))
        assertFalse(UnraidSectionParser.sameContainer("", ""))
    }

    @Test fun boundLogPayloadsAndPreserveDuplicates() {
        val line = UnraidLogLineDto("2026-01-01", "x".repeat(5000))
        val logs = UnraidSectionParser.logs(UnraidContainerLogsDto("plex", List(210) { line }, null))
        assertEquals(200, logs.lines.size)
        assertEquals(4096, logs.lines.first().message.length)
        assertEquals(logs.lines.first(), logs.lines.last())
    }

    @Test fun arrayTotalWithoutAUsageReadingDoesNotReportAnEmptyArray() {
        val result = gson.fromJson(
            """{"array":{"state":"STARTED","capacity":{"kilobytes":{"total":"2000"}}}}""", UnraidDisksResponse::class.java
        )
        val storage = UnraidSectionParser.array(requireNotNull(result.array))
        assertFalse(storage.capacity.isUsable)
        assertNull(storage.capacity.warningLevel(10))
    }
}
