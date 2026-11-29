Slice: i135-b
Branch: claude/i135-b-server-settings
Issue: #135. Not the last slice: PR body uses `Refs #135`.
Depends on: i135-a.
Gate: the automated gate in docs/WORKFLOW.md. No Room change, no new dependency.

I135-B SETTINGS "SERVER"

BACKGROUND
Issue #135, PRD "Own music server". i135-a built preferences, encrypted credentials, `SubsonicApi.ping`, `RemoteLibrarySync` and `RemoteServerState`. This slice is the Settings UI on top. Remote songs only appear in the library with i135-c, so in this release the section syncs but shows songs only as a count.

SCOPE
1. New section `SERVER` in `SettingsSectionTitle`, placed right after ONLINE. Follow the existing `buildSettingsSections` pattern and the Settings copy style (English, sentence case, like the rest of Settings after i125-c).
2. Rows:
   - "Server address" (shows the URL or "Not set"), "Username", "Password" (shows dots or "Not set"; "Password needed" when state is NEEDS_PASSWORD). Each opens a small edit dialog in the existing dialog style with `UnderlineTextField`; the password field is masked with a show/hide toggle and the stored password is never shown back (empty field = keep current). URL validation from i135-a (https required) shown inline under the field.
   - "Test connection": runs `ping`, a progress state on the row, then the result as the row subtitle: "Connected", "Wrong username or password", "Can't reach the server", "Server error". Works even while the switch is off (it is an explicit user action), never otherwise.
   - "Remote library" switch, default off, disabled until URL, username and password are set. The FIRST time it is turned on, a one-time explainer dialog (same pattern as the Online sources explainer, `remoteExplainerShown`): what is sent (username, a login token instead of the password, which songs and covers are requested, the IP address), where (only the server address above), that songs played are kept in a cache on the phone, and that nothing is sent while the switch is off. "Turn on" / "Cancel".
   - "Refresh library": triggers `RemoteLibrarySync.refresh()`; subtitle from the last result: "1,234 songs · synced 5 min ago", "Couldn't sync · <relative time>", "Never synced". Progress state while running. Hidden while the switch is off.
   - "Quality on mobile data": segmented control "Smaller" (default) / "Original" with the subtitle "Wi-Fi always plays the original file". Hidden while the switch is off.
   - "Clear stream cache": shows the cache size (i135-d fills the cache; until then it shows 0 B), confirmation dialog. Put the size/clear calls behind an interface that i135-d implements; in this slice a stub returning 0 is fine.
   - "Forget server": confirmation dialog, clears URL, username, password, turns the switch off and clears the stream cache. It does NOT delete `remote_track` rows (favorites, playlists and history keep pointing at the same ids if the server is added again); say that in one line in the dialog.
3. Strings in resources, Indonesian not needed (Settings is English).

TESTS (test-writer first)
- Settings sections test for the new section in every state: not configured, configured off, on + synced, on + unreachable, needs password, rows hidden while off.
- ViewModel: switch disabled until complete credentials, explainer shown only the first time, test connection maps each ping result to its subtitle, forget clears everything listed above and keeps catalog rows (fake repository).
- Screenshots of the Server section (configured and on; not configured) in light and dark, of the explainer and of the password dialog. Look at them.

DONE MEANS
- `ci` green; the screenshots looked at.
- `docs/status/i135-b.md`: the real connection test against Fadli's server and the Keystore round trip need his phone.
- ROADMAP tick of i135-b. `## Catatan rilis` e.g. "Pengaturan > Server: isi alamat server Navidrome, tes koneksi, dan nyalakan Remote library. Lagu dari server muncul di rilis berikutnya."
