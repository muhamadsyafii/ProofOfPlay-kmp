/*
 * Created by Muhamad Syafii
 * 1/12/2026 - muhamadsyafii4@gmail.com
 * Copyright (c) 2026 Muhamad Syafii
 * SPDX-License-Identifier: MIT
 */

package com.apex.proofofplay.delivery

import com.apex.proofofplay.integration.ProofOfPlayEnvironment
import com.apex.proofofplay.domain.model.PopDestination
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

internal class DesktopProofOfPlayUploadScheduler(
    private val deliveryRegistry: ProofOfPlayDeliveryRegistry,
    private val environment: ProofOfPlayEnvironment
) : ProofOfPlayUploadScheduler {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val deliveryMutexes = deliveryRegistry.destinations.associateWith { Mutex() }
    private val deliveryJobs = ConcurrentHashMap<PopDestination, Job>()
    private var reconciliationJob: Job? = null

    override fun enqueueUpload() {
        deliveryRegistry.destinations.forEach { destination ->
            deliveryJobs.compute(destination) { _, current ->
                current?.takeIf { job -> job.isActive }
                    ?: scope.launch { drainSafely(destination) }
            }
        }
    }

    override fun scheduleReconciliation() {
        if (reconciliationJob?.isActive == true) return
        reconciliationJob = scope.launch {
            while (isActive) {
                delay(RECONCILIATION_INTERVAL_MILLIS)
                enqueueUpload()
            }
        }
    }

    override fun stop() {
        deliveryJobs.values.forEach(Job::cancel)
        deliveryJobs.clear()
        reconciliationJob?.cancel()
        reconciliationJob = null
    }

    private suspend fun drainSafely(destination: PopDestination) {
        checkNotNull(deliveryMutexes[destination]).withLock {
            try {
                deliveryRegistry.drain(destination)
            } catch (error: CancellationException) {
                throw error
            } catch (error: Throwable) {
                environment.error("Desktop POP delivery failed for $destination", error)
            }
        }
    }

    private companion object {
        const val RECONCILIATION_INTERVAL_MILLIS = 60_000L
    }
}
