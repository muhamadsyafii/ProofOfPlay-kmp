/*
 * Created by Muhamad Syafii
 * 1/12/2026 - muhamadsyafii4@gmail.com
 * Copyright (c) 2026 Muhamad Syafii
 * SPDX-License-Identifier: MIT
 */

package com.apex.proofofplay.data.remote

import io.ktor.client.HttpClient
import io.ktor.client.HttpClientConfig
import io.ktor.client.engine.HttpClientEngineConfig
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.serialization.kotlinx.json.json
import kotlinx.serialization.json.Json

private val popJson = Json {
    ignoreUnknownKeys = true
    explicitNulls = false
    isLenient = false
}

internal fun <T : HttpClientEngineConfig> HttpClientConfig<T>.configureProofOfPlayHttpClient() {
    expectSuccess = false
    followRedirects = false
    install(ContentNegotiation) {
        json(popJson)
    }
    install(HttpTimeout) {
        connectTimeoutMillis = 30_000
        requestTimeoutMillis = 45_000
        socketTimeoutMillis = 30_000
    }
}

internal expect fun createProofOfPlayHttpClient(): HttpClient
