/*
 * Created by Muhamad Syafii
 * 1/12/2026 - muhamadsyafii4@gmail.com
 * Copyright (c) 2026 Muhamad Syafii
 * SPDX-License-Identifier: MIT
 */

package com.apex.proofofplay.data.remote

import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import okhttp3.Interceptor

internal actual fun createProofOfPlayHttpClient(): HttpClient = createProofOfPlayHttpClient(null)

internal fun createProofOfPlayHttpClient(networkInterceptor: Interceptor?): HttpClient = HttpClient(OkHttp) {
    if (networkInterceptor != null) {
        engine { addNetworkInterceptor(networkInterceptor) }
    }
    configureProofOfPlayHttpClient()
}
