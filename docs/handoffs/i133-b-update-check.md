Slice: i133-b
Branch: claude/i133-b-update-check
Issue: #133. Not the last slice: PR body uses `Refs #133`.
Depends on: nothing (works against an empty or missing public repo: the result is "no update").
Gate: the automated gate in docs/WORKFLOW.md. No Room change (preferences in DataStore), no new dependency (no WorkManager, no OkHttp).

I133-B UPDATE CHECK AND SETTINGS "UPDATES"

BACKGROUND
Issue #133 and PRD "In-app updates". Second network feature after Online sources. Releases are read from the public repo `akusoo/Sonata-releases` (mirrored by i133-a), anonymously, no token anywhere. Download and install are i133-c; this slice ends at "an update is available".

SCOPE
1. New package `data/update/`:
   - `UpdateApi`: `GET https://api.github.com/repos/akusoo/Sonata-releases/releases/latest` with `Accept: application/vnd.github+json` through the existing `OnlineHttpClient` (reuse, do not fork it; add a constructor parameter or method only if needed) and the existing `onlineUserAgent(versionName)`. Parse with `org.json`: `tag_name`, `name`, `body` (notes), `published_at`, and the first asset whose name ends in `.apk` (`browser_download_url`, `size`). Ignore `draft`/`prerelease` releases. 404, rate limit (403/429), no network, bad JSON: all return null (silent).
   - Pure `isNewerVersion(installed: String, tag: String): Boolean`: strips a leading `v`, compares dot-separated integers (missing parts = 0); unparsable on either side = false.
   - `UpdateChecker`: `checkIfDue(now)` runs only when the switch is on, the installed versionCode is not 1 (local/debug builds never check), and the last attempt is 24 h or more ago (`shouldCheckForUpdate(enabled, versionCode, lastCheckAt, now)`, pure). `checkNow()` ignores the 24 h rule but not the versionCode rule. Stores `lastUpdateCheckAt` (attempt time, also on failure, so a broken network does not cause a request on every start) and the last found release (tag, notes, apk url, size) in `PreferencesRepository`. Injected dispatcher and clock.
2. Start: `SonataApplication.onCreate` launches `checkIfDue` in `applicationScope` off the main thread, after the first frame is not blocked (no work on the main thread, no effect on cold start). In-process only, no WorkManager: "once a day" means at most once per 24 h when the app is opened.
3. Preferences (DataStore, `PreferencesRepository`): `updateCheckEnabled` (default TRUE, Fadli's daily check), `lastUpdateCheckAt`, `lastUpdateResult` (the found release or none), `dismissedUpdateTag`. Include `updateCheckEnabled` in the full backup settings if Backup already carries other switches the same way; the timestamps and found release are not backed up.
4. Settings: new section `UPDATES` in `SettingsSectionTitle`, placed right after ABOUT. Rows (English, like the rest of Settings): "Check for updates" switch; "Check now" row whose subtitle is the last result: "Up to date · checked <relative time>", "Sonata 0.2.N is available", "Couldn't check · <relative time>" or "Never checked". Tapping "Check now" shows a small progress state on the row while it runs. Follow the existing `buildSettingsSections` pattern.
5. Update-available dialog: when a check finds a newer version whose tag is not `dismissedUpdateTag`, `MainActivity` shows one dialog (same style as the existing dialogs, `CrashReportDialog` placement) over the current screen: title "Sonata 0.2.N is available", the release notes (plain text, scrollable, max height), buttons "Later" (stores `dismissedUpdateTag`, the dialog does not return for that version; the Settings row still shows it) and "Download & install". In this slice "Download & install" opens the release page (`html_url`) in the browser with `ACTION_VIEW`; i133-c replaces that action. The Settings row "Sonata 0.2.N is available" opens the same dialog.
6. Docs: `docs/ARCHITECTURE.md` gets a section "In-app updates (i133, `data/update/`)" (the one host, no token, the 24 h rule, silent failure, the versionCode-1 rule).

TESTS (test-writer first)
- `isNewerVersion`: equal, newer patch, older, `v` prefix, different lengths (0.2 vs 0.2.0), garbage.
- `shouldCheckForUpdate`: off, versionCode 1, under/over 24 h, never checked.
- Release JSON parsing on recorded responses in `app/src/test/resources/github/` (normal release with an APK asset, no APK asset, draft/prerelease, malformed).
- `UpdateChecker` with a fake API and virtual time: stores the attempt time on failure, stores the result on success, `checkNow` bypasses the 24 h rule, dismissed tag suppresses the dialog state but not the Settings row.
- Settings sections test updated for the new section; screenshot of Settings with the Updates section (light and dark) and of the dialog. Look at them.

DONE MEANS
- `ci` green; the screenshots looked at.
- `docs/status/i133-b.md` says plainly: the real request against GitHub, the dialog on start and the browser hand-off were not tried on a device.
- ROADMAP tick of i133-b. `## Catatan rilis` e.g. "Pengaturan > Updates: Sonata mengecek versi baru sekali sehari dan memberi tahu kalau ada. Bisa dimatikan."

ASSUMPTIONS (PM)
- Default ON (Fadli asked for a daily check and easy updates for friends). Only the IP address and the User-Agent reach GitHub; nothing about the library.
- Not tied to "Online sources" or its Wi-Fi-only setting: one small JSON request a day.
- Anonymous GitHub API limit (60 requests/hour per IP) is far above one a day; a 403 is just "couldn't check".
