/*
 * Created by Muhamad Syafii
 * 1/12/2026 - muhamadsyafii4@gmail.com
 * Copyright (c) 2026 Muhamad Syafii
 * SPDX-License-Identifier: MIT
 */

package com.apex.proofofplay.data.remote

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
internal data class PopTokenRequest(
    @SerialName("device_id") val deviceId: String
)

@Serializable
internal data class PopTokenResponse(
    @SerialName("device_id") val deviceId: String,
    val token: String
)

@Serializable
internal data class PopBatchRequest(
    @SerialName("batch_id") val batchId: String,
    @SerialName("device_id") val deviceId: String,
    @SerialName("app_version") val appVersion: String,
    @SerialName("sent_at") val sentAt: String,
    val events: List<PopEventRequest>
)

@Serializable
internal data class PopEventRequest(
    @SerialName("event_id") val eventId: String,
    @SerialName("play_session_id") val playSessionId: String,
    @SerialName("display_id") val displayId: String?,
    @SerialName("content_id") val contentId: String,
    @SerialName("campaign_id") val campaignId: String?,
    @SerialName("playlist_id") val playlistId: String?,
    @SerialName("widget_id") val widgetId: String?,
    @SerialName("region_id") val regionId: String?,
    @SerialName("media_type") val mediaType: String?,
    @SerialName("played_at") val playedAt: String,
    @SerialName("duration_ms") val durationMs: Long?,
    @SerialName("planned_duration_ms") val plannedDurationMs: Long?,
    val status: String,
    @SerialName("end_reason") val endReason: String?,
    val tag: String?,
    @SerialName("payload_version") val payloadVersion: Int
)

@Serializable
internal data class PopBatchResponse(
    val accepted: Int,
    @SerialName("batch_id") val batchId: String,
    val status: String
)
