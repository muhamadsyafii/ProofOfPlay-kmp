/*
 * Created by Muhamad Syafii
 * 1/12/2026 - muhamadsyafii4@gmail.com
 * Copyright (c) 2026 Muhamad Syafii
 * SPDX-License-Identifier: MIT
 */

package com.apex.proofofplay.data.remote

import com.apex.proofofplay.PopNetworkPhase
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
        var defaultProvisionHeader = ""
        var authorizationHeader = ""
        var requestBody = ""
        val client = HttpClient(
            MockEngine { request ->
                requestUrl = request.url.toString()
                requestPath = request.url.encodedPath
                provisionHeader = request.headers["X-Pop-Provision"].orEmpty()
                defaultProvisionHeader = request.headers["X-Provision-Key"].orEmpty()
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

        val environment = FakeProofOfPlayEnvironment(provisionKeyHeaderName = "X-Pop-Provision")
        val result = PopTokenTransport(client, environment)
            .generate("device-1", "provision-secret")

        val issued = assertIs<PopTokenResult.Issued>(result)
        assertEquals("device-1", issued.credentials.deviceId)
        assertEquals("pop-token", issued.credentials.token)
        assertEquals("https://pop-api.example/v1/pop/auth/token", requestUrl)
        assertEquals("/v1/pop/auth/token", requestPath)
        assertEquals("provision-secret", provisionHeader)
        assertEquals("", defaultProvisionHeader)
        assertEquals("", authorizationHeader)
        assertTrue(requestBody.contains("\"device_id\":\"device-1\""))
        assertTrue(environment.infoMessages.any { it.contains("X-Pop-Provision=<redacted:configured>") })
        assertTrue(environment.infoMessages.none { it.contains("test-gateway") || it.contains("request-1") })
        assertTrue(environment.infoMessages.none { it.contains("provision-secret") })
        assertEquals(listOf(PopNetworkPhase.REQUEST, PopNetworkPhase.RESPONSE),
            environment.networkTraces.map { it.phase })
        assertEquals(200, environment.networkTraces.last().statusCode)
        assertTrue(environment.networkTraces.none { trace ->
            "provision-secret" in trace.toString() || "pop-token" in trace.toString()
        })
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
                    content = """{"error":"wrong-key"}""",
                    status = HttpStatusCode.Unauthorized
                )
            }
        ) {
            configureProofOfPlayHttpClient()
        }

        val result = PopTokenTransport(client, FakeProofOfPlayEnvironment())
            .generate("device-1", "wrong-key")

        val rejected = assertIs<PopTokenResult.Rejected>(result)
        assertEquals("HTTP 401", rejected.message)
        client.close()
    }

    @Test
    fun invalidServerTokenIsRejectedBeforeItCanBecomeAnAuthorizationHeader() = runTest {
        val client = HttpClient(
            MockEngine {
                respond(
                    content = """{"device_id":"device-1","token":"bad\r\nheader"}""",
                    status = HttpStatusCode.OK,
                    headers = headersOf(HttpHeaders.ContentType, "application/json")
                )
            }
        ) {
            configureProofOfPlayHttpClient()
        }

        val result = PopTokenTransport(client, FakeProofOfPlayEnvironment())
            .generate("device-1", "provision-secret")

        assertIs<PopTokenResult.Rejected>(result)
        client.close()
    }

    @Test
    fun transportExceptionCannotEchoProvisionKeyIntoDiagnostics() = runTest {
        val client = HttpClient(MockEngine { error("provision-secret") }) {
            configureProofOfPlayHttpClient()
        }
        val environment = FakeProofOfPlayEnvironment()

        val result = PopTokenTransport(client, environment)
            .generate("device-1", "provision-secret")

        val retryable = assertIs<PopTokenResult.Retryable>(result)
        assertEquals("POP token transport failure", retryable.message)
        assertTrue(environment.warningMessages.none { "provision-secret" in it })
        client.close()
    }

}
