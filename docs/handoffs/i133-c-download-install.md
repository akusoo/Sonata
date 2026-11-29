Slice: i133-c
Branch: claude/i133-c-download-install
Issue: #133. Last slice: PR body uses `Closes #133`.
Depends on: i133-b.
Gate: the automated gate in docs/WORKFLOW.md. No Room change, no new dependency. New permission `REQUEST_INSTALL_PACKAGES`: state it in the PR and status file.

I133-C DOWNLOAD AND INSTALL FROM INSIDE THE APP

BACKGROUND
Issue #133, PRD "In-app updates". i133-b finds the newer release (APK url and size in preferences) and shows the dialog whose "Download & install" opens the browser. This slice downloads the APK in the app, verifies it and hands it to the Android installer. Installing a newer versionCode with the same signing key keeps all app data.

SCOPE
1. Download (`data/update/`): `UpdateDownloader` streams the APK url to `cacheDir/updates/sonata-<tag>.apk` through `OnlineHttpClient` (extend it with a download method that takes an Accept header, a size cap and a progress callback; keep the image path working unchanged; https only, GitHub redirects to objects.githubusercontent.com, which the existing redirect handling covers). Size cap 150 MB and the asset `size` must match the bytes written. Write to `.tmp`, rename when complete. Progress as a `StateFlow` (bytes/total). Cancelable. Any failure: delete the temp file, show "Download failed" with Retry. Delete older files in `cacheDir/updates/` before starting and after a successful install hand-off.
2. Verify before installing (pure checks behind a small `ApkInfoReader` interface so they are JVM-testable): `PackageManager.getPackageArchiveInfo` with `GET_SIGNING_CERTIFICATES` (API 28+) or `GET_SIGNATURES` (26-27). The APK must have the same package name as the app, a versionCode greater than the installed one, and a signing certificate set equal to the installed app's (compare SHA-256 of each certificate). Any mismatch: delete the file, show "This update can't be verified" and do not install.
3. Install: if `packageManager.canRequestPackageInstalls()` is false, explain in one line ("Allow Sonata to install updates") and open `Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES` with `package:` uri; continue when the user comes back with permission. Install with a `PackageInstaller` session (`MODE_FULL_INSTALL`, `setAppPackageName`), status delivered to a non-exported receiver via a `PendingIntent` (`FLAG_MUTABLE` is required for the installer's status extras on API 31+). On `STATUS_PENDING_USER_ACTION` start the confirmation intent from the extras. The system dialog always asks the user; Sonata never installs silently.
4. Manifest: `REQUEST_INSTALL_PACKAGES`. No FileProvider needed with PackageInstaller sessions.
5. UI: the i133-b dialog's "Download & install" now starts the download inside the dialog: progress bar with "Downloading… 12.3 / 28.1 MB" and "Cancel"; then "Installing…" while the session is handed over. The dialog can be closed during download (download keeps running while the process lives; the Settings "Check now" row shows the progress). Playback is not touched.
6. Docs: extend the ARCHITECTURE "In-app updates" section (download path, the three checks, installer session, permission flow).

TESTS (test-writer first)
- Verification logic: same package/higher code/same certs = OK; other package, equal or lower code, different cert, extra or missing cert = rejected.
- Downloader with a fake connection: size mismatch, over the cap, interrupted stream (no file left), success (renamed, progress reaches total), cancel.
- Old-file cleanup.
- Screenshots of the dialog states (downloading, failed, can't verify), light and dark. Look at them.

DONE MEANS
- `ci` green; screenshots looked at.
- `docs/status/i133-c.md` says plainly what needs a device: the real download, the unknown-sources permission screen, the installer confirmation, that the app restarts on the new version with favorites/playlists/history intact, and the behaviour on Android 8-9 (GET_SIGNATURES path). Fadli checks the first in-app update on his phone with a backup made first.
- ROADMAP tick of i133-c and of the parent line. `## Catatan rilis` e.g. "Update bisa diunduh dan dipasang langsung dari Sonata. Android meminta izin \"pasang aplikasi\" sekali, lalu selalu minta konfirmasi."

ASSUMPTIONS (PM)
- No background/automatic download: the download starts only from the user's tap.
- No mobile-data warning; an APK is ~10-30 MB and the user tapped it.
