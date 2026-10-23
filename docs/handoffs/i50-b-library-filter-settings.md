Slice: i50-b
Branch: claude/i50-b-library-filter-settings
Issue: #50 (Fadli, "Filter library: durasi minimum dan folder yang dikecualikan")
Depends on: i50-a.
Gate: the automated gate in docs/WORKFLOW.md. Fadli checks the release on his phone.

i50-b LIBRARY FILTER, SETTINGS UI

BACKGROUND
i50-a filters the library by minimum length and excluded folders, stored in `PreferencesRepository`. This slice adds the controls in the existing Settings screen (i15-a, `ui/settings/`). The Settings screen already exists, so nothing to wait for.

SCOPE
1. Settings, Library section (`SettingsSections.kt`, `buildSettingsSections`), after the track count and rescan rows, two new rows:
   - "minimum length" with the current value on the right ("off", "15 s", "30 s", "1 min", "2 min"). Tapping it opens a small bottom sheet built from the existing sheet parts (`ui/sheets/SheetParts.kt`, `BottomSheetFrame.kt`) with those five choices, the current one marked. Choosing one saves it and closes the sheet.
   - "excluded folders" with the count on the right ("none" / "2 folders"). Tapping it opens a new screen.
   - The track count row keeps showing the visible (filtered) count, as it does now through `tracks()`.
2. New screen "Excluded folders" (`ui/settings/ExcludedFoldersScreen.kt` + ViewModel), reached from Settings like Licenses is:
   - Lists every folder that holds at least one track in the UNFILTERED library (`MediaLibraryRepository.allTracks()`), grouped by `Track.folder`, sorted by path, each row showing the path and its song count, with a checkbox/toggle: checked = excluded. Toggling saves at once (add/remove in `PreferencesRepository`).
   - An excluded folder whose tracks are all gone from the phone still shows (from the saved set, count 0) so it can be un-excluded.
   - Root folder ("") is shown as "/ (storage root)" or similar.
   - Empty library: an empty state line, no crash.
   - No system folder picker (SAF): the list comes from folders that actually hold music, which is what Fadli needs and needs no new permission.
3. Strings in English in `strings.xml`, lowercase labels like the rest of Settings. Concept C rules: 48dp touch targets, accent #FF2F6B decorative only, text/icons accentStrong #CF003C, no `Modifier.clip` on torn shapes.

TESTS (test-writer first)
- `buildSettingsSections`: the two new rows with the right values (off/15 s/30 s/1 min/2 min; none/1 folder/N folders).
- Settings ViewModel: choosing a length saves it; values follow the preference flow.
- Excluded folders ViewModel: folders derived from `allTracks()` with counts, sorted; excluded set reflected; toggle adds/removes; saved folder with no tracks still listed; empty library.
- Screenshots: Settings with the new rows, the minimum-length sheet, the Excluded folders screen with a few folders (one checked). Record, then LOOK at them.

DONE MEANS
- Both controls work end to end against i50-a's preferences, `ci` green, screenshots reviewed.
- `docs/status/i50-b.md` states what needs a device: real folder names on Fadli's phone, and that hiding/showing happens at once.
- ROADMAP: tick the i50-b line and add the "Autonomous changes" line for #50.
- PR body: `Closes #50`, `## Catatan rilis` in Indonesian, e.g. "Di Pengaturan sekarang bisa atur durasi minimum lagu dan pilih folder yang disembunyikan dari library."

ASSUMPTIONS (PM)
- Five fixed length choices instead of a free number field: quicker to use, no input validation. Default stays 30 s.
- Folders are chosen from the folders that already contain songs, not from a file browser.
