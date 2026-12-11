package com.darkbrotherz.rcrobocontrolpro

import com.darkbrotherz.rcrobocontrolpro.core.protocol.HardwareProtocol
import org.junit.Assert.assertEquals
import org.junit.Test

class HardwareProtocolTest {

    @Test
    fun truckMasterPacket_formatsAllFlagsAndClampsSpeed() {
        val packet = HardwareProtocol.truckMasterPacket(
            drive = "F",
            speed = 300,
            steering = "L",
            headlightOn = true,
            parkingOn = false,
            hornOn = true,
            trailerUpOn = false,
            trailerDownOn = true,
            diffLockOn = true
        )
        assertEquals("CMD,F,255,L,1,0,1,0,1,1\n", packet)
    }

    @Test
    fun carPackets_formatDriveSteerAndSignals() {
        assertEquals("CMD,SPEED,128\n", HardwareProtocol.carSpeedPacket(128))
        assertEquals("CMD,DRIVE,FORWARD,200\n", HardwareProtocol.carDrivePacket("FORWARD", 200))
        assertEquals("CMD,DRIVE,STOP\n", HardwareProtocol.carDriveStopPacket())
        assertEquals("CMD,STEER,RIGHT,180\n", HardwareProtocol.carSteerPacket("RIGHT", 180))
        assertEquals("CMD,STEER,CENTER\n", HardwareProtocol.carSteerCenterPacket())
        assertEquals("CMD,SIGNAL,LEFT_ON\n", HardwareProtocol.signalPacket("LEFT", true))
        assertEquals("CMD,SIGNAL,RIGHT_OFF\n", HardwareProtocol.signalPacket("RIGHT", false))
    }

    @Test
    fun modularHardwarePackets_clampServoAndFormatLedAndRgbChunks() {
        assertEquals("VV1,180\n", HardwareProtocol.servoAnglePacket("VV1", 210))
        assertEquals("HV2,0\n", HardwareProtocol.servoAnglePacket("HV2", -10))
        assertEquals("L3,ON\n", HardwareProtocol.ledSwitchPacket("L3", true))
        assertEquals("L3,OFF\n", HardwareProtocol.ledSwitchPacket("L3", false))
        assertEquals(
            "CHUNK,255,128,0,200,LED1,LED2,LED3\n",
            HardwareProtocol.rgbChunkPacket(255, 128, 0, 200, listOf("LED1", "LED2", "LED3"))
        )
    }
}
