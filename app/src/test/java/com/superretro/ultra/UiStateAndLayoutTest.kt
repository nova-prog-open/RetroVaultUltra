package com.superretro.ultra

import com.superretro.ultra.domain.model.AppPreferences
import com.superretro.ultra.domain.model.ControlGroupId
import com.superretro.ultra.domain.model.ControlOrientation
import com.superretro.ultra.domain.model.RetroThemePreset
import com.superretro.ultra.domain.model.TouchControlLayout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class UiStateAndLayoutTest {

    @Test
    fun `theme lookup resolves classicboy_gold and falls back to it for unknown ids`() {
        assertEquals(RetroThemePreset.CLASSICBOY_GOLD, RetroThemePreset.fromId("classicboy_gold"))
        assertEquals(RetroThemePreset.CLASSICBOY_GOLD, RetroThemePreset.fromId("unknown_theme_id"))
        assertEquals(RetroThemePreset.SNES_USA, RetroThemePreset.fromId("snes_usa"))
    }

    @Test
    fun `touch control default groups cover all ids inside safe bounds and keep start select low`() {
        for (orientation in ControlOrientation.entries) {
            val groups = TouchControlLayout.defaultGroups(orientation)
            assertEquals(ControlGroupId.entries.size, groups.size)
            for (groupId in ControlGroupId.entries) {
                val transform = groups[groupId]!!
                assertTrue("X out of bounds for $orientation/$groupId", transform.offsetXFraction in 0.01f..0.99f)
                assertTrue("Y out of bounds for $orientation/$groupId", transform.offsetYFraction in 0.01f..0.99f)
                assertTrue("Scale out of bounds for $orientation/$groupId", transform.scale in 0.5f..2.0f)
            }
            val meta = groups[ControlGroupId.SYSTEM_META]!!
            assertTrue(
                "Expected SYSTEM_META near bottom in $orientation, got ${meta.offsetYFraction}",
                meta.offsetYFraction >= 0.92f
            )
        }
    }

    @Test
    fun `default app preferences enable classicboy gold theme and haptic feedback`() {
        val defaults = AppPreferences()
        assertEquals("classicboy_gold", defaults.themeId)
        assertTrue(defaults.hapticFeedback)
    }
}
