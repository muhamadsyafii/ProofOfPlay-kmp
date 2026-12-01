/*
 * Created by Muhamad Syafii
 * 1/12/2026 - muhamadsyafii4@gmail.com
 * Copyright (c) 2026 Muhamad Syafii
 * SPDX-License-Identifier: MIT
 */

package com.apex.proofofplay.data.local

import androidx.room3.Dao
import androidx.room3.Insert
import androidx.room3.OnConflictStrategy
import androidx.room3.Query
import androidx.room3.Transaction
import androidx.room3.Update
import com.apex.proofofplay.domain.model.PopDestination
import com.apex.proofofplay.domain.model.PopUploadStatus

@Dao
internal abstract class ProofOfPlayDao {
    @Insert(onConflict = OnConflictStrategy.ABORT)
    protected abstract suspend fun insertOutbox(entities: List<PopOutboxEntity>): List<Long>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    protected abstract suspend fun insertActiveSession(entity: PopActiveSessionEntity)

    @Update
    protected abstract suspend fun updateActiveSession(entity: PopActiveSessionEntity)

    @Query("DELETE FROM pop_active_session WHERE playbackToken = :playbackToken")
    protected abstract suspend fun deleteActiveSession(playbackToken: String): Int

    @Query("SELECT * FROM pop_active_session WHERE playbackToken = :playbackToken LIMIT 1")
    abstract suspend fun activeSession(playbackToken: String): PopActiveSessionEntity?

    @Query("SELECT * FROM pop_active_session ORDER BY startedAtEpochMs ASC")
    abstract suspend fun activeSessions(): List<PopActiveSessionEntity>

    @Query("SELECT COUNT(*) FROM pop_active_session")
    abstract suspend fun activeSessionCount(): Int

    @Query("DELETE FROM pop_active_session")
    protected abstract suspend fun deleteAllActiveSessions()

    @Query("DELETE FROM pop_outbox")
    protected abstract suspend fun deleteAllOutboxEvents()

    @Transaction
    open suspend fun clearAllData() {
        deleteAllActiveSessions()
        deleteAllOutboxEvents()
    }

    @Transaction
    open suspend fun recordStart(
        activeSession: PopActiveSessionEntity,
        startEvents: List<PopOutboxEntity>
    ): String {
        activeSession(activeSession.playbackToken)?.let { return it.playSessionId }
        insertActiveSession(activeSession)
        insertOutbox(startEvents)
        return activeSession.playSessionId
    }

    @Transaction
    open suspend fun recordStart(
        activeSession: PopActiveSessionEntity,
        startEvent: PopOutboxEntity
    ): String = recordStart(activeSession, listOf(startEvent))

    @Transaction
    open suspend fun recordEnd(
        playbackToken: String,
        eventId: String,
        reason: String,
        occurredAtEpochMs: Long,
        enqueuedAtEpochMs: Long,
        destinations: List<String>
    ): Boolean {
        val session = activeSession(playbackToken) ?: return false
        val durationMs = session.accumulatedDurationMs + activeSegmentDuration(
            session = session,
            occurredAtEpochMs = occurredAtEpochMs
        )
        insertOutbox(
            destinations.map { destination ->
                PopOutboxEntity(
                    eventId = eventId,
                    destination = destination,
                    playSessionId = session.playSessionId,
                    playbackToken = session.playbackToken,
                    eventType = "END",
                    endReason = reason,
                    mediaType = session.mediaType,
                    scheduleId = session.scheduleId,
                    displayId = session.displayId,
                    layoutId = session.layoutId,
                    mediaId = session.mediaId,
                    widgetId = session.widgetId,
                    regionId = session.regionId,
                    tag = session.tag,
                    occurredAtEpochMs = occurredAtEpochMs,
                    durationMs = durationMs.coerceAtLeast(0L),
                    plannedDurationMs = session.plannedDurationMs,
                    uploadStatus = PopUploadStatus.PENDING.name,
                    enqueuedAtEpochMs = enqueuedAtEpochMs
                )
            }
        )
        deleteActiveSession(playbackToken)
        return true
    }

    @Transaction
    open suspend fun pauseAll(occurredAtEpochMs: Long) {
        activeSessions().forEach { session ->
            if (session.lastResumedAtEpochMs != null) {
                updateActiveSession(
                    session.copy(
                        accumulatedDurationMs = session.accumulatedDurationMs +
                            activeSegmentDuration(session, occurredAtEpochMs),
                        lastResumedAtEpochMs = null,
                        playbackState = "PAUSED"
                    )
                )
            }
        }
    }

    @Transaction
    open suspend fun resumeAll(occurredAtEpochMs: Long) {
        activeSessions().forEach { session ->
            if (session.lastResumedAtEpochMs == null) {
                updateActiveSession(
                    session.copy(
                        lastResumedAtEpochMs = occurredAtEpochMs,
                        playbackState = "PLAYING"
                    )
                )
            }
        }
    }

    @Query(
        """
        SELECT batchId FROM pop_outbox
        WHERE destination = :destination
          AND uploadStatus = :pendingStatus
          AND batchId IS NOT NULL
          AND (nextRetryAtEpochMs IS NULL OR nextRetryAtEpochMs <= :now)
        GROUP BY batchId
        ORDER BY MIN(id) ASC
        LIMIT 1
        """
    )
    protected abstract suspend fun findRetryBatchId(
        destination: String,
        now: Long,
        pendingStatus: String = "PENDING"
    ): String?

    @Query(
        """
        SELECT * FROM pop_outbox
        WHERE destination = :destination
          AND uploadStatus = :pendingStatus
          AND batchId = :batchId
          AND (nextRetryAtEpochMs IS NULL OR nextRetryAtEpochMs <= :now)
        ORDER BY id ASC
        LIMIT :limit
        """
    )
    protected abstract suspend fun findPendingByBatchId(
        destination: String,
        batchId: String,
        now: Long,
        limit: Int,
        pendingStatus: String = "PENDING"
    ): List<PopOutboxEntity>

    @Query(
        """
        SELECT * FROM pop_outbox
        WHERE destination = :destination
          AND uploadStatus = :pendingStatus
          AND batchId IS NULL
          AND (nextRetryAtEpochMs IS NULL OR nextRetryAtEpochMs <= :now)
        ORDER BY id ASC
        LIMIT :limit
        """
    )
    protected abstract suspend fun findUnbatchedPending(
        destination: String,
        now: Long,
        limit: Int,
        pendingStatus: String = "PENDING"
    ): List<PopOutboxEntity>

    @Query(
        """
        UPDATE pop_outbox
        SET uploadStatus = :inFlightStatus,
            batchId = :batchId,
            attemptCount = attemptCount + 1,
            leaseExpiresAtEpochMs = :leaseExpiresAtEpochMs,
            lastError = NULL
        WHERE id IN (:ids)
          AND destination = :destination
          AND uploadStatus = :pendingStatus
        """
    )
    protected abstract suspend fun markInFlight(
        ids: List<Long>,
        destination: String,
        batchId: String,
        leaseExpiresAtEpochMs: Long,
        pendingStatus: String = "PENDING",
        inFlightStatus: String = "IN_FLIGHT"
    ): Int

    @Query(
        """
        UPDATE pop_outbox
        SET uploadStatus = :pendingStatus,
            leaseExpiresAtEpochMs = NULL
        WHERE uploadStatus = :inFlightStatus
          AND destination = :destination
          AND leaseExpiresAtEpochMs IS NOT NULL
          AND leaseExpiresAtEpochMs <= :now
        """
    )
    abstract suspend fun recoverExpiredLeases(
        destination: String,
        now: Long,
        inFlightStatus: String = "IN_FLIGHT",
        pendingStatus: String = "PENDING"
    ): Int

    @Transaction
    open suspend fun claimNextBatch(
        destination: PopDestination = PopDestination.CLOUD,
        newBatchId: String,
        now: Long,
        leaseExpiresAtEpochMs: Long,
        limit: Int
    ): ClaimedPopBatch? {
        require(limit in 1..50) { "POP batch limit must be between 1 and 50" }
        recoverExpiredLeases(destination.name, now)
        val retryBatchId = findRetryBatchId(destination.name, now)
        val effectiveBatchId = retryBatchId ?: newBatchId
        val candidates = if (retryBatchId != null) {
            findPendingByBatchId(destination.name, retryBatchId, now, limit)
        } else {
            findUnbatchedPending(destination.name, now, limit)
        }
        if (candidates.isEmpty()) return null
        if (
            markInFlight(
                ids = candidates.map(PopOutboxEntity::id),
                destination = destination.name,
                batchId = effectiveBatchId,
                leaseExpiresAtEpochMs = leaseExpiresAtEpochMs
            ) != candidates.size
        ) {
            return null
        }
        return ClaimedPopBatch(
            destination = destination,
            batchId = effectiveBatchId,
            events = candidates.map { event ->
                event.copy(
                    uploadStatus = PopUploadStatus.IN_FLIGHT.name,
                    batchId = effectiveBatchId,
                    attemptCount = event.attemptCount + 1,
                    leaseExpiresAtEpochMs = leaseExpiresAtEpochMs,
                    lastError = null
                )
            }
        )
    }

    @Query(
        "DELETE FROM pop_outbox WHERE destination = :destination " +
            "AND batchId = :batchId AND uploadStatus = :inFlightStatus"
    )
    abstract suspend fun acknowledgeBatch(
        destination: String = "CLOUD",
        batchId: String,
        inFlightStatus: String = "IN_FLIGHT"
    ): Int

    @Query(
        """
        UPDATE pop_outbox
        SET uploadStatus = :pendingStatus,
            nextRetryAtEpochMs = :nextRetryAtEpochMs,
            leaseExpiresAtEpochMs = NULL,
            lastError = :error
        WHERE destination = :destination
          AND batchId = :batchId AND uploadStatus = :inFlightStatus
        """
    )
    abstract suspend fun releaseBatchForRetry(
        destination: String = "CLOUD",
        batchId: String,
        nextRetryAtEpochMs: Long,
        error: String,
        inFlightStatus: String = "IN_FLIGHT",
        pendingStatus: String = "PENDING"
    ): Int

    @Query(
        """
        UPDATE pop_outbox
        SET uploadStatus = :blockedStatus,
            leaseExpiresAtEpochMs = NULL,
            lastError = :error
        WHERE destination = :destination
          AND batchId = :batchId AND uploadStatus = :inFlightStatus
        """
    )
    abstract suspend fun blockBatchForAuthentication(
        destination: String = "CLOUD",
        batchId: String,
        error: String,
        inFlightStatus: String = "IN_FLIGHT",
        blockedStatus: String = "AUTH_BLOCKED"
    ): Int

    @Query(
        """
        UPDATE pop_outbox
        SET uploadStatus = :pendingStatus,
            nextRetryAtEpochMs = NULL,
            lastError = NULL
        WHERE destination = :destination
          AND uploadStatus = :blockedStatus
        """
    )
    abstract suspend fun unblockAuthenticationFailures(
        destination: String = "CLOUD",
        blockedStatus: String = "AUTH_BLOCKED",
        pendingStatus: String = "PENDING"
    ): Int

    @Query(
        """
        UPDATE pop_outbox
        SET uploadStatus = :quarantinedStatus,
            leaseExpiresAtEpochMs = NULL,
            lastError = :error
        WHERE destination = :destination
          AND batchId = :batchId AND uploadStatus = :inFlightStatus
        """
    )
    abstract suspend fun quarantineBatch(
        destination: String = "CLOUD",
        batchId: String,
        error: String,
        inFlightStatus: String = "IN_FLIGHT",
        quarantinedStatus: String = "QUARANTINED"
    ): Int

    @Query("SELECT COUNT(*) FROM pop_outbox WHERE uploadStatus = :status")
    abstract suspend fun countByStatus(status: String): Int

    @Query(
        "SELECT COUNT(*) FROM pop_outbox WHERE destination = :destination AND uploadStatus = :status"
    )
    abstract suspend fun countByDestinationAndStatus(destination: String, status: String): Int

    @Query("SELECT occurredAtEpochMs FROM pop_outbox ORDER BY id ASC LIMIT 1")
    abstract suspend fun oldestEventEpochMs(): Long?

    @Query(
        "SELECT occurredAtEpochMs FROM pop_outbox WHERE destination = :destination " +
            "ORDER BY id ASC LIMIT 1"
    )
    abstract suspend fun oldestEventEpochMs(destination: String): Long?

    private fun activeSegmentDuration(
        session: PopActiveSessionEntity,
        occurredAtEpochMs: Long
    ): Long = session.lastResumedAtEpochMs
        ?.let { resumedAt -> (occurredAtEpochMs - resumedAt).coerceAtLeast(0L) }
        ?: 0L
}
