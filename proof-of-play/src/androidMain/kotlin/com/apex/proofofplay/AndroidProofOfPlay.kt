/*
 * Created by Muhamad Syafii
 * 1/12/2026 - muhamadsyafii4@gmail.com
 * Copyright (c) 2026 Muhamad Syafii
 * SPDX-License-Identifier: MIT
 */

package com.apex.proofofplay

import android.content.Context
import com.apex.proofofplay.data.local.createProofOfPlayDatabase
import com.apex.proofofplay.data.remote.createProofOfPlayHttpClient
import com.apex.proofofplay.delivery.AndroidProofOfPlayRuntime
import com.apex.proofofplay.delivery.AndroidProofOfPlayUploadScheduler
import java.io.File
import java.math.BigInteger
import java.security.MessageDigest
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import okhttp3.Interceptor

/** Android entry point. Call from Application startup so WorkManager can resume pending uploads. */
object AndroidProofOfPlay {
    private val initMutex = Mutex()
    private var client: ProofOfPlayClient? = null
    private var activeConfig: ProofOfPlayConfig? = null

    /**
     * Initializes the POP library with runtime URLs and credentials.
     * Provision keys and supplied device tokens stay in process memory unless the host provides a
     * secure [PopCredentialStore]. A fresh process must call this method again.
     * [networkInterceptor] observes the internal OkHttp traffic. Install diagnostics only in
     * development builds and redact sensitive headers before storing requests.
     */
    suspend fun init(
        context: Context,
        config: ProofOfPlayConfig,
        credentialStore: PopCredentialStore = InMemoryPopCredentialStore(),
        networkInterceptor: Interceptor? = null
    ): ProofOfPlayClient = initMutex.withLock {
        client?.takeIf { !it.isClosed }?.let { existing ->
            require(config == activeConfig) { "POP is already initialized with a different configuration" }
            return@withLock existing
        }
        val appContext = context.applicationContext
        val baseDirectory = File(appContext.filesDir, "proof_of_play/${deviceDirectoryName(config.deviceId)}")
            .absolutePath
        val database = createProofOfPlayDatabase(appContext, baseDirectory)
        try {
            createProofOfPlayClient(
                config = config,
                database = database,
                baseDirectory = baseDirectory,
                credentialStore = credentialStore,
                httpClient = createProofOfPlayHttpClient(networkInterceptor),
                schedulerFactory = { registry, environment ->
                    AndroidProofOfPlayUploadScheduler(appContext, environment.destinationConfigs)
                },
                onRegistryReady = { registry ->
                    AndroidProofOfPlayRuntime.deliveryRegistry = registry
                },
                onClose = {
                    AndroidProofOfPlayRuntime.deliveryRegistry = null
                }
            ).also {
                client = it
                activeConfig = config
            }
        } catch (error: Throwable) {
            AndroidProofOfPlayRuntime.deliveryRegistry = null
            throw error
        }
    }

    /** Stops delivery and releases resources while preserving the outbox on disk. */
    suspend fun shutdown() = initMutex.withLock {
        client?.close()
        client = null
        activeConfig = null
        AndroidProofOfPlayRuntime.deliveryRegistry = null
    }
}

private fun deviceDirectoryName(deviceId: String): String {
    val digest = MessageDigest.getInstance("SHA-256").digest(deviceId.encodeToByteArray())
    return BigInteger(1, digest).toString(16).padStart(64, '0')
}
