/*
 * Created by Muhamad Syafii
 * 1/12/2026 - muhamadsyafii4@gmail.com
 * Copyright (c) 2026 Muhamad Syafii
 * SPDX-License-Identifier: MIT
 */

package com.apex.proofofplay.integration

import com.apex.proofofplay.data.remote.PopTokenTransport
import com.apex.proofofplay.data.remote.configureProofOfPlayHttpClient
import com.apex.proofofplay.support.FakeProofOfPlayEnvironment
import com.apex.proofofplay.support.InMemoryPopCredentialStore
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ProofOfPlayTokenManagerTest {
    @Test
    fun missingProvisionKeyRemembersDeviceWithoutCallingBackend() = runTest {
        var requests = 0
        val client = HttpClient(MockEngine { requests += 1; error("must not be called") }) {
            configureProofOfPlayHttpClient()
        }
        val store = InMemoryPopCredentialStore()
        val environment = FakeProofOfPlayEnvironment(provisionKey = "")
        val manager = ProofOfPlayTokenManager(
            store,
            PopTokenTransport(client, environment),
            environment
        )

        assertEquals(
            ProofOfPlayProvisioningResult.NOT_CONFIGURED,
            manager.ensure("device-1")
        )
        assertEquals("device-1", store.deviceId)
        assertNull(store.token)
        assertEquals(0, requests)
        client.close()
    }

    @Test
    fun issuedTokenIsReusedAndRefreshReplacesOnlyPopToken() = runTest {
        var requests = 0
        val client = HttpClient(
            MockEngine {
                requests += 1
                respond(
                    content = """{"device_id":"device-1","token":"pop-token-$requests"}""",
                    status = HttpStatusCode.OK,
                    headers = headersOf(HttpHeaders.ContentType, "application/json")
                )
            }
        ) {
            configureProofOfPlayHttpClient()
        }
        val store = InMemoryPopCredentialStore()
        val environment = FakeProofOfPlayEnvironment(provisionKey = "provision-secret")
        val manager = ProofOfPlayTokenManager(
            store,
            PopTokenTransport(client, environment),
            environment
        )

        assertEquals(ProofOfPlayProvisioningResult.READY, manager.ensure("device-1"))
        assertEquals(ProofOfPlayProvisioningResult.READY, manager.ensure("device-1"))
        assertEquals(1, requests)
        assertEquals("pop-token-1", store.token)

        assertEquals(ProofOfPlayProvisioningResult.READY, manager.refreshRememberedDevice())
        assertEquals(2, requests)
        assertEquals("device-1", store.deviceId)
        assertEquals("pop-token-2", store.token)
        client.close()
    }

    @Test
    fun invalidStoredTokenIsReplacedBeforeCloudDelivery() = runTest {
        var requests = 0
        val client = HttpClient(
            MockEngine {
                requests += 1
                respond(
                    content = """{"device_id":"device-1","token":"valid-token"}""",
                    status = HttpStatusCode.OK,
                    headers = headersOf(HttpHeaders.ContentType, "application/json")
                )
            }
        ) {
            configureProofOfPlayHttpClient()
        }
        val store = InMemoryPopCredentialStore("device-1", "bad token")
        val environment = FakeProofOfPlayEnvironment(provisionKey = "provision-secret")
        val manager = ProofOfPlayTokenManager(
            store,
            PopTokenTransport(client, environment),
            environment
        )

        assertEquals(ProofOfPlayProvisioningResult.READY, manager.ensure("device-1"))
        assertEquals(1, requests)
        assertEquals("valid-token", store.token)
        client.close()
    }

}
