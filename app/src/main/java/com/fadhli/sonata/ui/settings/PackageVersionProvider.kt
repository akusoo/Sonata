package com.fadhli.sonata.ui.settings

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.pm.PackageInfoCompat

/**
 * Production [VersionProvider]: reads the installed package's name and version from PackageManager at runtime
 * (i15-a), so the release build shows exactly its tag's version (the release workflow passes it in via
 * `-PsonataVersionName` / `-PsonataVersionCode`). A debug build shows the Gradle defaults.
 */
class PackageVersionProvider(private val context: Context) : VersionProvider {
    override fun appVersion(): AppVersion {
        val packageManager = context.packageManager
        val packageName = context.packageName
        val info = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            packageManager.getPackageInfo(packageName, PackageManager.PackageInfoFlags.of(0))
        } else {
            @Suppress("DEPRECATION")
            packageManager.getPackageInfo(packageName, 0)
        }
        return AppVersion(
            appName = context.applicationInfo.loadLabel(packageManager).toString(),
            versionName = info.versionName.orEmpty(),
            versionCode = PackageInfoCompat.getLongVersionCode(info),
        )
    }
}
