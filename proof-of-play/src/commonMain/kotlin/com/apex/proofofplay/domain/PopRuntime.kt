/*
 * Created by Muhamad Syafii
 * 1/12/2026 - muhamadsyafii4@gmail.com
 * Copyright (c) 2026 Muhamad Syafii
 * SPDX-License-Identifier: MIT
 */

package com.apex.proofofplay.domain

internal expect fun newPopId(): String
internal expect fun formatUtcEpochMillis(epochMillis: Long): String

internal fun currentEpochMillis(): Long = kotlin.time.Clock.System.now().toEpochMilliseconds()
