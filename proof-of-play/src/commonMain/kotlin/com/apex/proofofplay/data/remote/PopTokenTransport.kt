/*
 * Created by Muhamad Syafii
 * 1/12/2026 - muhamadsyafii4@gmail.com
 * Copyright (c) 2026 Muhamad Syafii
 * SPDX-License-Identifier: MIT
 */

package com.apex.proofofplay.data.remote

import com.apex.proofofplay.PopNetworkPhase
import com.apex.proofofplay.PopNetworkTrace
import com.apex.proofofplay.isValidPopBearerToken
import com.apex.proofofplay.domain.model.PopCredentials
import com.apex.proofofplay.domain.model.PopDestination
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
        environment.networkTrace(PopNetworkTrace(
            destination = PopDestination.CLOUD,
            phase = PopNetworkPhase.REQUEST,
            path = PopHttpContract.TOKEN_PATH
        ))
        environment.info(
            "POP_HTTP_REQUEST | method=POST | path=${PopHttpContract.TOKEN_PATH} | " +
                "headers={Accept=application/json, Content-Type=application/json, " +
                "${environment.provisionKeyHeaderName}=<redacted:configured>} | " +
                "body={device_id=$deviceId}"
        )
        val response = try {
            httpClient.post(endpoint) {
                header(environment.provisionKeyHeaderName, provisionKey)
                configurePopJsonRequest()
                setBody(PopTokenRequest(deviceId))
            }
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            environment.networkTrace(PopNetworkTrace(
                destination = PopDestination.CLOUD,
                phase = PopNetworkPhase.FAILURE,
                path = PopHttpContract.TOKEN_PATH
            ))
            environment.warning(
                "POP_HTTP_FAILURE | path=${PopHttpContract.TOKEN_PATH} | " +
                    "type=${error.safePopFailureType()}"
            )
            return PopTokenResult.Retryable("POP token transport failure")
        }
        environment.networkTrace(PopNetworkTrace(
            destination = PopDestination.CLOUD,
            phase = PopNetworkPhase.RESPONSE,
            path = PopHttpContract.TOKEN_PATH,
            statusCode = response.status.value
        ))
        environment.info(
            "POP_HTTP_RESPONSE | path=${PopHttpContract.TOKEN_PATH} | ${response.toSafePopResponseLog()}"
        )

        if (response.status.value == 200) {
            val body = try {
                response.body<PopTokenResponse>()
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                return PopTokenResult.Retryable(
                    "POP token response could not be parsed"
                )
            }
            if (body.deviceId != deviceId) {
                return PopTokenResult.Rejected("POP token response device_id does not match request")
            }
            val token = body.token
            if (!isValidPopBearerToken(token)) {
                return PopTokenResult.Rejected("POP token response contains an invalid bearer token")
            }
            return PopTokenResult.Issued(PopCredentials(deviceId, token))
        }

        val message = response.safePopErrorMessage()
        return if (response.status.isRetryablePopFailure()) {
            PopTokenResult.Retryable(message, response.retryAfterMillis())
        } else {
            PopTokenResult.Rejected(message)
        }
    }
}
