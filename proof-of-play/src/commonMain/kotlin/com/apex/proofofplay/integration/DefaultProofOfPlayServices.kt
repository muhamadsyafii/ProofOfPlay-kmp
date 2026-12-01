/*
 * Created by Muhamad Syafii
 * 1/12/2026 - muhamadsyafii4@gmail.com
 * Copyright (c) 2026 Muhamad Syafii
 * SPDX-License-Identifier: MIT
 */

package com.apex.proofofplay.integration

import com.apex.proofofplay.data.repository.PopQueueStore
import com.apex.proofofplay.data.repository.ProofOfPlayEventRepository
import com.apex.proofofplay.delivery.ProofOfPlayUploadScheduler
import com.apex.proofofplay.domain.currentEpochMillis
import com.apex.proofofplay.domain.model.PlaybackEndedInput
import com.apex.proofofplay.domain.model.PlaybackEndReason
import com.apex.proofofplay.domain.model.PlaybackStartedInput
import com.apex.proofofplay.domain.model.PopCredentials
import com.apex.proofofplay.domain.model.PopQueueSnapshot
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

internal class DefaultProofOfPlayRecorder(
    private val repository: ProofOfPlayEventRepository,
    private val scheduler: ProofOfPlayUploadScheduler,
    private val environment: ProofOfPlayEnvironment
) : ProofOfPlayRecorder {
    override suspend fun recordStart(input: PlaybackStartedInput): String {
        require(input.playbackToken.isNotBlank()) { "playbackToken must not be blank" }
        require(input.mediaType.isNotBlank()) { "mediaType must not be blank" }
        require(input.contentId.isNotBlank()) { "contentId must not be blank" }
        require(input.occurredAtEpochMs > 0L) { "START timestamp must be positive" }
        val sessionId = repository.recordStart(input)
        environment.info(
            "POP_EVENT_RECORDED | type=START | session=$sessionId | " +
                "content=${input.contentId} | region=${input.regionId} | status=PENDING"
        )
        scheduler.enqueueUpload()
        return sessionId
    }

    override suspend fun recordEnd(input: PlaybackEndedInput) {
        require(input.playbackToken.isNotBlank()) { "playbackToken must not be blank" }
        require(input.occurredAtEpochMs > 0L) { "END timestamp must be positive" }
        if (repository.recordEnd(input.playbackToken, input.reason.name, input.occurredAtEpochMs)) {
            environment.info(
                "POP_EVENT_RECORDED | type=END | reason=${input.reason.name} | status=PENDING"
            )
            scheduler.enqueueUpload()
        } else {
            environment.debug(
                "POP_EVENT_IGNORED | type=END | reason=no-active-session"
            )
        }
    }

    override suspend fun pauseAll(occurredAtEpochMs: Long) {
        repository.pauseAll(occurredAtEpochMs)
        environment.debug("POP_SESSIONS_PAUSED")
    }

    override suspend fun resumeAll(occurredAtEpochMs: Long) {
        repository.resumeAll(occurredAtEpochMs)
        environment.debug("POP_SESSIONS_RESUMED")
    }

    override suspend fun interruptAll(reason: PlaybackEndReason, occurredAtEpochMs: Long) {
        val activeTokens = repository.activeTokens()
        activeTokens.forEach { token ->
            repository.recordEnd(token, reason.name, occurredAtEpochMs)
        }
        if (activeTokens.isNotEmpty()) {
            environment.info(
                "POP_EVENTS_INTERRUPTED | count=${activeTokens.size} | reason=${reason.name}"
            )
            scheduler.enqueueUpload()
        }
    }
}

internal class DefaultProofOfPlayProvisioner(
    private val credentialStore: ProofOfPlayCredentialStore,
    private val tokenManager: ProofOfPlayTokenManager,
    private val queueStore: PopQueueStore,
    private val scheduler: ProofOfPlayUploadScheduler
) : ProofOfPlayProvisioner {
    override suspend fun ensureProvisioned(deviceId: String): ProofOfPlayProvisioningResult {
        val result = tokenManager.ensure(deviceId)
        if (result == ProofOfPlayProvisioningResult.READY) {
            queueStore.unblockAuthenticationFailures()
            scheduler.enqueueUpload()
        }
        return result
    }

    override suspend fun provision(deviceId: String, token: String) {
        val credentials = PopCredentials(deviceId.trim(), token.trim())
        require(credentials.deviceId.isNotBlank()) { "deviceId must not be blank" }
        require(credentials.token.isNotBlank()) { "token must not be blank" }
        credentialStore.save(credentials)
        queueStore.unblockAuthenticationFailures()
        scheduler.enqueueUpload()
    }

    override suspend fun clearCredentials() {
        credentialStore.clear()
    }

    override suspend fun isProvisioned(): Boolean = credentialStore.read() != null
}

internal class DefaultProofOfPlayMaintenance(
    private val recorder: ProofOfPlayRecorder,
    private val scheduler: ProofOfPlayUploadScheduler,
    private val queueStore: PopQueueStore,
    private val environment: ProofOfPlayEnvironment
) : ProofOfPlayMaintenance {
    private val initializationMutex = Mutex()
    private var initialized = false

    override suspend fun initialize() {
        initializationMutex.withLock {
            if (!initialized) {
                recorder.interruptAll(
                    reason = PlaybackEndReason.PROCESS_RESTARTED,
                    occurredAtEpochMs = currentEpochMillis()
                )
                initialized = true
                environment.info(
                    "POP maintenance initialized | destinations=" +
                        environment.destinationConfigs.joinToString { it.destination.name }
                )
            }
        }
        scheduler.scheduleReconciliation()
        scheduler.enqueueUpload()
    }

    override fun stop() {
        scheduler.stop()
    }

    override suspend fun clearAllData() {
        initializationMutex.withLock {
            scheduler.stop()
            queueStore.clearAllData()
            initialized = false
            environment.info("POP local data cleared")
        }
    }

    override suspend fun queueSnapshot(): PopQueueSnapshot = queueStore.snapshot()
}
