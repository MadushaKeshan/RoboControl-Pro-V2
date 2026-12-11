package com.darkbrotherz.rcrobocontrolpro.core.protocol

/**
 * Single source of truth for all outgoing ASCII wire protocol packets sent to Arduino/ESP targets.
 */
object HardwareProtocol {

    const val MAX_LEDS_PER_PROJECT = 60
    const val MAX_SERVOS_PER_AXIS = 15
    const val LED_CHUNK_SIZE = 5

    fun truckMasterPacket(
        drive: String,
        speed: Int,
        steering: String,
        headlightOn: Boolean,
        parkingOn: Boolean,
        hornOn: Boolean,
        trailerUpOn: Boolean,
        trailerDownOn: Boolean,
        diffLockOn: Boolean
    ): String {
        val clampedSpeed = speed.coerceIn(0, 255)
        val h = if (headlightOn) "1" else "0"
        val p = if (parkingOn) "1" else "0"
        val horn = if (hornOn) "1" else "0"
        val up = if (trailerUpOn) "1" else "0"
        val down = if (trailerDownOn) "1" else "0"
        val diff = if (diffLockOn) "1" else "0"
        return "CMD,$drive,$clampedSpeed,$steering,$h,$p,$horn,$up,$down,$diff\n"
    }

    fun carSpeedPacket(speed: Int): String = "CMD,SPEED,${speed.coerceIn(0, 255)}\n"

    fun carDrivePacket(direction: String, speed: Int): String =
        "CMD,DRIVE,$direction,${speed.coerceIn(0, 255)}\n"

    fun carDriveStopPacket(): String = "CMD,DRIVE,STOP\n"

    fun carSteerPacket(direction: String, speed: Int): String =
        "CMD,STEER,$direction,${speed.coerceIn(0, 255)}\n"

    fun carSteerCenterPacket(): String = "CMD,STEER,CENTER\n"

    fun carStatePacket(subsystem: String, state: String): String = "CMD,$subsystem,$state\n"

    fun signalPacket(side: String, on: Boolean): String =
        "CMD,SIGNAL,${side}_${if (on) "ON" else "OFF"}\n"

    fun servoAnglePacket(shortId: String, angle: Int): String =
        "$shortId,${angle.coerceIn(0, 180)}\n"

    fun ledSwitchPacket(shortId: String, isOn: Boolean): String =
        "$shortId,${if (isOn) "ON" else "OFF"}\n"

    fun rgbChunkPacket(
        red: Int,
        green: Int,
        blue: Int,
        brightness: Int,
        ledIds: List<String>
    ): String {
        val r = red.coerceIn(0, 255)
        val g = green.coerceIn(0, 255)
        val b = blue.coerceIn(0, 255)
        val br = brightness.coerceIn(0, 255)
        return "CHUNK,$r,$g,$b,$br,${ledIds.joinToString(",")}\n"
    }
}
