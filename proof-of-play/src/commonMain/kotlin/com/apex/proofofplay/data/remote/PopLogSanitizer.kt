/*
 * Created by Muhamad Syafii
 * 1/12/2026 - muhamadsyafii4@gmail.com
 * Copyright (c) 2026 Muhamad Syafii
 * SPDX-License-Identifier: MIT
 */

package com.apex.proofofplay.data.remote

private const val MAX_POP_LOG_DETAIL_LENGTH = 160

internal fun Throwable.safePopLogMessage(): String =
    message
        .orEmpty()
        .replace('\n', ' ')
        .replace('\r', ' ')
        .take(MAX_POP_LOG_DETAIL_LENGTH)
        .ifBlank { "unknown" }
