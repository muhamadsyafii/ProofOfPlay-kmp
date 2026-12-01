/*
 * Created by Muhamad Syafii
 * 1/12/2026 - muhamadsyafii4@gmail.com
 * Copyright (c) 2026 Muhamad Syafii
 * SPDX-License-Identifier: MIT
 */

package com.apex.proofofplay.delivery

import com.apex.proofofplay.data.remote.PopBatchTransport
import com.apex.proofofplay.data.remote.PopDeliveryResult
import com.apex.proofofplay.data.repository.PopUploadQueue
import com.apex.proofofplay.integration.ProofOfPlayEnvironment
import com.apex.proofofplay.integration.ProofOfPlayProvisioningResult
import com.apex.proofofplay.integration.ProofOfPlayTokenManager
import com.apex.proofofplay.domain.model.PopDestination
import com.apex.proofofplay.domain.model.PopAuthentication

internal interface ProofOfPlayUploadScheduler {
    fun enqueueUpload()
    fun scheduleReconciliation()
    fun stop()
}

internal enum class DeliveryRunResult {
    COMPLETE,
    RETRY,
    AUTHENTICATION_BLOCKED
}

internal class ProofOfPlayDeliveryEngine(
    private val queue: PopUploadQueue,
    private val transport: PopBatchTransport,
    private val tokenManager: ProofOfPlayTokenManager,
    private val environment: ProofOfPlayEnvironment
) {
    val destination: PopDestination = queue.destination

    suspend fun drain(): DeliveryRunResult {
        val snapshot = queue.snapshot()
        if (snapshot.pending == 0 && snapshot.inFlight == 0 && snapshot.authBlocked == 0) {
            return DeliveryRunResult.COMPLETE
        }
        environment.info(
            "POP_QUEUE_DRAIN | destination=$destination | pending=${snapshot.pending} | " +
                "inFlight=${snapshot.inFlight} | " +
                "authBlocked=${snapshot.authBlocked} | quarantined=${snapshot.quarantined} | " +
                "activeSessions=${snapshot.activeSessions}"
        )
        if (environment.destinationConfig(destination).authentication == PopAuthentication.DeviceToken) {
            when (tokenManager.ensureRememberedDevice()) {
                ProofOfPlayProvisioningResult.READY -> queue.unblockAuthenticationFailures()
                ProofOfPlayProvisioningResult.RETRYABLE_FAILURE -> return DeliveryRunResult.RETRY
                ProofOfPlayProvisioningResult.NOT_CONFIGURED,
                ProofOfPlayProvisioningResult.REJECTED -> return DeliveryRunResult.AUTHENTICATION_BLOCKED
            }
        }
        repeat(MAX_BATCHES_PER_RUN) {
            val batch = queue.claimNextBatch(BATCH_SIZE) ?: return DeliveryRunResult.COMPLETE
            environment.info(
                "POP_BATCH_CLAIMED | destination=$destination | batch=${batch.batchId} | " +
                    "events=${batch.events.size}"
            )
            when (val result = transport.send(batch)) {
                PopDeliveryResult.Accepted -> {
                    queue.acknowledge(batch.batchId)
                    environment.info(
                        "POP_BATCH_ACKNOWLEDGED | destination=$destination | " +
                            "batch=${batch.batchId} | " +
                            "events=${batch.events.size} | outboxStatus=DELETED"
                    )
                }

                is PopDeliveryResult.Retryable -> {
                    queue.retry(
                        batchId = batch.batchId,
                        error = result.message,
                        retryAfterMillis = result.retryAfterMillis,
                        attemptCount = batch.events.maxOfOrNull { it.attemptCount } ?: 1
                    )
                    environment.warning(
                        "POP_BATCH_RETRY_SCHEDULED | destination=$destination | " +
                            "batch=${batch.batchId} | " +
                            "detail=${result.message}"
                    )
                    return DeliveryRunResult.RETRY
                }

                is PopDeliveryResult.AuthenticationBlocked -> {
                    if (environment.destinationConfig(destination).authentication != PopAuthentication.DeviceToken) {
                        queue.blockAuthentication(batch.batchId, result.message)
                        return DeliveryRunResult.AUTHENTICATION_BLOCKED
                    }
                    when (tokenManager.refreshRememberedDevice()) {
                        ProofOfPlayProvisioningResult.READY -> {
                            queue.unblockAuthenticationFailures()
                            queue.retry(
                                batchId = batch.batchId,
                                error = "POP token refreshed after unauthorized response",
                                retryAfterMillis = 0L,
                                attemptCount = batch.events.maxOfOrNull { it.attemptCount } ?: 1
                            )
                            return DeliveryRunResult.RETRY
                        }

                        ProofOfPlayProvisioningResult.RETRYABLE_FAILURE -> {
                            queue.retry(
                                batchId = batch.batchId,
                                error = result.message,
                                retryAfterMillis = null,
                                attemptCount = batch.events.maxOfOrNull { it.attemptCount } ?: 1
                            )
                            return DeliveryRunResult.RETRY
                        }

                        ProofOfPlayProvisioningResult.NOT_CONFIGURED,
                        ProofOfPlayProvisioningResult.REJECTED -> {
                            queue.blockAuthentication(batch.batchId, result.message)
                            environment.warning(
                                "POP_BATCH_AUTH_BLOCKED | destination=$destination | " +
                                    "batch=${batch.batchId} | " +
                                    "detail=${result.message}"
                            )
                            return DeliveryRunResult.AUTHENTICATION_BLOCKED
                        }
                    }
                }

                is PopDeliveryResult.InvalidPayload -> {
                    queue.quarantine(batch.batchId, result.message)
                    environment.error(
                        "POP_BATCH_QUARANTINED | destination=$destination | " +
                            "batch=${batch.batchId} | " +
                            "detail=${result.message}"
                    )
                }
            }
        }
        return DeliveryRunResult.RETRY
    }

    private companion object {
        const val BATCH_SIZE = 50
        const val MAX_BATCHES_PER_RUN = 20
    }
}

internal class ProofOfPlayDeliveryRegistry(
    engines: List<ProofOfPlayDeliveryEngine>
) {
    private val enginesByDestination = engines.associateBy(ProofOfPlayDeliveryEngine::destination)

    val destinations: Set<PopDestination> = enginesByDestination.keys

    suspend fun drain(destination: PopDestination): DeliveryRunResult =
        checkNotNull(enginesByDestination[destination]) {
            "POP delivery engine is not configured for $destination"
        }.drain()
}
