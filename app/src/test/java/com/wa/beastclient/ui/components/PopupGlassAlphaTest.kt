package com.wa.beastclient.ui.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PopupGlassAlphaTest {

    @Test
    fun withoutLiveBlurPopupsAreNearlySolid() {
        for (dark in listOf(true, false)) {
            for (dense in listOf(true, false)) {
                val alpha = resolvePopupGlassAlpha(isDark = dark, liveBlur = false, dense = dense)
                assertTrue("dark=$dark dense=$dense alpha=$alpha", alpha >= 0.95f)
            }
        }
    }

    @Test
    fun withLiveBlurPopupsStaySeeThroughButReadable() {
        assertEquals(0.64f, resolvePopupGlassAlpha(isDark = true, liveBlur = true), 0.001f)
        assertEquals(0.74f, resolvePopupGlassAlpha(isDark = false, liveBlur = true), 0.001f)
        assertEquals(0.72f, resolvePopupGlassAlpha(isDark = true, liveBlur = true, dense = true), 0.001f)
        assertEquals(0.80f, resolvePopupGlassAlpha(isDark = false, liveBlur = true, dense = true), 0.001f)
        for (dark in listOf(true, false)) {
            val normal = resolvePopupGlassAlpha(isDark = dark, liveBlur = true)
            val dense = resolvePopupGlassAlpha(isDark = dark, liveBlur = true, dense = true)
            val solid = resolvePopupGlassAlpha(isDark = dark, liveBlur = false)
            assertTrue("normal=$normal", normal >= 0.5f && normal < solid)
            assertTrue("dense=$dense normal=$normal", dense >= normal && dense < solid)
        }
    }

    @Test
    fun solidValuesMatchConstants() {
        assertEquals(POPUP_SOLID_ALPHA_DARK, resolvePopupGlassAlpha(isDark = true, liveBlur = false), 0f)
        assertEquals(POPUP_SOLID_ALPHA_LIGHT, resolvePopupGlassAlpha(isDark = false, liveBlur = false), 0f)
    }

    @Test
    fun scrimDimsMoreInDarkMode() {
        val dark = resolvePopupScrimAlpha(isDark = true)
        val light = resolvePopupScrimAlpha(isDark = false)
        assertTrue(dark > light)
        assertTrue(light >= 0.1f && dark <= 0.4f)
    }
}
