/*
 * Created by Muhamad Syafii
 * 1/12/2026 - muhamadsyafii4@gmail.com
 * Copyright (c) 2026 Muhamad Syafii
 * SPDX-License-Identifier: MIT
 */

package com.apex.proofofplay.data.remote

import com.apex.proofofplay.domain.model.PopCredentials
import com.apex.proofofplay.integration.ProofOfPlayEnvironment
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import kotlinx.coroutines.CancellationException

internal class PopTokenTransport(
    private val httpClient: HttpClient,
    private val environment: ProofOfPlayEnvironment
) {
    suspend fun generate(deviceId: String, provisionKey: String): PopTokenResult {
        val endpoint = environment.cloudApiBaseUrl.toPopEndpoint(PopHttpContract.TOKEN_PATH)
        environment.info(
            "POP_HTTP_REQUEST | method=POST | url=$endpoint | " +
                "headers={Accept=application/json, Content-Type=application/json, " +
                "${PopHttpContract.PROVISION_KEY_HEADER}=<redacted:configured>} | " +
                "body={device_id=$deviceId}"
        )
        val response = try {
            httpClient.post(endpoint) {
                header(PopHttpContract.PROVISION_KEY_HEADER, provisionKey)
                configurePopJsonRequest()
                setBody(PopTokenRequest(deviceId))
            }
        } catch (error: CancellationException) {
            throw error
        } catch (error: Throwable) {
            environment.warning(
                "POP_HTTP_FAILURE | url=$endpoint | " +
                    "detail=${error.safePopLogMessage()}"
            )
            return PopTokenResult.Retryable(error.message ?: "POP token transport failure")
        }
        environment.info(
            "POP_HTTP_RESPONSE | url=$endpoint | ${response.toSafePopResponseLog()}"
        )

        if (response.status.value == 200) {
            val body = try {
                response.body<PopTokenResponse>()
            } catch (error: Throwable) {
                return PopTokenResult.Retryable(
                    "Successful POP token response could not be parsed: ${error.message}"
                )
            }
            if (body.deviceId != deviceId) {
                return PopTokenResult.Rejected("POP token response device_id does not match request")
            }
            val token = body.token.trim()
            if (token.isEmpty()) {
                return PopTokenResult.Rejected("POP token response is empty")
            }
            return PopTokenResult.Issued(PopCredentials(deviceId, token))
        }

        val message = response.readPopErrorMessage()
        return if (response.status.isRetryablePopFailure()) {
            PopTokenResult.Retryable(message, response.retryAfterMillis())
        } else {
            PopTokenResult.Rejected(message)
        }
    }
}
