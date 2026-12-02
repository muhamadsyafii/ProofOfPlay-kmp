/*
 * Created by Muhamad Syafii
 * 2/12/2026 - muhamadsyafii4@gmail.com
 * Copyright (c) 2026 Muhamad Syafii
 * SPDX-License-Identifier: MIT
 */

package com.apex.proofofplay

import com.apex.proofofplay.domain.model.PopDestination

/** A sanitized POP HTTP exchange event. It never contains credentials, headers, or payloads. */
data class PopNetworkTrace(
    val destination: PopDestination,
    val phase: PopNetworkPhase,
    val path: String,
    val statusCode: Int? = null,
    val eventCount: Int? = null
)

enum class PopNetworkPhase {
    REQUEST,
    RESPONSE,
    FAILURE
}

/** Optional observer. Called on the delivery coroutine; implementations must return promptly. */
fun interface PopNetworkObserver {
    fun onTrace(trace: PopNetworkTrace)
}
