package com.fadhli.sonata.ui.settings

/** The installed app's identity as PackageManager reports it at runtime (i15-a). */
data class AppVersion(
    val appName: String,
    val versionName: String,
    val versionCode: Long,
)

/**
 * Reads [AppVersion] at runtime. Production wraps `PackageManager.getPackageInfo`; tests pass a fake.
 * CONTRACT STUB (i15-a): the production implementation is not written yet.
 */
fun interface VersionProvider {
    fun appVersion(): AppVersion
}
