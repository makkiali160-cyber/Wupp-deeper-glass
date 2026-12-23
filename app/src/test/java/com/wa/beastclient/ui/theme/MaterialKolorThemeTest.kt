package com.wa.beastclient.ui.theme

import androidx.compose.ui.graphics.Color
import com.materialkolor.PaletteStyle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MaterialKolorThemeTest {

    @Test
    fun resolvePaletteStyleMatchesThemeCharacter() {
        assertEquals(PaletteStyle.Vibrant, resolvePaletteStyleForTheme(WuppThemeMode.SYNTHWAVE))
        assertEquals(PaletteStyle.Vibrant, resolvePaletteStyleForTheme(WuppThemeMode.EMBER))
        assertEquals(PaletteStyle.Neutral, resolvePaletteStyleForTheme(WuppThemeMode.PAPER_INK))
        assertEquals(PaletteStyle.Neutral, resolvePaletteStyleForTheme(WuppThemeMode.NOIR_GOLD))
        assertEquals(PaletteStyle.Expressive, resolvePaletteStyleForTheme(WuppThemeMode.AMOLED))
        assertEquals(PaletteStyle.Expressive, resolvePaletteStyleForTheme(WuppThemeMode.LIGHT))
        assertEquals(PaletteStyle.Neutral, resolvePaletteStyleForTheme(WuppThemeMode.SILVER_CHROME))
        assertEquals(PaletteStyle.Neutral, resolvePaletteStyleForTheme(WuppThemeMode.PLATINUM_CHROME))
    }

    @Test
    fun silverChromeAndPlatinumChromePalettesKeepTheirMeasuredValues() {
        val dark = colorsForTheme(WuppThemeMode.SILVER_CHROME)
        assertTrue(dark.isDark)
        assertEquals("#0B0D11", "#%06X".format(dark.appSurface.value.shr(32).toLong() and 0xFFFFFF))
        assertEquals("#101318", "#%06X".format(dark.elevatedBar.value.shr(32).toLong() and 0xFFFFFF))
        assertEquals("#D8DEE9", "#%06X".format(dark.accentGreen.value.shr(32).toLong() and 0xFFFFFF))
        assertEquals("#F2F5F9", "#%06X".format(dark.brightGreen.value.shr(32).toLong() and 0xFFFFFF))
        // Brushed silver is bright, so icons on FAB/badges/pills must use dark ink.
        assertEquals(WuppFixedColors.OnAccent, dark.brightGreen.contrastingContentColor())

        val light = colorsForTheme(WuppThemeMode.PLATINUM_CHROME)
        assertTrue(!light.isDark)
        assertEquals("#EEF1F6", "#%06X".format(light.appSurface.value.shr(32).toLong() and 0xFFFFFF))
        assertEquals("#3B4252", "#%06X".format(light.accentGreen.value.shr(32).toLong() and 0xFFFFFF))
        assertEquals("#4C566A", "#%06X".format(light.brightGreen.value.shr(32).toLong() and 0xFFFFFF))
    }

    @Test
    fun buildWuppMaterialColorSchemeGeneratesHarmonizedTonalRolesForLightDarkAndAmoled() {
        val lightScheme = buildWuppMaterialColorScheme(
            waColors = WaLightColors,
            themeMode = WuppThemeMode.LIGHT,
            pureBlackOled = false,
            dynamicScheme = null
        )
        assertEquals(WaLightColors.accentGreen, lightScheme.primary)
        assertEquals(WaLightColors.appSurface, lightScheme.background)
        assertNotEquals(Color.Unspecified, lightScheme.tertiaryContainer)
        assertNotEquals(Color.Unspecified, lightScheme.inversePrimary)

        val amoledScheme = buildWuppMaterialColorScheme(
            waColors = WaAmoledColors,
            themeMode = WuppThemeMode.AMOLED,
            pureBlackOled = true,
            dynamicScheme = null
        )
        assertEquals(WaAmoledColors.accentGreen, amoledScheme.primary)
        assertEquals(Color.Black, amoledScheme.surfaceContainerLowest)
    }

    @Test
    fun dynamicColorSchemeAlignsHomeAndThemeAccents() {
        val dynamicPrimary = Color(0xFF7B9DFF)
        val mockScheme = androidx.compose.material3.darkColorScheme(
            primary = dynamicPrimary,
            onPrimary = Color(0xFF002060),
            primaryContainer = Color(0xFF1F3878),
            onPrimaryContainer = Color(0xFFD9E2FF)
        )
        val dynamicWa = applyDynamicColorSchemeToWaColors(WaAmoledColors, mockScheme)
        assertEquals(dynamicPrimary, dynamicWa.accentGreen)
        assertEquals(dynamicPrimary, dynamicWa.brightGreen)
        assertEquals(
            dynamicPrimary,
            resolveEffectiveHomeAccent(
                colors = dynamicWa,
                dynamicColors = true,
                accentStyle = com.wa.beastclient.domain.appearance.HomeAccentStyle.EMERALD
            )
        )
        assertEquals(
            dynamicPrimary,
            resolveEffectiveHomeAccent(
                colors = dynamicWa,
                dynamicColors = true,
                accentStyle = com.wa.beastclient.domain.appearance.HomeAccentStyle.OCEAN
            )
        )
        assertEquals(
            com.wa.beastclient.domain.appearance.HomeAccentStyle.OCEAN.resolve(isDark = true),
            resolveEffectiveHomeAccent(
                colors = WaAmoledColors,
                dynamicColors = false,
                accentStyle = com.wa.beastclient.domain.appearance.HomeAccentStyle.OCEAN
            )
        )
    }
}
