package com.fadhli.sonata.ui.settings

/**
 * One row on the Settings → Licenses screen (i15-b).
 *
 * [covers] lists the `libs.` accessors from `app/build.gradle.kts` that this entry accounts for, written
 * exactly as they appear after `libs.` (e.g. `"androidx.compose.material3"`, `"kotlinx.coroutines.android"`).
 * An item ending in `.*` covers every accessor under that prefix (e.g. `"androidx.compose.*"`). Use the
 * prefix form for a grouped entry such as "Jetpack Compose"; list exact accessors for everything else.
 *
 * [licenseKey] names the license text, which must exist as `app/src/main/res/raw/<licenseKey>.txt`
 * (e.g. `apache_2_0`, `ofl_1_1`). Keys are lowercase with underscores so they are valid raw resource names.
 */
data class LicenseEntry(
    val name: String,
    val covers: List<String>,
    val licenseName: String,
    val licenseKey: String,
)

/**
 * Hand-maintained, checked-in license data for the Licenses screen (i15-b). No network, no new dependency.
 *
 * STUB: [entries] is empty and [licenseText] always returns null, so the drift-guard tests in
 * `OpenSourceLicensesTest` fail by assertion. The implementer fills in [entries] (one per direct
 * `implementation(...)` dependency plus the two bundled fonts) and makes [licenseText] resolve the key
 * to its raw resource. Adjust the shape freely as long as the tests still express the same rules.
 *
 * Production lookup: map each key to a `R.raw.<key>` id and read it with
 * `context.resources.openRawResource(id)`. That needs a Context, so the JVM drift test does not call it.
 * It reads the file by path (`app/src/main/res/raw/<key>.txt`) instead.
 */
object OpenSourceLicenses {

    /** Every licensed component shown on the screen. Empty in this stub. */
    val entries: List<LicenseEntry> = emptyList()

    /**
     * Resource id of the full license text for [licenseKey], or null when none is bundled.
     * Always null in this stub.
     */
    fun licenseTextResId(licenseKey: String): Int? = null
}
