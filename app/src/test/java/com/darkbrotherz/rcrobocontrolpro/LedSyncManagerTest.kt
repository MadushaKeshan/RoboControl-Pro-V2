package com.darkbrotherz.rcrobocontrolpro

import com.darkbrotherz.rcrobocontrolpro.core.protocol.LedSyncManager
import com.darkbrotherz.rcrobocontrolpro.data.model.LedState
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Collections

class LedSyncManagerTest {

    @Test
    fun updateState_chunksLedsInGroupsOfFiveAndTurnsOffWhenCleared() = runBlocking {
        val sentPackets = Collections.synchronizedList(mutableListOf<String>())
        val manager = LedSyncManager(this) { packet ->
            sentPackets.add(packet)
        }

        val sevenIds = (1..7).map { "LED$it" }
        manager.updateState(LedState(255, 100, 50, 200, sevenIds))
        delay(120)

        assertEquals(2, sentPackets.size)
        assertEquals("CHUNK,255,100,50,200,LED1,LED2,LED3,LED4,LED5\n", sentPackets[0])
        assertEquals("CHUNK,255,100,50,200,LED6,LED7\n", sentPackets[1])

        sentPackets.clear()
        manager.updateState(LedState(0, 0, 0, 0, emptyList()))
        delay(120)

        assertEquals(2, sentPackets.size)
        assertTrue(sentPackets[0].startsWith("CHUNK,0,0,0,0,LED1,LED2,LED3,LED4,LED5"))
        assertTrue(sentPackets[1].startsWith("CHUNK,0,0,0,0,LED6,LED7"))

        manager.stopPeriodicSync()
    }
}
