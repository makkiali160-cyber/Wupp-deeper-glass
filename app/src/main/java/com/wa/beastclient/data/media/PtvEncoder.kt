@file:OptIn(androidx.media3.common.util.UnstableApi::class)

package com.wa.beastclient.data.media

import android.content.Context
import android.media.MediaCodecInfo
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import android.os.Handler
import android.os.Looper
import androidx.media3.common.Effect
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.effect.FrameDropEffect
import androidx.media3.effect.Presentation
import androidx.media3.transformer.AudioEncoderSettings
import androidx.media3.transformer.Composition
import androidx.media3.transformer.DefaultEncoderFactory
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.EditedMediaItemSequence
import androidx.media3.transformer.Effects
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.InAppMp4Muxer
import androidx.media3.transformer.Transformer
import androidx.media3.transformer.VideoEncoderSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.coroutines.resume

/**
 * Turns a raw camera recording into a WhatsApp-ready video note:
 * - upright pixels (orientation comes from the decoder, never a rotation tag),
 * - centre 1:1 crop baked into the frames,
 * - 384x384 (multiple of 16), H.264 `video/avc` + AAC-LC `audio/mp4a-latm`,
 * - about 1.1 Mbps video and 80 kbps audio, capped at 60 seconds,
 * - `moov` at the front (fast-start), checked by [Mp4FastStart].
 *
 * Uses Media3 Transformer only: no FFmpeg, no native encoder code.
 */
object PtvEncoder {
    const val SIZE = 384
    const val VIDEO_BITRATE = 1_100_000
    const val AUDIO_BITRATE = 80_000
    const val MAX_DURATION_MS = 60_000L
    const val MIN_DURATION_MS = 1_000L
    private const val MOOV_RESERVE_BYTES = 64 * 1024

    data class Result(val file: File, val width: Int, val height: Int, val durationSec: Int)

    /** Encodes [raw] into [dest]. Deletes a partial [dest] on any failure or cancellation. */
    suspend fun encode(context: Context, raw: File, dest: File): kotlin.Result<Result> = try {
        kotlin.Result.success(encodeOrThrow(context, raw, dest))
    } catch (e: kotlinx.coroutines.CancellationException) {
        runCatching { dest.delete() }
        throw e
    } catch (t: Throwable) {
        runCatching { dest.delete() }
        kotlin.Result.failure(t)
    }

    private suspend fun encodeOrThrow(context: Context, raw: File, dest: File): Result {
        val rawInfo = probe(raw)
        require(rawInfo.hasVideo) { "recording has no video track" }
        require(rawInfo.durationMs >= MIN_DURATION_MS) { "recording is too short" }
        runCatching { dest.delete() }

        val error = transcode(
            context.applicationContext,
            raw,
            dest,
            clipToMax = rawInfo.durationMs > MAX_DURATION_MS + 500L,
            limitFps = rawInfo.fps > 31
        )
        if (error != null) error(error)
        require(dest.exists() && dest.length() > 0L) { "empty output" }

        val fastStart = Mp4FastStart.ensureFastStart(dest)
        val outInfo = probe(dest)
        val valid = outInfo.hasVideo &&
            outInfo.videoMime == MimeTypes.VIDEO_H264 &&
            outInfo.width == SIZE &&
            outInfo.height == SIZE &&
            outInfo.rotationDegrees == 0 &&
            (!outInfo.hasAudio || outInfo.audioMime == MimeTypes.AUDIO_AAC) &&
            outInfo.durationMs in MIN_DURATION_MS..(MAX_DURATION_MS + 2_000L)
        if (!valid || !fastStart) {
            runCatching { dest.delete() }
            error(
                "encoded video note failed checks (fastStart=$fastStart v=${outInfo.videoMime} " +
                    "${outInfo.width}x${outInfo.height} rot=${outInfo.rotationDegrees} " +
                    "a=${outInfo.audioMime} dur=${outInfo.durationMs}ms)"
            )
        }
        val seconds = ((outInfo.durationMs + 500L) / 1000L).toInt().coerceIn(1, 60)
        return Result(dest, outInfo.width, outInfo.height, seconds)
    }

    /** Width/height/rotation/track info of an MP4. */
    internal     data class Probe(
        val hasVideo: Boolean,
        val hasAudio: Boolean,
        val videoMime: String,
        val audioMime: String,
        val width: Int,
        val height: Int,
        val rotationDegrees: Int,
        val durationMs: Long,
        val fps: Int = 0
    )

    internal fun probe(file: File): Probe {
        var hasVideo = false
        var hasAudio = false
        var videoMime = ""
        var audioMime = ""
        var width = 0
        var height = 0
        var rotation = 0
        var durationMs = 0L
        var fps = 0
        val extractor = MediaExtractor()
        try {
            extractor.setDataSource(file.absolutePath)
            for (i in 0 until extractor.trackCount) {
                val format = extractor.getTrackFormat(i)
                val mime = format.getString(MediaFormat.KEY_MIME).orEmpty()
                if (mime.startsWith("video/") && !hasVideo) {
                    hasVideo = true
                    videoMime = mime
                    width = format.intOrZero(MediaFormat.KEY_WIDTH)
                    height = format.intOrZero(MediaFormat.KEY_HEIGHT)
                    rotation = format.intOrZero(MediaFormat.KEY_ROTATION)
                    fps = runCatching {
                        if (!format.containsKey(MediaFormat.KEY_FRAME_RATE)) 0
                        else Math.round(format.getFloat(MediaFormat.KEY_FRAME_RATE))
                    }.recoverCatching {
                        format.intOrZero(MediaFormat.KEY_FRAME_RATE)
                    }.getOrDefault(0)
                    if (format.containsKey(MediaFormat.KEY_DURATION)) {
                        durationMs = (format.getLong(MediaFormat.KEY_DURATION) / 1000L)
                    }
                } else if (mime.startsWith("audio/") && !hasAudio) {
                    hasAudio = true
                    audioMime = mime
                }
            }
        } finally {
            runCatching { extractor.release() }
        }
        return Probe(hasVideo, hasAudio, videoMime, audioMime, width, height, rotation, durationMs, fps)
    }

    private fun MediaFormat.intOrZero(key: String): Int =
        runCatching { if (containsKey(key)) getInteger(key) else 0 }.getOrDefault(0)

    private suspend fun transcode(
        context: Context,
        src: File,
        dest: File,
        clipToMax: Boolean,
        limitFps: Boolean
    ): String? = withContext(Dispatchers.Main) {
        suspendCancellableCoroutine { cont ->
            val transformer = try {
                val encoderFactory = DefaultEncoderFactory.Builder(context)
                    .setRequestedVideoEncoderSettings(
                        VideoEncoderSettings.Builder()
                            .setBitrate(VIDEO_BITRATE)
                            .setBitrateMode(MediaCodecInfo.EncoderCapabilities.BITRATE_MODE_VBR)
                            .setiFrameIntervalSeconds(1f)
                            .setMaxBFrames(0)
                            // DefaultEncoderFactory ignores H.264 profile requests; the device
                            // encoder picks a compatible Baseline/Main/High profile.
                            .setEncodingProfileLevel(
                                MediaCodecInfo.CodecProfileLevel.AVCProfileMain,
                                MediaCodecInfo.CodecProfileLevel.AVCLevel31
                            )
                            .build()
                    )
                    .setRequestedAudioEncoderSettings(
                        AudioEncoderSettings.Builder()
                            .setBitrate(AUDIO_BITRATE)
                            .setProfile(MediaCodecInfo.CodecProfileLevel.AACObjectLC)
                            .build()
                    )
                    .setEnableFallback(true)
                    .build()
                val muxerFactory = InAppMp4Muxer.Factory()
                    .setAttemptStreamableOutputEnabled(true)
                    .setFreeSpaceAfterFileTypeBoxBytes(MOOV_RESERVE_BYTES)
                Transformer.Builder(context)
                    .setVideoMimeType(MimeTypes.VIDEO_H264)
                    .setAudioMimeType(MimeTypes.AUDIO_AAC)
                    .setEncoderFactory(encoderFactory)
                    .setMuxerFactory(muxerFactory)
                    .addListener(object : Transformer.Listener {
                        override fun onCompleted(composition: Composition, exportResult: ExportResult) {
                            if (cont.isActive) cont.resume(null)
                        }

                        override fun onError(
                            composition: Composition,
                            exportResult: ExportResult,
                            exportException: ExportException
                        ) {
                            if (cont.isActive) cont.resume(exportException.message ?: "export failed")
                        }
                    })
                    .build()
            } catch (t: Throwable) {
                if (cont.isActive) cont.resume(t.message ?: "transformer init failed")
                return@suspendCancellableCoroutine
            }
            try {
                val itemBuilder = MediaItem.Builder().setUri(Uri.fromFile(src))
                if (clipToMax) {
                    itemBuilder.setClippingConfiguration(
                        MediaItem.ClippingConfiguration.Builder()
                            .setEndPositionMs(MAX_DURATION_MS)
                            .build()
                    )
                }
                val effects = buildList<Effect> {
                    add(
                        Presentation.createForWidthAndHeight(
                            SIZE,
                            SIZE,
                            Presentation.LAYOUT_SCALE_TO_FIT_WITH_CROP
                        )
                    )
                    if (limitFps) add(FrameDropEffect.createDefaultFrameDropEffect(30f))
                }
                val item = EditedMediaItem.Builder(itemBuilder.build())
                    .setEffects(Effects(emptyList(), effects))
                    .build()
                val sequence = EditedMediaItemSequence.Builder(item).build()
                val composition = Composition.Builder(listOf(sequence))
                    .setHdrMode(Composition.HDR_MODE_TONE_MAP_HDR_TO_SDR_USING_OPEN_GL)
                    .build()
                transformer.start(composition, dest.absolutePath)
            } catch (t: Throwable) {
                if (cont.isActive) cont.resume(t.message ?: "transcode start failed")
                return@suspendCancellableCoroutine
            }
            cont.invokeOnCancellation {
                Handler(Looper.getMainLooper()).post {
                    runCatching { transformer.cancel() }
                    runCatching { dest.delete() }
                }
            }
        }
    }
}
