package com.wa.beastclient.ui.camera

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.graphics.Color as AndroidColor
import android.media.AudioAttributes as AndroidAudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaActionSound
import android.os.Build
import android.view.Surface
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.MirrorMode
import androidx.camera.video.FallbackStrategy
import androidx.camera.video.FileOutputOptions
import androidx.camera.video.Quality
import androidx.camera.video.QualitySelector
import androidx.camera.video.Recording
import androidx.camera.video.VideoRecordEvent
import androidx.camera.view.CameraController
import androidx.camera.view.LifecycleCameraController
import androidx.camera.view.PreviewView
import androidx.camera.view.video.AudioConfig
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FlipCameraAndroid
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.wa.beastclient.R
import com.wa.beastclient.core.i18n.appString
import com.wa.beastclient.data.media.PtvEncoder
import com.wa.beastclient.data.media.PtvPlayback
import com.wa.beastclient.data.media.VoiceNotePlaybackManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.coroutines.resume
import kotlin.math.min

/** Cache files used while a video note is recorded, encoded and sent. */
internal object PtvFiles {
    const val MAX_DURATION_MS = PtvEncoder.MAX_DURATION_MS
    const val MIN_DURATION_NANOS = 1_000_000_000L

    fun dir(context: Context): File = File(context.cacheDir, "ptv").apply { mkdirs() }

    fun newRawFile(context: Context): File =
        File(dir(context), "raw_${System.currentTimeMillis()}.mp4")

    fun newOutputFile(context: Context): File =
        File(dir(context), "note_${System.currentTimeMillis()}.mp4")

    /** Deletes leftovers from old cancelled recordings and failed encodes. */
    fun deleteStale(context: Context) {
        val cutoff = System.currentTimeMillis() - 24L * 60L * 60L * 1000L
        runCatching {
            dir(context).listFiles()?.forEach { f ->
                if (f.isFile && f.lastModified() in 1 until cutoff) f.delete()
            }
        }
    }
}

/**
 * Records a round video note: circular preview, front/rear lens choice when idle, 60 second cap,
 * and a tap on the shutter to start or stop. A clip shorter than one second is thrown away.
 * When stopped, [PtvEncoder] bakes the upright centre-square frames into a compact fast-start
 * MP4, then [onRecorded] gets the finished cache file to send. The caller owns that file and
 * must delete it after sending.
 */
@Composable
internal fun PtvRecorderDialog(
    onRecorded: (file: File, durationSec: Int) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val view = LocalView.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val mainExecutor = remember(context) { ContextCompat.getMainExecutor(context) }
    val dialogWindow = remember(view) { (view.parent as? DialogWindowProvider)?.window }
    val disposables = remember { mutableListOf<() -> Unit>() }

    DisposableEffect(context) {
        val activity = context.findActivitySafe()
        val previous = activity?.requestedOrientation
        activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_LOCKED
        PtvFiles.deleteStale(context)
        onDispose {
            if (activity != null && previous != null) activity.requestedOrientation = previous
            disposables.forEach { runCatching { it() } }
            disposables.clear()
        }
    }

    val controller = remember(context) {
        LifecycleCameraController(context).apply {
            setEnabledUseCases(CameraController.VIDEO_CAPTURE)
            cameraSelector = CameraSelector.DEFAULT_FRONT_CAMERA
            videoCaptureQualitySelector = QualitySelector.from(
                Quality.HD,
                FallbackStrategy.lowerQualityOrHigherThan(Quality.HD)
            )
            // Front recordings are mirrored in the file too, matching the preview.
            videoCaptureMirrorMode = MirrorMode.MIRROR_MODE_ON_FRONT_ONLY
            isTapToFocusEnabled = true
        }
    }
    val previewView = remember(context) {
        PreviewView(context).apply {
            // COMPATIBLE keeps the preview on a TextureView, so the circular mask and overlays
            // never show black square corners or break the glass effects.
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
            scaleType = PreviewView.ScaleType.FILL_CENTER
            setBackgroundColor(AndroidColor.BLACK)
        }
    }

    val disposeFlag = remember { AtomicBoolean(false) }
    val discardFlag = remember { AtomicBoolean(false) }
    var recording by remember { mutableStateOf<Recording?>(null) }
    var recordingNanos by remember { mutableLongStateOf(0L) }
    var encoding by remember { mutableStateOf(false) }
    var lensFront by remember { mutableStateOf(true) }
    var hasFront by remember { mutableStateOf(true) }
    var hasBack by remember { mutableStateOf(true) }
    var initialized by remember { mutableStateOf(false) }
    var streaming by remember { mutableStateOf(false) }
    var delivered by remember { mutableStateOf(false) }
    var bindAttempt by remember { mutableIntStateOf(0) }
    var focusRequest by remember { mutableStateOf<AudioFocusRequest?>(null) }
    val audioManager = remember(context) { context.getSystemService(Context.AUDIO_SERVICE) as AudioManager }

    fun toast(resId: Int) {
        Toast.makeText(context, appString(resId), Toast.LENGTH_SHORT).show()
    }

    fun abandonAudioFocus() {
        focusRequest?.let { runCatching { audioManager.abandonAudioFocusRequest(it) } }
        focusRequest = null
    }

    fun requestAudioFocus() {
        abandonAudioFocus()
        runCatching {
            val attrs = AndroidAudioAttributes.Builder()
                .setUsage(AndroidAudioAttributes.USAGE_MEDIA)
                .setContentType(AndroidAudioAttributes.CONTENT_TYPE_MUSIC)
                .build()
            val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
                .setAudioAttributes(attrs)
                .setAcceptsDelayedFocusGain(false)
                .build()
            audioManager.requestAudioFocus(req)
            focusRequest = req
        }
    }

    fun finishDelivery(out: File, seconds: Int) {
        if (delivered || disposeFlag.get()) {
            if (!delivered) runCatching { out.delete() }
            return
        }
        delivered = true
        onRecorded(out, seconds)
    }

    lateinit var handleRecordEvent: (VideoRecordEvent, File) -> Unit

    fun startRecording(): Boolean {
        if (!initialized || !streaming || recording != null || encoding) return false
        val raw = PtvFiles.newRawFile(context)
        val hasMic = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED
        val audio = if (hasMic) AudioConfig.create(true) else AudioConfig.AUDIO_DISABLED
        discardFlag.set(false)
        recordingNanos = 0L
        // Stop anything already playing so it never bleeds into the microphone.
        runCatching { PtvPlayback.stop() }
        runCatching { com.wa.beastclient.data.media.StickerSoundPlayer.stop() }
        runCatching { VoiceNotePlaybackManager.stop(context) }
        requestAudioFocus()
        val rec = runCatching {
            controller.startRecording(
                FileOutputOptions.Builder(raw).build(),
                audio,
                mainExecutor
            ) { event -> handleRecordEvent(event, raw) }
        }.getOrElse {
            raw.delete()
            abandonAudioFocus()
            toast(R.string.ptv_record_failed)
            return false
        }
        recording = rec
        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
        return true
    }

    handleRecordEvent = handler@{ event, raw ->
        when (event) {
            is VideoRecordEvent.Status -> recordingNanos = event.recordingStats.recordedDurationNanos
            is VideoRecordEvent.Finalize -> {
                recording = null
                recordingNanos = 0L
                abandonAudioFocus()
                if (disposeFlag.get() || discardFlag.get()) {
                    raw.delete()
                    return@handler
                }
                val durationNanos = event.recordingStats.recordedDurationNanos
                val usable = CameraUiLogic.isUsableRecording(event.error, raw.length()) &&
                    durationNanos >= PtvFiles.MIN_DURATION_NANOS
                if (!usable) {
                    raw.delete()
                    if (event.error == CameraUiLogic.FINALIZE_ERROR_NO_VALID_DATA ||
                        durationNanos < PtvFiles.MIN_DURATION_NANOS
                    ) {
                        toast(R.string.ptv_too_short)
                    } else {
                        toast(R.string.ptv_record_failed)
                    }
                    return@handler
                }
                encoding = true
                scope.launch {
                    val out = PtvFiles.newOutputFile(context)
                    try {
                        val encoded = withContext(Dispatchers.IO) { PtvEncoder.encode(context, raw, out) }
                        encoding = false
                        encoded.onSuccess { res ->
                            if (disposeFlag.get()) res.file.delete() else finishDelivery(res.file, res.durationSec)
                        }.onFailure {
                            out.delete()
                            if (!disposeFlag.get() && !delivered) toast(R.string.ptv_encode_failed)
                        }
                    } catch (e: kotlinx.coroutines.CancellationException) {
                        out.delete()
                        throw e
                    } finally {
                        raw.delete()
                    }
                }
            }
            else -> Unit
        }
    }

    fun stopRecording(discard: Boolean = false) {
        val rec = recording ?: return
        if (discard) discardFlag.set(true)
        runCatching { rec.stop() }
    }

    val latestStop by rememberUpdatedStateCompat(::stopRecording)

    // ---- Window + camera lifecycle -------------------------------------------------------
    DisposableEffect(dialogWindow, lifecycleOwner, controller) {
        dialogWindow?.let { window ->
            window.setLayout(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT)
            window.setBackgroundDrawable(AndroidColor.BLACK.toAndroidDrawable())
            window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                window.attributes = window.attributes.apply {
                    layoutInDisplayCutoutMode =
                        WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
                }
            }
            WindowCompat.setDecorFitsSystemWindows(window, false)
            WindowCompat.getInsetsController(window, window.decorView).apply {
                hide(WindowInsetsCompat.Type.statusBars())
                systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            }
        }
        previewView.controller = controller
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE || event == Lifecycle.Event.ON_STOP) {
                latestStop(true)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            disposeFlag.set(true)
            recording?.let { rec ->
                discardFlag.set(true)
                runCatching { rec.stop() }
            }
            abandonAudioFocus()
            runCatching { controller.unbind() }
            previewView.controller = null
            dialogWindow?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    LaunchedEffect(controller, bindAttempt) {
        val ready = suspendCancellableCoroutine { cont ->
            val future = controller.initializationFuture
            future.addListener(
                { if (cont.isActive) cont.resume(runCatching { future.get() }.isSuccess) },
                mainExecutor
            )
        }
        if (!ready) {
            toast(R.string.ptv_record_failed)
            return@LaunchedEffect
        }
        hasFront = runCatching { controller.hasCamera(CameraSelector.DEFAULT_FRONT_CAMERA) }.getOrDefault(false)
        hasBack = runCatching { controller.hasCamera(CameraSelector.DEFAULT_BACK_CAMERA) }.getOrDefault(false)
        if (!hasFront && !hasBack) {
            toast(R.string.ptv_record_failed)
            return@LaunchedEffect
        }
        if (lensFront && !hasFront) lensFront = false
        if (!lensFront && !hasBack) lensFront = true
        runCatching {
            controller.cameraSelector =
                if (lensFront) CameraSelector.DEFAULT_FRONT_CAMERA else CameraSelector.DEFAULT_BACK_CAMERA
            if (bindAttempt > 0) controller.unbind()
            controller.bindToLifecycle(lifecycleOwner)
        }.onFailure { toast(R.string.ptv_record_failed) }
        initialized = true
    }

    LaunchedEffect(lensFront, initialized) {
        if (!initialized) return@LaunchedEffect
        val wanted = if (lensFront) CameraSelector.DEFAULT_FRONT_CAMERA else CameraSelector.DEFAULT_BACK_CAMERA
        if (controller.cameraSelector != wanted) {
            runCatching { controller.cameraSelector = wanted }
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = androidx.lifecycle.Observer<PreviewView.StreamState> { state ->
            streaming = state == PreviewView.StreamState.STREAMING
        }
        previewView.previewStreamState.observe(lifecycleOwner, observer)
        onDispose { previewView.previewStreamState.removeObserver(observer) }
    }

    // Auto-stop at 60 seconds and keep the timer live.
    LaunchedEffect(recording) {
        val rec = recording ?: return@LaunchedEffect
        while (recording === rec) {
            if (PtvFiles.MAX_DURATION_MS > 0L) {
                // CameraX reports the real recorded duration through Status events; this fallback
                // wall clock guarantees the cap even if those events pause.
                recordingNanos = maxOf(recordingNanos, recordingNanos + 50_000_000L)
            }
            if (recordingNanos >= PtvFiles.MAX_DURATION_MS * 1_000_000L) {
                stopRecording()
                break
            }
            delay(50L)
        }
    }

    // ---- Layout --------------------------------------------------------------------------
    Dialog(
        onDismissRequest = {
            if (recording != null) stopRecording(discard = true)
            else if (!encoding) onDismiss()
        },
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
            dismissOnBackPress = true,
            dismissOnClickOutside = false
        )
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
        ) {
            val circleSize = minOf(maxWidth - 40.dp, 380.dp)
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(circleSize)
                    .clip(CircleShape)
                    .border(3.dp, Color.White.copy(alpha = 0.92f), CircleShape)
            ) {
                AndroidView(factory = { previewView }, modifier = Modifier.fillMaxSize())
                if (!streaming && !encoding) {
                    Text(
                        text = appString(R.string.ptv_starting_camera),
                        color = Color.White.copy(alpha = 0.8f),
                        fontSize = 13.sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(24.dp)
                    )
                }
                if (encoding) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.Black.copy(alpha = 0.55f)),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        CircularProgressIndicator(color = Color.White, strokeWidth = 2.5.dp)
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = appString(R.string.ptv_encoding),
                            color = Color.White,
                            fontSize = 13.sp
                        )
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                RoundOrbButton(
                    icon = Icons.Rounded.Close,
                    description = appString(R.string.ptv_cancel),
                    enabled = !encoding,
                    onClick = {
                        if (recording != null) stopRecording(discard = true)
                        else if (!encoding) onDismiss()
                    }
                )
                Spacer(Modifier.weight(1f))
                if (recording != null) {
                    Text(
                        text = CameraUiLogic.formatRecordingDuration(recordingNanos),
                        color = Color.White,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.45f))
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
                Spacer(Modifier.weight(1f))
                if (hasFront && hasBack) {
                    RoundOrbButton(
                        icon = Icons.Rounded.FlipCameraAndroid,
                        description = appString(R.string.camera_switch),
                        enabled = recording == null && !encoding,
                        onClick = { if (recording == null && !encoding) lensFront = !lensFront }
                    )
                } else {
                    Spacer(Modifier.size(46.dp))
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter)
                    .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal))
                    .padding(bottom = 22.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                val isRecording = recording != null
                Text(
                    text = appString(
                        when {
                            encoding -> R.string.ptv_encoding
                            isRecording -> R.string.ptv_tap_to_stop
                            else -> R.string.ptv_tap_to_record
                        }
                    ),
                    color = Color.White.copy(alpha = 0.9f),
                    fontSize = 13.sp,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(14.dp))
                Box(
                    modifier = Modifier
                        .size(84.dp)
                        .clip(CircleShape)
                        .border(4.dp, Color.White, CircleShape)
                        .clickable(
                            enabled = initialized && streaming && !encoding,
                            role = Role.Button,
                            onClickLabel = appString(if (isRecording) R.string.ptv_tap_to_stop else R.string.ptv_tap_to_record)
                        ) {
                            if (recording != null) stopRecording()
                            else startRecording()
                        }
                        .semantics {
                            contentDescription = appString(if (isRecording) R.string.ptv_tap_to_stop else R.string.ptv_tap_to_record)
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(if (isRecording) 34.dp else 62.dp)
                            .clip(if (isRecording) androidx.compose.foundation.shape.RoundedCornerShape(8.dp) else CircleShape)
                            .background(if (isRecording) Color(0xFFF2364D) else Color.White)
                    )
                }
            }
        }
    }
}

@Composable
private fun RoundOrbButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    description: String,
    enabled: Boolean,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(46.dp)
            .clip(CircleShape)
            .background(Color(0xCC14181D))
            .border(1.dp, Color.White.copy(alpha = 0.14f), CircleShape)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (enabled) Color.White else Color.White.copy(alpha = 0.35f),
            modifier = Modifier.size(23.dp)
        )
    }
}

@Composable
private fun <T> rememberUpdatedStateCompat(value: T): androidx.compose.runtime.State<T> =
    androidx.compose.runtime.rememberUpdatedState(value)

private fun Context.findActivitySafe(): android.app.Activity? {
    var ctx: Context? = this
    while (ctx is android.content.ContextWrapper) {
        if (ctx is android.app.Activity) return ctx
        ctx = ctx.baseContext
    }
    return ctx as? android.app.Activity
}

private fun Int.toAndroidDrawable(): android.graphics.drawable.Drawable =
    android.graphics.drawable.ColorDrawable(this)
