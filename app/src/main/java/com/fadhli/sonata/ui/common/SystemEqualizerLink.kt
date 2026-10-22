package com.fadhli.sonata.ui.common

import android.content.ActivityNotFoundException
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import com.fadhli.sonata.SonataApplication
import com.fadhli.sonata.playback.SystemEqualizer

/**
 * Whether the phone has a system effects panel to hand off to (i16). Checked once per screen entry; the
 * answer does not change while the screen is up.
 */
@Composable
fun rememberSystemEqualizerAvailable(): Boolean {
    val context = LocalContext.current
    return remember(context) { SystemEqualizer.isAvailable(context.packageManager) }
}

/**
 * Returns the action that opens the system effects panel for Sonata's audio session (i16). The panel is
 * started with `startActivityForResult`, as its docs require; the result is ignored. The panel can vanish
 * between the availability check and the tap, so a missing activity is swallowed.
 *
 * The application is cast inside the action, not at composition time, so screens that are composed without
 * a [SonataApplication] (screenshot tests, previews) still render.
 */
@Composable
fun rememberOpenSystemEqualizer(): () -> Unit {
    val context = LocalContext.current
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { }
    return remember(context, launcher) {
        {
            val app = context.applicationContext as SonataApplication
            try {
                launcher.launch(
                    SystemEqualizer.openPanelIntent(
                        audioSessionId = app.audioSessionProvider.audioSessionId(),
                        packageName = context.packageName,
                    ),
                )
            } catch (_: ActivityNotFoundException) {
                // The panel went away after the availability check. Nothing to show.
            }
        }
    }
}
