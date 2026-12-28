package com.example.mediamanager.data.repository

import com.example.mediamanager.data.remote.api.UnraidException
import com.example.mediamanager.data.repository.UnraidStatsProtocol.Step
import com.google.gson.Gson
import com.google.gson.JsonParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class UnraidStatsProtocolTest {
    private val gson = Gson()

    @Test fun connectionInitCarriesApiKey() {
        val frame = JsonParser.parseString(UnraidStatsProtocol.connectionInit(gson, "secret")).asJsonObject
        assertEquals("connection_init", frame["type"].asString)
        assertEquals("secret", frame["payload"].asJsonObject["x-api-key"].asString)
    }

    @Test fun ackSubscribesOnce() {
        val step = UnraidStatsProtocol.process(gson, """{"type":"connection_ack"}""", subscribed = false, containerId = "abc")
        step as Step.Send
        assertTrue(step.subscribed)
        val frame = JsonParser.parseString(step.text).asJsonObject
        assertEquals("subscribe", frame["type"].asString)
        assertEquals("container-stats", frame["id"].asString)
        assertTrue(frame["payload"].asJsonObject["query"].asString.contains("dockerContainerStats"))
        assertEquals(Step.Ignore, UnraidStatsProtocol.process(gson, """{"type":"connection_ack"}""", true, "abc"))
    }

    @Test fun pingIsAnsweredWithPayload() {
        val step = UnraidStatsProtocol.process(gson, """{"type":"ping","payload":{"n":1}}""", true, "abc") as Step.Send
        val frame = JsonParser.parseString(step.text).asJsonObject
        assertEquals("pong", frame["type"].asString)
        assertEquals(1, frame["payload"].asJsonObject["n"].asInt)
    }

    @Test fun nextEmitsOnlySelectedContainer() {
        fun next(id: String) = """{"id":"container-stats","type":"next","payload":{"data":{"dockerContainerStats":
            {"id":"$id","cpuPercent":2.5,"memUsage":"100MiB / 1GiB","memPercent":9.8,"netIO":"1kB / 2kB","blockIO":"0B / 0B"}}}}"""
        val value = UnraidStatsProtocol.process(gson, next("server:abc"), true, "abc") as Step.Value
        assertEquals(2.5, value.stats.cpuPercent, 0.0)
        assertEquals("100MiB / 1GiB", value.stats.memUsage)
        assertEquals(Step.Ignore, UnraidStatsProtocol.process(gson, next("server:other"), true, "abc"))
        assertEquals(Step.Ignore, UnraidStatsProtocol.process(gson, """{"id":"x","type":"next","payload":{}}""", true, "abc"))
    }

    @Test fun errorsAreSurfaced() {
        try {
            UnraidStatsProtocol.process(gson, """{"type":"error","id":"container-stats","payload":[{"message":"Forbidden resource"}]}""", true, "abc")
            fail("expected error")
        } catch (e: UnraidException.GraphQL) {
            assertEquals("Forbidden resource", e.detail)
        }
        try {
            UnraidStatsProtocol.process(gson, """{"id":"container-stats","type":"next","payload":{"errors":[{"message":"bad"}]}}""", true, "abc")
            fail("expected error")
        } catch (e: UnraidException.GraphQL) {
            assertEquals("bad", e.detail)
        }
        try {
            UnraidStatsProtocol.process(gson, "not json", true, "abc")
            fail("expected error")
        } catch (_: UnraidException.InvalidResponse) {}
        assertEquals(Step.Complete, UnraidStatsProtocol.process(gson, """{"type":"complete"}""", true, "abc"))
    }

    @Test fun completeFrameAndUtf8ByteLimit() {
        val completeFrame = JsonParser.parseString(UnraidStatsProtocol.complete(gson)).asJsonObject
        assertEquals("complete", completeFrame["type"].asString)
        assertEquals(UnraidStatsProtocol.SUBSCRIPTION_ID, completeFrame["id"].asString)

        // 50,000 3-byte UTF-8 chars = 150,000 bytes > MAX_FRAME_BYTES (131,072), even though char length < 131,072
        val oversized = """{"type":"ping","payload":"${"€".repeat(50_000)}"}"""
        assertTrue(oversized.length < UnraidStatsProtocol.MAX_FRAME_BYTES)
        try {
            UnraidStatsProtocol.process(gson, oversized, true, "abc")
            fail("expected InvalidResponse for oversized UTF-8 frame")
        } catch (_: UnraidException.InvalidResponse) {}
    }
}
