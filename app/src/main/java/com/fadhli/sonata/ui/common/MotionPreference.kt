package com.fadhli.sonata.ui.common

import android.provider.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext

/**
 * False when the user has turned system animations off (Developer options'
 * animator duration scale, or Settings > Accessibility > Remove animations,
 * which sets it to 0).
 *
 * Decorative infinite animations must check this: with a zero duration scale
 * a looping animation can degenerate into a per-frame flip between its end
 * values, which is a strobe rather than "no motion". Read once when the
 * composable enters composition, not observed live.
 */
@Composable
fun rememberAnimationsEnabled(): Boolean {
    val context = LocalContext.current
    return remember(context) {
        Settings.Global.getFloat(
            context.contentResolver,
            Settings.Global.ANIMATOR_DURATION_SCALE,
            1f,
        ) != 0f
    }
}
