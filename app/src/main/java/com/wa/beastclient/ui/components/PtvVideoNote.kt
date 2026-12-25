package com.wa.beastclient.ui.components

import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import androidx.annotation.OptIn
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.compose.ContentFrame
import androidx.media3.ui.compose.SURFACE_TYPE_TEXTURE_VIEW
import com.wa.beastclient.data.media.PtvPlayback
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

private const val THUMB_PX = 256

/** Small shared still cache so recycled rows never re-run MediaMetadataRetriever. */
private val ptvThumbCache = object : android.util.LruCache<String, ImageBitmap>(16) {}

/**
 * A round video note. Shows its still thumbnail until tapped, then plays through the single
 * shared [PtvPlayback] player inside a TextureView-backed circle. Only one note plays at a time;
 * another tap switches to it, and leaving the screen or scrolling the row away releases it.
 */
@OptIn(UnstableApi::class)
@Composable
fun PtvVideoNote(
    file: File,
    durationSec: Int,
    modifier: Modifier = Modifier,
    onLongClick: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val path = file.absolutePath
    val playback by PtvPlayback.state.collectAsStateWithLifecycle()
    val activePlayer = playback.player.takeIf { playback.path == path }
    val thumbKey = "$path:${file.length()}"
    var thumb by remember(thumbKey) { mutableStateOf(ptvThumbCache.get(thumbKey)) }
    LaunchedEffect(thumbKey) {
        if (thumb == null) {
            val loaded = withContext(Dispatchers.IO) { loadSquarePtvThumb(file) }
            if (loaded != null) {
                ptvThumbCache.put(thumbKey, loaded)
                thumb = loaded
            }
        }
    }
    // Release the decoder when this row leaves composition (scrolled away) or the app stops.
    DisposableEffect(lifecycleOwner, path) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP && PtvPlayback.state.value.path == path) {
                PtvPlayback.stop()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            if (PtvPlayback.state.value.path == path) PtvPlayback.stop()
        }
    }
    Box(
        modifier = modifier
            .clip(CircleShape)
            .background(Color.Black)
            .border(2.5.dp, Color.White.copy(alpha = 0.85f), CircleShape)
            .combinedClickable(
                onClick = { PtvPlayback.toggle(context, file) },
                onLongClick = onLongClick
            ),
        contentAlignment = Alignment.Center
    ) {
        if (activePlayer != null) {
            ContentFrame(
                activePlayer,
                Modifier.fillMaxSize(),
                SURFACE_TYPE_TEXTURE_VIEW,
                ContentScale.Crop,
                true
            ) {}
        } else {
            val bitmap = thumb
            if (bitmap != null) {
                Image(
                    bitmap = bitmap,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
            Box(
                modifier = Modifier
                    .size(54.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.48f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.PlayArrow,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(34.dp)
                )
            }
        }
        // Show a pause hint only while this note is actually playing.
        if (activePlayer != null && playback.isPlaying) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(12.dp)
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.42f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Pause,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
        if (durationSec > 0) {
            Text(
                text = formatPtvDuration(durationSec),
                color = Color.White,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 12.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.45f))
                    .padding(horizontal = 7.dp, vertical = 2.dp)
            )
        }
    }
}

private fun formatPtvDuration(seconds: Int): String {
    val s = seconds.coerceAtLeast(0)
    return String.format(java.util.Locale.US, "%d:%02d", s / 60, s % 60)
}

/** First frame, centre-cropped square, as a small still for the circle. */
internal fun loadSquarePtvThumb(file: File): ImageBitmap? {
    if (!file.exists() || file.length() <= 0L) return null
    val retriever = MediaMetadataRetriever()
    try {
        retriever.setDataSource(file.absolutePath)
        val frame = retriever.getFrameAtTime(0L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
            ?: retriever.frameAtTime
            ?: return null
        val side = minOf(frame.width, frame.height).coerceAtLeast(1)
        val square = Bitmap.createBitmap(
            frame,
            (frame.width - side) / 2,
            (frame.height - side) / 2,
            side,
            side
        )
        val scaled = Bitmap.createScaledBitmap(square, THUMB_PX, THUMB_PX, true)
        if (scaled !== square) square.recycle()
        val bmp = scaled.copy(Bitmap.Config.ARGB_8888, false)
        scaled.recycle()
        if (frame !== square) frame.recycle()
        return bmp.asImageBitmap()
    } catch (_: Throwable) {
        return null
    } finally {
        runCatching { retriever.release() }
    }
}
