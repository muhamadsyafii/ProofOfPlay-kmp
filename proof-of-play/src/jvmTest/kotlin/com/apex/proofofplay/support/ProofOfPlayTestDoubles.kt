/*
 * Created by Muhamad Syafii
 * 1/12/2026 - muhamadsyafii4@gmail.com
 * Copyright (c) 2026 Muhamad Syafii
 * SPDX-License-Identifier: MIT
 */

package com.apex.proofofplay.support

import com.apex.proofofplay.PopNetworkTrace
import com.apex.proofofplay.domain.model.PopCredentials
import com.apex.proofofplay.domain.model.PopDestination
import com.apex.proofofplay.domain.model.PopDestinationConfig
import com.apex.proofofplay.integration.ProofOfPlayCredentialStore
import com.apex.proofofplay.integration.ProofOfPlayEnvironment

internal class InMemoryPopCredentialStore(
    initialDeviceId: String? = null,
    initialToken: String? = null
) : ProofOfPlayCredentialStore {
    var deviceId: String? = initialDeviceId
        private set
    var token: String? = initialToken
        private set

    override suspend fun read(): PopCredentials? {
        val currentDeviceId = deviceId
        val currentToken = token
        return if (currentDeviceId != null && currentToken != null) {
            PopCredentials(currentDeviceId, currentToken)
        } else {
            null
        }
    }

    override suspend fun readDeviceId(): String? = deviceId

    override suspend fun saveDeviceId(deviceId: String) {
        if (this.deviceId != deviceId) token = null
        this.deviceId = deviceId
    }

    override suspend fun save(credentials: PopCredentials) {
        deviceId = credentials.deviceId
        token = credentials.token
    }

    override suspend fun clearToken() {
        token = null
    }

    override suspend fun clear() {
        deviceId = null
        token = null
    }
}

internal class FakeProofOfPlayEnvironment(
    override val deviceId: String = "device-1",
    override val provisionKey: String = "",
    override val provisionKeyHeaderName: String = "X-Provision-Key",
    override val cloudApiBaseUrl: String = "https://pop-api.example",
    override val destinationConfigs: List<PopDestinationConfig> = listOf(
        PopDestinationConfig(
            destination = PopDestination.CLOUD,
            baseUrl = cloudApiBaseUrl,
            requiresInternet = true
        )
    ),
    override val appVersion: String = "1.0.0",
    override val baseDirectory: String = "."
) : ProofOfPlayEnvironment {
    val debugMessages = mutableListOf<String>()
    val infoMessages = mutableListOf<String>()
    val warningMessages = mutableListOf<String>()
    val errorMessages = mutableListOf<String>()
    val networkTraces = mutableListOf<PopNetworkTrace>()

    override fun debug(message: String) {
        debugMessages += message
    }

    override fun info(message: String) {
        infoMessages += message
    }

    override fun warning(message: String, throwable: Throwable?) {
        warningMessages += message
    }

    override fun error(message: String, throwable: Throwable?) {
        errorMessages += message
    }

    override fun networkTrace(trace: PopNetworkTrace) {
        networkTraces += trace
    }
}
