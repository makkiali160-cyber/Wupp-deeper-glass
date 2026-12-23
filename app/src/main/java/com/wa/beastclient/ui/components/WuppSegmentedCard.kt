package com.wa.beastclient.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.unit.dp
import com.wa.beastclient.ui.theme.LocalWaColors
import com.wa.beastclient.ui.theme.LocalWuppClassicUi
import com.wa.beastclient.ui.theme.WuppGlassTokens
import com.wa.beastclient.ui.theme.WuppSilverTokens
import com.wa.beastclient.ui.theme.WuppThemeMode
import com.wa.beastclient.ui.theme.silverChromeRimBrush

/** Where one row sits inside a rounded grouped card. */
enum class WuppCardSegment {
    SINGLE,
    TOP,
    MIDDLE,
    BOTTOM
}

/** Segment for [index] in a group of [count] rows. */
fun wuppSegmentPosition(index: Int, count: Int): WuppCardSegment = when {
    count <= 1 -> WuppCardSegment.SINGLE
    index <= 0 -> WuppCardSegment.TOP
    index >= count - 1 -> WuppCardSegment.BOTTOM
    else -> WuppCardSegment.MIDDLE
}

private val WuppCardOuterPadding = 16.dp
private val WuppCardDividerStart = 72.dp
private val WuppCardDividerEnd = 16.dp
private val WuppCardBorderWidth = 0.65.dp
private val WuppCardDividerHeight = 0.5.dp

private fun wuppCardShape(segment: WuppCardSegment): RoundedCornerShape = when (segment) {
    WuppCardSegment.SINGLE -> RoundedCornerShape(SettingsGroupRadius)
    WuppCardSegment.TOP -> RoundedCornerShape(
        topStart = SettingsGroupRadius,
        topEnd = SettingsGroupRadius
    )
    WuppCardSegment.BOTTOM -> RoundedCornerShape(
        bottomStart = SettingsGroupRadius,
        bottomEnd = SettingsGroupRadius
    )
    WuppCardSegment.MIDDLE -> RoundedCornerShape(0.dp)
}

/**
 * One row of a grouped translucent glass card, matching the Settings group cards without live
 * backdrop blur. Outer edges get the group corner radius and a hairline rim; rows between rows
 * get a subtle inset divider. In Classic Flat mode rows stay flat and full width.
 */
@Composable
fun WuppSegmentedCard(
    position: WuppCardSegment,
    modifier: Modifier = Modifier,
    showDivider: Boolean = position == WuppCardSegment.TOP || position == WuppCardSegment.MIDDLE,
    content: @Composable BoxScope.() -> Unit
) {
    val colors = LocalWaColors.current
    val classic = LocalWuppClassicUi.current
    val dividerColor = if (colors.isDark) {
        Color.White.copy(alpha = WuppGlassTokens.DividerOnDarkLightAlpha)
    } else {
        colors.divider
    }

    if (classic) {
        Box(modifier = modifier.fillMaxWidth()) {
            content()
            if (showDivider) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .padding(start = WuppCardDividerStart, end = WuppCardDividerEnd)
                        .height(WuppCardDividerHeight)
                        .background(dividerColor)
                )
            }
        }
        return
    }

    val shape = wuppCardShape(position)
    val surfaceTint = when (colors.themeMode) {
        WuppThemeMode.SILVER_CHROME -> WuppSilverTokens.SmokedGlassTint
        WuppThemeMode.PLATINUM_CHROME -> WuppSilverTokens.PlatinumSurface
        else -> if (colors.isDark) WuppGlassTokens.CardTintDark else WuppGlassTokens.CardTintLight
    }
    val surfaceAlpha = resolveGlassCardSurfaceAlpha(isDark = colors.isDark, liveBlur = false)
    val silverRim = colors.themeMode == WuppThemeMode.SILVER_CHROME
    val rimBrush = remember(colors.isDark, silverRim) {
        when {
            silverRim -> silverChromeRimBrush()
            colors.isDark -> Brush.verticalGradient(
                listOf(
                    Color.White.copy(alpha = WuppGlassTokens.CardRimTopAlpha),
                    Color.White.copy(alpha = WuppGlassTokens.CardRimMidAlpha),
                    Color.White.copy(alpha = WuppGlassTokens.CardRimBottomAlpha)
                )
            )
            else -> Brush.verticalGradient(
                listOf(
                    Color.White.copy(alpha = WuppGlassTokens.CardRimLightTopAlpha),
                    Color.White.copy(alpha = WuppGlassTokens.CardRimLightMidAlpha),
                    Color.Black.copy(alpha = WuppGlassTokens.CardRimLightBottomAlpha)
                )
            )
        }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = WuppCardOuterPadding)
            .drawWithCache {
                val outline = shape.createOutline(size, layoutDirection, this)
                val outlinePath = Path().apply {
                    when (outline) {
                        is Outline.Rounded -> addRoundRect(outline.roundRect)
                        is Outline.Rectangle -> addRect(outline.rect)
                        is Outline.Generic -> addPath(outline.path)
                        else -> addRect(Rect(0f, 0f, size.width, size.height))
                    }
                }
                val borderPx = WuppCardBorderWidth.toPx()
                val cornerPx = SettingsGroupRadius.toPx()
                val edgePx = cornerPx + borderPx
                onDrawBehind {
                    clipPath(outlinePath) {
                        drawRect(surfaceTint.copy(alpha = surfaceAlpha))
                        if (colors.isDark) {
                            drawRect(
                                brush = Brush.verticalGradient(
                                    0.0f to Color.White.copy(alpha = WuppGlassTokens.CardSheenTopAlpha),
                                    0.35f to Color.Transparent
                                )
                            )
                        }
                    }
                    val stroke = Stroke(width = borderPx)
                    if (position == WuppCardSegment.SINGLE) {
                        drawPath(outlinePath, brush = rimBrush, style = stroke)
                    } else {
                        // Side strips keep the left/right edges plus the rounded corner arcs of
                        // the outer end, without leaving square top/bottom border stubs.
                        val sideTop = if (position == WuppCardSegment.TOP) 0f else borderPx
                        val sideBottom = if (position == WuppCardSegment.BOTTOM) size.height else size.height - borderPx
                        clipRect(left = 0f, top = sideTop, right = edgePx, bottom = sideBottom) {
                            drawPath(outlinePath, brush = rimBrush, style = stroke)
                        }
                        clipRect(left = size.width - edgePx, top = sideTop, right = size.width, bottom = sideBottom) {
                            drawPath(outlinePath, brush = rimBrush, style = stroke)
                        }
                        if (position == WuppCardSegment.TOP) {
                            clipRect(left = 0f, top = 0f, right = size.width, bottom = edgePx) {
                                drawPath(outlinePath, brush = rimBrush, style = stroke)
                            }
                        }
                        if (position == WuppCardSegment.BOTTOM) {
                            clipRect(left = 0f, top = size.height - edgePx, right = size.width, bottom = size.height) {
                                drawPath(outlinePath, brush = rimBrush, style = stroke)
                            }
                        }
                    }
                }
            }
            .clip(shape)
    ) {
        content()
        if (showDivider) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(start = WuppCardDividerStart, end = WuppCardDividerEnd)
                    .height(WuppCardDividerHeight)
                    .background(dividerColor)
            )
        }
    }
}
