package com.example.mediamanager.data.repository

import com.example.mediamanager.data.remote.api.UnraidException
import com.example.mediamanager.data.remote.api.UnraidGraphQLClient
import com.example.mediamanager.domain.model.UnraidVmAction
import com.example.mediamanager.domain.model.UnraidVmCommandResult
import com.example.mediamanager.domain.model.UnraidVmState
import com.example.mediamanager.domain.model.UnraidVmVerification
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.coroutines.coroutineContext
import kotlin.math.max

/**
 * Issues a VM mutation and verifies the resulting state (port of iOS `UnraidVMCommands.swift`).
 *
 * The mutation only reports acceptance; the domain list is polled (bypassing caches) until the
 * expected state is observed. Reboots are observed during the mutation as well, because some API
 * versions wait for shutdown/start inside the mutation and the transition would otherwise be missed.
 */
object UnraidVmCommandRunner {

    suspend fun run(
        action: UnraidVmAction,
        attempts: Int,
        intervalMillis: Long,
        mutate: suspend () -> Boolean?,
        readState: suspend () -> UnraidVmState,
        clock: () -> Long = System::currentTimeMillis
    ): UnraidVmCommandResult = coroutineScope {
        val interval = max(1L, intervalMillis)
        val observation = RebootObservation()
        val observer = if (action == UnraidVmAction.REBOOT) {
            launch {
                while (isActive && !observation.completed) {
                    try {
                        observation.observe(readState())
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        observation.error = e.message
                        observation.terminalError = !shouldRetryVerification(e)
                        if (observation.terminalError) return@launch
                    }
                    delay(interval)
                }
            }
        } else null

        try {
            val accepted = mutate() ?: throw UnraidException.NoData()
            if (!accepted) throw UnraidException.GraphQL("VM command was not successful")
            val verifier = UnraidVmVerification(action)
            val deadline = clock() + max(10L, attempts.toLong() * interval)
            var lastError: String? = null
            for (attempt in 0 until max(1, attempts)) {
                coroutineContext.ensureActive()
                if (action == UnraidVmAction.REBOOT) {
                    if (observation.completed) return@coroutineScope UnraidVmCommandResult.Verified
                    lastError = observation.error
                    if (observation.terminalError) break
                } else {
                    try {
                        if (verifier.observe(readState())) return@coroutineScope UnraidVmCommandResult.Verified
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        lastError = e.message
                        if (!shouldRetryVerification(e)) break
                    }
                }
                if (clock() >= deadline) break
                delay(interval)
            }
            when {
                lastError != null -> UnraidVmCommandResult.Unverified(
                    "Command accepted, but the VM state could not be verified: $lastError"
                )
                action == UnraidVmAction.REBOOT -> UnraidVmCommandResult.Unverified(
                    "Reboot accepted, but a shutdown-to-running transition was not observed. " +
                        "Check the VM before issuing another command."
                )
                else -> UnraidVmCommandResult.Unverified(
                    "Command accepted, but the expected VM state was not observed before verification timed out. " +
                        "The operation may still be in progress."
                )
            }
        } finally {
            observer?.cancel()
        }
    }

    /** Stop bounded verification on throttling; the cache keeps Retry-After for the next refresh. */
    private fun shouldRetryVerification(error: Throwable): Boolean =
        error !is UnraidException.RateLimited && UnraidGraphQLClient.shouldRetryRead(error)

    private class RebootObservation {
        private val verification = UnraidVmVerification(UnraidVmAction.REBOOT)
        @Volatile var completed = false
        @Volatile var error: String? = null
        @Volatile var terminalError = false

        fun observe(state: UnraidVmState) {
            completed = verification.observe(state) || completed
            error = null
        }
    }
}
