/*
 * Created by Muhamad Syafii
 * 1/12/2026 - muhamadsyafii4@gmail.com
 * Copyright (c) 2026 Muhamad Syafii
 * SPDX-License-Identifier: MIT
 */

package com.apex.proofofplay

import com.apex.proofofplay.domain.model.PopAuthentication
import com.apex.proofofplay.domain.model.PopDestination
import com.apex.proofofplay.domain.model.PopDestinationConfig
import io.ktor.http.Url

/** Authentication for the Cloud POP endpoint. Credentials are supplied by the host at startup. */
sealed interface CloudCredentials {
    /** Exchange this key for a device token through /v1/pop/auth/token. */
    data class ProvisionKey(
        val value: String,
        val headerName: String
    ) : CloudCredentials {
        init {
            require(headerName.isNotEmpty() && headerName.all { character ->
                character in 'A'..'Z' || character in 'a'..'z' ||
                    character in '0'..'9' || character in "!#$%&'*+-.^_`|~"
            }) { "Provision key header name must be a valid HTTP field name" }
        }

        override fun toString(): String = "ProvisionKey(<redacted>)"
    }

    /** Use a device token that the host obtained previously. */
    data class DeviceToken(val value: String) : CloudCredentials {
        override fun toString(): String = "DeviceToken(<redacted>)"
    }
}

/** Cloud destination with HTTPS base URL and one device authentication strategy. */
data class CloudEndpoint(
    val baseUrl: String,
    val credentials: CloudCredentials
)

/** Unauthenticated POP receiver reachable only through this device's loopback interface. */
data class LocalEndpoint(
    val baseUrl: String
)

/** Runtime configuration. No server address or credential is bundled with the library. */
data class ProofOfPlayConfig(
    val deviceId: String,
    val appVersion: String,
    val cloud: CloudEndpoint? = null,
    val local: LocalEndpoint? = null,
    val networkObserver: PopNetworkObserver? = null
) {
    init {
        require(deviceId.isNotBlank() && deviceId == deviceId.trim() && deviceId.length <= 128) {
            "deviceId must contain 1..128 non-whitespace characters and have no surrounding spaces"
        }
        require(deviceId.none { it.code < 32 || it.code == 127 }) {
            "deviceId must not contain control characters"
        }
        require(appVersion.isNotBlank()) { "appVersion must not be blank" }
        require(appVersion.none { it.code < 32 || it.code == 127 }) {
            "appVersion must not contain control characters"
        }
        require(cloud != null || local != null) { "At least one POP destination is required" }
        cloud?.let {
            validateBaseUrl(it.baseUrl)
            require(Url(it.baseUrl).protocol.name == "https") {
                "Cloud POP requires HTTPS"
            }
            val secret = it.credentials.secret()
            require(secret.isNotBlank() && secret == secret.trim() &&
                secret.none { character -> character.code < 32 || character.code == 127 }) {
                "Cloud credential must be a non-blank value without control characters"
            }
            if (it.credentials is CloudCredentials.DeviceToken) {
                require(isValidPopBearerToken(secret)) {
                    "Cloud device token must use RFC 6750 Bearer token syntax"
                }
            }
        }
        local?.let {
            validateBaseUrl(it.baseUrl)
            require(Url(it.baseUrl).host.lowercase() in setOf("localhost", "127.0.0.1", "::1", "[::1]")) {
                "Unauthenticated Local POP is restricted to loopback"
            }
        }
    }

    internal fun destinations(): List<PopDestinationConfig> = buildList {
        cloud?.let {
            add(PopDestinationConfig(
                destination = PopDestination.CLOUD,
                baseUrl = it.baseUrl.trimEnd('/'),
                requiresInternet = true,
                authentication = PopAuthentication.DeviceToken
            ))
        }
        local?.let {
            add(PopDestinationConfig(
                destination = PopDestination.LOCAL,
                baseUrl = it.baseUrl.trimEnd('/'),
                requiresInternet = false,
                authentication = PopAuthentication.None
            ))
        }
    }
}

private fun CloudCredentials.secret(): String = when (this) {
    is CloudCredentials.ProvisionKey -> value
    is CloudCredentials.DeviceToken -> value
}

/** RFC 6750 section 2.1: one or more b64token characters, then optional '=' padding. */
internal fun isValidPopBearerToken(value: String): Boolean {
    val paddingStart = value.indexOf('=').let { if (it < 0) value.length else it }
    return paddingStart > 0 &&
        value.take(paddingStart).all { character ->
            character in 'A'..'Z' || character in 'a'..'z' ||
                character in '0'..'9' || character in "-._~+/"
        } &&
        value.drop(paddingStart).all { it == '=' }
}

private fun validateBaseUrl(value: String) {
    require(value.isNotBlank()) { "POP base URL must not be blank" }
    val url = runCatching { Url(value) }.getOrNull()
    require(url != null && url.host.isNotBlank() && url.protocol.name in setOf("http", "https")) {
        "POP base URL must be an absolute HTTP(S) URL"
    }
    require(url.user == null && url.password == null && url.fragment.isEmpty() &&
        url.parameters.isEmpty()) {
        "POP base URL must not contain credentials, query, or fragment"
    }
    require(!url.encodedPath.endsWith("/v1/pop/batches") &&
        !url.encodedPath.endsWith("/v1/pop/auth/token")) {
        "POP base URL must not include an endpoint path"
    }
}
