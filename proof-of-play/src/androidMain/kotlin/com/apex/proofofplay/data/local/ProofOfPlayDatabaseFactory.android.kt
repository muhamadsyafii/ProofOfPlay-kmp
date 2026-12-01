/*
 * Created by Muhamad Syafii
 * 1/12/2026 - muhamadsyafii4@gmail.com
 * Copyright (c) 2026 Muhamad Syafii
 * SPDX-License-Identifier: MIT
 */

package com.apex.proofofplay.data.local

import android.content.Context
import androidx.room3.Room
import java.io.File

internal fun createProofOfPlayDatabase(
    context: Context,
    baseDirectory: String
): ProofOfPlayDatabase {
    val databaseFile = File(baseDirectory, DATABASE_NAME)
    databaseFile.parentFile?.mkdirs()
    return buildProofOfPlayDatabase(
        Room.databaseBuilder<ProofOfPlayDatabase>(
            context = context.applicationContext,
            name = databaseFile.absolutePath,
            factory = ProofOfPlayDatabaseConstructor::initialize
        )
    )
}

private const val DATABASE_NAME = "proof_of_play_outbox.db"
