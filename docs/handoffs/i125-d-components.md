Slice: i125-d
Branch: claude/i125-d-components
Issue: #125. Not the last slice: PR body uses `Refs #125`.
Depends on: i125-c.
Gate: the automated gate in docs/WORKFLOW.md, including reviewed light and dark screenshots. No Room change, no new dependency.

I125-D SHEETS, DIALOGS, MINI PLAYER, NOW PLAYING, CONTROLS

BACKGROUND
Issue #125, design `docs/design/identity-2026-11/README.md` section Components (Mini player, Now Playing, Bottom sheets, Dialogs, Snackbar, Segmented control, Switch), boards PNowPlaying(+Dark), PQueue, PTrackSheet, PTrackInfo(+Dark), PSortFilter, PDialog, PAlbumDetail (snackbar), PSettings (segmented control, switch).

SCOPE
1. Mini player: keep the wave-top shape. Ink surface (inverse surface, so light ink with dark text in dark), cover 48 with a slight tilt, name + artist, live equalizer, pink 36 dp disc with an `on-accent` glyph inside a 48 dp target.
2. Now Playing: cover 320 dp tilted about 1°, accent rule 3 dp under it (276 dp), title Archivo Black 28 upper case, artist 17 sp SemiBold with the equalizer, scrubber with 48 dp touch height and the triangle head, times `SonataData`, transport row (shuffle, previous, play disc 72, next, repeat; disc colors play-disc / play-glyph per theme), then the text row Queue · ♥ Saved · More. The "now playing" eyebrow moves to the top bar as a quiet label. Keep the #107 swipe-down and the #41 layout fix working.
3. Queue: History, Now playing, Up next with drag handles and Remove (accent-strong), section labels as in PQueue. Behaviour unchanged.
4. Bottom sheets (`BottomSheetFrame`): raised surface, zigzag top edge, handle, scrim behind. No `Modifier.clip` on torn/zigzag shapes (hard rule): draw the edge. Titled sheets (Track info, Sort & filter) use titleLarge. The track sheet puts the rating row (Rating N of 5 + five 48 dp stars) right under the track header.
5. Dialogs (`ConfirmationDialog` and friends): raised, titleLarge title, body 15 sp ink-soft, 2 dp ink rule above the actions, Cancel as a text link, the destructive action as a 2 dp accent-strong outline button. No filled destructive buttons.
6. Snackbar: ink surface above the mini player, message left, detail in `SonataData` right.
7. Segmented control (Theme, Minimum rating, any other choice row that uses it): square cells, 1 dp ink border, selected = ink fill, 48 dp tall and at least 48 dp wide. Switch: square track, 1.5 dp ink outline, ink fill when on. If these are new shared components, put them in `ui/common` and note them in docs/ARCHITECTURE.md.

TESTS
- Visual slice. Keep every existing semantics/behaviour test green (queue reorder, rating taps, dialog actions). Any new pure helper (for example the zigzag path builder) gets a JVM test first.
- Screenshots: re-record; look at Now Playing, Queue, Track sheet, Track info, Sort & filter, Delete playlist dialog, Album detail with snackbar, Settings, in light and dark.
- Touch targets: 48 dp on every interactive element you touched (assert in a semantics test where the existing tests already do this).

DONE MEANS
- `ci` green; screenshots looked at and judged against the boards.
- `docs/status/i125-d.md` lists as unverified on a device: sheet drag feel, scrubber touch, the tilt on real screens.
- ROADMAP tick of i125-d. PR `Refs #125`. `## Catatan rilis` e.g. "Mini player, layar Now Playing, sheet dan dialog dapat tampilan baru seperti di desktop."

ASSUMPTIONS (PM)
- Motion values are not changed here (i125-f); only the static look.
