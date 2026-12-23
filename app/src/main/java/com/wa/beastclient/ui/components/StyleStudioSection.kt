package com.wa.beastclient.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.ChatBubble
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.wa.beastclient.R
import androidx.compose.ui.res.stringResource
import com.wa.beastclient.ui.icons.Icon
import com.wa.beastclient.ui.icons.LocalWuppIconPack
import com.wa.beastclient.ui.icons.WuppIconPack
import com.wa.beastclient.ui.theme.LocalWaColors
import com.wa.beastclient.ui.theme.WuppGlassTokens
import com.wa.beastclient.ui.theme.WuppSilverTokens
import com.wa.beastclient.ui.theme.WuppThemeMode
import com.wa.beastclient.ui.theme.silverChromeRimBrush
import com.wa.beastclient.ui.theme.LocalWuppBubbleRadiusDp
import com.wa.beastclient.ui.theme.WuppBubbleStyle
import com.wa.beastclient.ui.theme.WuppRadius
import com.wa.beastclient.ui.theme.WuppTextSize
import com.wa.beastclient.ui.theme.WuppTickStyle
import com.wa.beastclient.ui.theme.WuppThemeMode
import com.wa.beastclient.ui.theme.look

private val PreviewIcons = listOf(
    Icons.Rounded.ChatBubble,
    Icons.Rounded.Call,
    Icons.Rounded.Search,
    Icons.Rounded.Notifications,
    Icons.Rounded.Lock,
    Icons.Rounded.Settings
)

/** Pickers for icon pack, receipt ticks and bubble shape, each card drawn in its own style. */
@Composable
fun StyleStudioSection(
    iconPack: WuppIconPack,
    onSelectIconPack: (WuppIconPack) -> Unit,
    tickStyle: WuppTickStyle,
    onSelectTickStyle: (WuppTickStyle) -> Unit,
    bubbleStyle: WuppBubbleStyle,
    onSelectBubbleStyle: (WuppBubbleStyle) -> Unit,
    themeMode: WuppThemeMode = WuppThemeMode.AMOLED,
    modifier: Modifier = Modifier
) {
    val themeLook = themeMode.look()
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        StudioLabel(stringResource(R.string.style_studio_icons))
        StudioRow {
            WuppIconPack.entries.forEach { pack ->
                StudioCard(selected = pack == iconPack, onClick = { onSelectIconPack(pack) }) {
                    val shown = if (pack == WuppIconPack.AUTO) themeLook.iconPack else pack
                    CompositionLocalProvider(LocalWuppIconPack provides shown) {
                        IconPackPreview()
                    }
                    Spacer(Modifier.height(8.dp))
                    StudioCardTitle(pack.label, pack == iconPack)
                    StudioCardCaption(if (pack == WuppIconPack.AUTO) "${pack.tagline} (${themeLook.iconPack.label})" else pack.tagline)
                }
            }
        }

        StudioLabel(stringResource(R.string.style_studio_ticks))
        StudioRow {
            WuppTickStyle.entries.forEach { style ->
                StudioCard(selected = style == tickStyle, compact = true, onClick = { onSelectTickStyle(style) }) {
                    TickPreview(if (style == WuppTickStyle.AUTO) themeLook.tickStyle else style)
                    Spacer(Modifier.height(6.dp))
                    StudioCardTitle(style.label, style == tickStyle)
                }
            }
        }

        StudioLabel(stringResource(R.string.style_studio_bubbles))
        StudioRow {
            WuppBubbleStyle.entries.forEach { style ->
                StudioCard(selected = style == bubbleStyle, compact = true, onClick = { onSelectBubbleStyle(style) }) {
                    BubblePreview(if (style == WuppBubbleStyle.AUTO) themeLook.bubbleStyle else style)
                    Spacer(Modifier.height(6.dp))
                    StudioCardTitle(style.label, style == bubbleStyle)
                }
            }
        }
    }
}

@Composable
private fun StudioLabel(text: String) {
    Text(
        text = text,
        color = LocalWaColors.current.textSecondary,
        fontSize = WuppTextSize.Label,
        fontWeight = FontWeight.Medium
    )
}

@Composable
private fun StudioRow(content: @Composable () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) { content() }
}

@Composable
private fun StudioCard(
    selected: Boolean,
    onClick: () -> Unit,
    compact: Boolean = false,
    content: @Composable () -> Unit
) {
    val colors = LocalWaColors.current
    val isClassic = com.wa.beastclient.ui.theme.LocalWuppClassicUi.current
    val shape = remember { RoundedCornerShape(WuppRadius.Medium) }
    val isSilver = colors.themeMode == WuppThemeMode.SILVER_CHROME
    val cardBg = when {
        selected -> colors.pillActiveBg.copy(alpha = 0.6f)
        isClassic -> colors.appSurface.copy(alpha = 0.55f)
        isSilver -> WuppSilverTokens.SmokedGlassTint.copy(alpha = 0.68f)
        colors.themeMode == WuppThemeMode.PLATINUM_CHROME -> WuppSilverTokens.PlatinumSurface.copy(alpha = 0.82f)
        colors.isDark -> WuppGlassTokens.CardTintDark.copy(alpha = 0.62f)
        else -> WuppGlassTokens.CardTintLight.copy(alpha = 0.78f)
    }
    val cardBorder = when {
        selected -> colors.accentGreen
        isClassic -> colors.divider
        isSilver -> androidx.compose.ui.graphics.Color.White.copy(alpha = WuppGlassTokens.HighlightBorderDarkAlpha)
        else -> colors.divider
    }
    val rim = remember(isSilver, isClassic) {
        if (isSilver && !isClassic) silverChromeRimBrush() else null
    }
    Column(
        modifier = Modifier
            .widthIn(min = if (compact) 84.dp else 118.dp)
            .clip(shape)
            .background(cardBg)
            .then(if (rim != null) Modifier.border(0.65.dp, rim, shape) else Modifier)
            .border(if (selected) 1.5.dp else 0.7.dp, cardBorder, shape)
            .semantics {
                role = Role.RadioButton
                this.selected = selected
            }
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.Start
    ) { content() }
}

@Composable
private fun StudioCardTitle(text: String, selected: Boolean) {
    val colors = LocalWaColors.current
    Text(
        text = text,
        color = if (selected) colors.accentGreen else colors.textPrimary,
        fontSize = WuppTextSize.BodySmall,
        fontWeight = FontWeight.Medium,
        maxLines = 1
    )
}

@Composable
private fun StudioCardCaption(text: String) {
    Text(
        text = text,
        color = LocalWaColors.current.textSecondary,
        fontSize = WuppTextSize.Caption,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.width(118.dp)
    )
}

@Composable
private fun IconPackPreview() {
    val colors = LocalWaColors.current
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        PreviewIcons.chunked(3).forEach { rowIcons ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                rowIcons.forEach { icon ->
                    Icon(icon, contentDescription = null, tint = colors.textPrimary, modifier = Modifier.size(22.dp))
                }
            }
        }
    }
}

@Composable
private fun TickPreview(style: WuppTickStyle) {
    val colors = LocalWaColors.current
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        if (style == WuppTickStyle.CLASSIC || style == WuppTickStyle.AUTO) {
            CompositionLocalProvider(com.wa.beastclient.ui.theme.LocalWuppTickStyle provides style) {
                DeliveryTickIcon(status = "DELIVERED", mutedColor = colors.textSecondary)
                DeliveryTickIcon(status = "READ", mutedColor = colors.textSecondary)
            }
        } else {
            ReceiptGlyph(ReceiptLevel.SENT, style, colors.textSecondary, "SENT")
            ReceiptGlyph(ReceiptLevel.READ, style, colors.blueTick, "READ")
        }
    }
}

@Composable
private fun BubblePreview(style: WuppBubbleStyle) {
    val colors = LocalWaColors.current
    val radius = LocalWuppBubbleRadiusDp.current
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        listOf(false to true, true to false, true to true).forEach { (fromMe, last) ->
            val shape = styledBubbleShape(
                style = style,
                isFromMe = fromMe,
                showTail = last,
                isFirstInCluster = !fromMe || !last,
                isLastInCluster = last,
                cornerRadiusDp = (radius * 0.7f).toInt()
            )
            val outline = style == WuppBubbleStyle.OUTLINE
            Box(
                modifier = Modifier
                    .padding(start = if (fromMe) 18.dp else 0.dp)
                    .size(width = 46.dp, height = 14.dp)
                    .clip(shape)
                    .background(
                        when {
                            outline -> colors.chatCanvas
                            fromMe -> colors.outgoingBubble
                            else -> colors.incomingBubble
                        }
                    )
                    .then(
                        if (outline) {
                            Modifier.border(
                                1.dp,
                                if (fromMe) colors.accentGreen.copy(alpha = 0.75f) else colors.textSecondary.copy(alpha = 0.38f),
                                shape
                            )
                        } else {
                            Modifier
                        }
                    )
            )
        }
    }
}
