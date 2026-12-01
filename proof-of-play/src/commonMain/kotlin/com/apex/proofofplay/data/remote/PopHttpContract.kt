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
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType

internal object PopHttpContract {
    const val TOKEN_PATH = "/v1/pop/auth/token"
    const val BATCH_PATH = "/v1/pop/batches"
    const val PROVISION_KEY_HEADER = "X-Provision-Key"
    const val DEVICE_ID_HEADER = "X-Device-Id"
    const val REQUEST_ID_HEADER = "X-Request-Id"
    const val CORRELATION_ID_HEADER = "X-Correlation-Id"
    const val MAX_ERROR_BODY_LENGTH = 1_000
}

internal fun String.toPopEndpoint(path: String): String = trim().trimEnd('/') + path

internal fun HttpRequestBuilder.configurePopJsonRequest() {
    header(HttpHeaders.Accept, ContentType.Application.Json)
    contentType(ContentType.Application.Json)
}

internal suspend fun HttpResponse.readPopErrorMessage(): String =
    runCatching { bodyAsText() }
        .getOrNull()
        ?.take(PopHttpContract.MAX_ERROR_BODY_LENGTH)
        ?.takeIf(String::isNotBlank)
        ?: "HTTP ${status.value}"

internal fun HttpResponse.retryAfterMillis(): Long? =
    headers[HttpHeaders.RetryAfter]
        ?.trim()
        ?.toLongOrNull()
        ?.coerceAtLeast(0L)
        ?.times(1_000L)

internal fun HttpResponse.toSafePopResponseLog(): String {
    val requestId = headers[PopHttpContract.REQUEST_ID_HEADER]
        ?: headers[PopHttpContract.CORRELATION_ID_HEADER]
        ?: "<missing>"
    return buildString {
        append("status=${status.value}")
        append(" | content_type=${headers[HttpHeaders.ContentType] ?: "<missing>"}")
        append(" | server=${headers[HttpHeaders.Server] ?: "<missing>"}")
        append(" | request_id=$requestId")
        headers[HttpHeaders.RetryAfter]?.let { append(" | retry_after=$it") }
    }
}

internal fun HttpStatusCode.isRetryablePopFailure(): Boolean =
    value == 408 || value == 425 || value == 429 || value in 500..599
