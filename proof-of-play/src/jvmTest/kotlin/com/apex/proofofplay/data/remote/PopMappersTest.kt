/*
 * Created by Muhamad Syafii
 * 1/12/2026 - muhamadsyafii4@gmail.com
 * Copyright (c) 2026 Muhamad Syafii
 * SPDX-License-Identifier: MIT
 */

package com.apex.proofofplay.data.remote

import com.apex.proofofplay.data.local.PopOutboxEntity
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class PopMappersTest {
    @Test
    fun startMapsToBackendContractWithoutZeroDuration() {
        val request = event(eventType = "START").toRequest()

        assertEquals("d82fd120-91b8-4997-bbbf-e555290b69a9", request.playSessionId)
        assertEquals("12", request.displayId)
        assertEquals("14", request.contentId)
        assertEquals("11", request.campaignId)
        assertEquals("13", request.playlistId)
        assertEquals("15", request.widgetId)
        assertEquals("region-1", request.regionId)
        assertEquals("VIDEO", request.mediaType)
        assertEquals("2023-11-14T22:13:20Z", request.playedAt)
        assertEquals(30_000L, request.plannedDurationMs)
        assertEquals("STARTED", request.status)
        assertEquals("test", request.tag)
        assertEquals(2, request.payloadVersion)
        assertNull(request.durationMs)
        assertNull(request.endReason)
    }

    @Test
    fun endReasonsMapToStableBackendStatuses() {
        val expectedStatuses = mapOf(
            "COMPLETED" to "COMPLETED",
            "MANUAL_SKIP" to "SKIPPED",
            "TIMELINE_REPLACED" to "SKIPPED",
            "RENDERER_FAILED" to "ERROR",
            "PLAYER_RECOVERED" to "INTERRUPTED",
            "APP_STOPPED" to "INTERRUPTED",
            "PROCESS_RESTARTED" to "INTERRUPTED"
        )

        expectedStatuses.forEach { (reason, expectedStatus) ->
            val request = event(
                eventType = "END",
                endReason = reason,
                durationMs = 15_000L
            ).toRequest()

            assertEquals(expectedStatus, request.status, reason)
            assertEquals(15_000L, request.durationMs, reason)
            assertEquals(reason, request.endReason, reason)
            assertEquals(2, request.payloadVersion, reason)
        }
    }

    @Test
    fun optionalFullAnalyticsFieldsAreOmittedWhenMetadataIsUnavailable() {
        val request = event(eventType = "START").copy(
            displayId = 0,
            scheduleId = 0,
            widgetId = 0,
            regionId = " ",
            mediaType = "",
            tag = "",
            plannedDurationMs = 0L
        ).toRequest()

        assertNull(request.displayId)
        assertNull(request.campaignId)
        assertNull(request.widgetId)
        assertNull(request.regionId)
        assertNull(request.mediaType)
        assertNull(request.tag)
        assertNull(request.plannedDurationMs)
    }

    private fun event(
        eventType: String,
        endReason: String? = null,
        durationMs: Long = 0L
    ) = PopOutboxEntity(
        id = 1,
        eventId = "18c570e8-ae31-482d-9d6f-d3e346bf7698",
        playSessionId = "d82fd120-91b8-4997-bbbf-e555290b69a9",
        playbackToken = "token-1",
        eventType = eventType,
        endReason = endReason,
        mediaType = "VIDEO",
        scheduleId = 11,
        displayId = 12,
        layoutId = 13,
        mediaId = "14",
        widgetId = 15,
        regionId = "region-1",
        tag = "test",
        occurredAtEpochMs = 1_700_000_000_000L,
        durationMs = durationMs,
        plannedDurationMs = 30_000L,
        uploadStatus = "IN_FLIGHT",
        batchId = "73efa89f-abba-4a6f-86df-eaac47541740",
        attemptCount = 1,
        enqueuedAtEpochMs = 1_700_000_000_000L
    )
}
