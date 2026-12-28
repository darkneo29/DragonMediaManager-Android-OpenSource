package com.example.mediamanager.data.repository

import com.example.mediamanager.data.remote.api.UnraidException
import com.example.mediamanager.domain.model.UnraidVmAction
import com.example.mediamanager.domain.model.UnraidVmCommandResult
import com.example.mediamanager.domain.model.UnraidVmState
import com.example.mediamanager.domain.model.UnraidVmState.PAUSED
import com.example.mediamanager.domain.model.UnraidVmState.RUNNING
import com.example.mediamanager.domain.model.UnraidVmState.SHUTTING_DOWN
import com.example.mediamanager.domain.model.UnraidVmState.STOPPED
import com.example.mediamanager.domain.model.UnraidVmVerification
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.net.ConnectException

class UnraidVmCommandRunnerTest {

    private suspend fun TestScope.run(
        action: UnraidVmAction,
        states: List<UnraidVmState>,
        accepted: Boolean? = true,
        attempts: Int = 5
    ): UnraidVmCommandResult {
        var index = 0
        return UnraidVmCommandRunner.run(
            action = action,
            attempts = attempts,
            intervalMillis = 1_000,
            mutate = { accepted },
            readState = { states[minOf(index++, states.lastIndex)] },
            clock = { testScheduler.currentTime }
        )
    }

    @Test fun stopIsVerifiedOnceShutoffIsObserved() = runTest {
        assertEquals(UnraidVmCommandResult.Verified, run(UnraidVmAction.STOP, listOf(RUNNING, SHUTTING_DOWN, STOPPED)))
    }

    @Test fun pauseNeverObservedIsUnverified() = runTest {
        val result = run(UnraidVmAction.PAUSE, listOf(RUNNING))
        assertTrue(result is UnraidVmCommandResult.Unverified)
        assertTrue((result as UnraidVmCommandResult.Unverified).message.contains("timed out"))
    }

    @Test fun rebootRequiresShutdownThenRunning() = runTest {
        assertEquals(UnraidVmCommandResult.Verified, run(UnraidVmAction.REBOOT, listOf(RUNNING, STOPPED, RUNNING)))
        val unverified = run(UnraidVmAction.REBOOT, listOf(RUNNING))
        assertTrue((unverified as UnraidVmCommandResult.Unverified).message.startsWith("Reboot accepted"))
    }

    @Test fun rejectedCommandThrows() = runTest {
        try {
            run(UnraidVmAction.START, listOf(RUNNING), accepted = false)
            fail("expected failure")
        } catch (e: UnraidException.GraphQL) {
            assertEquals("GraphQL error: VM command was not successful", e.message)
        }
    }

    @Test fun missingResultIsNoData() = runTest {
        try {
            run(UnraidVmAction.START, listOf(RUNNING), accepted = null)
            fail("expected failure")
        } catch (_: UnraidException.NoData) {}
    }

    @Test fun nonRetryableVerificationErrorStopsEarly() = runTest {
        var reads = 0
        val result = UnraidVmCommandRunner.run(
            action = UnraidVmAction.START,
            attempts = 10,
            intervalMillis = 1_000,
            mutate = { true },
            readState = { reads++; throw UnraidException.FeatureUnavailable("The VM is no longer present in the server's domain list.") },
            clock = { testScheduler.currentTime }
        )
        assertEquals(1, reads)
        assertTrue((result as UnraidVmCommandResult.Unverified).message.contains("no longer present"))
    }

    @Test fun retryableVerificationErrorKeepsPolling() = runTest {
        var reads = 0
        val result = UnraidVmCommandRunner.run(
            action = UnraidVmAction.RESUME,
            attempts = 5,
            intervalMillis = 1_000,
            mutate = { true },
            readState = { if (reads++ < 2) throw ConnectException("refused") else RUNNING },
            clock = { testScheduler.currentTime }
        )
        assertEquals(UnraidVmCommandResult.Verified, result)
    }

    @Test fun verificationRules() {
        assertTrue(UnraidVmVerification(UnraidVmAction.FORCE_STOP).observe(STOPPED))
        assertTrue(UnraidVmVerification(UnraidVmAction.PAUSE).observe(PAUSED))
        val reboot = UnraidVmVerification(UnraidVmAction.REBOOT)
        assertEquals(false, reboot.observe(RUNNING))
        assertEquals(false, reboot.observe(SHUTTING_DOWN))
        assertTrue(reboot.observe(RUNNING))
    }
}
