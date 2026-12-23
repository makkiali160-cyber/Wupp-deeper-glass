package com.wa.beastclient.ui.theme

import android.app.Activity
import android.content.Context
import android.os.Build
import android.os.PowerManager

/** Plain description of a display mode, so the choice below can be tested without Android. */
data class DisplayModeInfo(
    val id: Int,
    val width: Int,
    val height: Int,
    val refreshRate: Float
)

/**
 * Picks the mode with the same resolution as [current] and the highest refresh rate.
 * Returns null when nothing is better than the current mode (so we leave the system alone).
 */
fun pickHighestRefreshMode(current: DisplayModeInfo, modes: List<DisplayModeInfo>): DisplayModeInfo? {
    val best = modes
        .filter { it.width == current.width && it.height == current.height }
        .maxByOrNull { it.refreshRate }
        ?: return null
    return best.takeIf { it.refreshRate > current.refreshRate + 0.5f && it.id != current.id }
}

/**
 * True when a previously stored preferred mode no longer fits the current display size
 * (for example after a resolution change), so it should be cleared.
 */
fun shouldClearStoredMode(current: DisplayModeInfo, storedModeId: Int, modes: List<DisplayModeInfo>): Boolean {
    if (storedModeId == 0) return false
    val stored = modes.firstOrNull { it.id == storedModeId } ?: return true
    return stored.width != current.width || stored.height != current.height
}

/**
 * Asks the system to run this window at the highest refresh rate the screen supports at its
 * current resolution. When [enabled] is false the system default is restored.
 */
fun applyHighRefreshRate(activity: Activity, enabled: Boolean) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M) return
    runCatching {
        val window = activity.window
        val attrs = window.attributes
        // While the phone is saving power, the OS overrides the window mode anyway. Clear our
        // pin so the system can pick whatever rate it wants without a fight.
        val powerSave = (activity.getSystemService(Context.POWER_SERVICE) as? PowerManager)
            ?.isPowerSaveMode == true
        if (!enabled || powerSave) {
            if (attrs.preferredDisplayModeId != 0 || attrs.preferredRefreshRate != 0f) {
                attrs.preferredDisplayModeId = 0
                attrs.preferredRefreshRate = 0f
                window.attributes = attrs
            }
            return
        }
        @Suppress("DEPRECATION")
        val display = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            activity.display
        } else {
            activity.windowManager.defaultDisplay
        } ?: return
        val toInfo = { m: android.view.Display.Mode ->
            DisplayModeInfo(m.modeId, m.physicalWidth, m.physicalHeight, m.refreshRate)
        }
        val current = toInfo(display.mode)
        val all = display.supportedModes.map(toInfo)
        val target = pickHighestRefreshMode(current, all)
        if (target == null) {
            // Already at the best rate for this resolution (or a 60 Hz screen): restore default.
            if (shouldClearStoredMode(current, attrs.preferredDisplayModeId, all)) {
                attrs.preferredDisplayModeId = 0
                attrs.preferredRefreshRate = 0f
                window.attributes = attrs
            }
            return
        }
        // Pin both the mode id and the refresh rate so SurfaceFlinger schedules 8.3 ms frames
        // at the active resolution (120 Hz on Galaxy S23 SM-S911W, 90 Hz on 90 Hz phones).
        var changed = false
        if (attrs.preferredDisplayModeId != target.id) {
            attrs.preferredDisplayModeId = target.id
            changed = true
        }
        if (attrs.preferredRefreshRate != target.refreshRate) {
            attrs.preferredRefreshRate = target.refreshRate
            changed = true
        }
        if (changed) window.attributes = attrs
    }
}
