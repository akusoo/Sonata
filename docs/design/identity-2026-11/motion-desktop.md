# Sonata Desktop — motion (2026-11-16)

Owner brief (16 Nov): the app feels stiff; state changes jump. Character chosen: **mixed**. The UI is calm and quick: 120–260 ms, ease-out, no bounce. The player is livelier, with soft springs for track change, the cover, full screen, the heart and rating. Scope: screens and tabs; panels, menus, dialogs and toasts; list changes; player and micro-interactions. The Now Playing cover **sways slowly** while playing.

Prototype: `docs/design/motion/prototype.html` (open in a browser; also published at https://claude.ai/artifact/HzcVKwx1P7TTN8c3L9GoPc; Slow ×5, Reduced motion and Dark switches; every motion names its ID when it runs). The IDs continue `concept-c-screen-plan.md` §9 (M-01–M-25) and spec §10.12 (M-26–M-38); this file is the desktop source of truth where they differ.

## 1. Principles

1. **Motion explains a change of place.** Something that appears comes from where it lives (the menu from its anchor, the panel from its edge, the album's detail from its tile). Something that leaves goes back the same way.
2. **Exits are faster than entries** (about 60 %). Nobody waits for something to leave.
3. **Only the part that changes moves.** The Now Playing panel never moves when the list column navigates; the list header never moves when only the rows change.
4. **Calm UI, lively player.** UI uses `ease-out` and `ease-in` with no overshoot. Only the player and the favorite/rating/pin feedback use `ease-spring` / `ease-pop`.
5. **Interruptible.** A new action cancels or reverses the running animation from where it is; it never queues behind it. Clicking Back during a push reverses the push.
6. **Never slower than the input.** Keyboard focus (crop marks) has no animation. Typing, scrubbing and dragging follow the input 1:1.
7. **Print, not glass.** No blur, no shadow, no 3D. Things move flat, like paper slid on a desk; depth is still the edge and the scrim.

## 2. Tokens (add to tokens.json / sonata-tokens.css)

| Token | Value | Use |
|---|---|---|
| `duration-press` | 80ms | press push (exists) |
| `duration-hover` | 120ms | hover screen, underline (exists) |
| `duration-exit` | 140ms | **new** — every exit (menu, dialog, toast, panel content, row fade) |
| `duration-swap` | 160ms | **new** — crossfades in place (tab content, search results, glyph swaps, theme) |
| `duration-enter` | 220ms | menus, toasts, dialogs, content enter (exists) |
| `duration-screen` | 260ms | **new** — push / pop between screens in the list column |
| `duration-panel` | 280ms | **new** — side panels, Hide/Show player, queue panel in full screen |
| `duration-pop` | 280ms | heart, rating, pin (was 150ms: too short for a spring to read) |
| `duration-track` | 380ms | **new** — track change in the player (cover slide, title) |
| `duration-full` | 440ms | **new** — open the full-screen player (cover morph) |
| `duration-list` | 200ms | **new** — row insert / remove / reorder |
| `stagger-row` | 20ms | **new** — first-paint stagger, first 8 rows only |
| `duration-sway` | 6000ms | **new** — cover sway half-cycle |
| `duration-eq` | 900ms | (exists) |
| `duration-skeleton` | 1400ms | (exists) |
| `ease-out` | cubic-bezier(0.2, 0, 0, 1) | enters (exists) |
| `ease-in` | cubic-bezier(0.4, 0, 1, 1) | **new** — exits |
| `ease-in-out` | cubic-bezier(0.4, 0, 0.2, 1) | moves on screen, sway (exists) |
| `ease-pop` | cubic-bezier(0.3, 1.6, 0.5, 1) | heart/rating overshoot (exists) |
| `ease-spring` | `linear(0, 0.089, 0.276, 0.479, 0.658, 0.797, 0.895, 0.958, 0.995, 1.013, 1.019, 1.019, 1.016, 1.012, 1.008, 1.005, 1.003, 1.001, 1, 1, 1, 1, 1, 1, 1)` — a damped spring, damping ratio 0.78, ω 11.5 rad/s, 24 samples, 1.9 % overshoot. Fallback `cubic-bezier(0.25, 1.15, 0.5, 1)` | **new** — player only: track change, full screen, panel collapse of the player |

`ease-spring` is generated once (see `springLinear()` in the prototype) and written into the token file as a literal `linear()` string. CSS `linear()` runs in Safari 17.2+ / WKWebView macOS 14.2+ and WebView2 (Chromium 113+); keep the fallback in an `@supports not (transition-timing-function: linear(0, 1))` block.

## 3. Catalog

Reduced motion column: what remains under `prefers-reduced-motion: reduce`. "Fade" means opacity only at `duration-swap` or less.

### A. Screens and tabs

| ID | Trigger | What moves | Duration / easing | Reduced |
|---|---|---|---|---|
| M-39 | Push in the list column: Library → album / artist / genre / folder / collection / playlist; Settings, Stats, Licenses, Excluded folders | Outgoing column fades out (`duration-exit`, `ease-in`). Incoming column fades in and rises 8px (`duration-screen`, `ease-out`), starting 60ms before the exit ends. The NP panel and window chrome do not move. | 140 + 260, 60 overlap | Fade |
| M-40 | Push from a visible tile or row art (album tile, artist portrait, playlist tile, collection row) | The clicked art morphs (position + size, no rotation change) into the detail's hero art while M-39 runs around it. Back reverses into the same tile if it is still on screen, else plain M-41. | `duration-screen` + 60, `ease-out` | Fade, no morph |
| M-41 | Back (‹ link, Esc, ⌘[) | Mirror of M-39: incoming fades in and drops from −8px; scroll position restored before the fade. | 140 + 220 | Fade |
| M-10 | Level-1 / level-2 tab switch (Library · Lists, Tracks · Albums · …, Settings tabs, Stats ranges, search filters) | Underline slides and changes width to the new label (accent on level 1, ink on level 2). | 220ms `ease-in-out` | Jumps |
| M-42 | Content under a switched tab | Crossfade in place, no slide (siblings, not depth). Header and tab row stay. | `duration-swap` | Fade |
| M-21 | Search results while typing | Result blocks crossfade; section labels hold position; the count updates without animation. | `duration-swap` linear | Fade |
| M-43 | Full-screen player open (F, button, cover click) | The NP cover morphs from the panel to its full-screen position and size (one shared element), title and artist too; the rest of full screen fades in 120ms after; the library fades out. Close is the reverse at `duration-screen`. | `duration-full` `ease-spring` / close 260 `ease-out` | Fade 160 |
| M-44 | Full-screen idle (3 s) / wake | Chrome fades out over `duration-enter`; wakes over `duration-hover`. Cursor hides with the fade. | 220 / 120 | Instant |
| M-45 | Theme change (Settings › Theme, or the system switching) | Whole window crossfades between themes; art does not change. | `duration-swap` | Instant |

### B. Panels, menus, dialogs, toasts

| ID | Trigger | What moves | Duration / easing | Reduced |
|---|---|---|---|---|
| M-46 | Hide player › | Panel content fades (`duration-exit`), then the panel slides right off and the list column widens with it (one motion: the column's width follows the panel); the PlayerBar rises 56px from the bottom when the panel is half way. Show player ‹ is the exact reverse. | panel `duration-panel` `ease-spring`; bar `duration-enter` `ease-out`, starts at 140ms | Fade both |
| M-29 | Right panel swap NP ⇄ Queue | Outgoing fades (`duration-exit`); incoming fades in + rises 8px. (Was 12dp; 8px on desktop.) | 140 / 220 | Fade |
| M-32 | Side panels (Sort & filter, Track info) | Open: scrim 0 → its value in 180ms; panel slides in from +100% x with its torn edge leading (`duration-panel`, `ease-out`). Close: panel slides out (`duration-exit` + 40, `ease-in`), scrim fades. Close must animate (today it vanishes). | 280 / 180 | Fade |
| M-31 | Context menu, submenu | Fade + 4px drop from the anchor (menus that open upward rise 4px instead); submenu opens after 150ms hover intent and slides 4px from the parent side. Close: fade only. | 120 (sub 90) / exit 80 | Fade |
| M-08 | Dialog | Scrim fades in; card fades in and scales 0.97 → 1 from its centre. Exit: fade + 0.98, faster. | `duration-enter` `ease-out` / `duration-exit` `ease-in` | Fade |
| M-30 | Toast | Rise 8px + fade in from bottom-left. Exit: fade + 4px drop. A new toast replaces the old one: old exits first (`duration-exit`), new enters right after. Timer pauses on hover / focus (FIXES decision). | 220 / 140 | Fade |
| M-47 | Disclosure (m3u "23 not found" Hide/Show, crash report details, Track info extra rows if collapsed) | Height opens with `grid-template-rows: 0fr → 1fr` and the content fades in 40ms behind. | `duration-enter` `ease-out` / close `duration-exit` | Instant |
| M-36 | Tooltip | as spec 10.12 | — | — |

### C. Lists

| ID | Trigger | What moves | Duration / easing | Reduced |
|---|---|---|---|---|
| M-17 | First paint of a list screen (first visit in this session, not on Back, not on virtual scroll recycling) | First 8 visible rows fade in and rise 4px, `stagger-row` apart; rows below appear with row 8. Strip tiles do the same left → right (first 6). | 180 per row, `ease-out` | None (instant) |
| M-48 | Skeleton → real rows (scan, slow load) | Real rows replace skeleton rows top-down as they arrive; each row crossfades with the skeleton it replaces. | `duration-swap` | Instant |
| M-16 | Remove a row (queue ×, Remove in playlist edit, remove from playlist, unfavorite in Favorites only, remove an excluded folder, delete playlist from Lists) | Row fades to 0 (`duration-exit`), then its height collapses 56 → 0 while the rows below move up (`duration-list`, `ease-in-out`). | 140 + 200 | Instant |
| M-49 | Undo (toast) puts a row back | The gap opens 0 → 56 at the old index (`duration-list`), the row fades in, then holds a `paper-2` highlight that fades over 600ms so the eye finds it. | 200 + 600 | Highlight only |
| M-15 | Reorder by drag (queue, playlist edit) | as spec: lifted row `paper-2` + 6px x; others shift `duration-list`; drop settles `duration-list` `ease-out`. Keyboard reorder (⌥↑/↓) uses the same shift. | 200 | Instant |
| M-50 | Add to queue / add to playlist | If the Queue is open, the new row grows in at its place (as M-49 without highlight); the Up next count changes without animation; the toast is M-30. | 200 | Instant |
| M-51 | Sort or filter changes the order (Sort & filter, favorites only, minimum rating, sort key in header) | Rows crossfade as a block and the list scrolls to top; no per-row reordering (too many rows). | `duration-swap` | Instant |
| M-20 | Art loads (placeholder → halftone) | Crossfade. Never redraw the canvas during an animation. | 180 linear | Instant |
| M-52 | Strip arrows (Most played, On this day) | Smooth scroll by one page of tiles, snapping to a tile edge. | 320 `ease-in-out` | Jump |

### D. Player and micro-interactions

| ID | Trigger | What moves | Duration / easing | Reduced |
|---|---|---|---|---|
| M-01 | Cover sway while playing (NP panel, full screen, compact NP) | Rotate −2° ↔ +2°, alternate, infinite. Pause: freeze at the current angle (`animation-play-state: paused`), not snap. (The current keyframes go −2° → +1°: fix to ±2°.) | `duration-sway` `ease-in-out` | Static −1.2° |
| M-28 | Track change in NP panel / full screen | Next: old cover slides 24px left and fades (`duration-exit`); new cover enters from 24px right with `ease-spring` and resumes the sway from 0°. Previous: mirrored. Title and artist crossfade with a 6px slide in the same direction. Progress resets without animation. A track picked from the list (not next/prev) uses a plain crossfade. | `duration-track` | Crossfade 150 |
| M-33 | Track change in the PlayerBar | Art + title block slides 12px the same direction; buttons stay. | 280 `ease-out` | Crossfade |
| M-19 | Play / pause | Glyph crossfades bars ↔ triangle with a 0.8 → 1 scale on the incoming glyph. Disc: press 0.94 (`duration-press`), release springs back. | `duration-swap` | Glyph swap only |
| M-02 | Equalizer | Wave while playing; on pause bars settle to rest height over 200ms (not freeze mid-bar); on play they start from rest. | as spec | Static bars |
| M-12 | Favorite | Heart 1 → 1.25 → 1 and fills `accent-strong`; unfavorite: 1 → 0.9 → 1 and empties. | `duration-pop` `ease-pop` | Colour only |
| M-53 | Rating (Track info stars, menu Rating ›) | Stars fill left → right, 30ms apart, each 1 → 1.15 → 1. Lowering or clearing empties right → left. Hover preview has no motion (the halftone screen only). | `duration-pop` `ease-pop` | Fill only |
| M-13 / M-14 | Pin / unpin | as screen plan | — | — |
| M-35 | Play disc hover / press | as spec 10.12 | — | — |
| M-54 | Shuffle / repeat toggle | Icon swaps with `duration-swap` crossfade; repeat-one's "1" pops in (`ease-pop`). | 160 | Swap |
| M-11 / M-38 | Scrub, scrub hover | as spec | — | — |
| M-26 / M-27 | Hover tint, hover underline | as spec 10.12 | — | — |
| M-37 | Focus marks | No animation, ever. | 0 | — |

## 4. Implementation rules

- **One place for motion:** `src/lib/motion.ts` exports the durations (read from CSS variables), `reducedMotion` (a store that follows `matchMedia`), Svelte transitions built on the tokens (`riseIn`, `fadeOut`, `collapse`, `dropIn`), `flipRows` for non-virtualized lists, and `navigate(fn, kind)` which wraps a view change in `document.startViewTransition` when available (WKWebView macOS 15+, WebView2), else runs M-39 with Svelte transitions.
- **View Transitions:** give the list column `view-transition-name: column`, the NP cover `np-art`, a clicked tile's art a temporary `view-transition-name: hero` (remove it after). Never name the NP panel during a push, so it does not move. Theme change (M-45) uses a root view transition.
- **Only transform and opacity** (plus `grid-template-rows` for M-47 and the one collapsing row in M-16). No animating width/height of big containers; M-46 moves the panel with `transform` and lets the column's width change at the end, or animates the grid column with a single `width` transition on the panel wrapper only — measure both and keep the one without dropped frames.
- **Virtualized lists:** M-16 / M-49 animate only the affected row and translate the rows currently rendered below it; never touch off-screen rows. M-17 runs once per screen per session (keep a Set of visited screens).
- **Interruptions:** keep a handle to the running animation (`Animation`, `ViewTransition`); a new trigger calls `finish()` or reverses (`reverse()` on WAAPI) before starting the next. Double-clicking Next quickly must not stack slides: the second one starts from the current frame.
- **Reduced motion:** a global rule in base.css turns transforms off for `.m-*` classes; JS helpers return duration 0 (or the fade variant) when `reducedMotion` is true. Infinite loops stop (not just pause rendering).
- **Budget:** no frame over 16.7ms with 10k songs, CPU ×6 (tools/perf); `will-change` only while an animation runs; halftone canvases are never redrawn mid-animation.
- **Tests:** logic only — the first-paint-once rule, interruption (second Next starts from the current state), reduced-motion durations, direction of track change (next/prev/picked), toast replacement order.
