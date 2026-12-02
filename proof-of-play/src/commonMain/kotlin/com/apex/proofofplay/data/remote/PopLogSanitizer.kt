/*
 * Created by Muhamad Syafii
 * 1/12/2026 - muhamadsyafii4@gmail.com
 * Copyright (c) 2026 Muhamad Syafii
 * SPDX-License-Identifier: MIT
 */

package com.apex.proofofplay.data.remote

// Exception messages may contain URLs, headers, or response fragments.
internal fun Throwable.safePopFailureType(): String = this::class.simpleName ?: "unknown"
