/*
 * Created by Muhamad Syafii
 * 2/12/2026 - muhamadsyafii4@gmail.com
 * Copyright (c) 2026 Muhamad Syafii
 * SPDX-License-Identifier: MIT
 */

package com.apex.proofofplay.sample.android

import android.app.Activity
import android.os.Bundle
import android.widget.TextView
import com.chuckerteam.chucker.api.Chucker
import com.apex.proofofplay.domain.model.PlaybackEndReason
import com.apex.proofofplay.domain.model.PlaybackEndedInput
import com.apex.proofofplay.domain.model.PlaybackStartedInput
import java.util.UUID
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

class MainActivity : Activity() {
    private val scope = CoroutineScope(Job() + Dispatchers.Main)
    private var playbackToken: String? = null
    private var acceptedBeforePlayback = 0

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        playbackToken = savedInstanceState?.getString("playback_token")
        acceptedBeforePlayback = savedInstanceState?.getInt("accepted_before_playback") ?: 0
        val app = application as SampleApplication
        val status = findViewById<TextView>(R.id.status)
        val connection = findViewById<TextView>(R.id.connection_label)
        val endpoint = findViewById<TextView>(R.id.endpoint)
        val acceptedCount = findViewById<TextView>(R.id.accepted_count)
        val pendingCount = findViewById<TextView>(R.id.pending_count)
        val queueDetails = findViewById<TextView>(R.id.queue_details)
        val networkReport = findViewById<TextView>(R.id.network_report)
        val start = findViewById<TextView>(R.id.start_button)
        val end = findViewById<TextView>(R.id.end_button)
        val refresh = findViewById<TextView>(R.id.refresh_button)
        val network = findViewById<TextView>(R.id.network_button)
        window.statusBarColor = android.graphics.Color.rgb(16, 21, 28)
        window.navigationBarColor = android.graphics.Color.rgb(16, 21, 28)

        suspend fun refreshDashboard() {
            val queue = app.popClient.await().queueSnapshot()
            acceptedCount.text = app.receiver.acceptedEvents.toString()
            pendingCount.text = queue.pending.toString()
            queueDetails.text = "In flight ${queue.inFlight}  ·  Quarantined ${queue.quarantined}"
            networkReport.text = app.networkReport()
        }

        scope.launch {
            try {
                app.popClient.await()
                connection.text = "LOCAL RECEIVER CONNECTED"
                endpoint.text = "http://127.0.0.1:${app.receiver.port}/v1/pop/batches"
                status.text = "Ready to record a playback session."
                start.isEnabled = playbackToken == null
                end.isEnabled = playbackToken != null
                refreshDashboard()
            } catch (error: Exception) {
                connection.text = "CONNECTION ERROR"
                status.text = "Initialization failed: ${error.message}"
            }
        }

        start.setOnClickListener {
            start.isEnabled = false
            scope.launch {
                try {
                    val token = UUID.randomUUID().toString()
                    acceptedBeforePlayback = app.receiver.acceptedEvents
                    app.popClient.await().recordStart(
                        PlaybackStartedInput(
                            playbackToken = token,
                            mediaType = "VIDEO",
                            contentId = "android-sample-video",
                            occurredAtEpochMs = System.currentTimeMillis()
                        )
                    )
                    playbackToken = token
                    end.isEnabled = true
                    status.text = "START recorded. End playback to complete the session."
                    refreshDashboard()
                } catch (error: Exception) {
                    start.isEnabled = true
                    status.text = "START failed: ${error.message}"
                }
            }
        }

        end.setOnClickListener {
            val token = playbackToken ?: return@setOnClickListener
            end.isEnabled = false
            scope.launch {
                try {
                    val pop = app.popClient.await()
                    pop.recordEnd(
                        PlaybackEndedInput(token, PlaybackEndReason.COMPLETED, System.currentTimeMillis())
                    )
                    playbackToken = null
                    val delivered = withTimeoutOrNull(10_000) {
                        while (true) {
                            val queue = pop.queueSnapshot()
                            if (app.receiver.acceptedEvents >= acceptedBeforePlayback + 2 &&
                                queue.pending == 0 && queue.inFlight == 0) {
                                break
                            }
                            delay(50)
                        }
                        true
                    } ?: false
                    status.text = if (delivered) {
                        "START and END delivered. The queue is empty."
                    } else {
                        "END recorded. Delivery is still in progress."
                    }
                    start.isEnabled = true
                    refreshDashboard()
                } catch (error: Exception) {
                    end.isEnabled = true
                    status.text = "END failed: ${error.message}"
                }
            }
        }

        refresh.setOnClickListener {
            scope.launch {
                try {
                    refreshDashboard()
                    status.text = "Delivery status updated."
                } catch (error: Exception) {
                    status.text = "Status failed: ${error.message}"
                }
            }
        }
        network.setOnClickListener {
            if (Chucker.isOp) {
                startActivity(Chucker.getLaunchIntent(this))
            } else {
                status.text = "Chucker is available in debug builds."
            }
        }
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putString("playback_token", playbackToken)
        outState.putInt("accepted_before_playback", acceptedBeforePlayback)
        super.onSaveInstanceState(outState)
    }
}
