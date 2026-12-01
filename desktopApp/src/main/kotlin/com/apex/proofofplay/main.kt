/*
 * Created by Muhamad Syafii
 * 1/12/2026 - muhamadsyafii4@gmail.com
 * Copyright (c) 2026 Muhamad Syafii
 * SPDX-License-Identifier: MIT
 */

package com.apex.proofofplay

import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application

fun main() = application {
    Window(
        onCloseRequest = ::exitApplication,
        title = "ProofOfPlayKmp",
    ) {
        App()
    }
}