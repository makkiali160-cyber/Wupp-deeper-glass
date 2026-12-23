package com.wa.beastclient.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Wupp's text size scale. Use these instead of picking sizes by hand so screens
 * share the same steps and headings stand apart from body text.
 */
object WuppTextSize {
    /** Badges, tiny counters. */
    val Micro = 10.sp
    /** Timestamps, helper text under rows. */
    val Caption = 11.sp
    /** Section labels, chips, secondary row text. */
    val Label = 12.sp
    /** Subtitles and dense list text. */
    val BodySmall = 13.sp
    /** Default body and row titles. */
    val Body = 14.sp
    /** Emphasised body, message text. */
    val BodyLarge = 15.sp
    /** Card and sheet titles. */
    val Title = 16.sp
    /** Top bar and dialog titles. */
    val TitleLarge = 18.sp
    /** Screen headers. */
    val Headline = 20.sp
    /** Big headers, onboarding. */
    val HeadlineLarge = 24.sp
    /** Hero numbers and names. */
    val Display = 28.sp
    /** Largest hero text. */
    val DisplayLarge = 32.sp
}

/**
 * Wupp's corner radius scale. Small parts get small radii and big surfaces get
 * big ones, instead of every container sharing one rounded rectangle.
 */
object WuppRadius {
    /** Tiny tags and progress tracks. */
    val XSmall = 4.dp
    /** Thumbnails, small chips. */
    val Small = 8.dp
    /** Buttons, inputs, list tiles. */
    val Medium = 12.dp
    /** Cards and grouped settings. */
    val Large = 16.dp
    /** Floating panels and pills. */
    val XLarge = 20.dp
    /** Large cards and media previews. */
    val XXLarge = 24.dp
    /** Bottom sheets and dialogs. */
    val Sheet = 28.dp
}

/**
 * Colors that stay the same in every theme. They are for screens that are always
 * dark (photo and video viewer, status viewer, camera, calls) and for meanings that
 * never change with the theme, like the end-call red. Screens that follow the theme
 * use [LocalWaColors] instead.
 */
object WuppFixedColors {
    /** Green on always-dark screens: send, progress, selected. WhatsApp's dark-mode green. */
    val Accent = Color(0xFF21C063)
    /** Dark ink on top of [Accent] and other bright buttons. */
    val OnAccent = Color(0xFF0C1317)
    /** Background of always-dark screens. */
    val Surface = Color(0xFF0C1317)
    /** Buttons, chips and input fields on top of photos and videos. */
    val Control = Color(0xFF212A30)
    /** End call, recording, offline and not-sent. */
    val Danger = Color(0xFFE53935)
    /** The disc behind a music file's headphones in a chat, like WhatsApp's orange. */
    val MusicFile = Color(0xFFF5A623)

    // The photo and video preview before sending, measured from WhatsApp's own screen.
    /** Round buttons along the top, and the Filters pill. */
    val PreviewButton = Color(0xFF090E11)
    /** The HD button while HD is off: a darker disc. */
    val PreviewButtonOff = Color(0xFF030507)
    /** The "Add a caption…" bar. */
    val PreviewCaption = Color(0xFF12181C)
    /** The full-width bar behind the chat name and Send. */
    val PreviewBar = Color(0xFF0A1014)
    /** The chat-name chip on that bar. */
    val PreviewChip = Color(0xFF20272B)
    /** Text on that chip. */
    val PreviewChipText = Color(0xFFEAEDEE)
}

/**
 * Glass, smoked-card, rim and sheen values shared by the Compose chrome. Screens and chrome draw
 * these tokens instead of typing color numbers or alpha values by hand, so the glass look stays
 * in one place and [DesignTokenScanTest][com.wa.beastclient.ui.theme.DesignTokenScanTest] stays clean.
 */
object WuppGlassTokens {
    // Liquid glass container tints.
    val ContainerTintDark = Color(0xFF101215)
    val ContainerTintLight = Color(0xFFF7F9FC)
    // Smoked card tints (settings cards, theme previews, style cards).
    val CardTintDark = Color(0xFF12151A)
    val CardTintLight = Color(0xFFF6F8FB)
    // Floating bottom navigation pill and badge rings.
    val NavPillTintDark = Color(0xFF0E1014)
    val NavPillTintLight = Color(0xFFF6F9F7)
    // Idle icon tint on light glass navigation.
    val NavIdleTintLight = Color(0xFF202B32)
    // Classic (flat) card fills that sit next to glass cards.
    val ClassicCardDark = Color(0xFF1F2227)
    val ClassicCardLight = Color(0xFFE9E9EE)
    // Ink on top of bright green toggles in the settings dialogs.
    val OnBrightToggle = Color(0xFF072B17)
    // Home appearance preview fills.
    val PreviewElevatedDark = Color(0xFF14181F)
    val PreviewElevatedLight = Color(0xFFF6F7FA)
    val PreviewNestedDark = Color(0xFF1C222B)
    // Light circular button fill used in classic mode.
    val ClassicCircleLight = Color(0xFFEBEBF0)
    // Home surface tone fills.
    val HomeElevatedDark = Color(0xFF101318)
    val HomeElevatedLight = Color(0xFFF6F7FA)
    // Elevated chat-row card fill.
    val RowCardDark = Color(0xFF191E26)
    // Status ring and story error colors on Home.
    val StatusMineBg = Color(0xFF1A3438)
    val StatusRing = Color(0xFF4A2531)
    val StatusRingTint = Color(0xFFF48FB1)
    val StoryError = Color(0xFFFF6B6B)
    val StoryErrorBg = Color(0xB344181A)
    // Synthwave theme-preview wash.
    val SynthwaveWashA = Color(0x3D6D28D9)
    val SynthwaveWashB = Color(0x2800E5B8)

    // Specular rim and sheen alphas for dark glass.
    const val SheenTopAlpha = 0.07f
    const val CardSheenTopAlpha = 0.065f
    const val NavSheenTopAlpha = 0.06f
    const val CardRimTopAlpha = 0.20f
    const val CardRimMidAlpha = 0.08f
    const val CardRimBottomAlpha = 0.04f
    const val CardRimLightTopAlpha = 0.85f
    const val CardRimLightMidAlpha = 0.45f
    const val CardRimLightBottomAlpha = 0.06f
    const val DividerOnDarkLightAlpha = 0.08f
    const val HighlightBorderDarkAlpha = 0.14f
    const val HighlightBorderLightAlpha = 0.48f
    const val AccentRimAlpha = 0.28f

    // Clear optical "liquid droplet" floating chrome (nav capsule, pills, search bar, popups).
    const val LiquidChromeSaturation = 1.45f
    const val LiquidChromeBlurDp = 3f
    const val LiquidRefractionHeightDp = 12f
    const val LiquidRefractionAmountDp = 24f
    const val NavRefractionHeightDp = 20f
    const val NavRefractionAmountDp = 38f
    const val LiquidLensMaxHeightFraction = 0.42f
    const val LiquidLensMaxAmountFraction = 0.78f
    const val LiquidSurfaceAlphaDark = 0.16f
    const val LiquidSurfaceAlphaLight = 0.14f
    const val NavPillSurfaceAlphaDark = 0.16f
    const val NavPillSurfaceAlphaLight = 0.12f
    const val PopupSurfaceAlphaDark = 0.14f
    const val PopupSurfaceAlphaLight = 0.12f
    const val PopupDenseSurfaceAlphaDark = 0.16f
    const val PopupDenseSurfaceAlphaLight = 0.14f
    const val GlassHighlightAlphaDark = 0.72f
    const val GlassHighlightAlphaLight = 0.95f
    const val GlassShadowAlphaDark = 0.42f
    const val GlassShadowAlphaLight = 0.18f
    const val GlassInnerShadowAlphaDark = 0.22f
    const val GlassInnerShadowAlphaLight = 0.09f
    const val GlassBottomRimAlphaDark = 0.30f
    const val GlassBottomRimAlphaLight = 0.55f
    const val NavHighlightAlphaDark = 0.74f
    const val NavHighlightAlphaLight = 0.95f
    const val NavShadowAlphaDark = 0.44f
    const val NavShadowAlphaLight = 0.18f
    const val NavInnerShadowAlphaDark = 0.24f
    const val NavInnerShadowAlphaLight = 0.10f
    const val NavBottomRimAlphaDark = 0.34f
    const val NavBottomRimAlphaLight = 0.55f
    const val NavLabelShadowAlphaDark = 0.45f
    const val NavLabelShadowAlphaLight = 0.55f
    const val ActivePillSurfaceAlphaDark = 0.22f
    const val ActivePillSurfaceAlphaLight = 0.24f
    const val ActivePillSheenAlpha = 0.12f
    const val ActivePillHighlightAlpha = 0.55f
    const val ActivePillInnerShadowAlphaDark = 0.20f
    const val ActivePillInnerShadowAlphaLight = 0.08f
}

/** Fallback colors for contact and group avatars on Home. Same in every theme. */
object WuppAvatarTokens {
    val PaletteDark: List<Color> = listOf(
        Color(0xFF4A2E2B), // Warm terracotta brown (e.g. Mom)
        Color(0xFF1E3A5F), // Deep slate blue (e.g. Talha)
        Color(0xFF3E2742), // Plum
        Color(0xFF1B3B36), // Deep teal
        Color(0xFF423824)  // Charcoal olive
    )
    val PaletteLight: List<Color> = listOf(
        Color(0xFFF2998E), // Peach
        Color(0xFF78A9FF), // Sky blue
        Color(0xFFD7AEFB), // Lavender
        Color(0xFF81C995), // Sage
        Color(0xFFFDD663)  // Warm amber
    )
    val GroupBgDark = Color(0xFF092D2F)
    val GroupFgDark = Color(0xFF95DBD4)
    val GroupBgLight = Color(0xFF1F353D)
    val GroupFgLight = Color(0xFF99B2BD)
    val DefaultBgDark = Color(0xFF3B4A54)
    val DefaultFgDark = Color(0xFF8A979F)
    val DefaultBgLight = Color(0xFFDFE5E7)
    val DefaultFgLight = Color(0xFFFFFFFF)
}

/** Silver / Chrome and Platinum Chrome theme values (smoked obsidian glass and frosted platinum). */
object WuppSilverTokens {
    val ObsidianDeep = Color(0xFF0B0D11)
    val ObsidianBase = Color(0xFF101318)
    val SmokedGlassTint = Color(0xFF0E1116)
    val SilverBase = Color(0xFFD8DEE9)
    val SilverHighlight = Color(0xFFF2F5F9)
    val SilverMuted = Color(0xFFA7B0BE)
    val PlatinumSurface = Color(0xFFEEF1F6)
    val SlateChrome = Color(0xFF3B4252)
    val SlateChromeBright = Color(0xFF4C566A)
    // Vertical specular rim gradient for silver/chrome glass (white 0.34 -> 0.14 -> 0.06).
    const val RimTopAlpha = 0.34f
    const val RimMidAlpha = 0.14f
    const val RimBottomAlpha = 0.06f
}
