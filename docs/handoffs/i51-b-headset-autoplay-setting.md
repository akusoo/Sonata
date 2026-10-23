Slice: i51-b
Branch: claude/i51-b-headset-autoplay-setting
Depends on: i51-a (the preference). Runs after i49-b (same Settings files: SettingsSections.kt, SettingsScreen.kt, SettingsViewModel.kt).
Parallel with: none.
Issue: #51 (Closes #51 in the PR: this is the last slice).
Gate: automated (docs/WORKFLOW.md), with reviewed Settings screenshots.

I51-B AUTO-PLAY ON HEADPHONES, SETTINGS ROW

WHAT FADLI WANTS
A switch in Settings, default off (issue #51). i51-a already reads the preference; this slice only shows and changes it.

SECTIONS (ui/settings/SettingsSections.kt)
- New row `SettingsRow.HeadsetAutoPlay(enabled: Boolean)` in the Audio section, after "Volume normalization" (i49-b) and before Equalizer. Update `buildSettingsSections` KDoc and tests (row present, order, value passed through).

VIEWMODEL (SettingsViewModel)
- Add the preference to what it already combines (dispatcher injected). Until it answers, show off (the default). `onHeadsetAutoPlayToggled()` writes the opposite value.
- Tests first: fresh state off, stored on shows on, toggling writes.

SCREEN (SettingsScreen.kt)
- A `LedgerRow` titled "play on headphones" with "on" / "off" as trailing text, same mono bold style as the other values. Tapping the row flips it. Settings has no Material switches by design: no Switch, no card.
- A second small line under the title, muted, says the limit plainly: "only while sonata is open or recently paused". This is how the limit stays visible to Fadli in the app.
- TalkBack: "play on headphones, off, double tap to turn on". 48dp target. Fits at 390dp and 1.3x font scale.
- Strings in English in `res/values/strings.xml`, lower case like the rest.

SCREENSHOTS
- Update the Settings baselines; look at the PNGs yourself.

DONE MEANS
- Settings > Audio shows "play on headphones: off" on a fresh install; tapping saves it across restarts and i51-a uses it.
- `ci` green, `docs/status/i51-b.md` written, `docs/ROADMAP.md` ticks i51-b and the #51 parent line, plus the "Autonomous changes" line for #51 that repeats it is the limited version.

ASSUMPTIONS (PM, 2026-10-23)
- English label "play on headphones" for Fadli's "putar otomatis saat headset tersambung".
- Tap-to-flip row with text value, matching how Settings shows values; no toggle widget.
