package com.superretro.ultra

import com.superretro.ultra.netplay.OnlineRoomCode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OnlineRoomCodeTest {
    @Test
    fun generatedCodesAreShareableAndUnambiguous() {
        repeat(100) {
            val code = OnlineRoomCode.generate()
            assertTrue(OnlineRoomCode.isValid(code))
            assertFalse(code.any { it in "IO01" })
        }
    }

    @Test
    fun normalizesUserInput() {
        assertEquals("ABC234", OnlineRoomCode.normalize(" ab-c 234 "))
        assertTrue(OnlineRoomCode.isValid("ABC234"))
        assertFalse(OnlineRoomCode.isValid("ABC23"))
    }
}
