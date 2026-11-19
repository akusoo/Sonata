package com.fadhli.sonata.ui.settings

import com.fadhli.sonata.R

/**
 * One row on the Settings → Licenses screen (i15-b).
 *
 * [covers] lists the `libs.` accessors from `app/build.gradle.kts` that this entry accounts for, written
 * exactly as they appear after `libs.` (e.g. `"androidx.compose.material3"`, `"kotlinx.coroutines.android"`).
 * An item ending in `.*` covers every accessor under that prefix (e.g. `"androidx.compose.*"`). Use the
 * prefix form for a grouped entry such as "Jetpack Compose"; list exact accessors for everything else.
 * Fonts have no Gradle alias and cover nothing.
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

private const val APACHE_2_0 = "Apache License 2.0"
private const val OFL_1_1 = "SIL Open Font License 1.1"
private const val CC_BY_NC_SA_3_0 = "CC BY-NC-SA 3.0"

/**
 * Hand-maintained, checked-in license data for the Licenses screen (i15-b). No network, no new dependency.
 *
 * Every `implementation(...)` alias in `app/build.gradle.kts` must be covered by an entry here; the drift guard
 * in `OpenSourceLicensesTest` fails otherwise. Each license was checked against the library's own published
 * POM `<licenses>` block (Apache 2.0 for all of them) and, for the fonts, the SIL OFL 1.1 license note in each
 * font file's name table. Transitive dependencies are not listed; the screen's footer says so.
 */
object OpenSourceLicenses {

    val entries: List<LicenseEntry> = listOf(
        LicenseEntry(
            name = "Jetpack Compose",
            covers = listOf("androidx.compose.*"),
            licenseName = APACHE_2_0,
            licenseKey = "apache_2_0",
        ),
        LicenseEntry(
            name = "Activity",
            covers = listOf("androidx.activity.compose"),
            licenseName = APACHE_2_0,
            licenseKey = "apache_2_0",
        ),
        LicenseEntry(
            name = "Core KTX",
            covers = listOf("androidx.core.ktx"),
            licenseName = APACHE_2_0,
            licenseKey = "apache_2_0",
        ),
        LicenseEntry(
            name = "Lifecycle",
            covers = listOf(
                "androidx.lifecycle.runtime.ktx",
                "androidx.lifecycle.runtime.compose",
                "androidx.lifecycle.viewmodel.compose",
            ),
            licenseName = APACHE_2_0,
            licenseKey = "apache_2_0",
        ),
        LicenseEntry(
            name = "Navigation",
            covers = listOf("androidx.navigation.compose"),
            licenseName = APACHE_2_0,
            licenseKey = "apache_2_0",
        ),
        LicenseEntry(
            name = "DataStore",
            covers = listOf("androidx.datastore.preferences"),
            licenseName = APACHE_2_0,
            licenseKey = "apache_2_0",
        ),
        LicenseEntry(
            name = "Kotlin coroutines",
            covers = listOf("kotlinx.coroutines.android"),
            licenseName = APACHE_2_0,
            licenseKey = "apache_2_0",
        ),
        LicenseEntry(
            name = "Media3",
            covers = listOf("androidx.media3.*"),
            licenseName = APACHE_2_0,
            licenseKey = "apache_2_0",
        ),
        LicenseEntry(
            name = "Coil",
            covers = listOf("coil.compose"),
            licenseName = APACHE_2_0,
            licenseKey = "apache_2_0",
        ),
        LicenseEntry(
            name = "Room",
            covers = listOf("androidx.room.runtime", "androidx.room.ktx"),
            licenseName = APACHE_2_0,
            licenseKey = "apache_2_0",
        ),
        LicenseEntry(
            name = "Archivo Black",
            covers = emptyList(),
            licenseName = OFL_1_1,
            licenseKey = "ofl_1_1",
        ),
        LicenseEntry(
            name = "Archivo",
            covers = emptyList(),
            licenseName = OFL_1_1,
            licenseKey = "ofl_1_1",
        ),
        LicenseEntry(
            name = "JetBrains Mono",
            covers = emptyList(),
            licenseName = OFL_1_1,
            licenseKey = "ofl_1_1",
        ),
        // Data, not a dependency (i117-a): genre tags fetched from MusicBrainz when Online sources is on.
        LicenseEntry(
            name = "MusicBrainz genre data",
            covers = emptyList(),
            licenseName = CC_BY_NC_SA_3_0,
            licenseKey = "cc_by_nc_sa_3_0",
        ),
    )

    /** Resource id of the full license text for [licenseKey], or null when none is bundled. */
    fun licenseTextResId(licenseKey: String): Int? = when (licenseKey) {
        "apache_2_0" -> R.raw.apache_2_0
        "ofl_1_1" -> R.raw.ofl_1_1
        "cc_by_nc_sa_3_0" -> R.raw.cc_by_nc_sa_3_0
        else -> null
    }
}
