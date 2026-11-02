Slice: i97-b
Branch: claude/i97-b-crash-report-dialog
Issue: #97. Last slice: PR body uses `Closes #97`.
Depends on: i97-a (`CrashReportStore`, `crashReportStore` in `SonataApplication`).
Gate: the automated gate in docs/WORKFLOW.md, including reviewed screenshots. No Room change, no new dependency.

I97-B "APP STOPPED UNEXPECTEDLY" DIALOG WITH COPY

WHAT FADLI WANTS
When the app opens after a crash, a small dialog says the app stopped unexpectedly and has a Copy button, so a friend can paste the report into WhatsApp. Shown once: the report is deleted after it has been shown or closed.

PM DECISIONS
1. Where: in `MainActivity`, on top of whatever screen the app opens on (also over the permission screen), using the existing Concept C `ConfirmationDialog` frame. No new screen, no navigation route.
2. When: at Activity start, read the report off the main thread (`Dispatchers.IO`, via a small ViewModel or a `LaunchedEffect`; injected dispatcher per the hard rules). If there is one, keep its text in memory (ViewModel, survives rotation; do NOT put the text in saved instance state, it can be 32 KB) and delete the file at once, so the dialog never appears twice even if the app crashes again or is killed while it is open.
3. Copy (in the app's English copy, strings.xml, like the rest of the UI; precedent i66-a): title "Sonata stopped unexpectedly", one body line such as "A crash report was saved on this phone. Copy it and send it to Fadli. It holds no song titles, playlist names or file paths.", confirm action "copy", dismiss action "close". If Fadli wants the Indonesian wording he quoted, a later kecil issue changes the strings.
4. The report itself is shown inside the dialog in JetBrains Mono, small, in a scrollable box with a max height (so the friend can see what is being shared). Use the dialog's `content` slot.
5. "copy" puts the full text on the clipboard (`ClipboardManager`, plain text, label "Sonata crash report"), shows a short confirmation ("copied"), and keeps the dialog open; "close", back and tapping outside dismiss it. On Android 13+ the system shows its own clipboard toast; showing ours as well is fine.
6. Accessibility: the title is a heading, both actions are 48dp targets, the report box is readable by TalkBack. Accent #FF2F6B only as a line; text uses ink/accentStrong.

SCOPE
- A small `CrashReportViewModel` (or equivalent) in `ui/crash/`: loads once, exposes `report: String?`, `onDismiss()`. Deletion happens on load (decision 2).
- `ui/crash/CrashReportDialog.kt`: the composable on `ConfirmationDialog`.
- `MainActivity.kt`: show it when `report != null`.
- `strings.xml`: the copy above.

TESTS FIRST (test-writer)
- ViewModel: no report -> null and nothing deleted; report present -> text exposed and the store's delete called once; dismiss -> null; a second load after delete -> null.
- Screenshots (Roborazzi): the dialog with a realistic sample report (fake, no private data), and with a long report scrolled to top. Record, then LOOK at the PNGs against Concept C.

DONE MEANS
- `ci` green. Screenshots recorded and looked at.
- After a crash, the next app start shows the dialog once; copy puts the scrubbed report on the clipboard; after close (or after it was shown) it does not come back. A real crash and the clipboard on a phone are stated as unverified in docs/status/i97-b.md.
- No playback change.
- PR `## Catatan rilis`, e.g.: "Kalau Sonata sempat crash, saat dibuka lagi muncul jendela kecil dengan tombol copy untuk menyalin laporan crash. Tempel saja di WhatsApp, isinya tanpa judul lagu, nama playlist, atau jalur file."

NOT IN THIS SLICE
- A "crash log" row in Settings, share sheet, history of more than one report, sending anything over the network.
