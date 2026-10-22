package com.fadhli.sonata.ui.settings

import com.google.common.truth.Truth.assertWithMessage
import java.io.File
import org.junit.Test

/**
 * Drift guard for the offline Licenses screen (i15-b). Fails when an `implementation(libs.…)` is added to
 * `app/build.gradle.kts` without a matching [LicenseEntry], or when an entry points at a missing license text.
 * Written first (TDD); against the stub both tests fail by assertion.
 */
class OpenSourceLicensesTest {

    /** The module directory. Gradle runs unit tests from `app/`, but accept the repo root too. */
    private val moduleDir: File = listOf(File("."), File("app"))
        .first { File(it, "build.gradle.kts").exists() }

    /**
     * Every `libs.` accessor on a runtime `implementation(...)` line, e.g. `androidx.compose.material3`.
     * Unwraps `platform(libs.…)`. Only lines that start with `implementation(` count, so
     * `testImplementation`, `androidTestImplementation`, `debugImplementation` and `ksp(...)` are excluded.
     */
    private fun runtimeLibsAliases(): List<String> {
        val buildFile = File(moduleDir, "build.gradle.kts").readText()
        val pattern = Regex("""(?m)^\s*implementation\(\s*(?:platform\(\s*)?libs\.([A-Za-z0-9_.]+)""")
        return pattern.findAll(buildFile).map { it.groupValues[1] }.toList()
    }

    /** True when some entry's [LicenseEntry.covers] names [alias] exactly, or as a `prefix.*` group. */
    private fun isCovered(alias: String): Boolean = OpenSourceLicenses.entries.any { entry ->
        entry.covers.any { cover ->
            cover == alias || (cover.endsWith(".*") && alias.startsWith(cover.removeSuffix("*")))
        }
    }

    @Test
    fun everyRuntimeImplementationAlias_isCoveredByALicenseEntry() {
        val aliases = runtimeLibsAliases()

        // Parser sanity: it finds the runtime aliases and skips test-only configurations.
        assertWithMessage("parser found no implementation(libs.…) lines in build.gradle.kts").that(aliases).isNotEmpty()
        assertWithMessage("testImplementation-only alias leaked into the runtime list").that(aliases).doesNotContain("junit")

        val uncovered = aliases.filterNot { isCovered(it) }
        assertWithMessage(
            "implementation(libs.…) aliases with no OpenSourceLicenses entry covering them " +
                "(add an entry to ui/settings/OpenSourceLicenses.kt): $uncovered",
        ).that(uncovered).isEmpty()
    }

    @Test
    fun everyEntryLicenseKey_hasALicenseTextResource() {
        val entries = OpenSourceLicenses.entries
        // Without this an empty list would pass every per-entry check below.
        assertWithMessage("OpenSourceLicenses.entries is empty").that(entries).isNotEmpty()

        val problems = mutableListOf<String>()
        for (entry in entries) {
            val key = entry.licenseKey
            if (!Regex("[a-z0-9_]+").matches(key)) {
                problems += "${entry.name}: key '$key' is not a valid raw resource name"
                continue
            }
            val textFile = File(moduleDir, "src/main/res/raw/$key.txt")
            if (!textFile.isFile || textFile.readText().isBlank()) {
                problems += "${entry.name}: missing or blank ${textFile.path}"
            }
            if (OpenSourceLicenses.licenseTextResId(key) == null) {
                problems += "${entry.name}: licenseTextResId('$key') returned null"
            }
        }
        assertWithMessage("license key problems:\n${problems.joinToString("\n")}").that(problems).isEmpty()
    }
}
