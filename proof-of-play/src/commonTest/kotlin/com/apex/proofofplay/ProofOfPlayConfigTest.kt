/*
 * Created by Muhamad Syafii
 * 1/12/2026 - muhamadsyafii4@gmail.com
 * Copyright (c) 2026 Muhamad Syafii
 * SPDX-License-Identifier: MIT
 */

package com.apex.proofofplay

import com.apex.proofofplay.domain.model.PopAuthentication
import com.apex.proofofplay.domain.model.PopDestination
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse

class ProofOfPlayConfigTest {
    @Test
    fun acceptsCloudAndLocalWithIndependentAuthentication() {
        val config = ProofOfPlayConfig(
            deviceId = "BOX-1",
            appVersion = "1.2.0",
            cloud = CloudEndpoint("https://pop.example.test/", CloudCredentials.ProvisionKey(
                value = "secret",
                headerName = "X-Pop-Provision"
            )),
            local = LocalEndpoint("http://127.0.0.1:7777/")
        )

        assertEquals(listOf(PopDestination.CLOUD, PopDestination.LOCAL),
            config.destinations().map { it.destination })
        assertEquals(PopAuthentication.DeviceToken, config.destinations().first().authentication)
        assertEquals(PopAuthentication.None, config.destinations().last().authentication)
        assertEquals("http://127.0.0.1:7777", config.destinations().last().baseUrl)
        assertFalse(config.toString().contains("secret"))
        assertEquals("X-Pop-Provision",
            (config.cloud?.credentials as CloudCredentials.ProvisionKey).headerName)
        assertEquals("X-Pop-Provision",
            ConfiguredPopEnvironment(config, ".").provisionKeyHeaderName)
    }

    @Test
    fun rejectsUnsafeOrIncompleteConfiguration() {
        assertFailsWith<IllegalArgumentException> {
            ProofOfPlayConfig("BOX-1", "1.0")
        }
        assertFailsWith<IllegalArgumentException> {
            ProofOfPlayConfig(" BOX-1 ", "1.0", local = LocalEndpoint("http://localhost:7777"))
        }
        assertFailsWith<IllegalArgumentException> {
            ProofOfPlayConfig("BOX-1", "1.0", local = LocalEndpoint("http://192.168.1.10:7777"))
        }
        assertFailsWith<IllegalArgumentException> {
            ProofOfPlayConfig("BOX-1", "1.0", cloud = CloudEndpoint(
                "http://pop.example.test", CloudCredentials.DeviceToken("token")))
        }
        assertFailsWith<IllegalArgumentException> {
            ProofOfPlayConfig("BOX-1", "1.0", cloud = CloudEndpoint(
                "https://pop.example.test/v1/pop/batches", CloudCredentials.DeviceToken("token")))
        }
        for (unsafeToken in listOf("has space", "line\r\nbreak", "nonascii-é", "bad:token")) {
            assertFailsWith<IllegalArgumentException> {
                ProofOfPlayConfig("BOX-1", "1.0", cloud = CloudEndpoint(
                    "https://pop.example.test", CloudCredentials.DeviceToken(unsafeToken)))
            }
        }
        for (headerName in listOf("", "X Provision Key", "X-Provision-Key\r\nInjected")) {
            assertFailsWith<IllegalArgumentException> {
                CloudCredentials.ProvisionKey("secret", headerName)
            }
        }
    }
}
