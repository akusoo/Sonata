package com.fadhli.sonata.diagnostics

import android.os.Build
import com.fadhli.sonata.data.db.SonataDatabase
import com.fadhli.sonata.ui.settings.VersionProvider

/** Production [DeviceInfoProvider]: app version from [versionProvider], phone from `Build`. No permission needed. */
class AndroidDeviceInfoProvider(private val versionProvider: VersionProvider) : DeviceInfoProvider {
    override fun deviceInfo(): DeviceInfo {
        val version = versionProvider.appVersion()
        return DeviceInfo(
            versionName = version.versionName,
            versionCode = version.versionCode,
            databaseVersion = SonataDatabase.VERSION,
            manufacturer = Build.MANUFACTURER,
            model = Build.MODEL,
            androidRelease = Build.VERSION.RELEASE,
            sdkInt = Build.VERSION.SDK_INT,
        )
    }
}
