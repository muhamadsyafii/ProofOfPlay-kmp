/*
 * Created by Muhamad Syafii
 * 1/12/2026 - muhamadsyafii4@gmail.com
 * Copyright (c) 2026 Muhamad Syafii
 * SPDX-License-Identifier: MIT
 */

package com.apex.proofofplay.data.local

import com.apex.proofofplay.data.repository.ProofOfPlayEventRepository
import com.apex.proofofplay.domain.model.PlaybackStartedInput
import com.apex.proofofplay.domain.model.PopDestination
import com.apex.proofofplay.domain.model.PopUploadStatus
import kotlin.io.path.createTempDirectory
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull

class ProofOfPlayDatabaseTest {
    private lateinit var temporaryDirectory: java.io.File
    private lateinit var database: ProofOfPlayDatabase
    private lateinit var dao: ProofOfPlayDao

    @BeforeTest
    fun setUp() {
        temporaryDirectory = createTempDirectory("pop-database-test-").toFile()
        database = createProofOfPlayDatabase(temporaryDirectory.absolutePath)
        dao = database.dao()
    }

    @AfterTest
    fun tearDown() {
        database.close()
        temporaryDirectory.deleteRecursively()
    }

    @Test
    fun startAndEndAreSeparateEventsWithOneSession() = kotlinx.coroutines.test.runTest {
        val repository = ProofOfPlayEventRepository(dao)
        val sessionId = repository.recordStart(startInput("token-1", occurredAt = 1_000L))
        repository.recordEnd("token-1", "COMPLETED", occurredAtEpochMs = 6_000L)

        val batch = dao.claimNextBatch(
            newBatchId = "batch-1",
            now = Long.MAX_VALUE - 1,
            leaseExpiresAtEpochMs = Long.MAX_VALUE,
            limit = 50
        )

        assertNotNull(batch)
        assertEquals(2, batch.events.size)
        val start = batch.events[0]
        val end = batch.events[1]
        assertEquals("START", start.eventType)
        assertEquals("END", end.eventType)
        assertNotEquals(start.eventId, end.eventId)
        assertEquals(sessionId, start.playSessionId)
        assertEquals(sessionId, end.playSessionId)
        assertEquals(5_000L, end.durationMs)
        assertEquals(0, dao.activeSessionCount())
    }

    @Test
    fun dualDestinationUsesStableEventIdAndAcknowledgesIndependently() =
        kotlinx.coroutines.test.runTest {
            val repository = ProofOfPlayEventRepository(
                dao = dao,
                destinations = listOf(PopDestination.LOCAL, PopDestination.CLOUD)
            )
            repository.recordStart(startInput("token-1", occurredAt = 1_000L))

            val localBatch = dao.claimNextBatch(
                destination = PopDestination.LOCAL,
                newBatchId = "local-batch",
                now = Long.MAX_VALUE - 1,
                leaseExpiresAtEpochMs = Long.MAX_VALUE,
                limit = 50
            )
            val cloudBatch = dao.claimNextBatch(
                destination = PopDestination.CLOUD,
                newBatchId = "cloud-batch",
                now = Long.MAX_VALUE - 1,
                leaseExpiresAtEpochMs = Long.MAX_VALUE,
                limit = 50
            )

            assertNotNull(localBatch)
            assertNotNull(cloudBatch)
            assertEquals(localBatch.events.single().eventId, cloudBatch.events.single().eventId)
            assertEquals("LOCAL", localBatch.events.single().destination)
            assertEquals("CLOUD", cloudBatch.events.single().destination)

            dao.acknowledgeBatch(destination = "LOCAL", batchId = localBatch.batchId)

            assertEquals(
                0,
                dao.countByDestinationAndStatus("LOCAL", PopUploadStatus.IN_FLIGHT.name)
            )
            assertEquals(
                1,
                dao.countByDestinationAndStatus("CLOUD", PopUploadStatus.IN_FLIGHT.name)
            )
        }

    @Test
    fun pauseTimeIsNotIncludedInActualDuration() = kotlinx.coroutines.test.runTest {
        val repository = ProofOfPlayEventRepository(dao)
        repository.recordStart(startInput("token-1", occurredAt = 1_000L))
        repository.pauseAll(4_000L)
        repository.resumeAll(9_000L)
        repository.recordEnd("token-1", "COMPLETED", occurredAtEpochMs = 11_000L)

        val batch = dao.claimNextBatch(
            newBatchId = "batch-1",
            now = Long.MAX_VALUE - 1,
            leaseExpiresAtEpochMs = Long.MAX_VALUE,
            limit = 50
        )

        assertEquals(5_000L, batch?.events?.last()?.durationMs)
    }

    @Test
    fun duplicateStartForTheSamePlaybackTokenIsIdempotent() = kotlinx.coroutines.test.runTest {
        val repository = ProofOfPlayEventRepository(dao)
        val firstSession = repository.recordStart(startInput("token-1", occurredAt = 1_000L))
        val secondSession = repository.recordStart(startInput("token-1", occurredAt = 2_000L))

        val batch = dao.claimNextBatch(
            newBatchId = "batch-1",
            now = Long.MAX_VALUE - 1,
            leaseExpiresAtEpochMs = Long.MAX_VALUE,
            limit = 50
        )

        assertEquals(firstSession, secondSession)
        assertEquals(1, batch?.events?.size)
        assertEquals(1, dao.activeSessionCount())
    }

    @Test
    fun clearAllDataRemovesActiveSessionsAndQueuedEvents() = kotlinx.coroutines.test.runTest {
        val repository = ProofOfPlayEventRepository(dao)
        repository.recordStart(startInput("token-1", occurredAt = 1_000L))

        dao.clearAllData()

        assertEquals(0, dao.activeSessionCount())
        assertEquals(0, dao.countByStatus(PopUploadStatus.PENDING.name))
        assertEquals(null, dao.oldestEventEpochMs())
    }

    @Test
    fun retryKeepsBatchIdAndClaimIsBoundedToFifty() = kotlinx.coroutines.test.runTest {
        val repository = ProofOfPlayEventRepository(dao)
        repeat(51) { index ->
            repository.recordStart(startInput("token-$index", occurredAt = index + 1L))
        }
        val first = dao.claimNextBatch(
            newBatchId = "batch-original",
            now = Long.MAX_VALUE - 2,
            leaseExpiresAtEpochMs = Long.MAX_VALUE - 1,
            limit = 50
        )
        assertEquals(50, first?.events?.size)
        dao.releaseBatchForRetry(
            batchId = "batch-original",
            nextRetryAtEpochMs = 10L,
            error = "timeout"
        )

        val retried = dao.claimNextBatch(
            newBatchId = "batch-new",
            now = Long.MAX_VALUE - 2,
            leaseExpiresAtEpochMs = Long.MAX_VALUE - 1,
            limit = 50
        )

        assertEquals("batch-original", retried?.batchId)
        assertEquals(50, retried?.events?.size)
    }

    @Test
    fun unrelatedInvalidPayloadRemainsQuarantined() = kotlinx.coroutines.test.runTest {
        val repository = ProofOfPlayEventRepository(dao)
        repository.recordStart(startInput("token-1", occurredAt = 1_000L))
        dao.claimNextBatch(
            newBatchId = "invalid-batch",
            now = Long.MAX_VALUE - 2,
            leaseExpiresAtEpochMs = Long.MAX_VALUE - 1,
            limit = 50
        )
        dao.quarantineBatch(
            batchId = "invalid-batch",
            error = "{\"error\":\"events[0]: event_id harus UUID\"}"
        )

        assertEquals(0, dao.countByStatus(PopUploadStatus.PENDING.name))
        assertEquals(1, dao.countByStatus(PopUploadStatus.QUARANTINED.name))
    }

    private fun startInput(token: String, occurredAt: Long) = PlaybackStartedInput(
        playbackToken = token,
        mediaType = "VIDEO",
        scheduleId = 11,
        displayId = 12,
        layoutId = 13,
        contentId = "14",
        widgetId = 15,
        regionId = "region-1",
        tag = "test",
        plannedDurationMs = 30_000L,
        occurredAtEpochMs = occurredAt
    )

}
