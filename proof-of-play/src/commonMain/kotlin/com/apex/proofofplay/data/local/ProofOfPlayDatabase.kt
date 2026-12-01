/*
 * Created by Muhamad Syafii
 * 1/12/2026 - muhamadsyafii4@gmail.com
 * Copyright (c) 2026 Muhamad Syafii
 * SPDX-License-Identifier: MIT
 */

package com.apex.proofofplay.data.local

import androidx.room3.ConstructedBy
import androidx.room3.Database
import androidx.room3.RoomDatabase
import androidx.room3.RoomDatabaseConstructor

@Database(
    entities = [PopOutboxEntity::class, PopActiveSessionEntity::class],
    version = 1,
    exportSchema = true
)
@ConstructedBy(ProofOfPlayDatabaseConstructor::class)
internal abstract class ProofOfPlayDatabase : RoomDatabase() {
    abstract fun dao(): ProofOfPlayDao
}

@Suppress("NO_ACTUAL_FOR_EXPECT")
internal expect object ProofOfPlayDatabaseConstructor :
    RoomDatabaseConstructor<ProofOfPlayDatabase> {
    override fun initialize(): ProofOfPlayDatabase
}
