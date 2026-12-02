/*
 * Created by Muhamad Syafii
 * 1/12/2026 - muhamadsyafii4@gmail.com
 * Copyright (c) 2026 Muhamad Syafii
 * SPDX-License-Identifier: MIT
 */

package com.apex.proofofplay.integration

import com.apex.proofofplay.PopNetworkTrace
import com.apex.proofofplay.domain.model.PlaybackEndedInput
import com.apex.proofofplay.domain.model.PlaybackEndReason
import com.apex.proofofplay.domain.model.PlaybackStartedInput
import com.apex.proofofplay.domain.model.PopCredentials
import com.apex.proofofplay.domain.model.PopDestination
import com.apex.proofofplay.domain.model.PopDestinationConfig
import com.apex.proofofplay.domain.model.PopQueueSnapshot

internal interface ProofOfPlayRecorder {
    suspend fun recordStart(input: PlaybackStartedInput): String
    suspend fun recordEnd(input: PlaybackEndedInput)
    suspend fun pauseAll(occurredAtEpochMs: Long)
    suspend fun resumeAll(occurredAtEpochMs: Long)
    suspend fun interruptAll(reason: PlaybackEndReason, occurredAtEpochMs: Long)
}

internal interface ProofOfPlayProvisioner {
    suspend fun ensureProvisioned(deviceId: String): ProofOfPlayProvisioningResult
    suspend fun provision(deviceId: String, token: String)
    suspend fun clearCredentials()
    suspend fun isProvisioned(): Boolean
}

enum class ProofOfPlayProvisioningResult {
    READY,
    NOT_CONFIGURED,
    RETRYABLE_FAILURE,
    REJECTED
}

internal interface ProofOfPlayMaintenance {
    suspend fun initialize()
    fun stop()
    suspend fun clearAllData()
    suspend fun queueSnapshot(): PopQueueSnapshot
}

/** Supplied by the host application without coupling this feature to :shared. */
internal interface ProofOfPlayEnvironment {
    val baseDirectory: String
    val deviceId: String
    val appVersion: String
    val destinationConfigs: List<PopDestinationConfig>
    val cloudApiBaseUrl: String
    val provisionKey: String
    val provisionKeyHeaderName: String

    fun destinationConfig(destination: PopDestination): PopDestinationConfig =
        destinationConfigs.first { it.destination == destination }

    fun debug(message: String)
    fun info(message: String)
    fun warning(message: String, throwable: Throwable? = null)
    fun error(message: String, throwable: Throwable? = null)
    fun networkTrace(trace: PopNetworkTrace) = Unit
}

/** Credentials are implemented by the host's platform-backed secure store. */
interface ProofOfPlayCredentialStore {
    suspend fun read(): PopCredentials?
    suspend fun readDeviceId(): String?
    suspend fun saveDeviceId(deviceId: String)
    suspend fun save(credentials: PopCredentials)
    suspend fun clearToken()
    suspend fun clear()
}
