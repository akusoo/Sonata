Slice: i116-c
Branch: claude/i116-c-online-cover-actions
Issue: #116. PR body: `Closes #116`.
Depends on: i116-b.
Besar: Friday rule applies.
Gate: the automated gate in docs/WORKFLOW.md, with reviewed screenshots of the new album actions.

I116-C PER-ALBUM COVER ACTIONS, BACKUP, DOCS

PM DECISIONS
1. Album detail gets the two actions only when the switch is on and the album has NO embedded art (an album with its own art never shows them): "change cover" and "remove online cover". Put them where album-level actions fit the current album detail design (an overflow `more` link opening the existing bottom-sheet pattern is the default; say what you chose).
2. "change cover": a sheet listing the other candidates from i116-a (`candidateIds`, up to 8) as halftone thumbnails (500 px CAA images downloaded on demand through the same client, gate and limiter; a candidate that fails to load is just left out). Picking one stores it as FOUND with that release id and replaces the cached file. No candidates (or offline): the sheet says so in one line. No free-text search in this issue.
3. "remove online cover": deletes the cached file and sets the row to REMOVED, so the album is never queried again and shows the placeholder. "change cover" on a REMOVED album is still allowed and brings it back.
4. "Clear online data" deletes FOUND and NOT_FOUND rows and all files, but KEEPS REMOVED rows (they are Fadli's decisions, not fetched data). Write this down in the confirmation text ("your removed covers stay removed").
5. Backup (i99 format): add the REMOVED album keys as an optional list (bump the backup format version only if the format requires it for a new optional field; older files without it must still restore, and older app versions ignore unknown fields as they do today; test both). Online cache data (FOUND/NOT_FOUND, images) is NOT backed up. Restore merges REMOVED keys (Gabung) or replaces them (Ganti), like the other data.
6. Docs in this PR: README "Privacy" section and the intro line ("tanpa internet") rewritten: no network unless "Online sources" is switched on; what it sends and to whom; off by default. README feature list gains the Online section. `docs/ARCHITECTURE.md` "Online sources" section updated with the actions and backup rule.

SCOPE
- test-writer first: action visibility rule, change/remove state transitions, clear keeps REMOVED, backup round trip with and without the new field.
- ui-implementer for the sheet and actions; playback-engineer for the backup and repository parts.
- Screenshots of album detail with the actions and the change-cover sheet (with candidates, and the empty line).

DONE MEANS
- Issue #116 closes with this PR. Status file lists what is unverified without a phone (real candidates, image quality, offline sheet).
