/*
 * Created by Muhamad Syafii
 * 1/12/2026 - muhamadsyafii4@gmail.com
 * Copyright (c) 2026 Muhamad Syafii
 * SPDX-License-Identifier: MIT
 */

package com.apex.proofofplay.data.remote

import com.apex.proofofplay.support.FakeProofOfPlayEnvironment
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.engine.mock.toByteArray
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

class PopTokenTransportTest {
    @Test
    fun validResponseUsesDedicatedProvisionHeaderAndReturnsDeviceToken() = runTest {
        var requestUrl = ""
        var requestPath = ""
        var provisionHeader = ""
        var authorizationHeader = ""
        var requestBody = ""
        val client = HttpClient(
            MockEngine { request ->
                requestUrl = request.url.toString()
                requestPath = request.url.encodedPath
                provisionHeader = request.headers["X-Provision-Key"].orEmpty()
                authorizationHeader = request.headers[HttpHeaders.Authorization].orEmpty()
                requestBody = request.body.toByteArray().decodeToString()
                respond(
                    content = """{"device_id":"device-1","token":"pop-token"}""",
                    status = HttpStatusCode.OK,
                    headers = headersOf(
                        HttpHeaders.ContentType to listOf("application/json"),
                        HttpHeaders.Server to listOf("test-gateway"),
                        "X-Request-Id" to listOf("request-1")
                    )
                )
            }
        ) {
            configureProofOfPlayHttpClient()
        }

        val environment = FakeProofOfPlayEnvironment()
        val result = PopTokenTransport(client, environment)
            .generate("device-1", "provision-secret")

        val issued = assertIs<PopTokenResult.Issued>(result)
        assertEquals("device-1", issued.credentials.deviceId)
        assertEquals("pop-token", issued.credentials.token)
        assertEquals("https://pop-api.example/v1/pop/auth/token", requestUrl)
        assertEquals("/v1/pop/auth/token", requestPath)
        assertEquals("provision-secret", provisionHeader)
        assertEquals("", authorizationHeader)
        assertTrue(requestBody.contains("\"device_id\":\"device-1\""))
        assertTrue(environment.infoMessages.any { it.contains("X-Provision-Key=<redacted:configured>") })
        assertTrue(environment.infoMessages.any { it.contains("server=test-gateway") })
        assertTrue(environment.infoMessages.any { it.contains("request_id=request-1") })
        assertTrue(environment.infoMessages.none { it.contains("provision-secret") })
        client.close()
    }

    @Test
    fun rateLimitIsRetryableAndHonorsRetryAfter() = runTest {
        val client = HttpClient(
            MockEngine {
                respond(
                    content = """{"error":"rate limit"}""",
                    status = HttpStatusCode.TooManyRequests,
                    headers = headersOf(HttpHeaders.RetryAfter, "5")
                )
            }
        ) {
            configureProofOfPlayHttpClient()
        }

        val result = PopTokenTransport(client, FakeProofOfPlayEnvironment())
            .generate("device-1", "provision-secret")

        val retryable = assertIs<PopTokenResult.Retryable>(result)
        assertEquals(5_000L, retryable.retryAfterMillis)
        client.close()
    }

    @Test
    fun invalidProvisionKeyIsRejectedWithoutRetryLoop() = runTest {
        val client = HttpClient(
            MockEngine {
                respond(
                    content = """{"error":"provision key tidak valid"}""",
                    status = HttpStatusCode.Unauthorized
                )
            }
        ) {
            configureProofOfPlayHttpClient()
        }

        val result = PopTokenTransport(client, FakeProofOfPlayEnvironment())
            .generate("device-1", "wrong-key")

        assertIs<PopTokenResult.Rejected>(result)
        client.close()
    }

}
