/*
 * Created by Muhamad Syafii
 * 1/12/2026 - muhamadsyafii4@gmail.com
 * Copyright (c) 2026 Muhamad Syafii
 * SPDX-License-Identifier: MIT
 */

package com.apex.proofofplay.data.remote

import com.apex.proofofplay.domain.model.PopCredentials

internal sealed interface PopDeliveryResult {
    data object Accepted : PopDeliveryResult
    data class Retryable(val message: String, val retryAfterMillis: Long? = null) : PopDeliveryResult
    data class AuthenticationBlocked(val message: String) : PopDeliveryResult
    data class InvalidPayload(val message: String) : PopDeliveryResult
}

internal sealed interface PopTokenResult {
    data class Issued(val credentials: PopCredentials) : PopTokenResult
    data class Retryable(val message: String, val retryAfterMillis: Long? = null) : PopTokenResult
    data class Rejected(val message: String) : PopTokenResult
}
