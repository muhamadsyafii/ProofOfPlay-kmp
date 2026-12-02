/*
 * Created by Muhamad Syafii
 * 1/12/2026 - muhamadsyafii4@gmail.com
 * Copyright (c) 2026 Muhamad Syafii
 * SPDX-License-Identifier: MIT
 */

package com.apex.proofofplay.delivery

import com.apex.proofofplay.data.local.ProofOfPlayDatabase
import com.apex.proofofplay.data.local.createProofOfPlayDatabase
import com.apex.proofofplay.data.remote.PopBatchTransport
import com.apex.proofofplay.data.remote.PopTokenTransport
import com.apex.proofofplay.data.remote.configureProofOfPlayHttpClient
import com.apex.proofofplay.data.repository.PopUploadQueue
import com.apex.proofofplay.data.repository.PopQueueStore
import com.apex.proofofplay.data.repository.ProofOfPlayEventRepository
import com.apex.proofofplay.domain.model.PlaybackStartedInput
import com.apex.proofofplay.domain.model.PopDestination
import com.apex.proofofplay.domain.model.PopDestinationConfig
import com.apex.proofofplay.integration.ProofOfPlayTokenManager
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
import kotlin.io.path.createTempDirectory
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ProofOfPlayDeliveryEngineTest {
    private lateinit var temporaryDirectory: java.io.File
    private lateinit var database: ProofOfPlayDatabase

    @BeforeTest
    fun setUp() {
        temporaryDirectory = createTempDirectory("pop-delivery-test-").toFile()
        database = createProofOfPlayDatabase(temporaryDirectory.absolutePath)
    }

    @AfterTest
    fun tearDown() {
        database.close()
        temporaryDirectory.deleteRecursively()
    }

    @Test
    fun cloudProvisionsBeforeBatchAndNeverSendsProvisionKeyWithBearer() = runTest {
        val paths = mutableListOf<String>()
        val client = HttpClient(
            MockEngine { request ->
                paths += request.url.encodedPath
                when (request.url.encodedPath) {
                    "/v1/pop/auth/token" -> {
                        assertEquals("provision-secret", request.headers["X-Provision-Key"])
                        assertNull(request.headers[HttpHeaders.Authorization])
                        respond(
                            content = """{"device_id":"device-1","token":"issued-pop-token"}""",
                            status = HttpStatusCode.OK,
                            headers = headersOf(HttpHeaders.ContentType, "application/json")
                        )
                    }
                    "/v1/pop/batches" -> {
                        assertEquals("Bearer issued-pop-token", request.headers[HttpHeaders.Authorization])
                        assertNull(request.headers["X-Provision-Key"])
                        val body = request.body.toByteArray().decodeToString()
                        val batchId = requireNotNull(Regex(""""batch_id":"([^"]+)"""").find(body))
                            .groupValues[1]
                        respond(
                            content = """{"accepted":1,"batch_id":"$batchId","status":"accepted"}""",
                            status = HttpStatusCode.Accepted,
                            headers = headersOf(HttpHeaders.ContentType, "application/json")
                        )
                    }
                    else -> error("Unexpected POP endpoint")
                }
            }
        ) {
            configureProofOfPlayHttpClient()
        }
        val store = InMemoryPopCredentialStore()
        val environment = FakeProofOfPlayEnvironment(provisionKey = "provision-secret")
        val queue = PopUploadQueue(database.dao())
        val tokenManager = ProofOfPlayTokenManager(
            credentialStore = store,
            tokenTransport = PopTokenTransport(client, environment),
            environment = environment
        )
        val engine = ProofOfPlayDeliveryEngine(
            queue = queue,
            transport = PopBatchTransport(client, store, environment),
            tokenManager = tokenManager,
            environment = environment
        )
        store.saveDeviceId("device-1")
        ProofOfPlayEventRepository(database.dao()).recordStart(startInput("token-1"))

        assertEquals(DeliveryRunResult.COMPLETE, engine.drain())
        assertEquals(listOf("/v1/pop/auth/token", "/v1/pop/batches"), paths)
        assertEquals("issued-pop-token", store.token)
        assertEquals(0, queue.snapshot().pending)
        client.close()
    }

    @Test
    fun acceptedBatchIsRemovedFromOutbox() = runTest {
        val fixture = fixture(HttpStatusCode.Accepted, accepted = 1)
        fixture.repository.recordStart(startInput("token-1"))

        assertEquals(DeliveryRunResult.COMPLETE, fixture.engine.drain())
        with(fixture.queue.snapshot()) {
            assertEquals(0, pending)
            assertEquals(0, inFlight)
        }
        fixture.client.close()
    }

    @Test
    fun serverFailureReturnsBatchToPendingForRetry() = runTest {
        val fixture = fixture(HttpStatusCode.ServiceUnavailable)
        fixture.repository.recordStart(startInput("token-1"))

        assertEquals(DeliveryRunResult.RETRY, fixture.engine.drain())
        with(fixture.queue.snapshot()) {
            assertEquals(1, pending)
            assertEquals(0, inFlight)
        }
        fixture.client.close()
    }

    @Test
    fun unauthorizedResponseBlocksClaimedBatch() = runTest {
        val fixture = fixture(HttpStatusCode.Unauthorized)
        fixture.repository.recordStart(startInput("token-1"))

        assertEquals(DeliveryRunResult.AUTHENTICATION_BLOCKED, fixture.engine.drain())
        with(fixture.queue.snapshot()) {
            assertEquals(0, pending)
            assertEquals(1, authBlocked)
        }
        fixture.client.close()
    }

    @Test
    fun unauthorizedResponseRefreshesDedicatedPopTokenAndRetriesStableBatch() = runTest {
        val fixture = fixture(
            status = HttpStatusCode.Unauthorized,
            provisionKey = "provision-secret"
        )
        fixture.repository.recordStart(startInput("token-1"))

        assertEquals(DeliveryRunResult.RETRY, fixture.engine.drain())
        with(fixture.queue.snapshot()) {
            assertEquals(1, pending)
            assertEquals(0, authBlocked)
        }
        assertEquals("refreshed-pop-token", fixture.credentialStore.token)
        fixture.client.close()
    }

    @Test
    fun invalidPayloadIsQuarantinedWithoutRetryLoop() = runTest {
        val fixture = fixture(HttpStatusCode.BadRequest)
        fixture.repository.recordStart(startInput("token-1"))

        assertEquals(DeliveryRunResult.COMPLETE, fixture.engine.drain())
        with(fixture.queue.snapshot()) {
            assertEquals(0, pending)
            assertEquals(1, quarantined)
        }
        fixture.client.close()
    }

    @Test
    fun localFailureDoesNotBlockCloudAcknowledgement() = runTest {
        val configs = listOf(
            PopDestinationConfig(PopDestination.LOCAL, "http://127.0.0.1:8787", false),
            PopDestinationConfig(PopDestination.CLOUD, "https://pop-api.example", true)
        )
        val client = HttpClient(
            MockEngine { request ->
                val requestBody = request.body.toByteArray().decodeToString()
                val batchId = Regex("\\\"batch_id\\\":\\\"([^\\\"]+)\\\"")
                    .find(requestBody)
                    ?.groupValues
                    ?.get(1)
                    ?: "unknown"
                if (request.url.host == "127.0.0.1") {
                    respond(
                        content = """{"message":"local unavailable"}""",
                        status = HttpStatusCode.ServiceUnavailable,
                        headers = headersOf(HttpHeaders.ContentType, "application/json")
                    )
                } else {
                    respond(
                        content =
                            """{"accepted":1,"batch_id":"$batchId","status":"accepted"}""",
                        status = HttpStatusCode.Accepted,
                        headers = headersOf(HttpHeaders.ContentType, "application/json")
                    )
                }
            }
        ) {
            configureProofOfPlayHttpClient()
        }
        val environment = FakeProofOfPlayEnvironment(destinationConfigs = configs)
        val credentialStore = InMemoryPopCredentialStore("device-1", "pop-token")
        val tokenManager = ProofOfPlayTokenManager(
            credentialStore = credentialStore,
            tokenTransport = PopTokenTransport(client, environment),
            environment = environment
        )
        val queueStore = PopQueueStore(database.dao(), configs.map { it.destination })
        val repository = ProofOfPlayEventRepository(database.dao(), queueStore.destinations)
        val registry = ProofOfPlayDeliveryRegistry(
            configs.map { config ->
                ProofOfPlayDeliveryEngine(
                    queue = queueStore.queue(config.destination),
                    transport = PopBatchTransport(
                        client,
                        credentialStore,
                        environment,
                        config
                    ),
                    tokenManager = tokenManager,
                    environment = environment
                )
            }
        )
        repository.recordStart(startInput("token-1"))

        assertEquals(DeliveryRunResult.RETRY, registry.drain(PopDestination.LOCAL))
        assertEquals(DeliveryRunResult.COMPLETE, registry.drain(PopDestination.CLOUD))
        assertEquals(1, queueStore.queue(PopDestination.LOCAL).snapshot().pending)
        assertEquals(0, queueStore.queue(PopDestination.CLOUD).snapshot().pending)
        client.close()
    }

    private fun fixture(
        status: HttpStatusCode,
        accepted: Int = 0,
        provisionKey: String = ""
    ): DeliveryFixture {
        val client = HttpClient(
            MockEngine { request ->
                if (request.url.encodedPath.endsWith("/v1/pop/auth/token")) {
                    return@MockEngine respond(
                        content =
                            """{"device_id":"device-1","token":"refreshed-pop-token"}""",
                        status = HttpStatusCode.OK,
                        headers = headersOf(HttpHeaders.ContentType, "application/json")
                    )
                }
                val requestBody = request.body.toByteArray().decodeToString()
                val batchId = Regex("\\\"batch_id\\\":\\\"([^\\\"]+)\\\"")
                    .find(requestBody)
                    ?.groupValues
                    ?.get(1)
                    ?: request.headers["X-Test-Batch-Id"]
                    ?: "unknown"
                val body = if (status.value in 200..299) {
                    """{"accepted":$accepted,"batch_id":"$batchId","status":"accepted"}"""
                } else {
                    """{"message":"failure"}"""
                }
                respond(
                    content = body,
                    status = status,
                    headers = headersOf(HttpHeaders.ContentType, "application/json")
                )
            }
        ) {
            configureProofOfPlayHttpClient()
        }
        val queue = PopUploadQueue(database.dao())
        val repository = ProofOfPlayEventRepository(database.dao())
        val credentialStore = InMemoryPopCredentialStore(
            initialDeviceId = "device-1",
            initialToken = "pop-token"
        )
        val environment = FakeProofOfPlayEnvironment(provisionKey = provisionKey)
        val transport = PopBatchTransport(client, credentialStore, environment)
        val tokenManager = ProofOfPlayTokenManager(
            credentialStore = credentialStore,
            tokenTransport = PopTokenTransport(client, environment),
            environment = environment
        )
        return DeliveryFixture(
            client = client,
            queue = queue,
            repository = repository,
            credentialStore = credentialStore,
            engine = ProofOfPlayDeliveryEngine(queue, transport, tokenManager, environment)
        )
    }

    private fun startInput(token: String) = PlaybackStartedInput(
        playbackToken = token,
        mediaType = "VIDEO",
        scheduleId = 11,
        displayId = 12,
        layoutId = 13,
        contentId = "14",
        widgetId = 15,
        regionId = "region-1",
        tag = "test",
        plannedDurationMs = 30_000L,
        occurredAtEpochMs = 1_700_000_000_000L
    )

    private data class DeliveryFixture(
        val client: HttpClient,
        val queue: PopUploadQueue,
        val repository: ProofOfPlayEventRepository,
        val credentialStore: InMemoryPopCredentialStore,
        val engine: ProofOfPlayDeliveryEngine
    )
}
