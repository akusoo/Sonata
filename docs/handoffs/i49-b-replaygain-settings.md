Slice: i49-b
Branch: claude/i49-b-replaygain-settings
Depends on: i49-a (needs `ReplayGainMode` and `PreferencesRepository.replayGainMode`).
Parallel with: none.
Issue: #49 (Closes #49 in the PR: this is the last slice).
Gate: automated (docs/WORKFLOW.md), with reviewed Settings screenshots. Fadli checks the row on his phone.

I49-B REPLAYGAIN SETTING ROW (Settings, Audio section)

WHAT FADLI WANTS
A switch in Settings: off / track / album, default track (issue #49). i49-a already reads and saves the mode; this slice only shows and changes it.

SECTIONS (ui/settings/SettingsSections.kt)
- New row `SettingsRow.VolumeNormalization(mode: ReplayGainMode)`.
- The Audio section now always exists: first the normalization row, then the Equalizer row only when the panel exists (as today). Update the `buildSettingsSections` KDoc and tests: Audio present with and without equalizer, row order, and the mode passed through.

VIEWMODEL (SettingsViewModel)
- Takes `PreferencesRepository` (or just the mode flow and a setter, your call, keep the test simple) and combines `replayGainMode` with the track count. Inject the dispatcher for the `combine` (hard rule). `onVolumeNormalizationSelected(mode)` writes it. Until the preference answers, show TRACK (the default), not a blank.
- Tests first: initial state shows TRACK, a stored ALBUM shows ALBUM, selecting OFF writes OFF.

SCREEN (SettingsScreen.kt)
- A `LedgerRow` titled "Volume normalization" with the current value as the trailing text, in the same mono bold style as the About values ("off", "track", "album", lower case like the app's other links).
- Tapping the row opens a small `DropdownMenu` anchored to the row with three entries: "off", "track (each song)", "album (keep album dynamics)" - or shorter if it reads better, your call; the current one marked (ink check or bold, never #FF2F6B text). Each entry 48dp tall. Choosing closes the menu and saves. No switch, no card, no new visual language (Settings has no toggles by design).
- TalkBack: the row reads as "Volume normalization, track" and says it opens a choice.
- Strings in `res/values/strings.xml` in English like the rest of Settings.
- The row must fit at 390dp and 1.3x font scale.

SCREENSHOTS
- Update the Settings baselines (the Audio section now appears even without an equalizer) and add one with the menu open if the screenshot setup can show it; otherwise say so. Look at the PNGs yourself.

DONE MEANS
- Settings > Audio shows "Volume normalization" with "track" on a fresh install; changing it is saved across app restarts and is heard right away on the playing song (via i49-a).
- `ci` green, `docs/status/i49-b.md` written (device-only checks named), `docs/ROADMAP.md` ticks `i49-b` and adds the "Autonomous changes" line for #49. Update the Settings paragraph in `docs/ARCHITECTURE.md`.

ASSUMPTIONS (PM, 2026-10-23)
- English labels, matching the rest of Settings; Fadli's words "mati / track / album" become "off / track / album".
- A dropdown, not three inline links, because the row already has a trailing value and that keeps the row one line at 1.3x.
