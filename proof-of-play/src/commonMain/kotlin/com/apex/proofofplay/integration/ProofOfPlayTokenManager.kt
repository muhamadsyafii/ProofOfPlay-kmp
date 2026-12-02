/*
 * Created by Muhamad Syafii
 * 1/12/2026 - muhamadsyafii4@gmail.com
 * Copyright (c) 2026 Muhamad Syafii
 * SPDX-License-Identifier: MIT
 */

package com.apex.proofofplay.integration

import com.apex.proofofplay.data.remote.PopTokenResult
import com.apex.proofofplay.data.remote.PopTokenTransport
import com.apex.proofofplay.isValidPopBearerToken
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

internal class ProofOfPlayTokenManager(
    private val credentialStore: ProofOfPlayCredentialStore,
    private val tokenTransport: PopTokenTransport,
    private val environment: ProofOfPlayEnvironment
) {
    private val mutex = Mutex()

    suspend fun ensure(deviceId: String, forceRefresh: Boolean = false): ProofOfPlayProvisioningResult =
        mutex.withLock {
            val normalizedDeviceId = deviceId.trim()
            if (normalizedDeviceId.isEmpty() || normalizedDeviceId.length > MAX_DEVICE_ID_LENGTH) {
                environment.warning("POP_AUTH_REJECTED | reason=invalid-device-id")
                return@withLock ProofOfPlayProvisioningResult.REJECTED
            }

            credentialStore.saveDeviceId(normalizedDeviceId)
            val existing = credentialStore.read()
            if (!forceRefresh && existing?.deviceId == normalizedDeviceId &&
                isValidPopBearerToken(existing.token)) {
                environment.debug("POP_AUTH_READY | source=stored-credential")
                return@withLock ProofOfPlayProvisioningResult.READY
            }

            val provisionKey = environment.provisionKey.trim()
            if (provisionKey.isEmpty()) {
                environment.warning("POP_AUTH_NOT_CONFIGURED | reason=missing-provision-key")
                return@withLock ProofOfPlayProvisioningResult.NOT_CONFIGURED
            }

            if (forceRefresh) credentialStore.clearToken()
            when (val result = tokenTransport.generate(normalizedDeviceId, provisionKey)) {
                is PopTokenResult.Issued -> {
                    credentialStore.save(result.credentials)
                    environment.info("POP device token provisioned for device=$normalizedDeviceId")
                    ProofOfPlayProvisioningResult.READY
                }

                is PopTokenResult.Retryable -> {
                    environment.warning("POP token provisioning scheduled for retry: ${result.message}")
                    ProofOfPlayProvisioningResult.RETRYABLE_FAILURE
                }

                is PopTokenResult.Rejected -> {
                    environment.error("POP token provisioning rejected: ${result.message}")
                    ProofOfPlayProvisioningResult.REJECTED
                }
            }
        }

    suspend fun ensureRememberedDevice(): ProofOfPlayProvisioningResult {
        val deviceId = credentialStore.readDeviceId()
            ?: return ProofOfPlayProvisioningResult.NOT_CONFIGURED
        return ensure(deviceId)
    }

    suspend fun refreshRememberedDevice(): ProofOfPlayProvisioningResult {
        val deviceId = credentialStore.readDeviceId()
            ?: return ProofOfPlayProvisioningResult.NOT_CONFIGURED
        return ensure(deviceId, forceRefresh = true)
    }

    private companion object {
        const val MAX_DEVICE_ID_LENGTH = 128
    }
}
