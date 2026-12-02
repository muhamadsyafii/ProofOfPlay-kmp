/*
 * Created by Muhamad Syafii
 * 2/12/2026 - muhamadsyafii4@gmail.com
 * Copyright (c) 2026 Muhamad Syafii
 * SPDX-License-Identifier: MIT
 */

package com.apex.proofofplay.sample.android

import android.app.Application
import com.apex.proofofplay.AndroidProofOfPlay
import com.apex.proofofplay.LocalEndpoint
import com.apex.proofofplay.PopNetworkObserver
import com.apex.proofofplay.PopNetworkTrace
import com.apex.proofofplay.ProofOfPlayClient
import com.apex.proofofplay.ProofOfPlayConfig
import com.chuckerteam.chucker.api.ChuckerInterceptor
import java.util.ArrayDeque
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async

class SampleApplication : Application() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val networkTraces = ArrayDeque<PopNetworkTrace>()
    lateinit var receiver: LocalPopReceiver
        private set
    lateinit var popClient: Deferred<ProofOfPlayClient>
        private set

    override fun onCreate() {
        super.onCreate()
        receiver = LocalPopReceiver().also { it.start() }
        popClient = scope.async {
            AndroidProofOfPlay.init(
                context = this@SampleApplication,
                networkInterceptor = ChuckerInterceptor.Builder(this@SampleApplication)
                    .redactHeaders("Authorization", "Cookie", "X-Provision-Key")
                    .build(),
                config = ProofOfPlayConfig(
                    deviceId = "ANDROID-SAMPLE",
                    appVersion = "0.1.0",
                    local = LocalEndpoint("http://127.0.0.1:${receiver.port}"),
                    networkObserver = PopNetworkObserver { trace ->
                        synchronized(networkTraces) {
                            if (networkTraces.size == 8) networkTraces.removeFirst()
                            networkTraces.addLast(trace)
                        }
                    }
                )
            )
        }
    }

    fun networkReport(): String = synchronized(networkTraces) {
        if (networkTraces.isEmpty()) return@synchronized "No HTTP requests yet."
        networkTraces.joinToString("\n") { trace ->
            "${trace.phase} ${trace.destination} ${trace.path} " +
                "status=${trace.statusCode ?: "-"} events=${trace.eventCount ?: "-"}"
        }
    }
}
