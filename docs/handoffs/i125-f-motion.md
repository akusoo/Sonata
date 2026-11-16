Slice: i125-f
Branch: claude/i125-f-motion
Issue: #125. LAST slice: PR body uses `Closes #125`. If i125-e is still unticked when this slice is done, use `Refs #125` here and `Closes #125` on i125-e instead.
Depends on: i125-d.
Gate: the automated gate in docs/WORKFLOW.md. No Room change, no new dependency.

I125-F MOTION VALUES

BACKGROUND
Issue #125, design `docs/design/identity-2026-11/README.md` section Motion (phone values) and `motion-desktop.md`. Calm UI, spring only in the player. The existing player motion (3c-13) stays where it already matches.

SCOPE
Compare the current motion with the phone values and change only what differs:
- Bottom sheet in: 280 ms spring (damping 0.78); out: 140 ms ease-in.
- Screen push: 260 ms shared axis X.
- Mini player -> Now Playing: 380 ms container transform; back the same. Keep the #41 and #107 behaviour.
- Now Playing cover: sways ±2° over 6 s while playing, rests when paused (eases back, no jump).
- List rows on first load: fade-up, 20 ms stagger, first 12 rows only. Must not hurt scroll or cold start: no per-row animation after the first load and nothing on later recompositions.
- Tabs and toggles: 160 ms cross-fade; snackbar in 220 ms.
- Animator duration scale 0 / Remove animations: fades only, no sway (read the system setting once, the way existing code does if it already does).
Keep the values as named constants in one place (an existing motion file if there is one) and note it in docs/ARCHITECTURE.md.

TESTS (test-writer first for the logic)
- Pure helpers: the stagger delay for row index i (0, 20, …, 220 ms; none from row 12 on; none after the first load), the sway angle as a function of time and play state, and the "reduced motion" switch (scale 0 -> no sway, fades only).
- Screenshots should not change; if a baseline changes, find out why before re-recording.

DONE MEANS
- `ci` green; no screenshot drift.
- `docs/status/i125-f.md` says plainly that the motion itself was not seen on a device: feel, frame rate and the reduced-motion behaviour need Fadli's phone.
- ROADMAP tick of i125-f and the parent i125 line. PR `Closes #125` (see the header). `## Catatan rilis` e.g. "Animasi baru yang lebih tenang: sheet, pindah layar, dan sampul yang bergoyang pelan saat lagu diputar. Ikut pengaturan “Hapus animasi” di ponsel."

ASSUMPTIONS (PM)
- Where the design and the existing 3c-13 motion already match, nothing is touched.
