/*
 * Created by Muhamad Syafii
 * 1/12/2026 - muhamadsyafii4@gmail.com
 * Copyright (c) 2026 Muhamad Syafii
 * SPDX-License-Identifier: MIT
 */

package com.apex.proofofplay

import com.apex.proofofplay.data.local.createProofOfPlayDatabase
import com.apex.proofofplay.delivery.DesktopProofOfPlayUploadScheduler
import java.io.File
import java.math.BigInteger
import java.security.MessageDigest

/** Desktop JVM entry point. The caller selects an application-owned storage directory. */
object DesktopProofOfPlay {
    /** Initialize a desktop client with an absolute application-owned storage directory. */
    suspend fun init(
        baseDirectory: String,
        config: ProofOfPlayConfig,
        credentialStore: PopCredentialStore = InMemoryPopCredentialStore()
    ): ProofOfPlayClient {
        val directory = File(baseDirectory)
        require(directory.isAbsolute) { "POP baseDirectory must be an absolute path" }
        require(directory.isDirectory || directory.mkdirs()) { "Cannot create POP baseDirectory" }
        val deviceDirectory = File(directory.canonicalFile, deviceDirectoryName(config.deviceId))
        val database = createProofOfPlayDatabase(deviceDirectory.absolutePath)
        return createProofOfPlayClient(
            config = config,
            database = database,
            baseDirectory = deviceDirectory.absolutePath,
            credentialStore = credentialStore,
            schedulerFactory = { registry, environment ->
                DesktopProofOfPlayUploadScheduler(registry, environment)
            }
        )
    }
}

private fun deviceDirectoryName(deviceId: String): String {
    val digest = MessageDigest.getInstance("SHA-256").digest(deviceId.encodeToByteArray())
    return BigInteger(1, digest).toString(16).padStart(64, '0')
}
