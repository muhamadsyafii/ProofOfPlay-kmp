/*
 * Created by Muhamad Syafii
 * 1/12/2026 - muhamadsyafii4@gmail.com
 * Copyright (c) 2026 Muhamad Syafii
 * SPDX-License-Identifier: MIT
 */

package com.apex.proofofplay

import com.apex.proofofplay.data.local.ProofOfPlayDatabase
import com.apex.proofofplay.data.remote.PopBatchTransport
import com.apex.proofofplay.data.remote.PopTokenTransport
import com.apex.proofofplay.data.remote.createProofOfPlayHttpClient
import com.apex.proofofplay.data.repository.PopQueueStore
import com.apex.proofofplay.data.repository.ProofOfPlayEventRepository
import com.apex.proofofplay.delivery.ProofOfPlayDeliveryEngine
import com.apex.proofofplay.delivery.ProofOfPlayDeliveryRegistry
import com.apex.proofofplay.delivery.ProofOfPlayUploadScheduler
import com.apex.proofofplay.domain.model.PlaybackEndedInput
import com.apex.proofofplay.domain.model.PlaybackEndReason
import com.apex.proofofplay.domain.model.PlaybackStartedInput
import com.apex.proofofplay.domain.model.PopCredentials
import com.apex.proofofplay.domain.model.PopQueueSnapshot
import com.apex.proofofplay.integration.DefaultProofOfPlayMaintenance
import com.apex.proofofplay.integration.DefaultProofOfPlayProvisioner
import com.apex.proofofplay.integration.DefaultProofOfPlayRecorder
import com.apex.proofofplay.integration.ProofOfPlayCredentialStore
import com.apex.proofofplay.integration.ProofOfPlayEnvironment
import com.apex.proofofplay.integration.ProofOfPlayProvisioningResult
import com.apex.proofofplay.integration.ProofOfPlayTokenManager
import io.ktor.client.HttpClient
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** Public entry point for playback recording and queue observation. */
class ProofOfPlayClient internal constructor(
    private val deviceId: String,
    private val hasCloud: Boolean,
    private val recorder: DefaultProofOfPlayRecorder,
    private val provisioner: DefaultProofOfPlayProvisioner,
    private val maintenance: DefaultProofOfPlayMaintenance,
    private val database: ProofOfPlayDatabase,
    private val httpClient: HttpClient,
    private val onClose: () -> Unit
) {
    internal var isClosed: Boolean = false
        private set

    /** Persist a START event and return its session UUID. Use the input playbackToken for END. */
    suspend fun recordStart(input: PlaybackStartedInput): String {
        checkOpen()
        return recorder.recordStart(input)
    }
    /** Persist an END event for [PlaybackEndedInput.playbackToken]. */
    suspend fun recordEnd(input: PlaybackEndedInput) {
        checkOpen()
        recorder.recordEnd(input)
    }
    /** Pause duration accumulation for all currently active sessions. */
    suspend fun pauseAll(occurredAtEpochMs: Long) {
        checkOpen()
        recorder.pauseAll(occurredAtEpochMs)
    }
    /** Resume duration accumulation for all currently paused sessions. */
    suspend fun resumeAll(occurredAtEpochMs: Long) {
        checkOpen()
        recorder.resumeAll(occurredAtEpochMs)
    }
    /** End every active session with [reason], such as when the player stops. */
    suspend fun interruptAll(reason: PlaybackEndReason, occurredAtEpochMs: Long) {
        checkOpen()
        recorder.interruptAll(reason, occurredAtEpochMs)
    }

    /** Return persisted counts for pending, in-flight, blocked, and quarantined events. */
    suspend fun queueSnapshot(): PopQueueSnapshot {
        checkOpen()
        return maintenance.queueSnapshot()
    }
    /** Ensure a Cloud device token exists, or return READY when Cloud is disabled. */
    suspend fun ensureProvisioned(): ProofOfPlayProvisioningResult {
        checkOpen()
        if (!hasCloud) return ProofOfPlayProvisioningResult.READY
        return provisioner.ensureProvisioned(deviceId)
    }

    /** Deletes this device's local POP events and active sessions, then restarts reconciliation. */
    suspend fun clearLocalData() {
        checkOpen()
        maintenance.clearAllData()
        maintenance.initialize()
    }

    /** Stops background delivery and releases resources. Pending rows remain in the database. */
    fun close() {
        if (isClosed) return
        isClosed = true
        onClose()
        maintenance.stop()
        httpClient.close()
        database.close()
    }

    private fun checkOpen() = check(!isClosed) { "ProofOfPlayClient is closed" }
}

/** Optional host-owned store for reusing device tokens across process restarts. */
interface PopCredentialStore : ProofOfPlayCredentialStore

/** Process-only default. Pass a secure host-owned store if token persistence is needed. */
class InMemoryPopCredentialStore : PopCredentialStore {
    private val mutex = Mutex()
    private var credentials: PopCredentials? = null
    private var deviceId: String? = null

    override suspend fun read(): PopCredentials? = mutex.withLock { credentials }
    override suspend fun readDeviceId(): String? = mutex.withLock { deviceId }
    override suspend fun saveDeviceId(deviceId: String) { mutex.withLock { this.deviceId = deviceId } }
    override suspend fun save(credentials: PopCredentials) {
        mutex.withLock {
            deviceId = credentials.deviceId
            this.credentials = credentials
        }
    }
    override suspend fun clearToken() { mutex.withLock { credentials = null } }
    override suspend fun clear() {
        mutex.withLock {
            deviceId = null
            credentials = null
        }
    }
}

internal class ConfiguredPopEnvironment(
    private val config: ProofOfPlayConfig,
    override val baseDirectory: String
) : ProofOfPlayEnvironment {
    override val deviceId: String = config.deviceId
    override val appVersion: String = config.appVersion
    override val destinationConfigs = config.destinations()
    override val cloudApiBaseUrl: String = config.cloud?.baseUrl.orEmpty()
    override val provisionKey: String =
        (config.cloud?.credentials as? CloudCredentials.ProvisionKey)?.value.orEmpty()
    override val provisionKeyHeaderName: String =
        (config.cloud?.credentials as? CloudCredentials.ProvisionKey)?.headerName.orEmpty()

    override fun debug(message: String) = Unit
    override fun info(message: String) = Unit
    override fun warning(message: String, throwable: Throwable?) = Unit
    override fun error(message: String, throwable: Throwable?) = Unit
    override fun networkTrace(trace: PopNetworkTrace) {
        try {
            config.networkObserver?.onTrace(trace)
        } catch (_: Exception) {
            // A host-side diagnostics failure must never interrupt POP delivery.
        }
    }
}

internal suspend fun createProofOfPlayClient(
    config: ProofOfPlayConfig,
    database: ProofOfPlayDatabase,
    baseDirectory: String,
    credentialStore: PopCredentialStore,
    schedulerFactory: (ProofOfPlayDeliveryRegistry, ProofOfPlayEnvironment) -> ProofOfPlayUploadScheduler,
    httpClient: HttpClient = createProofOfPlayHttpClient(),
    onRegistryReady: (ProofOfPlayDeliveryRegistry) -> Unit = {},
    onClose: () -> Unit = {}
): ProofOfPlayClient {
    val environment = ConfiguredPopEnvironment(config, baseDirectory)
    try {
        credentialStore.saveDeviceId(config.deviceId)
        val suppliedToken = config.cloud?.credentials as? CloudCredentials.DeviceToken
        if (suppliedToken != null) {
            credentialStore.save(PopCredentials(config.deviceId, suppliedToken.value))
        }
        val dao = database.dao()
        val queueStore = PopQueueStore(dao, environment.destinationConfigs.map { it.destination })
        val tokenManager = ProofOfPlayTokenManager(
            credentialStore,
            PopTokenTransport(httpClient, environment),
            environment
        )
        val deliveryRegistry = ProofOfPlayDeliveryRegistry(
            environment.destinationConfigs.map { destination ->
                ProofOfPlayDeliveryEngine(
                    queue = queueStore.queue(destination.destination),
                    transport = PopBatchTransport(httpClient, credentialStore, environment, destination),
                    tokenManager = tokenManager,
                    environment = environment
                )
            }
        )
        val scheduler = schedulerFactory(deliveryRegistry, environment)
        val recorder = DefaultProofOfPlayRecorder(
            repository = ProofOfPlayEventRepository(dao, queueStore.destinations),
            scheduler = scheduler,
            environment = environment
        )
        val provisioner = DefaultProofOfPlayProvisioner(
            credentialStore = credentialStore,
            tokenManager = tokenManager,
            queueStore = queueStore,
            scheduler = scheduler
        )
        val maintenance = DefaultProofOfPlayMaintenance(recorder, scheduler, queueStore, environment)
        onRegistryReady(deliveryRegistry)
        maintenance.initialize()
        return ProofOfPlayClient(config.deviceId, config.cloud != null, recorder, provisioner, maintenance,
            database, httpClient, onClose)
    } catch (error: Throwable) {
        httpClient.close()
        database.close()
        throw error
    }
}
