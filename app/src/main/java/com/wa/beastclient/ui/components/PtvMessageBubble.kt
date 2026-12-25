package com.wa.beastclient.ui.components

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.wa.beastclient.R
import com.wa.beastclient.core.i18n.appString
import com.wa.beastclient.core.service.OutboxStatus
import com.wa.beastclient.data.db.ChatMessage
import com.wa.beastclient.ui.theme.LocalWaColors
import com.wa.beastclient.ui.theme.WuppTextSize
import java.io.File

/** A round video note: circular inline player (or download placeholder) plus its time row. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun PtvMessageBubble(
    msg: ChatMessage,
    isSelectionMode: Boolean,
    isDownloadingMedia: Boolean,
    mediaDownloadError: String?,
    effectiveOutgoing: Boolean,
    showSeconds: Boolean,
    use24Hour: Boolean,
    onToggleSelect: () -> Unit,
    onRequestDownload: () -> Unit,
    onLongPress: () -> Unit,
    onCancelUpload: () -> Unit,
    onRetryUpload: () -> Unit
) {
    val colors = LocalWaColors.current
    val localFile = remember(msg.localMediaPath) {
        msg.localMediaPath?.takeIf { it.isNotBlank() }?.let { p ->
            File(p).takeIf { it.exists() && it.length() > 0L }
        }
    }
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(contentAlignment = Alignment.Center) {
            if (localFile != null) {
                PtvVideoNote(
                    file = localFile,
                    durationSec = msg.durationSec,
                    modifier = Modifier.size(196.dp),
                    onLongClick = onLongPress
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(196.dp)
                        .clip(CircleShape)
                        .background(colors.quotedBg)
                        .combinedClickable(
                            onClick = {
                                if (isSelectionMode) onToggleSelect() else onRequestDownload()
                            },
                            onLongClick = onLongPress
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (isDownloadingMedia) {
                            CircularProgressIndicator(
                                color = colors.accentGreen,
                                modifier = Modifier.size(28.dp),
                                strokeWidth = 2.5.dp
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.Download,
                                contentDescription = appString(R.string.ptv_tap_to_download),
                                tint = colors.textPrimary,
                                modifier = Modifier.size(28.dp)
                            )
                        }
                        Text(
                            text = if (mediaDownloadError != null) {
                                mediaDownloadError
                            } else {
                                appString(R.string.ptv_tap_to_download)
                            },
                            color = colors.textSecondary,
                            fontSize = WuppTextSize.BodySmall,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
            if (isSelectionMode) {
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.25f))
                        .clickable(onClick = onToggleSelect)
                )
            }
            if (effectiveOutgoing && !isSelectionMode &&
                (msg.deliveryStatus == OutboxStatus.PENDING || msg.deliveryStatus == OutboxStatus.FAILED)
            ) {
                UploadStateOverlay(
                    messageId = msg.id,
                    notSent = msg.deliveryStatus == OutboxStatus.FAILED,
                    onCancel = onCancelUpload,
                    onRetry = onRetryUpload,
                    modifier = Modifier.align(Alignment.Center)
                )
            }
        }
        Row(
            modifier = Modifier.padding(top = 4.dp, start = 4.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            MessageMetaCluster(
                timeText = formatMessageClock(msg.timestamp, includeSeconds = showSeconds, use24Hour = use24Hour),
                isEdited = msg.isEdited,
                isEphemeral = msg.isEphemeral,
                isDeleted = msg.isDeletedBySender,
                deletedAtMs = msg.deletedAt,
                isFromMe = msg.isFromMe,
                deliveryStatus = msg.deliveryStatus,
                isPinned = msg.isPinned
            )
        }
    }
}
