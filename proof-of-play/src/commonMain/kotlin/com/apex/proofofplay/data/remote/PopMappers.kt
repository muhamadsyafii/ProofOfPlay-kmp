/*
 * Created by Muhamad Syafii
 * 1/12/2026 - muhamadsyafii4@gmail.com
 * Copyright (c) 2026 Muhamad Syafii
 * SPDX-License-Identifier: MIT
 */

package com.apex.proofofplay.data.remote

import com.apex.proofofplay.data.local.PopOutboxEntity
import com.apex.proofofplay.domain.formatUtcEpochMillis
import com.apex.proofofplay.domain.model.PlaybackEndReason
import com.apex.proofofplay.domain.model.PopEventType

internal fun PopOutboxEntity.toRequest(): PopEventRequest = PopEventRequest(
    eventId = eventId,
    playSessionId = playSessionId,
    displayId = displayId.toOptionalWireId(),
    contentId = mediaId,
    campaignId = scheduleId.toOptionalWireId(),
    playlistId = layoutId.toOptionalWireId(),
    widgetId = widgetId.toOptionalWireId(),
    regionId = regionId.toOptionalWireText(),
    mediaType = mediaType.toOptionalWireText(),
    playedAt = formatUtcEpochMillis(occurredAtEpochMs),
    durationMs = durationMs.takeIf { it > 0L },
    plannedDurationMs = plannedDurationMs?.takeIf { it > 0L },
    status = toRemoteStatus(),
    endReason = endReason.toOptionalWireText(),
    tag = tag.toOptionalWireText(),
    payloadVersion = FULL_ANALYTICS_PAYLOAD_VERSION
)

private fun Int.toOptionalWireId(): String? = takeIf { it > 0 }?.toString()

private fun String?.toOptionalWireText(): String? =
    this?.trim()?.takeIf(String::isNotEmpty)?.take(MAX_WIRE_TEXT_LENGTH)

private fun PopOutboxEntity.toRemoteStatus(): String = when (eventType) {
    PopEventType.START.name -> PopApiStatus.STARTED
    PopEventType.END.name -> when (endReason) {
        PlaybackEndReason.COMPLETED.name -> PopApiStatus.COMPLETED
        PlaybackEndReason.MANUAL_SKIP.name,
        PlaybackEndReason.TIMELINE_REPLACED.name -> PopApiStatus.SKIPPED
        PlaybackEndReason.RENDERER_FAILED.name -> PopApiStatus.ERROR
        PlaybackEndReason.PLAYER_RECOVERED.name,
        PlaybackEndReason.APP_STOPPED.name,
        PlaybackEndReason.PROCESS_RESTARTED.name -> PopApiStatus.INTERRUPTED
        else -> PopApiStatus.ERROR
    }
    else -> PopApiStatus.ERROR
}.name

private enum class PopApiStatus {
    STARTED,
    COMPLETED,
    SKIPPED,
    ERROR,
    INTERRUPTED
}

private const val FULL_ANALYTICS_PAYLOAD_VERSION = 2
private const val MAX_WIRE_TEXT_LENGTH = 128
