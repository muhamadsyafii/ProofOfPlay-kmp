/*
 * Created by Muhamad Syafii
 * 1/12/2026 - muhamadsyafii4@gmail.com
 * Copyright (c) 2026 Muhamad Syafii
 * SPDX-License-Identifier: MIT
 */

package com.apex.proofofplay.data.repository

import com.apex.proofofplay.data.local.ClaimedPopBatch
import com.apex.proofofplay.data.local.PopActiveSessionEntity
import com.apex.proofofplay.data.local.PopOutboxEntity
import com.apex.proofofplay.data.local.ProofOfPlayDao
import com.apex.proofofplay.domain.currentEpochMillis
import com.apex.proofofplay.domain.model.PlaybackStartedInput
import com.apex.proofofplay.domain.model.PopEventType
import com.apex.proofofplay.domain.model.PopDestination
import com.apex.proofofplay.domain.model.PopDestinationQueueSnapshot
import com.apex.proofofplay.domain.model.PopQueueSnapshot
import com.apex.proofofplay.domain.model.PopUploadStatus
import com.apex.proofofplay.domain.newPopId

internal class ProofOfPlayEventRepository(
    private val dao: ProofOfPlayDao,
    private val destinations: List<PopDestination> = listOf(PopDestination.CLOUD)
) {
    suspend fun recordStart(input: PlaybackStartedInput): String {
        val playSessionId = newPopId()
        val eventId = newPopId()
        val now = currentEpochMillis()
        return dao.recordStart(
            activeSession = PopActiveSessionEntity(
                playbackToken = input.playbackToken,
                playSessionId = playSessionId,
                mediaType = input.mediaType,
                scheduleId = input.scheduleId,
                displayId = input.displayId,
                layoutId = input.layoutId,
                mediaId = input.contentId,
                widgetId = input.widgetId,
                regionId = input.regionId,
                tag = input.tag,
                startedAtEpochMs = input.occurredAtEpochMs,
                lastResumedAtEpochMs = input.occurredAtEpochMs,
                accumulatedDurationMs = 0L,
                plannedDurationMs = input.plannedDurationMs,
                playbackState = "PLAYING"
            ),
            startEvents = destinations.map { destination ->
                PopOutboxEntity(
                    eventId = eventId,
                    destination = destination.name,
                    playSessionId = playSessionId,
                    playbackToken = input.playbackToken,
                    eventType = PopEventType.START.name,
                    endReason = null,
                    mediaType = input.mediaType,
                    scheduleId = input.scheduleId,
                    displayId = input.displayId,
                    layoutId = input.layoutId,
                    mediaId = input.contentId,
                    widgetId = input.widgetId,
                    regionId = input.regionId,
                    tag = input.tag,
                    occurredAtEpochMs = input.occurredAtEpochMs,
                    durationMs = 0L,
                    plannedDurationMs = input.plannedDurationMs,
                    uploadStatus = PopUploadStatus.PENDING.name,
                    enqueuedAtEpochMs = now
                )
            }
        )
    }

    suspend fun recordEnd(playbackToken: String, reason: String, occurredAtEpochMs: Long): Boolean =
        dao.recordEnd(
            playbackToken = playbackToken,
            eventId = newPopId(),
            reason = reason,
            occurredAtEpochMs = occurredAtEpochMs,
            enqueuedAtEpochMs = currentEpochMillis(),
            destinations = destinations.map(PopDestination::name)
        )

    suspend fun pauseAll(occurredAtEpochMs: Long) = dao.pauseAll(occurredAtEpochMs)
    suspend fun resumeAll(occurredAtEpochMs: Long) = dao.resumeAll(occurredAtEpochMs)
    suspend fun activeTokens(): List<String> = dao.activeSessions().map { it.playbackToken }
}

internal class PopUploadQueue(
    private val dao: ProofOfPlayDao,
    val destination: PopDestination = PopDestination.CLOUD
) {
    suspend fun claimNextBatch(limit: Int): ClaimedPopBatch? {
        val now = currentEpochMillis()
        return dao.claimNextBatch(
            destination = destination,
            newBatchId = newPopId(),
            now = now,
            leaseExpiresAtEpochMs = now + LEASE_DURATION_MILLIS,
            limit = limit
        )
    }

    suspend fun acknowledge(batchId: String) {
        dao.acknowledgeBatch(destination.name, batchId)
    }

    suspend fun retry(
        batchId: String,
        error: String,
        retryAfterMillis: Long?,
        attemptCount: Int
    ) {
        val delayMillis = retryAfterMillis ?: calculateBackoff(batchId, attemptCount)
        dao.releaseBatchForRetry(
            destination = destination.name,
            batchId = batchId,
            nextRetryAtEpochMs = currentEpochMillis() + delayMillis,
            error = error.take(MAX_ERROR_LENGTH)
        )
    }

    suspend fun blockAuthentication(batchId: String, error: String) {
        dao.blockBatchForAuthentication(
            destination.name,
            batchId,
            error.take(MAX_ERROR_LENGTH)
        )
    }

    suspend fun quarantine(batchId: String, error: String) {
        dao.quarantineBatch(destination.name, batchId, error.take(MAX_ERROR_LENGTH))
    }

    suspend fun unblockAuthenticationFailures() {
        dao.unblockAuthenticationFailures(destination.name)
    }

    suspend fun snapshot(): PopDestinationQueueSnapshot = PopDestinationQueueSnapshot(
        destination = destination,
        pending = dao.countByDestinationAndStatus(destination.name, PopUploadStatus.PENDING.name),
        inFlight = dao.countByDestinationAndStatus(destination.name, PopUploadStatus.IN_FLIGHT.name),
        authBlocked = dao.countByDestinationAndStatus(
            destination.name,
            PopUploadStatus.AUTH_BLOCKED.name
        ),
        quarantined = dao.countByDestinationAndStatus(
            destination.name,
            PopUploadStatus.QUARANTINED.name
        ),
        activeSessions = dao.activeSessionCount(),
        oldestEventEpochMs = dao.oldestEventEpochMs(destination.name)
    )

    private fun calculateBackoff(batchId: String, attemptCount: Int): Long {
        val exponent = (attemptCount - 1).coerceIn(0, 10)
        val base = (BASE_BACKOFF_MILLIS shl exponent).coerceAtMost(MAX_BACKOFF_MILLIS)
        val jitterRange = (base / 5L).coerceAtLeast(1L)
        val entropy = batchId.fold(0L) { accumulator, character ->
            (accumulator * 31L + character.code).and(Long.MAX_VALUE)
        }
        return (base - jitterRange + entropy % (jitterRange * 2L + 1L))
            .coerceAtLeast(BASE_BACKOFF_MILLIS)
    }

    private companion object {
        const val LEASE_DURATION_MILLIS = 10 * 60 * 1_000L
        const val BASE_BACKOFF_MILLIS = 30_000L
        const val MAX_BACKOFF_MILLIS = 6 * 60 * 60 * 1_000L
        const val MAX_ERROR_LENGTH = 1_000
    }
}

internal class PopQueueStore(
    private val dao: ProofOfPlayDao,
    destinations: List<PopDestination>
) {
    private val queuesByDestination = destinations
        .distinct()
        .associateWith { destination -> PopUploadQueue(dao, destination) }

    val destinations: List<PopDestination> = queuesByDestination.keys.toList()

    fun queue(destination: PopDestination): PopUploadQueue =
        checkNotNull(queuesByDestination[destination]) {
            "POP queue is not configured for $destination"
        }

    suspend fun unblockAuthenticationFailures() {
        queuesByDestination.values.forEach { queue -> queue.unblockAuthenticationFailures() }
    }

    suspend fun clearAllData() {
        dao.clearAllData()
    }

    suspend fun snapshot(): PopQueueSnapshot {
        val destinations = queuesByDestination.values.map { queue -> queue.snapshot() }
        return PopQueueSnapshot(
            pending = destinations.sumOf(PopDestinationQueueSnapshot::pending),
            inFlight = destinations.sumOf(PopDestinationQueueSnapshot::inFlight),
            authBlocked = destinations.sumOf(PopDestinationQueueSnapshot::authBlocked),
            quarantined = destinations.sumOf(PopDestinationQueueSnapshot::quarantined),
            activeSessions = dao.activeSessionCount(),
            oldestEventEpochMs = destinations.mapNotNull { it.oldestEventEpochMs }.minOrNull(),
            destinations = destinations
        )
    }
}
