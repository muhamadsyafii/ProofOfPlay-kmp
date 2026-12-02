/*
 * Created by Muhamad Syafii
 * 2/12/2026 - muhamadsyafii4@gmail.com
 * Copyright (c) 2026 Muhamad Syafii
 * SPDX-License-Identifier: MIT
 */

package com.apex.proofofplay.sample

import com.apex.proofofplay.DesktopProofOfPlay
import com.apex.proofofplay.LocalEndpoint
import com.apex.proofofplay.PopNetworkObserver
import com.apex.proofofplay.PopNetworkPhase
import com.apex.proofofplay.PopNetworkTrace
import com.apex.proofofplay.ProofOfPlayConfig
import com.apex.proofofplay.domain.model.PlaybackEndReason
import com.apex.proofofplay.domain.model.PlaybackEndedInput
import com.apex.proofofplay.domain.model.PlaybackStartedInput
import com.sun.net.httpserver.HttpServer
import java.net.InetSocketAddress
import java.nio.file.Files
import java.util.Collections
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout

fun main() = runBlocking {
    val receivedBatches = Collections.synchronizedList(mutableListOf<String>())
    val networkTraces = Collections.synchronizedList(mutableListOf<PopNetworkTrace>())
    val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
    server.createContext("/v1/pop/batches") { exchange ->
        val request = exchange.requestBody.bufferedReader().use { it.readText() }
        receivedBatches.add(request)
        val batchId = requireNotNull(Regex("\"batch_id\":\"([^\"]+)\"").find(request))
            .groupValues[1]
        val eventCount = Regex("\"event_id\"").findAll(request).count()
        val response = """{"accepted":$eventCount,"batch_id":"$batchId","status":"accepted"}"""
            .encodeToByteArray()
        exchange.responseHeaders.add("Content-Type", "application/json")
        exchange.sendResponseHeaders(202, response.size.toLong())
        exchange.responseBody.use { it.write(response) }
    }
    server.start()

    val dataDirectory = Files.createTempDirectory("pop-desktop-sample-").toFile()
    try {
        val pop = DesktopProofOfPlay.init(
            baseDirectory = dataDirectory.absolutePath,
            config = ProofOfPlayConfig(
                deviceId = "DESKTOP-SAMPLE",
                appVersion = "0.1.0",
                local = LocalEndpoint("http://127.0.0.1:${server.address.port}"),
                networkObserver = PopNetworkObserver { trace ->
                    networkTraces.add(trace)
                    println("POP HTTP ${trace.phase} ${trace.destination} ${trace.path} " +
                        "status=${trace.statusCode ?: "-"} events=${trace.eventCount ?: "-"}")
                }
            )
        )
        try {
            val startedAt = System.currentTimeMillis()
            val playbackToken = "sample-playback"
            pop.recordStart(
                PlaybackStartedInput(
                    playbackToken = playbackToken,
                    mediaType = "VIDEO",
                    contentId = "sample-video",
                    occurredAtEpochMs = startedAt
                )
            )
            pop.recordEnd(
                PlaybackEndedInput(
                    playbackToken = playbackToken,
                    reason = PlaybackEndReason.COMPLETED,
                    occurredAtEpochMs = startedAt + 1_000
                )
            )
            withTimeout(10_000) {
                while (true) {
                    val queue = pop.queueSnapshot()
                    if (receivedBatches.isNotEmpty() && queue.pending == 0 && queue.inFlight == 0) break
                    delay(50)
                }
            }
            val payload = synchronized(receivedBatches) { receivedBatches.joinToString("\n") }
            check("\"status\":\"STARTED\"" in payload)
            check("\"status\":\"COMPLETED\"" in payload)
            check(networkTraces.any { it.phase == PopNetworkPhase.REQUEST })
            check(networkTraces.any { it.phase == PopNetworkPhase.RESPONSE && it.statusCode == 202 })
            println("POP desktop sample passed: START and END delivered, queue empty.")
        } finally {
            pop.close()
        }
    } finally {
        server.stop(0)
        dataDirectory.deleteRecursively()
    }
}
