/*
 * Created by Muhamad Syafii
 * 1/12/2026 - muhamadsyafii4@gmail.com
 * Copyright (c) 2026 Muhamad Syafii
 * SPDX-License-Identifier: MIT
 */

package com.apex.proofofplay.data.remote

import io.ktor.client.request.HttpRequestBuilder
import io.ktor.client.request.header
import io.ktor.client.statement.HttpResponse
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType

internal object PopHttpContract {
    const val TOKEN_PATH = "/v1/pop/auth/token"
    const val BATCH_PATH = "/v1/pop/batches"
    const val DEVICE_ID_HEADER = "X-Device-Id"
}

internal fun String.toPopEndpoint(path: String): String = trim().trimEnd('/') + path

internal fun HttpRequestBuilder.configurePopJsonRequest() {
    header(HttpHeaders.Accept, ContentType.Application.Json)
    contentType(ContentType.Application.Json)
}

// Server error bodies can echo credentials. Only the numeric status is retained in logs/outbox.
internal fun HttpResponse.safePopErrorMessage(): String = "HTTP ${status.value}"

internal fun HttpResponse.retryAfterMillis(): Long? =
    headers[HttpHeaders.RetryAfter]
        ?.trim()
        ?.toLongOrNull()
        ?.coerceAtLeast(0L)
        ?.times(1_000L)

internal fun HttpResponse.toSafePopResponseLog(): String = "status=${status.value}"

internal fun HttpStatusCode.isRetryablePopFailure(): Boolean =
    value == 408 || value == 425 || value == 429 || value in 500..599
