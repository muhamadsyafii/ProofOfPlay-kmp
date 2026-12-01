/*
 * Created by Muhamad Syafii
 * 1/12/2026 - muhamadsyafii4@gmail.com
 * Copyright (c) 2026 Muhamad Syafii
 * SPDX-License-Identifier: MIT
 */

package com.apex.proofofplay.domain.model

internal enum class PopEventType {
    START,
    END
}

/** Independent destinations for copies of the same playback event. */
enum class PopDestination {
    LOCAL,
    CLOUD
}

internal data class PopDestinationConfig(
    val destination: PopDestination,
    val baseUrl: String,
    val requiresInternet: Boolean,
    val authentication: PopAuthentication =
        if (destination == PopDestination.CLOUD) PopAuthentication.DeviceToken else PopAuthentication.None
)

internal sealed interface PopAuthentication {
    data object None : PopAuthentication
    data object DeviceToken : PopAuthentication
}

/** Reason used to map an END event to the POP V2 wire status. */
enum class PlaybackEndReason {
    COMPLETED,
    MANUAL_SKIP,
    RENDERER_FAILED,
    TIMELINE_REPLACED,
    PLAYER_RECOVERED,
    APP_STOPPED,
    PROCESS_RESTARTED
}

internal enum class PopUploadStatus {
    PENDING,
    IN_FLIGHT,
    AUTH_BLOCKED,
    QUARANTINED
}

/**
 * Playback START reported by the host player.
 *
 * [playbackToken] identifies one active playback and must be reused for its END event.
 * [contentId] is the non-blank wire `content_id`; optional numeric IDs use zero when absent.
 * [occurredAtEpochMs] is the actual occurrence time in Unix milliseconds.
 */
data class PlaybackStartedInput(
    val playbackToken: String,
    val mediaType: String,
    val contentId: String,
    val scheduleId: Int = 0,
    val displayId: Int = 0,
    val layoutId: Int = 0,
    val widgetId: Int = 0,
    val regionId: String = "",
    val tag: String = "",
    val plannedDurationMs: Long? = null,
    val occurredAtEpochMs: Long
)

/** Playback END for a previously started [playbackToken]. */
data class PlaybackEndedInput(
    val playbackToken: String,
    val reason: PlaybackEndReason,
    val occurredAtEpochMs: Long
)

/** Current persisted outbox and active-session counts across enabled destinations. */
data class PopQueueSnapshot(
    val pending: Int,
    val inFlight: Int,
    val authBlocked: Int,
    val quarantined: Int,
    val activeSessions: Int,
    val oldestEventEpochMs: Long?,
    val destinations: List<PopDestinationQueueSnapshot> = emptyList()
)

/** Current persisted outbox counts for one destination. */
data class PopDestinationQueueSnapshot(
    val destination: PopDestination,
    val pending: Int,
    val inFlight: Int,
    val authBlocked: Int,
    val quarantined: Int,
    val activeSessions: Int,
    val oldestEventEpochMs: Long?
)

/** Device-bound bearer token for implementations of the host credential store. */
data class PopCredentials(
    val deviceId: String,
    val token: String
) {
    override fun toString(): String = "PopCredentials(deviceId=$deviceId, token=<redacted>)"
}
