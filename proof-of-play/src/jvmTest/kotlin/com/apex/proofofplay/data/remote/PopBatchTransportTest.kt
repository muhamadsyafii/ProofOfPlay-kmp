/*
 * Created by Muhamad Syafii
 * 1/12/2026 - muhamadsyafii4@gmail.com
 * Copyright (c) 2026 Muhamad Syafii
 * SPDX-License-Identifier: MIT
 */

package com.apex.proofofplay.data.remote

import com.apex.proofofplay.data.local.ClaimedPopBatch
import com.apex.proofofplay.data.local.PopOutboxEntity
import com.apex.proofofplay.domain.model.PopDestination
import com.apex.proofofplay.domain.model.PopDestinationConfig
import com.apex.proofofplay.support.FakeProofOfPlayEnvironment
import com.apex.proofofplay.support.InMemoryPopCredentialStore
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
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

class PopBatchTransportTest {
    @Test
    fun validAckAcceptsBatchAndSendsReferenceJsonContract() = runTest {
        var requestUrl = ""
        var requestBody = ""
        var authorization = ""
        var deviceHeader = ""
        var provisionHeader = ""
        val client = HttpClient(
            MockEngine { request ->
                requestUrl = request.url.toString()
                requestBody = request.body.toByteArray().decodeToString()
                authorization = request.headers[HttpHeaders.Authorization].orEmpty()
                deviceHeader = request.headers["X-Device-Id"].orEmpty()
                provisionHeader = request.headers["X-Provision-Key"].orEmpty()
                respond(
                    content = """{"accepted":1,"batch_id":"batch-1","status":"accepted"}""",
                    status = HttpStatusCode.Accepted,
                    headers = headersOf(HttpHeaders.ContentType, "application/json")
                )
            }
        ) {
            configureProofOfPlayHttpClient()
        }
        val environment = FakeProofOfPlayEnvironment()
        val result = PopBatchTransport(client, credentialStore(), environment)
            .send(batch())

        assertIs<PopDeliveryResult.Accepted>(result)
        assertEquals("https://pop-api.example/v1/pop/batches", requestUrl)
        assertEquals("Bearer pop-token", authorization)
        assertEquals("device-1", deviceHeader)
        assertEquals("", provisionHeader)
        assertTrue(requestBody.contains("\"batch_id\":\"batch-1\""))
        assertTrue(requestBody.contains("\"play_session_id\":\"session-1\""))
        assertTrue(requestBody.contains("\"display_id\":\"12\""))
        assertTrue(requestBody.contains("\"content_id\":\"14\""))
        assertTrue(requestBody.contains("\"campaign_id\":\"11\""))
        assertTrue(requestBody.contains("\"playlist_id\":\"13\""))
        assertTrue(requestBody.contains("\"widget_id\":\"15\""))
        assertTrue(requestBody.contains("\"region_id\":\"region-1\""))
        assertTrue(requestBody.contains("\"media_type\":\"VIDEO\""))
        assertTrue(requestBody.contains("\"played_at\":\"2023-11-14T22:13:20Z\""))
        assertTrue(requestBody.contains("\"planned_duration_ms\":30000"))
        assertTrue(requestBody.contains("\"status\":\"STARTED\""))
        assertTrue(requestBody.contains("\"tag\":\"test\""))
        assertTrue(requestBody.contains("\"payload_version\":2"))
        assertFalse(requestBody.contains("\"duration_ms\""))
        assertFalse(requestBody.contains("\"created_at\""))
        assertFalse(requestBody.contains("\"event\""))
        assertFalse(requestBody.contains("\"end_reason\""))
        assertTrue(environment.infoMessages.any { it.contains("Authorization=<redacted:bearer>") })
        assertTrue(environment.infoMessages.any { it.contains("X-Device-Id=device-1") })
        assertTrue(environment.infoMessages.any { it.contains("payload_version=2") })
        assertTrue(environment.infoMessages.none { it.contains("pop-token") })
    }

    @Test
    fun completedEndSendsDurationAndCompletedStatus() = runTest {
        var requestBody = ""
        val client = HttpClient(
            MockEngine { request ->
                requestBody = request.body.toByteArray().decodeToString()
                respond(
                    content = """{"accepted":1,"batch_id":"batch-1","status":"accepted"}""",
                    status = HttpStatusCode.Accepted,
                    headers = headersOf(HttpHeaders.ContentType, "application/json")
                )
            }
        ) {
            configureProofOfPlayHttpClient()
        }

        val result = PopBatchTransport(client, credentialStore(), FakeProofOfPlayEnvironment())
            .send(batch(eventType = "END", endReason = "COMPLETED", durationMs = 15_000L))

        assertIs<PopDeliveryResult.Accepted>(result)
        assertTrue(requestBody.contains("\"duration_ms\":15000"))
        assertTrue(requestBody.contains("\"status\":\"COMPLETED\""))
        assertTrue(requestBody.contains("\"end_reason\":\"COMPLETED\""))
        assertTrue(requestBody.contains("\"payload_version\":2"))
    }

    @Test
    fun localDestinationSupportsCustomPortAndCanonicalBatchPath() = runTest {
        var requestUrl = ""
        var authorization: String? = "unobserved"
        val config = PopDestinationConfig(
            destination = PopDestination.LOCAL,
            baseUrl = "http://127.0.0.1:8787/",
            requiresInternet = false
        )
        val client = HttpClient(
            MockEngine { request ->
                requestUrl = request.url.toString()
                authorization = request.headers[HttpHeaders.Authorization]
                respond(
                    content = """{"accepted":1,"batch_id":"batch-1","status":"accepted"}""",
                    status = HttpStatusCode.Accepted,
                    headers = headersOf(HttpHeaders.ContentType, "application/json")
                )
            }
        ) {
            configureProofOfPlayHttpClient()
        }
        val environment = FakeProofOfPlayEnvironment(destinationConfigs = listOf(config))

        val result = PopBatchTransport(
            httpClient = client,
            credentialStore = InMemoryPopCredentialStore(),
            environment = environment,
            destinationConfig = config
        ).send(batch(destination = PopDestination.LOCAL))

        assertIs<PopDeliveryResult.Accepted>(result)
        assertEquals("http://127.0.0.1:8787/v1/pop/batches", requestUrl)
        assertEquals(null, authorization)
        assertTrue(environment.infoMessages.any { it.contains("destination=LOCAL") })
    }

    @Test
    fun mismatchedAcceptedCountKeepsBatchForRetry() = runTest {
        val client = HttpClient(
            MockEngine {
                respond(
                    content = """{"accepted":0,"batch_id":"batch-1","status":"accepted"}""",
                    status = HttpStatusCode.Accepted,
                    headers = headersOf(HttpHeaders.ContentType, "application/json")
                )
            }
        ) {
            configureProofOfPlayHttpClient()
        }

        val result = PopBatchTransport(client, credentialStore(), FakeProofOfPlayEnvironment())
            .send(batch())

        assertIs<PopDeliveryResult.Retryable>(result)
    }

    @Test
    fun serverErrorBodyCannotEchoBearerTokenIntoStoredFailureReason() = runTest {
        val client = HttpClient(
            MockEngine {
                respond(
                    content = """{"error":"pop-token"}""",
                    status = HttpStatusCode.Unauthorized
                )
            }
        ) {
            configureProofOfPlayHttpClient()
        }
        val environment = FakeProofOfPlayEnvironment()

        val result = PopBatchTransport(client, credentialStore(), environment).send(batch())

        val blocked = assertIs<PopDeliveryResult.AuthenticationBlocked>(result)
        assertEquals("HTTP 401", blocked.message)
        assertTrue(environment.infoMessages.none { "pop-token" in it })
        client.close()
    }

    private fun batch(
        eventType: String = "START",
        endReason: String? = null,
        durationMs: Long = 0L,
        destination: PopDestination = PopDestination.CLOUD
    ) = ClaimedPopBatch(
        destination = destination,
        batchId = "batch-1",
        events = listOf(
            PopOutboxEntity(
                id = 1,
                eventId = "event-1",
                destination = destination.name,
                playSessionId = "session-1",
                playbackToken = "token-1",
                eventType = eventType,
                endReason = endReason,
                mediaType = "VIDEO",
                scheduleId = 11,
                displayId = 12,
                layoutId = 13,
                mediaId = "14",
                widgetId = 15,
                regionId = "region-1",
                tag = "test",
                occurredAtEpochMs = 1_700_000_000_000L,
                durationMs = durationMs,
                plannedDurationMs = 30_000,
                uploadStatus = "IN_FLIGHT",
                batchId = "batch-1",
                attemptCount = 1,
                enqueuedAtEpochMs = 1_700_000_000_000L
            )
        )
    )

    private fun credentialStore() = InMemoryPopCredentialStore(
        initialDeviceId = "device-1",
        initialToken = "pop-token"
    )
}
