/*
 * Created by Muhamad Syafii
 * 1/12/2026 - muhamadsyafii4@gmail.com
 * Copyright (c) 2026 Muhamad Syafii
 * SPDX-License-Identifier: MIT
 */

package com.apex.proofofplay.domain

import java.time.Instant
import java.util.UUID

internal actual fun newPopId(): String = UUID.randomUUID().toString()
internal actual fun formatUtcEpochMillis(epochMillis: Long): String =
    Instant.ofEpochMilli(epochMillis).toString()
