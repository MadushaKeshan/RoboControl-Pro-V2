package com.darkbrotherz.rcrobocontrolpro.core.protocol

import com.darkbrotherz.rcrobocontrolpro.data.model.LedState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Sequential, race-free Sync Manager for generating and sending chunked LED packets
 * (5 LEDs per packet with 15ms inter-packet delay) plus 300ms periodic state reconciliation.
 */
class LedSyncManager(
    private val scope: CoroutineScope,
    private val sendDataFunc: (String) -> Unit
) {

    @Volatile
    private var currentState: LedState? = null

    @Volatile
    private var previousState: LedState? = null

    private val syncSignal = Channel<Unit>(Channel.CONFLATED)
    private var workerJob: Job? = null
    private var periodicJob: Job? = null

    /**
     * Starts the worker and 300ms periodic check loop.
     */
    fun startPeriodicSync() {
        ensureWorkerStarted()
        periodicJob?.cancel()
        periodicJob = scope.launch(Dispatchers.Default) {
            while (isActive) {
                delay(300)
                val curr = currentState
                if (curr != null && curr != previousState) {
                    syncSignal.trySend(Unit)
                }
            }
        }
    }

    /**
     * Stops both periodic and active transmission jobs.
     */
    fun stopPeriodicSync() {
        periodicJob?.cancel()
        periodicJob = null
        workerJob?.cancel()
        workerJob = null
    }

    /**
     * Updates the desired LED state and schedules immediate transmission if changed.
     */
    fun updateState(newState: LedState) {
        ensureWorkerStarted()
        currentState = newState
        if (newState != previousState) {
            syncSignal.trySend(Unit)
        }
    }

    private fun ensureWorkerStarted() {
        if (workerJob?.isActive == true) return
        workerJob = scope.launch(Dispatchers.IO) {
            for (ignored in syncSignal) {
                val targetState = currentState ?: continue
                if (targetState == previousState) continue

                if (targetState.activeLedIds.isEmpty()) {
                    val prevActive = previousState?.activeLedIds.orEmpty()
                    if (prevActive.isNotEmpty()) {
                        transmitChunks(0, 0, 0, 0, prevActive)
                    }
                    previousState = targetState
                } else {
                    transmitChunks(
                        targetState.red,
                        targetState.green,
                        targetState.blue,
                        targetState.brightness,
                        targetState.activeLedIds
                    )
                    previousState = targetState
                }
            }
        }
    }

    private suspend fun transmitChunks(
        red: Int,
        green: Int,
        blue: Int,
        brightness: Int,
        ledIds: List<String>
    ) {
        val chunks = ledIds.chunked(HardwareProtocol.LED_CHUNK_SIZE)
        for (chunk in chunks) {
            if (!currentCoroutineContext().isActive) break
            val packet = HardwareProtocol.rgbChunkPacket(red, green, blue, brightness, chunk)
            sendDataFunc(packet)
            delay(15)
        }
    }
}
