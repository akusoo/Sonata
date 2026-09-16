package com.fadhli.sonata.ui.permission

import android.Manifest
import android.os.Build

/**
 * The runtime permission needed to read the on-device audio library. This
 * differs by API level: the granular `READ_MEDIA_AUDIO` from API 33,
 * `READ_EXTERNAL_STORAGE` below that. `AndroidManifest.xml` declares both,
 * the legacy one scoped with `maxSdkVersion="32"`.
 */
fun libraryAudioPermission(): String =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        Manifest.permission.READ_MEDIA_AUDIO
    } else {
        Manifest.permission.READ_EXTERNAL_STORAGE
    }
