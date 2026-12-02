/*
 * Created by Muhamad Syafii
 * 1/12/2026 - muhamadsyafii4@gmail.com
 * Copyright (c) 2026 Muhamad Syafii
 * SPDX-License-Identifier: MIT
 */

package com.apex.proofofplay

import com.apex.proofofplay.domain.model.PlaybackEndReason
import com.apex.proofofplay.domain.model.PlaybackEndedInput
import com.apex.proofofplay.domain.model.PlaybackStartedInput
import com.sun.net.httpserver.HttpServer
import java.net.InetSocketAddress
import kotlin.io.path.createTempDirectory
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout

class DesktopProofOfPlayIntegrationTest {
    @Test
    fun recordsAndDeliversStringContentIdsToUnauthenticatedLoopback() = runBlocking {
        val requests = mutableListOf<String>()
        val networkTraces = mutableListOf<PopNetworkTrace>()
        val authorizationHeaders = mutableListOf<String?>()
        val deviceHeaders = mutableListOf<String?>()
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/v1/pop/batches") { exchange ->
            val body = exchange.requestBody.bufferedReader().use { it.readText() }
            synchronized(requests) {
                requests += body
                authorizationHeaders += exchange.requestHeaders.getFirst("Authorization")
                deviceHeaders += exchange.requestHeaders.getFirst("X-Device-Id")
            }
            val batchId = Regex("\"batch_id\":\"([^\"]+)\"").find(body)!!.groupValues[1]
            val accepted = Regex("\"event_id\"").findAll(body).count()
            val response = """{"accepted":$accepted,"batch_id":"$batchId","status":"accepted"}"""
                .toByteArray()
            exchange.responseHeaders.add("Content-Type", "application/json")
            exchange.sendResponseHeaders(202, response.size.toLong())
            exchange.responseBody.use { it.write(response) }
        }
        server.start()
        val directory = createTempDirectory("pop-library-test-").toFile()
        var client: ProofOfPlayClient? = null
        try {
            client = DesktopProofOfPlay.init(
                baseDirectory = directory.absolutePath,
                config = ProofOfPlayConfig(
                    deviceId = "DEVICE-1",
                    appVersion = "test-1",
                    local = LocalEndpoint("http://127.0.0.1:${server.address.port}"),
                    networkObserver = PopNetworkObserver { trace ->
                        synchronized(networkTraces) { networkTraces += trace }
                        if (trace.phase == PopNetworkPhase.REQUEST) error("observer failure")
                    }
                )
            )
            client.recordStart(PlaybackStartedInput(
                playbackToken = "play-1",
                mediaType = "VIDEO",
                contentId = "media-alpha",
                occurredAtEpochMs = 1_000L
            ))
            client.recordEnd(PlaybackEndedInput("play-1", PlaybackEndReason.COMPLETED, 2_000L))
            withTimeout(5_000) {
                while (client.queueSnapshot().pending != 0 || client.queueSnapshot().inFlight != 0 ||
                    synchronized(requests) { requests.isEmpty() }) {
                delay(50)
                }
            }
            val payloads = synchronized(requests) { requests.toList() }
            assertTrue(payloads.any { it.contains("\"content_id\":\"media-alpha\"") })
            assertTrue(payloads.any { it.contains("\"status\":\"STARTED\"") })
            assertTrue(payloads.any { it.contains("\"status\":\"COMPLETED\"") })
            assertTrue(synchronized(requests) { authorizationHeaders.all { it == null } })
            assertTrue(synchronized(requests) { deviceHeaders.all { it == "DEVICE-1" } })
            assertEquals(0, client.queueSnapshot().pending)
            assertEquals(0, client.queueSnapshot().inFlight)
            val traces = synchronized(networkTraces) { networkTraces.toList() }
            assertTrue(traces.any { it.phase == PopNetworkPhase.REQUEST &&
                it.path == "/v1/pop/batches" })
            assertTrue(traces.any { it.phase == PopNetworkPhase.RESPONSE &&
                it.statusCode == 202 })
            assertTrue(traces.all { "DEVICE-1" !in it.toString() })
        } finally {
            client?.close()
            server.stop(0)
            directory.deleteRecursively()
        }
    }
}
