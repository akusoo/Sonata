Slice: 3c-1-2
Worktree: dialogs-states        (branch worktree-dialogs-states)
Depends on: none               (3c-0 and 3c-0m are merged)
Parallel with: 3c-D, 3c-6      (3c-6 restyles NowPlayingScreen.kt only; do not touch it)
Gate: Fadli's look on each state he can reach + his TalkBack run (Empty Block button, delete dialog)

3c-1 + 3c-2 DIALOG COPY AND STATES

SETUP
Follow docs/WORKFLOW.md. Create a git worktree named dialogs-states (branch worktree-dialogs-states) off master. Read CLAUDE.md and the usual docs first. The Phase 3c section of docs/ROADMAP.md is current; this prompt refines the 3c-1 + 3c-2 entry and wins where they differ.
Do NOT edit docs/ROADMAP.md or docs/handoffs/. 3c-D (data layer, playback controller, LibraryViewModel's sort function) and 3c-6 (Now Playing) may run at the same time. Do not touch anything under data/ or playback/, NowPlayingScreen.kt, MiniPlayer.kt, LibraryViewModel.kt or SortOrder.kt. MainActivity.kt: only the smallest edits this slice needs (the playlist detail "browse library" callback, and the permission call site if the header needs wiring). Write docs/status/3c-1-2.md from the template when you finish.

GOAL
Two things, both about words and empty screens, no new features. (1) The three playlist dialogs get the design's copy. (2) Every empty, permission, no-results and loading state moves onto one shared "Empty Block" component in the Concept C style, with the design's copy, and the loader gets a caption. The clear-queue dialog is NOT in this slice (it moves to 3c-5c, its only entry point).

DESIGN SOURCE
Figma file RDaMOTkO1uQpSPbUtbbCsJ. Page "05 - States": STATE / library - permission (19:79), library - empty (19:103), library - loading (19:126), search - idle (19:149), search - no results (19:171), lists - empty (19:197), playlist - empty (19:220). Page "04 - Overlays": DLG / new playlist (17:79, 17:93), rename (17:107), delete (17:122, long name 17:134). STATE / playlist - not found (19:236) is NOT built: the code pops back at once, so the state is unreachable. Look at the boards for the block itself; the headers on those boards are already built (3c-0).

EMPTY BLOCK (rebuild ui/common/EmptyState.kt in place, keep the name and keep its parameters compatible so callers change only their copy)
- Centered in the space under the header: a 40dp icon, 20dp gap, headline, 8dp gap, body, 18dp gap, optional action.
- Icon: 40dp, tinted accentStrong (#CF003C, the theme primary; text and icons never use the #FF2F6B accent). The icon set swap is 3c-7, so keep the current Material icons for now. Hidden from TalkBack.
- Headline: Archivo Black 22sp, uppercase, ink, centered. Mark it as a heading. TalkBack should read it in natural case (contentDescription with the original string), as the header titles do.
- Body: JetBrains Mono Regular 12.5sp, ink-soft, centered, at most 280dp wide. Do not cap the line count (a cap would hide information); the board shows 2 to 3 lines.
- Action (optional): the existing UnderlineButton, Neutral style, lowercase label, Role.Button, 48dp touch target. Replace the Material Button.
- Fold the hand-rolled copies into it: LibraryPermissionScreen.kt (it is a copy of the old shell) and the favorites-only empty state in LibraryScreen.kt.

COPY (new or changed strings; keep resource names where the meaning is unchanged, delete strings that become unused)
- Permission, not requested: headline "Library access needed"; body "Sonata reads your device's music library to build your collection. Grant access to continue."; button "grant access". The rationale-needed and permanently-denied variants have no board: keep their current copy and their behavior (Allow access, Open Settings) but put them in the same Empty Block with lowercase buttons ("allow access", "open settings").
- Library empty (permission granted, zero audio files): headline "No tracks found"; body "We looked, but your library came up empty. Add some audio files to your device and they will show up here." The board has a "rescan library" button; there is no rescan action (the library refreshes itself when files change, and Settings is out of Phase 3c), so NO button. Flag this in the status file for the design chat.
- Library, favorites-only filter with nothing matching: no board. Keep the current copy ("No favorites yet", "Heart a track to see it here.", button "show all tracks", lowercase) in the Empty Block.
- Search idle: headline "Start typing"; body "Search your library by song, artist or album." (the board also says playlist; search does not cover playlists until 3c-5a, so do not promise it). No button.
- Search no results: headline "No results"; body "Nothing matches “<query>.” Try a different spelling or search for an artist instead." Truncate the query in this copy to 24 characters plus an ellipsis so a long query cannot blow up the block. The board's "0 results for ..." line under the field belongs to 3c-5a; skip it.
- Lists empty: headline "No playlists yet"; body "Create your first playlist to start organizing your library."; button "new playlist" (opens the create dialog, as today). The board shows the "+ new playlist" link above (that is the 3c-0 link, but 3c-0 hides it when the list is empty so the two controls never duplicate; keep that: the block's button is the only control).
- Playlist detail empty: headline "No tracks in this playlist"; body "Add tracks from your library to start listening."; button "browse library" which navigates to the Library screen (add an onBrowseLibrary callback to PlaylistDetailScreen; in MainActivity pop back to Library without growing the back stack, the same way the nav tabs do). The header block for the playlist detail (title with meta line, "0 tracks") is 3c-5b; leave the current name title as it is.
- Queue empty: no board; keep the current copy in the Empty Block.

LOADER CAPTION
LoadingIndicator gets an optional caption parameter: JetBrains Mono Regular 10.5sp, ink-soft, 14dp below the bars, centered. Keep the current three bars (the five-bar traveling wave is deferred, do not do it here). Keep the "Loading" content description for TalkBack; when there is a caption the node reads the caption instead. Captions: Library "scanning your library..." (use the single ellipsis character as the board does), Lists, Search, Playlist detail and Queue: "loading...".

DIALOG COPY (create, rename, delete in PlaylistsScreen.kt)
- Create: title "New playlist", buttons "cancel" and "create" (lowercase). Title text is already uppercased by ConfirmationDialog. Keep the name field exactly as built (labelled Material text field styled as an underline field): it was made that way for TalkBack and is not changed here.
- Rename: title "Rename list" (the board says list, not playlist), buttons "cancel" and "save".
- Delete: title "Delete playlist?"; body "“<name>” will be removed from your lists. The audio files stay on your device." The board also says "and its N tracks"; the Lists screen has no track counts yet, so leave the count out for now and flag it (it comes back when counts exist, 3c-5b). Truncate the name in the body to 32 characters plus an ellipsis, as the "long name" board requires. Buttons "cancel" and "delete" (destructive style on delete), replacing "Keep playlist" / "Delete playlist".
- Every dialog keeps its current TalkBack behavior. Do not change the ConfirmationDialog shell.

RULES
- Tokens only: SonataInk, SonataInkSoft, accentStrong via the theme's primary, ArchivoBlack, JetBrainsMono. #FF2F6B is never used for text or icons here. 48dp touch targets. No new components beyond the Empty Block and the caption; no Modifier.clip.
- TDD for real logic, written first: the query truncation for the no-results copy and the playlist name truncation for the delete body (pure functions, including exactly-at-the-limit, one over, empty, and query with quotes); the "which permission variant gets which copy and action" mapping if you extract it. Purely declarative composables are exempt; say so. Existing tests that assert on any string you rename must be updated with the code, not deleted.
- Update the previews for the touched states (one per state, on a paper background).
- Use ui-implementer for the composables and run code-reviewer over the whole diff. Run ./gradlew testDebugUnitTest and ./gradlew assembleDebug with JAVA_HOME set to the Android Studio JBR. Also run ./gradlew compileDebugAndroidTestKotlin so instrumented tests still compile.
- Commit on the worktree branch only. Do not merge and do not touch master.

REPORT (docs/status/3c-1-2.md)
Files changed and deleted, tests added, what you verified versus what needs the phone (list which states Fadli can actually reach), every deviation with the reason, adjacent problems. Explicitly list, for the design chat: no rescan action so no button on Library empty; the search-idle copy does not mention playlists yet; the delete body has no track count yet; the "not found" board is unbuilt because the state is unreachable.

GATE (Fadli's own)
His look on the states he can reach: revoke the audio permission in system settings for the permission screen (and both denied variants), search idle and no results, delete every playlist for Lists empty, an empty playlist, the favorites-only empty state, the loaders, and the three dialogs (new, rename, delete). The library-empty state is hard to reach on a phone full of music, so the preview will stand in. His TalkBack run: an Empty Block (headline read as a heading, button as a button, icon silent), and the delete dialog. Nothing merges before that.
