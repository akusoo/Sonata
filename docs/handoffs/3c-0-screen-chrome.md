Slice: 3c-0
Worktree: screen-chrome        (branch worktree-screen-chrome)
Depends on: none
Parallel with: 3c-0m, 3c-D
Gate: Fadli's look on his phone + his TalkBack run (nav row, Search Field, new-playlist link, back links)

3c-0 SCREEN CHROME AND SEARCH FIELD

SETUP
Follow docs/WORKFLOW.md. Create a git worktree named screen-chrome (branch worktree-screen-chrome) off master. Read CLAUDE.md and the usual docs first. The Phase 3c section of docs/ROADMAP.md is current; this prompt refines the 3c-0 entry and wins where they differ.
Do NOT edit docs/ROADMAP.md or docs/handoffs/. 3c-0m (restyles MiniPlayer.kt) and 3c-D (data and playback layer, tests only) may run at the same time. Do not touch MiniPlayer.kt, anything under playback/ or data/, or the MiniPlayer call in the Scaffold bottomBar. Write docs/status/3c-0.md from the template when you finish.

GOAL
Replace the stock Material TopAppBar with Concept C headers, add the corner Search Field and the new-playlist link, remove the Favorites screen, and try 22dp side padding. Only the header part of the design is in scope. Sub-tabs, dashed dividers, ledger rows and the Figma row sizes are NOT in this slice.

DESIGN SOURCE
Figma file RDaMOTkO1uQpSPbUtbbCsJ. On the Screens page: Library (2:73), Playlists (7:25), Search (9:50), Now Playing (5:24). On the page "02 - Library & detail": QUEUE / default (25:258) and PLAYLIST / detail (24:266). Look only at the header area of each. The boards draw a fake status bar (9:41, signal): do not draw that; use the real system inset. Positions below are measured from the top of the screen, so match by eye on the device.

NAV HEADER (Library, Lists, Search). The header is fixed; lists scroll under it.
- Ghost word behind everything: Archivo Black 92sp uppercase, ink at 5% opacity. STACK on Library, LOOSE on Lists, FIND on Search. Starts about 10 to 20dp from the left, near the top, cropped by the screen edge. Decorative: hidden from TalkBack (clearAndSetSemantics), no touch handling.
- Title: Archivo Black 36sp uppercase, ink, line height about 90%, trailing period. "LIBRARY.", "PLAYLISTS.", "SEARCH.". Left edge at 22dp. Mark it as a heading for TalkBack.
- Nav row under the title: two links, Library and Lists. JetBrains Mono Bold 12sp, letter spacing 0.04em, uppercase, about 16dp apart, starting at 22dp. Active: ink text with a 2dp accent (#FF2F6B) underline (decorative use, allowed). Inactive: ink-soft. On Search both are inactive. Each link has a touch target of at least 48dp. Expose the tab role and selected state to TalkBack.
- A 1dp full-width ink rule under the row.
- Search Field at the right end of the same row: right edge 22dp from the screen edge, 178dp wide, 36dp tall visible, fill SonataPaper2 (#DEDAD0), no corner radius, no border.
  Idle (Library, Lists): 16dp magnifier in ink-soft at 10dp inset, then "search" in JetBrains Mono Regular 12sp ink-soft starting 34dp from the field's left. The whole field is one tap target (at least 48dp tall touch area, 36dp visible), Role.Button, existing "Search library" content description. Tap navigates to Search immediately (launchSingleTop). No typing on the origin screen.
  Active (Search): same shell, icon in ink, query in Mono Bold 12sp ink, and a clear "X" (Mono Regular 13sp, ink-soft) inset 10dp from the right, shown only when the query is non-empty (tapping it sets the query to ""). Empty query shows the "search" placeholder. Replace the OutlinedTextField with a BasicTextField, single line, IME action Search. The Material Search icon is fine for now (icon set swap is 3c-7).
  Focus: request focus and show the keyboard the first time the Search screen appears (Fadli approved). Keep it to one clearly commented line so it is easy to remove.
- Text field state stays synchronous snapshot state per docs/CONVENTIONS.md (SearchViewModel.queryText already does this). Never source the field value from UiState.
- The placeholder ink-soft on paper-2 is about 4.2:1, under AA for small text. Fadli accepts it as designed. Keep it and mention it in your status file so it can go to the design chat.

NEW PLAYLIST LINK (Lists only)
Directly under the nav rule, fixed above the scrolling list (do not add a list item before the pinned-section anchor item): the text "+ NEW PLAYLIST" in JetBrains Mono Bold 12.5sp uppercase ink, left edge 22dp, about 15dp below the nav rule, at least 48dp touch target, Role.Button. Below it a full-width 2dp accent rule (decorative), then the list. Tapping opens the existing create-playlist dialog (the dialog state stays where it is in PlaylistsScreen). Show it when the playlist list is non-empty; the empty state keeps its own "New playlist" button (no duplicate control). New string for the label and content description.

BACK HEADER (Queue, Playlist detail) AND NOW PLAYING INTERIM
- Back link at 22dp from the left: JetBrains Mono Bold 11.5sp ink with a 2dp solid ink underline directly beneath. Labels: "< now playing" (Queue), "< lists" (Playlist detail), "< back" (Now Playing). Use the real single-angle glyph from the board. Tap = navController.popBackStack(), as today. At least 48dp touch target. TalkBack labels: "Back to Now Playing", "Back to Playlists", "Back" (new strings; keep the existing nav_back string).
- Ghost word in the same style: NEXT (Queue), ORDER (Playlist detail), starting about 20dp off the left edge, about 40dp from the top. No ghost word on Now Playing in this slice.
- Queue: title "QUEUE." in Archivo Black 36sp below the back link, as on the QUEUE / default board.
- Playlist detail: the playlist name stays where it is today. The header block with the collage art comes in 3c-5b.
- Now Playing: only the interim "< back" link top left. The top bar's queue icon goes away, so add an interim "queue" text link at the top right (existing UnderlineButton, Muted style, new "queue" string) so the queue stays reachable. 3c-6 replaces it with the queue / save / more row. The heart stays where it is.

NAVIGATION
- Remove the Scaffold topBar entirely. Headers live in the screens (or a thin wrapper); keep the screens' state hoisting as it is. Verify the status bar inset is neither doubled nor missing (edge-to-edge is on and the Scaffold innerPadding changes when the top bar goes).
- Library and Lists are lateral peers and the back stack must never grow by tapping between them. Library to Lists: navigate to the playlists route with launchSingleTop. Lists to Library: popBackStack to Library (non-inclusive). From Search's own nav row: Library pops back to Library; Lists navigates to Lists with popUpTo(Library, non-inclusive) and launchSingleTop. System back from Lists returns to Library.
- Remove Favorites completely: ROUTE_FAVORITES, its composable and imports, the top-bar heart icon, ui/favorites/* (3 files), FavoritesViewModelTest, and the strings favorites_empty_title, favorites_empty_body, favorites_unlike_content_description, nav_favorites_content_description. Grep first that nothing else uses them (only those files reference them today). KEEP FavoriteRepository, the heart on library rows, the Library favorites-only filter and the library_empty_favorites_* strings.
- Delete the dead ui/home/HomeScreen.kt (no references; Fadli asked for the dead code to go).
- Sort dropdown and "Favorites only" chip stay, but move from the top bar into a small row directly under the nav header rule, on Library only. Chip on the left (unchanged FilterChip), the existing sort icon button with its DropdownMenu (5 options, check mark, selected semantics, same strings) right-aligned. LibraryScreen takes the current sort order and a callback as parameters instead of MainActivity owning the menu. Same behavior. This is interim; 3c-3 and 3c-4 replace it.

SIDE PADDING TRIAL
Header and content on Library, Lists (check PinnedPlaylistsSection and PlaylistRow), Search results, Queue and Playlist detail go from 16dp to 22dp. Use one shared constant (for example SCREEN_SIDE_PADDING = 22.dp) so it can be flipped back to 16 in one edit. Queue rows keep a start padding that accounts for the 48dp drag handle; adjust the end padding and look at whether the handle glyph lines up with 22dp. Now Playing (24dp) and the dialogs are unchanged.

RULES
- New components go in ui/common (for example ScreenHeader.kt: NavHeader, BackHeader, GhostWord, NavLink, SearchField). Reuse theme tokens (SonataPaper2, SonataInk, SonataInkSoft, ArchivoBlack, JetBrainsMono). accent #FF2F6B is decorative only (the nav underline, the rule under the new-playlist link); text and icons use accentStrong (#CF003C). 48dp touch targets everywhere. No Modifier.clip on torn shapes (none expected here).
- TDD for real logic, written first: which nav tab is active for a route (Library route is Library, playlists route is Lists, Search is neither); which header type, ghost word and back label a route gets; the lateral-navigation decision if you extract it as a pure function; the search clear and placeholder visibility rules if extracted; when the new-playlist link shows (non-empty list only) if extracted. Purely declarative composables are exempt from tests; say so explicitly. The existing shouldShowMiniPlayer test must keep passing. Delete FavoritesViewModelTest together with the code it covers.
- Use ui-implementer for the composables and run code-reviewer over the whole diff. Run ./gradlew testDebugUnitTest and ./gradlew assembleDebug with JAVA_HOME set to the Android Studio JBR.
- Commit on the worktree branch only. Do not merge and do not touch master.

REPORT (docs/status/3c-0.md)
Files changed and deleted, tests added, what you verified on an emulator or device versus what you could not, every deviation from this prompt with the reason, any adjacent problems you noticed, and the contrast note above.

GATE (Fadli's own)
His look on his phone, and his TalkBack run over: the Library/Lists nav row (tab role and selected state), the idle Search Field, the active Search Field with the clear button, the new-playlist link, and the back links (labels and focus order). Nothing merges before that.
