Slice: i15-b
Branch: claude/i15-b-open-source-licenses
Depends on: i15-a.
Issue: #15 (last slice: Closes #15 in the PR).
Gate: the automated gate in docs/WORKFLOW.md.

I15-B OPEN-SOURCE LICENSES (offline)

What Fadli asked (issue #15): show the licenses of the open-source libraries the app uses, locally, without network.

PM DECISION: no new dependency
- Do NOT add AboutLibraries, play-services-oss-licenses or any Gradle plugin for this. Ship a hand-maintained, checked-in list instead, and guard it with a test so it cannot silently drift.
- Data: a pure Kotlin list (or a JSON file in `res/raw`, your call) of entries `name, Maven group (or font), license name, license key`. One entry per direct dependency that ends up in the APK (every `implementation(...)` in `app/build.gradle.kts`, grouped sensibly: e.g. one "Jetpack Compose" entry for the Compose BOM artifacts, one "Media3", "Room", "Navigation", "DataStore", "Lifecycle", "Activity", "Core KTX", "Kotlin coroutines", "Coil"), plus the two bundled fonts in `res/font`: Archivo Black and JetBrains Mono (both SIL Open Font License 1.1). Check each license against the library's own published license; do not guess.
- License texts: include the full text of each distinct license once (expected: Apache License 2.0 and SIL OFL 1.1) as raw resources, shown when the user taps a license.
- A footer line that transitive dependencies of these libraries (AndroidX, Kotlin, Okio etc.) are under their own licenses, mostly Apache 2.0.

DRIFT GUARD (TDD, the real logic of this slice)
- A JVM unit test that reads `app/build.gradle.kts` (or `gradle/libs.versions.toml` plus the build file), collects every `implementation(libs.…)` alias, and fails if an alias is not covered by some licenses entry (entries carry the aliases or groups they cover). Test-only dependencies (`testImplementation`, `androidTestImplementation`, `debugImplementation`) are excluded. Write it first, watch it fail for the right reason, then fill the list.
- A test that every entry's license key has a license text resource.

UI
- Settings (from i15-a) gets a section "Open-source licenses" with one row "Licenses" that navigates to a new route `ROUTE_LICENSES` (Back header to Settings, ghost word in the existing style).
- Licenses screen: ledger rows "name / license name"; tapping a row shows that license's full text (a Back-header sub-screen or the existing bottom-sheet frame, your call, say which). Mono text, scrollable, no network, no WebView.
- Only existing components; no new visual language.

RULES
- No Room change, no new dependency, no network. Strings in English. 48dp targets. Accent decorative only.

DONE MEANS
- Settings → Licenses lists every direct runtime dependency and both fonts with their license; tapping shows the full text, offline.
- The drift-guard test fails if someone adds an `implementation(...)` without a licenses entry.
- Screenshot tests of the licenses list and one license text, looked at. `ci` green. Close #15 via `Closes #15`.

REPORT (docs/status/i15-b.md)
The entry list with the license you verified for each, the drift-guard rule, screenshots looked at, and that the look needs Fadli's own check.
