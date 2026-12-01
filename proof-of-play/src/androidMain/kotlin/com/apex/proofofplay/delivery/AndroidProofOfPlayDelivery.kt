/*
 * Created by Muhamad Syafii
 * 1/12/2026 - muhamadsyafii4@gmail.com
 * Copyright (c) 2026 Muhamad Syafii
 * SPDX-License-Identifier: MIT
 */

package com.apex.proofofplay.delivery

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.apex.proofofplay.domain.model.PopDestination
import com.apex.proofofplay.domain.model.PopDestinationConfig
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CancellationException

internal class AndroidProofOfPlayUploadScheduler(
    private val context: Context,
    private val destinationConfigs: List<PopDestinationConfig>
) : ProofOfPlayUploadScheduler {
    private val connectedConstraints = Constraints.Builder()
        .setRequiredNetworkType(NetworkType.CONNECTED)
        .build()

    override fun enqueueUpload() {
        destinationConfigs.forEach { config ->
            val request = OneTimeWorkRequestBuilder<ProofOfPlayUploadWorker>()
                .setInputData(workDataOf(DESTINATION_INPUT_KEY to config.destination.name))
                .setConstraints(constraintsFor(config))
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
                .addTag(WORK_TAG)
                .addTag(destinationTag(config.destination))
                .build()
            WorkManager.getInstance(context).enqueueUniqueWork(
                uploadWorkName(config.destination),
                ExistingWorkPolicy.KEEP,
                request
            )
        }
    }

    override fun scheduleReconciliation() {
        cancelLegacyWork()
        destinationConfigs.forEach { config ->
            val request = PeriodicWorkRequestBuilder<ProofOfPlayUploadWorker>(15, TimeUnit.MINUTES)
                .setInputData(workDataOf(DESTINATION_INPUT_KEY to config.destination.name))
                .setConstraints(constraintsFor(config))
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
                .addTag(WORK_TAG)
                .addTag(destinationTag(config.destination))
                .build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                reconciliationWorkName(config.destination),
                ExistingPeriodicWorkPolicy.KEEP,
                request
            )
        }
    }

    override fun stop() {
        cancelLegacyWork()
        destinationConfigs.forEach { config ->
            WorkManager.getInstance(context).cancelUniqueWork(uploadWorkName(config.destination))
            WorkManager.getInstance(context).cancelUniqueWork(
                reconciliationWorkName(config.destination)
            )
        }
    }

    private fun constraintsFor(config: PopDestinationConfig): Constraints =
        if (config.requiresInternet) connectedConstraints else Constraints.NONE

    private fun uploadWorkName(destination: PopDestination): String =
        "proof-of-play-upload-${destination.name.lowercase()}"

    private fun reconciliationWorkName(destination: PopDestination): String =
        "proof-of-play-reconciliation-${destination.name.lowercase()}"

    private fun destinationTag(destination: PopDestination): String =
        "proof-of-play-${destination.name.lowercase()}"

    private fun cancelLegacyWork() {
        WorkManager.getInstance(context).cancelUniqueWork(LEGACY_UPLOAD_WORK_NAME)
        WorkManager.getInstance(context).cancelUniqueWork(LEGACY_RECONCILIATION_WORK_NAME)
    }

    private companion object {
        const val WORK_TAG = "proof-of-play"
        const val DESTINATION_INPUT_KEY = "pop-destination"
        const val LEGACY_UPLOAD_WORK_NAME = "proof-of-play-upload"
        const val LEGACY_RECONCILIATION_WORK_NAME = "proof-of-play-reconciliation"
    }
}

internal class ProofOfPlayUploadWorker(
    appContext: Context,
    workerParameters: WorkerParameters
) : CoroutineWorker(appContext, workerParameters) {

    override suspend fun doWork(): Result {
        val deliveryRegistry = AndroidProofOfPlayRuntime.deliveryRegistry ?: return Result.retry()
        val destination = inputData.getString(DESTINATION_INPUT_KEY)
            ?.let { value -> runCatching { PopDestination.valueOf(value) }.getOrNull() }
            ?: return Result.failure()
        if (destination !in deliveryRegistry.destinations) return Result.success()
        return try {
            when (deliveryRegistry.drain(destination)) {
                DeliveryRunResult.COMPLETE -> Result.success()
                DeliveryRunResult.RETRY -> Result.retry()
                DeliveryRunResult.AUTHENTICATION_BLOCKED -> Result.failure()
            }
        } catch (error: CancellationException) {
            throw error
        } catch (error: Throwable) {
            Result.retry()
        }
    }

    private companion object {
        const val DESTINATION_INPUT_KEY = "pop-destination"
    }
}

/** Set during host Application initialization, before pending WorkManager jobs are drained. */
internal object AndroidProofOfPlayRuntime {
    @Volatile var deliveryRegistry: ProofOfPlayDeliveryRegistry? = null
}
