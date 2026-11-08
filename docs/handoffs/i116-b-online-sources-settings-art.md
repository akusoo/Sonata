Slice: i116-b
Branch: claude/i116-b-online-sources-settings-art
Issue: #116. PR body: `Refs #116`.
Depends on: i116-a.
Besar: Friday rule applies.
Gate: the automated gate in docs/WORKFLOW.md, with recorded and reviewed screenshots for the new Settings rows and the explainer.

I116-B ONLINE SOURCES, SETTINGS AND SHOWING THE ART

PM DECISIONS
1. Settings: a new section "Online" after "Data" and before "About", three rows, names exactly as Fadli wrote them:
   - "Online sources" on/off (default off). Turning it ON the first time (`onlineExplainerShown` false) opens a short explainer first (a full screen or a `ConfirmationDialog`, follow the existing Settings/dialog patterns): what is sent (artist name, album name, and the phone's IP address through an ordinary HTTP request), to whom (MusicBrainz and the Cover Art Archive), that the songs themselves are never sent, and that covers are only added to albums without their own art and never written into the files. Buttons "Turn on" / "Cancel". Cancel leaves it off. After "Turn on" the flag is set and the explainer is not shown again.
   - "Wi-Fi only" on/off (default on), shown greyed out / disabled while Online sources is off.
   - "Clear online data": confirmation dialog, then i116-a's clear function, then a short snackbar. Always enabled.
   Copy language: follow the Settings screen's current language (English rows), keep it short; the explainer may be a few plain sentences.
2. Showing the art: the album art fallback chain becomes embedded art (unchanged, `AlbumArtFetcher`) -> online cached file for the track's album (only while the switch is on and the row is FOUND and the file exists) -> halftone placeholder. The online image goes through the same `HalftoneTransformation` as all other art, same torn shape. Implement it inside the existing fetcher path (for example the model carries the album key, or a second fetcher behind it); keep the memory-cache key distinct for online art so turning the switch off or clearing data does not leave a stale bitmap on screen (state how). No `Modifier.clip`, no `SubcomposeAsyncImage` (AlbumArt kdoc rules).
3. Priority: when the fetcher finds no embedded art for an album and the switch is on, it calls `requestVisible(album)` (i116-a). That is "the albums on screen first". When the image arrives, the tile updates (a flow of FOUND keys the art request observes, or an invalidation; your call, no per-frame work, no scroll jank).
4. Turning the switch off hides online art at once (no restart) and stops the queue; turning it on again shows the cached art without re-fetching.

SCOPE
- test-writer first for the Settings section builder changes (`SettingsSections.kt` is pure and tested), the "show online art?" decision (switch, status, file exists) and the explainer-once rule in the ViewModel.
- ui-implementer for the rows, explainer and dialog; playback-engineer (or top level) for the fetcher change if it touches the queue.
- Screenshots: Settings with the Online section (switch off and on), the explainer, the clear dialog. Record, then LOOK at them.

DONE MEANS
- Switch off: Settings shows the section, nothing else in the app changes (existing screenshot baselines unchanged except Settings).
- Status file says what only a phone shows: the art appearing while scrolling, no jank, behaviour without network.
