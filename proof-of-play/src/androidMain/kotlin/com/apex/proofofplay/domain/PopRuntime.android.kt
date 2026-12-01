/*
 * Created by Muhamad Syafii
 * 1/12/2026 - muhamadsyafii4@gmail.com
 * Copyright (c) 2026 Muhamad Syafii
 * SPDX-License-Identifier: MIT
 */

package com.apex.proofofplay.domain

import java.text.SimpleDateFormat
import java.util.UUID
import java.util.Locale
import java.util.TimeZone
import java.util.Date

internal actual fun newPopId(): String = UUID.randomUUID().toString()
internal actual fun formatUtcEpochMillis(epochMillis: Long): String =
    SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.US).apply {
        timeZone = TimeZone.getTimeZone("UTC")
    }.format(Date(epochMillis))
