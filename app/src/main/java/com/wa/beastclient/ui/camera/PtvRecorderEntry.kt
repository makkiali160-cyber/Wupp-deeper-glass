package com.wa.beastclient.ui.camera

import android.Manifest
import android.content.pm.PackageManager
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import com.wa.beastclient.R
import com.wa.beastclient.core.i18n.appString
import java.io.File

/**
 * Returns an opener for the PTV recorder that asks for camera + microphone permission first.
 * Kept out of ChatScreen so the screen composable stays under the JVM 64 KB method limit.
 */
@Composable
fun rememberPtvRecorderOpener(onOpen: () -> Unit): () -> Unit {
    val context = LocalContext.current
    val latestOpen by rememberUpdatedState(onOpen)
    val launcher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) {
        val camOk = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
            PackageManager.PERMISSION_GRANTED
        if (camOk) {
            latestOpen()
        } else {
            Toast.makeText(
                context,
                appString(R.string.chat_microphone_amp_camera_permissions_are_required),
                Toast.LENGTH_SHORT
            ).show()
        }
    }
    return {
        val camOk = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
            PackageManager.PERMISSION_GRANTED
        val micOk = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED
        if (camOk && micOk) {
            latestOpen()
        } else {
            launcher.launch(arrayOf(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO))
        }
    }
}

/** Holds the latest "send this clip" callback without triggering recomposition. */
class PtvSendSlot {
    var handler: ((File, Int) -> Unit)? = null
}

/** Hosts the PTV recorder dialog; keeps ChatScreen under the JVM method size limit. */
@Composable
fun PtvRecorderHost(
    visible: Boolean,
    onRecorded: (File, Int) -> Unit,
    onDismiss: () -> Unit
) {
    if (!visible) return
    PtvRecorderDialog(onRecorded = onRecorded, onDismiss = onDismiss)
}
