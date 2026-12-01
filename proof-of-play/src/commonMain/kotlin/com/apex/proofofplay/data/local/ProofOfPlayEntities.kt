/*
 * Created by Muhamad Syafii
 * 1/12/2026 - muhamadsyafii4@gmail.com
 * Copyright (c) 2026 Muhamad Syafii
 * SPDX-License-Identifier: MIT
 */

package com.apex.proofofplay.data.local

import androidx.room3.Entity
import androidx.room3.Index
import androidx.room3.PrimaryKey
import androidx.room3.ColumnInfo
import com.apex.proofofplay.domain.model.PopDestination

@Entity(
    tableName = "pop_outbox",
    indices = [
        Index(value = ["eventId", "destination"], unique = true),
        Index(value = ["playSessionId"]),
        Index(value = ["playbackToken"]),
        Index(value = ["destination", "uploadStatus", "nextRetryAtEpochMs", "id"]),
        Index(value = ["destination", "batchId", "uploadStatus"]),
        Index(value = ["destination", "leaseExpiresAtEpochMs"])
    ]
)
internal data class PopOutboxEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val eventId: String,
    @ColumnInfo(defaultValue = "'CLOUD'")
    val destination: String = PopDestination.CLOUD.name,
    val playSessionId: String,
    val playbackToken: String,
    val eventType: String,
    val endReason: String?,
    val mediaType: String,
    val scheduleId: Int,
    val displayId: Int,
    val layoutId: Int,
    val mediaId: String,
    val widgetId: Int,
    val regionId: String,
    val tag: String,
    val occurredAtEpochMs: Long,
    val durationMs: Long,
    val plannedDurationMs: Long?,
    val uploadStatus: String,
    val batchId: String? = null,
    val attemptCount: Int = 0,
    val nextRetryAtEpochMs: Long? = null,
    val leaseExpiresAtEpochMs: Long? = null,
    val lastError: String? = null,
    val enqueuedAtEpochMs: Long
)

@Entity(
    tableName = "pop_active_session",
    indices = [
        Index(value = ["playSessionId"], unique = true),
        Index(value = ["regionId"])
    ]
)
internal data class PopActiveSessionEntity(
    @PrimaryKey
    val playbackToken: String,
    val playSessionId: String,
    val mediaType: String,
    val scheduleId: Int,
    val displayId: Int,
    val layoutId: Int,
    val mediaId: String,
    val widgetId: Int,
    val regionId: String,
    val tag: String,
    val startedAtEpochMs: Long,
    val lastResumedAtEpochMs: Long?,
    val accumulatedDurationMs: Long,
    val plannedDurationMs: Long?,
    val playbackState: String
)

internal data class ClaimedPopBatch(
    val destination: PopDestination = PopDestination.CLOUD,
    val batchId: String,
    val events: List<PopOutboxEntity>
)
