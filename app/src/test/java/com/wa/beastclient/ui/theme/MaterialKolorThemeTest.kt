package com.wa.beastclient.ui.theme

import androidx.compose.ui.graphics.Color
import com.materialkolor.PaletteStyle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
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
