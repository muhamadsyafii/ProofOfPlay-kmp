/*
 * Created by Muhamad Syafii
 * 2/12/2026 - muhamadsyafii4@gmail.com
 * Copyright (c) 2026 Muhamad Syafii
 * SPDX-License-Identifier: MIT
 */

package com.apex.proofofplay.sample.android

import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.util.concurrent.atomic.AtomicInteger
import org.json.JSONObject

/** Minimal loopback receiver for trying the Local contract without an external server. */
class LocalPopReceiver {
    private val server = ServerSocket(0, 10, InetAddress.getByName("127.0.0.1"))
    private val accepted = AtomicInteger()

    val port: Int get() = server.localPort
    val acceptedEvents: Int get() = accepted.get()

    fun start() {
        Thread({
            while (!server.isClosed) {
                val socket = try {
                    server.accept()
                } catch (_: Exception) {
                    break
                }
                runCatching { handle(socket) }
            }
        }, "pop-sample-receiver").apply { isDaemon = true }.start()
    }

    private fun handle(socket: Socket) = socket.use { connection ->
        connection.soTimeout = 10_000
        val input = connection.getInputStream().buffered()
        val requestLine = readLine(input)
        require(requestLine.startsWith("POST /v1/pop/batches "))

        var contentLength = -1
        var chunked = false
        while (true) {
            val header = readLine(input)
            if (header.isEmpty()) break
            if (header.startsWith("Content-Length:", ignoreCase = true)) {
                contentLength = header.substringAfter(':').trim().toInt()
            }
            if (header.startsWith("Transfer-Encoding:", ignoreCase = true)) {
                chunked = header.substringAfter(':').contains("chunked", ignoreCase = true)
            }
        }
        val body = when {
            contentLength in 1..MAX_BODY_BYTES -> readExactly(input, contentLength)
            chunked -> readChunked(input)
            else -> error("Unsupported POP request body")
        }

        val batch = JSONObject(String(body, Charsets.UTF_8))
        val eventCount = batch.getJSONArray("events").length()
        val response = JSONObject()
            .put("accepted", eventCount)
            .put("batch_id", batch.getString("batch_id"))
            .put("status", "accepted")
            .toString()
            .toByteArray(Charsets.UTF_8)
        val output = connection.getOutputStream()
        output.write(
            ("HTTP/1.1 202 Accepted\r\nContent-Type: application/json\r\n" +
                "Content-Length: ${response.size}\r\nConnection: close\r\n\r\n")
                .toByteArray(Charsets.US_ASCII)
        )
        output.write(response)
        output.flush()
        accepted.addAndGet(eventCount)
    }

    private fun readLine(input: InputStream): String {
        val line = ByteArrayOutputStream()
        while (line.size() < 8_192) {
            val next = input.read()
            require(next >= 0) { "Incomplete HTTP headers" }
            if (next == '\n'.code) return line.toString("UTF-8").trimEnd('\r')
            line.write(next)
        }
        error("HTTP header line is too long")
    }

    private fun readExactly(input: InputStream, length: Int): ByteArray {
        val bytes = ByteArray(length)
        var offset = 0
        while (offset < bytes.size) {
            val count = input.read(bytes, offset, bytes.size - offset)
            require(count > 0) { "Incomplete POP request" }
            offset += count
        }
        return bytes
    }

    private fun readChunked(input: InputStream): ByteArray {
        val body = ByteArrayOutputStream()
        while (true) {
            val size = readLine(input).substringBefore(';').trim().toInt(16)
            require(size >= 0 && size <= MAX_BODY_BYTES - body.size())
            if (size == 0) {
                while (readLine(input).isNotEmpty()) Unit
                return body.toByteArray()
            }
            body.write(readExactly(input, size))
            require(readLine(input).isEmpty()) { "Invalid chunk terminator" }
        }
    }

    private companion object {
        const val MAX_BODY_BYTES = 1_048_576
    }
}
