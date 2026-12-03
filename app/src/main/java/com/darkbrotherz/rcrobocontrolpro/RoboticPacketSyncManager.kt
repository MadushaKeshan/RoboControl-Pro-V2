package com.darkbrotherz.rcrobocontrolpro

import kotlinx.coroutines.*
import java.io.OutputStream

/**
 * Manages throttled, categorized Bluetooth data packets for Servos (P1), DC Motors (P2), and LEDs (P3).
 * Prevents buffer overflows and ensures smooth non-lagging communication with Arduino.
 */
class RoboticPacketSyncManager(
    private val coroutineScope: CoroutineScope,
    private val getOutputStream: () -> OutputStream?
) {

    // Hardware States
    private val servoAngles = IntArray(8) { 90 }        // 8 Servos default at 90°
    private val dcMotorSpeeds = IntArray(6) { 0 }        // 6 DC Motors default at 0
    private val ledStates = IntArray(10) { 0 }           // 10 LEDs default OFF (0)

    private var syncJob: Job? = null
    private val sendIntervalMs = 50L // 50ms interval for smooth non-lagging transfer

    fun startSync() {
        syncJob?.cancel()
        syncJob = coroutineScope.launch(Dispatchers.IO) {
            while (isActive) {
                sendServoPacket()
                delay(sendIntervalMs)

                sendDcMotorPacket()
                delay(sendIntervalMs)

                sendLedPacket()
                delay(sendIntervalMs)
            }
        }
    }

    fun stopSync() {
        syncJob?.cancel()
    }

    // Update methods called from UI Sliders/Buttons
    fun updateServo(index: Int, angle: Int) {
        if (index in servoAngles.indices) servoAngles[index] = angle
    }

    fun updateDcMotor(index: Int, speed: Int) {
        if (index in dcMotorSpeeds.indices) dcMotorSpeeds[index] = speed
    }

    fun updateLed(index: Int, isOn: Boolean) {
        if (index in ledStates.indices) ledStates[index] = if (isOn) 1 else 0
    }

    // Packet Generation & Transmission
    private fun sendServoPacket() {
        val packet = "P1:" + servoAngles.joinToString(",") + "\n"
        sendRawData(packet)
    }

    private fun sendDcMotorPacket() {
        val packet = "P2:" + dcMotorSpeeds.joinToString(",") + "\n"
        sendRawData(packet)
    }

    private fun sendLedPacket() {
        val packet = "P3:" + ledStates.joinToString(",") + "\n"
        sendRawData(packet)
    }

    private fun sendRawData(data: String) {
        try {
            val outputStream = getOutputStream()
            outputStream?.write(data.toByteArray())
            outputStream?.flush()
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }
}
