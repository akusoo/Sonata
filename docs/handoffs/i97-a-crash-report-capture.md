Slice: i97-a
Branch: claude/i97-a-crash-report-capture
Issue: #97 (Fadli, "Log crash lokal dan layar \"App berhenti tiba-tiba\""). Not the last slice: PR body uses `Refs #97`.
Depends on: nothing.
Gate: the automated gate in docs/WORKFLOW.md. No Room schema change. No new dependency. Fadli checks the release on his phone.

I97-A CRASH REPORT: CAPTURE, PRIVACY-SAFE TEXT, ONE STORED REPORT

WHAT FADLI WANTS
He wants to give the APK to a few friends to test. When Sonata crashes on their phone, the last stack trace is saved to a local file; the next time the app opens, a small "app stopped unexpectedly" dialog (slice i97-b) lets them copy the report and paste it into WhatsApp. No network, no crash-reporting library, no private data. This slice is the invisible part: capture, text, storage. Nothing changes on screen.

PM DECISIONS
1. Plain `Thread.setDefaultUncaughtExceptionHandler`, installed as the FIRST statement of `SonataApplication.onCreate()` (after `super.onCreate()`), before anything else is built. It wraps the previous default handler: write the report, then ALWAYS call the previous handler so Android's normal crash behaviour (process death, system dialog) is unchanged. Covers every thread in the app process, including crashes inside `PlaybackService` (same process), without touching `PlaybackService` or any playback code.
2. The report text is built AT CRASH TIME and only the finished, scrubbed text is written to disk. Nothing private ever reaches the file.
3. Privacy rule: exception MESSAGES are never included, for the top throwable, every `Caused by` and every `Suppressed`. Messages are where file paths, song titles and playlist names end up (e.g. `FileNotFoundException: /storage/.../song.mp3`, a `SQLiteConstraintException` quoting a value). Only the exception class name and the stack frames (class, method, source file, line) are kept, plus a marker like `(message removed)`. Do not try to "redact" messages with regexes: a title cannot be recognised reliably, so drop them all.
4. Fields, in this order, as plain text, one `key: value` per line, then the trace:
   - `Sonata crash report` header line
   - `time:` local time with offset, ISO 8601 (e.g. `2026-11-02T14:03:21+07:00`), from an injected clock/zone
   - `version:` versionName and versionCode (read as installed, like `PackageVersionProvider`)
   - `device:` `Build.MANUFACTURER` and `Build.MODEL`
   - `android:` `Build.VERSION.RELEASE` and `(API <SDK_INT>)`
   - `database:` the Room schema version. Add `const val VERSION = 5` (current value) to `SonataDatabase`'s companion and use it in `@Database(version = SonataDatabase.VERSION)` so the two can never drift; the report reads the constant, it never opens the database.
   - `thread:` the crashing thread's name
   - a blank line, then the trace: `<exception class>`, `\tat <frame>` lines, `Caused by: <class>` chains, cycle-safe (a cause that refers back must not loop forever).
5. Size cap: the whole text is capped at 32,000 characters (fits a WhatsApp message and the clipboard). When cutting, keep the header fields and as much of the trace as fits, and end with a `... (truncated)` line. Frames are cut, never the header.
6. Storage: exactly one report, `noBackupFilesDir/crash/last-crash.txt`. A new crash overwrites the old one. Written synchronously in the handler (the process is about to die, no coroutines), via a temp file and rename so a half-written file is never read. Any failure while building or writing (IOException, anything) is swallowed so the previous handler still runs; a guard prevents re-entry if the handler itself throws.
7. Read API for i97-b: `CrashReportStore` with `read(): String?` (null when no file) and `delete()`. Pure file I/O on a directory passed in (testable on the JVM with a temp folder). Built in `SonataApplication` with `by lazy` like the other singletons, but the handler must NOT depend on a lazy that builds heavy objects.
8. Not covered (state it in the status file): native crashes (in the audio decoder, for example), ANRs, and crashes that happen before `Application.onCreate` runs (e.g. in a ContentProvider initialiser).

SCOPE
- New package `data/crash/`: `CrashReport.kt` (pure `buildCrashReport(throwable, threadName, info: CrashEnvironment, now): String`, where `CrashEnvironment` holds version name/code, manufacturer, model, Android release, SDK int, database version), `CrashReportStore.kt` (write/read/delete one file in a given directory), `CrashHandler.kt` (the wrapping `UncaughtExceptionHandler`, taking the store, an environment provider, a clock and the previous handler; `install()` helper).
- `SonataDatabase.kt`: `VERSION` constant only, no schema change (no new schema JSON, version stays 5).
- `SonataApplication.kt`: install the handler first thing in `onCreate()`; expose `crashReportStore` for i97-b.
- `docs/ARCHITECTURE.md`: one short line on `data/crash/` (one local report, messages dropped, no network).

TESTS FIRST (test-writer, JVM only)
- Report contains every field from decision 4 with the given values, in order.
- An exception whose message (and a cause's message, and a suppressed exception's message) contains a song title, a playlist name and a `/storage/emulated/0/Music/...` path: none of those strings appear in the report; the class names and frames do; the `(message removed)` marker does.
- Cause cycle terminates. A very deep trace is capped at 32,000 chars, header intact, ends with `... (truncated)`.
- Store: read on empty dir is null; write then read returns the text; second write overwrites; delete then read is null.
- Handler: writes the report AND calls the previous handler with the same thread and throwable; if the store throws, the previous handler is still called; with no previous handler it does not crash itself.

DONE MEANS
- `ci` green. Tests above written first and seen failing.
- A crash in the app process leaves one scrubbed `last-crash.txt`; Android's normal crash behaviour is unchanged. On-device behaviour (a real crash) is stated as unverified in docs/status/i97-a.md.
- No change in `playback/` or `PlaybackService`. No network. No new dependency. No UI change (screenshots unchanged).
- PR `## Catatan rilis` (plain Indonesian), e.g.: "Kalau Sonata crash, laporan singkatnya sekarang disimpan di HP (tanpa judul lagu, nama playlist, atau jalur file). Layar untuk menyalinnya menyusul di rilis berikutnya."

NOT IN THIS SLICE
- The dialog and the copy button (i97-b). Any Settings row. Sending anything anywhere.
