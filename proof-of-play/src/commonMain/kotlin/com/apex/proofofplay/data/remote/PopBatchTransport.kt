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
import com.apex.proofofplay.data.local.ClaimedPopBatch
import com.apex.proofofplay.domain.currentEpochMillis
import com.apex.proofofplay.domain.formatUtcEpochMillis
import com.apex.proofofplay.domain.model.PopDestinationConfig
import com.apex.proofofplay.domain.model.PopDestination
import com.apex.proofofplay.domain.model.PopAuthentication
import com.apex.proofofplay.integration.ProofOfPlayCredentialStore
import com.apex.proofofplay.integration.ProofOfPlayEnvironment
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.bearerAuth
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import kotlinx.coroutines.CancellationException

internal class PopBatchTransport(
    private val httpClient: HttpClient,
    private val credentialStore: ProofOfPlayCredentialStore,
    private val environment: ProofOfPlayEnvironment,
    private val destinationConfig: PopDestinationConfig =
        environment.destinationConfig(PopDestination.CLOUD)
) {
    suspend fun send(batch: ClaimedPopBatch): PopDeliveryResult {
        check(batch.destination == destinationConfig.destination) {
            "POP batch destination does not match transport destination"
        }
        val token = when (val authentication = destinationConfig.authentication) {
            PopAuthentication.None -> null
            PopAuthentication.DeviceToken -> credentialStore.read()
                ?.takeIf { it.deviceId == environment.deviceId }
                ?.token
                ?: return PopDeliveryResult.AuthenticationBlocked("POP credentials are not provisioned")
        }
        if (token != null && !isValidPopBearerToken(token)) {
            return PopDeliveryResult.AuthenticationBlocked("POP credentials contain an invalid bearer token")
        }
        val request = PopBatchRequest(
            batchId = batch.batchId,
            deviceId = environment.deviceId,
            appVersion = environment.appVersion,
            sentAt = formatUtcEpochMillis(currentEpochMillis()),
            events = batch.events.map { event -> event.toRequest() }
        )
        val destination = destinationConfig.destination.name
        val endpoint = destinationConfig.baseUrl.toPopEndpoint(PopHttpContract.BATCH_PATH)
        environment.networkTrace(PopNetworkTrace(
            destination = destinationConfig.destination,
            phase = PopNetworkPhase.REQUEST,
            path = PopHttpContract.BATCH_PATH,
            eventCount = batch.events.size
        ))
        environment.info(
            "POP_HTTP_REQUEST | destination=$destination | method=POST | path=${PopHttpContract.BATCH_PATH} | " +
                "headers={Accept=application/json, Content-Type=application/json, " +
                "Authorization=${if (token == null) "<none>" else "<redacted:bearer>"}, " +
                "${PopHttpContract.DEVICE_ID_HEADER}=${environment.deviceId}} | " +
                "body={batch_id=${batch.batchId}, device_id=${environment.deviceId}, " +
                "app_version=${environment.appVersion}, sent_at=${request.sentAt}, " +
                "payload_version=2, event_count=${batch.events.size}}"
        )
        val response = try {
            httpClient.post(endpoint) {
                if (token != null) bearerAuth(token)
                header(PopHttpContract.DEVICE_ID_HEADER, environment.deviceId)
                configurePopJsonRequest()
                setBody(request)
            }
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            environment.networkTrace(PopNetworkTrace(
                destination = destinationConfig.destination,
                phase = PopNetworkPhase.FAILURE,
                path = PopHttpContract.BATCH_PATH,
                eventCount = batch.events.size
            ))
            environment.warning(
                "POP_HTTP_FAILURE | destination=$destination | path=${PopHttpContract.BATCH_PATH} | " +
                    "batch=${batch.batchId} | " +
                    "type=${error.safePopFailureType()}"
            )
            return PopDeliveryResult.Retryable("POP transport failure")
        }
        environment.networkTrace(PopNetworkTrace(
            destination = destinationConfig.destination,
            phase = PopNetworkPhase.RESPONSE,
            path = PopHttpContract.BATCH_PATH,
            statusCode = response.status.value,
            eventCount = batch.events.size
        ))
        environment.info(
            "POP_HTTP_RESPONSE | destination=$destination | path=${PopHttpContract.BATCH_PATH} | " +
                "batch=${batch.batchId} | " +
                response.toSafePopResponseLog()
        )

        if (response.status.value == 200 || response.status.value == 202) {
            val body = try {
                response.body<PopBatchResponse>()
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                return PopDeliveryResult.Retryable(
                    "POP response could not be parsed"
                )
            }
            if (body.batchId != batch.batchId) {
                return PopDeliveryResult.Retryable("POP response batch_id does not match request")
            }
            if (body.accepted != batch.events.size) {
                return PopDeliveryResult.Retryable("POP accepted count does not match request")
            }
            return PopDeliveryResult.Accepted
        }

        val message = response.safePopErrorMessage()
        val retryAfterMillis = response.retryAfterMillis()
        return when {
            response.status.value == 401 -> PopDeliveryResult.AuthenticationBlocked(message)
            response.status.isRetryablePopFailure() ->
                PopDeliveryResult.Retryable(message, retryAfterMillis)
            else -> PopDeliveryResult.InvalidPayload(message)
        }
    }
}
