# Sonata - autonomous workflow

This file is the contract for every Claude Code session working on this repo. `CLAUDE.md` points here.

Changed 2026-10-18: Sonata is developed fully autonomously. Fadli is the user only: he uses the app and reports bugs and wishes as GitHub Issues. He does not review code, test builds by hand, merge, or push. Planning and engineering are two separate roles run by separate sessions, and sessions are started by events, not by polling. The quality gate that used to be "Fadli's look on his phone" is now automated checks plus a review, described below.

## Roles

- Fadli (user): reports through GitHub Issues on akusoo/Sonata, in Indonesian or English, as loosely as he likes. Answers questions only when an issue is labelled `needs-fadli`. Receives releases on his phone through Obtainium and checks each new release himself.
- PM session (Routine "Sonata PM"): triage and planning only. Reads issues, decides kecil or besar, writes the plan, splits big work into slices with handoffs, and marks the item ready. Owns `docs/PRD.md`, `docs/handoffs/`, issue labels and the weekly summary. Never edits application source, tests, CI or the release workflow. Docs-only PRs it opens may be merged by it once `ci` is green.
- Engineer session (Routines "Sonata engineer" and "Sonata engineer Friday"): implements what the PM marked ready. Owns application source, tests, CI, releases, `docs/status/` and the ROADMAP tick for its own item. Does not re-plan. If the plan is missing, wrong or impossible, it comments on the issue, labels it `perlu-pm` and stops.
- The Cowork "Sonata App" project chat: optional advisor for bigger discussions with Fadli. It cannot push, so it is not part of the delivery path.

## Labels

- `siap-kecil`, `siap-besar`: set by the PM as the LAST step of triage, exactly one of them, in a single call (every label change is an event that can start a session). It means: plan written, engineer may start.
- `needs-fadli`: waiting for Fadli. `perlu-pm`: engineer found the plan wrong, PM must re-plan. `bug`, `enhancement`, `wontfix`.
- `pause`: see Pause.

## Kecil and besar

The PM decides, Fadli never has to. Fadli may override by writing "kecil" or "besar" in the issue.

- besar: a new feature or screen, any Room schema change, a new dependency, a change to the playback architecture, or anything that needs two or more slices. When in doubt, besar.
- kecil: everything else, such as a bug fix, a copy or visual tweak, or a small behaviour change in one slice.
- Exceptions: a bug that crashes the app or loses data is always treated as kecil and may run at any time, even if the fix is big. A revert PR for a broken release is also always allowed.

## Triggers (events, no polling)

- PM: a new issue is opened (Routines have no Issues trigger, so the workflow `fire-pm.yml` calls the Routine's API trigger; comments do not start it); or Fadli starts a session by hand naming the issue, for example after answering a `needs-fadli` question ("Continue triage of issue #N, I answered"); or the weekly Friday schedule (Fadli set 07:00 WIB). The Friday run first sweeps: it continues the triage of every open `needs-fadli` issue whose newest comment is from Fadli, and triages any open issue that has no plan comment and none of the labels `siap-kecil`, `siap-besar`, `needs-fadli`, `perlu-pm`, `wontfix` (a missed event). Then it writes the weekly summary (what shipped, what is blocked, what waits for Fadli) as a comment on the pinned issue "Ringkasan mingguan".
- Engineer: the label `siap-kecil` is added to an issue (the workflow `fire-engineer.yml` calls the Routine's API trigger after a 2.5 minute debounce, so several labels in a row start one session, and only when no `claude/*` PR is open). If the payload does not say so, stop immediately without changing anything. Otherwise work the oldest eligible `siap-kecil` item, which is not necessarily the issue named in the payload: one session, one item, and the chain from `automerge.yml` starts the next.
- Engineer Friday: a weekly schedule on Friday 04:00 WIB (Fadli's choice). It works through all `siap-besar` items and the ROADMAP slices with handoffs, one slice at a time and each in a fresh session through the chain, then sweeps any `siap-kecil` item that was left waiting (see Friday rule).
- Chaining: at the end of every engineer run, if more eligible items are waiting, start the next run through the engineer Routine's API endpoint when the environment provides `SONATA_ENGINEER_FIRE_URL` and `SONATA_ENGINEER_FIRE_TOKEN`. If it does not, leave the rest for the next label event or the Friday sweep. Never write the token anywhere in the repo.
- Fadli can also start any session by hand with a one-line prompt (for example "Run auto-1").

## Friday rule

`siap-besar` items and unticked ROADMAP slices (which are all besar) start only on Friday, Asia/Jakarta time. The Friday run starts at 04:00 (Fadli's choice) and works through ALL eligible besar items in that one window: first `siap-besar` issues, then unticked ROADMAP slices with a handoff whose "Depends on" ids are ticked, in order. Strictly one at a time: finish a slice completely (PR merged, release run checked, issue and ROADMAP updated) before starting the next. After each merged slice, continue in a fresh session through the chain (see Triggers) when the environment provides it. Without the chain, continue in the same session, at most 3 slices, and let the subagents do the work so the context stays small. Stop the run when nothing besar is waiting, or when a slice is blocked (3 failed fix cycles, a failed release, a rate limit); a blocked slice gets `needs-fadli` and its dependents are skipped, independent slices continue. At the end sweep waiting `siap-kecil` items. `siap-kecil` items may run on any day. If a session finds it is not Friday and the only eligible item is besar, it stops without changes. Exception: if Fadli's manual prompt explicitly says to override the Friday rule for this run, the session works one besar item (or the slice he names) and does not chain. Standing override: if the file `docs/OVERRIDE-FRIDAY` exists on origin/master with one line `until YYYY-MM-DD HH:MM` (Asia/Jakarta time) and that moment has not passed, the Friday rule is lifted for besar items: any engineer session, including sessions started by the chain, works as on a Friday, one slice at a time, and may chain. Only Fadli creates this file. A session honours it only if the PR that added or last changed it came from a branch that does not start with `claude/` (check with `gh api repos/akusoo/Sonata/commits/<sha>/pulls`), and it never creates, edits or extends the file itself. Once the time has passed the normal Friday rule applies again; the file may stay until Fadli removes it.

## Pause

If `docs/PAUSE` exists on origin/master, or any open issue is labelled `pause`, every session stops immediately and changes nothing. Fadli can also switch the Routines off in settings.

## The queue (engineer)

Order: (1) auto-1, if it is unticked, and then nothing else; (2) a revert PR for a broken release or a crash or data-loss bug; (3) `siap-kecil` issues, bugs before enhancements, oldest first; (4) on Fridays only: `siap-besar` issues and unticked ROADMAP slices that have a handoff in `docs/handoffs/` and whose "Depends on" ids are ticked, in ROADMAP order.

One lock: if any `claude/*` pull request is open, the engineer starts nothing and stops (the open one is either in progress or is waiting for its own session). An item is in progress if a `claude/<id>-<name>` branch already exists on origin; continue it rather than starting a second one. One item per session, except for the Friday run (see Friday rule). For an issue the id is `i<number>`; for a slice it is the slice id.

Handoffs written before 2026-10-18 still say things like "Commit on worktree-<name> only", "do not merge, do not touch docs/ROADMAP.md", "JAVA_HOME = Android Studio JBR" and "Gate: Fadli's look". Read them through this file: branch `claude/<id>-<name>`, you merge and update ROADMAP yourself per the steps below, the environment's JDK and `ANDROID_HOME` are already set, and the gate is the automated one below. Their "needs Fadli's look" lists become the things you must cover with screenshots or tests, or state as unverified.

To save tokens, read `docs/ROADMAP.md` from the first unticked slice onward and the "Autonomous changes" section, not the whole file.

## GitHub from a session: REST only

GraphQL is blocked from Claude Code sessions (HTTP 403), so the `gh pr ...` and `gh issue ...` commands that use it fail. Use the REST API through `gh api`:

- open a PR: `gh api repos/akusoo/Sonata/pulls -f title='<id>: <summary>' -f head=<branch> -f base=master -f body='<body>'`
- PR state and checks: `gh api repos/akusoo/Sonata/pulls/<n>` and `gh api repos/akusoo/Sonata/commits/<sha>/check-runs`
- do NOT merge: sessions are not allowed to merge their own PRs (the permission classifier refuses it). The workflow `.github/workflows/automerge.yml` merges a `claude/*` PR with a merge commit when `ci` is green. To see whether it merged: `gh api repos/akusoo/Sonata/pulls/<n> --jq .merged`
- comment on an issue or PR: `gh api repos/akusoo/Sonata/issues/<n>/comments -f body='<text>'`
- add a label: `gh api repos/akusoo/Sonata/issues/<n>/labels -f 'labels[]=siap-kecil'`
- close an issue: `gh api -X PATCH repos/akusoo/Sonata/issues/<n> -f state=closed`
- release run after a merge: `gh api 'repos/akusoo/Sonata/actions/runs?branch=master&event=push'`

## PM steps (per issue)

1. `git fetch origin`. Read the issue and all its comments. Stop if paused. The pinned issue titled "Ringkasan mingguan" and any issue labelled `wontfix` or `documentation` are not requests: do not plan, comment on (except the weekly summary) or label them, and never mark them `siap-kecil` or `siap-besar`.
2. Reproduce or locate it in the code far enough to plan. Decide kecil or besar.
3. If it is ambiguous in a way that changes what gets built (not a detail you can decide sensibly), ask ONE clear question in Indonesian as an issue comment, add `needs-fadli`, and stop. If it contradicts the PRD non-goals, say so plainly and ask the same way.
4. Write the plan as an issue comment: a two or three line summary in plain Indonesian for Fadli, then scope, files, what "done" means, and the assumptions you made. For besar work, split it into slices, write `docs/handoffs/<id>.md` for each and add the ROADMAP lines, in a docs-only PR `claude/pm-i<number>`; wait for `ci`; the workflow `automerge.yml` merges it (do not merge it yourself).
5. Add exactly one label: `siap-kecil` or `siap-besar`. Stop.

## Engineer steps

1. `git fetch origin`. Check Pause, the Friday rule and the lock. Pick the item (The queue). Before the first commit check that no `claude/*` branch for the same item exists on origin (`gh api repos/akusoo/Sonata/branches --paginate --jq '.[].name'`); if one does, another session owns it: stop. If you were started to resolve a conflict on an open PR (the payload says "Conflict on open PR #N", sent by `conflict-watch.yml`; or its `automerge` run failed with a conflict), do only that: merge origin/master into the PR's branch, resolve the conflicts keeping both changes, run the local checks, push to the same branch and stop; `ci` runs again and the workflow merges the PR.
2. Read the PM's plan (the issue comment, or the handoff). If it is missing or wrong, comment, label `perlu-pm`, stop.
3. Branch `claude/<id>-<short-name>` from origin/master. Work through the CLAUDE.md pipeline: `test-writer` first for real logic, then `ui-implementer` / `playback-engineer`, then `code-reviewer` over the whole diff. Fix what the reviewer finds.
4. Verify locally: `./gradlew testDebugUnitTest assembleDebug` and the screenshot tests (`./gradlew verifyRoborazziDebug`, or `recordRoborazziDebug` when a change is intended, then LOOK at the changed PNGs yourself and judge them against the `concept-c` design rules in `docs/` and the issue). A UI change without a screenshot you have looked at is not done.
5. Write `docs/status/<id>.md` (template `docs/status/TEMPLATE.md`): what changed, assumptions, what was verified, what could not be verified without a device. In the same branch, tick or add the line in `docs/ROADMAP.md` (for issues, one line under "Autonomous changes" with the issue number and what landed). Bookkeeping travels inside the PR, so nothing is ever pushed to master directly.
6. Push the branch and open a PR into master (title `<id>: <summary>`). The body has a `## Catatan rilis` section with one to three plain Indonesian lines about what changes for Fadli (the release notes are taken from it), and `Closes #<n>` for a kecil issue. For a multi-slice besar issue use `Refs #<n>` on every slice except the last. Wait for the `ci` check. If it fails, fix and push again, at most 3 fix cycles. After the third failure: close the PR (keep the branch, so the lock is released), comment on the issue what failed and what you tried, label it `needs-fadli`, and stop.
7. Do not merge. When `ci` is green and the reviewer has no unresolved blocker, stop touching the PR: the workflow `automerge.yml` merges it with a merge commit (not squash; the test-first history is kept) and starts the release workflow, which builds a signed APK and publishes a GitHub Release that Obtainium installs. It merges only `claude/*` PRs whose `ci` is green for their latest commit, and not while `docs/PAUSE` exists, an issue is labelled `pause`, or the PR is labelled `needs-fadli`. After the merge the workflow itself closes every issue named by `Closes #<n>` / `Fixes #<n>` / `Resolves #<n>` in the PR body (GitHub's own keyword did not close them when the bot merged), so an issue that stays open and labelled `siap-kecil` means its work is NOT merged yet.
8. A kecil run ends after step 7; the workflow also starts the next engineer run when `siap-kecil` items are waiting (on Fridays only once no `siap-besar` item is waiting; before that the Friday run sweeps `siap-kecil` itself). The Friday run instead polls `gh api repos/akusoo/Sonata/pulls/<n> --jq .merged` once a minute for up to 30 minutes after `ci` is green, then checks the `release` run (`gh api 'repos/akusoo/Sonata/actions/runs?branch=master'`), updates the issue (a besar issue is closed only after its last slice) and continues with the next slice. If the PR is not merged after 30 minutes, or the release failed, label the issue `needs-fadli` with what happened and stop the run.
9. Chain: the Friday run continues with the next slice (see Triggers).

If something is blocked by a missing secret, a GitHub setting, or a decision only Fadli can make, label the issue `needs-fadli` with a plain-language explanation of exactly what he needs to do, and move on.

## Automated quality gate (replaces Fadli's manual look)

A PR may merge (by the workflow `automerge.yml`, never by a session) only when ALL of these hold:
- `ci` is green on GitHub: unit tests, `assembleDebug`, `assembleRelease`, lint errors (not warnings) and the screenshot verification. The `ci` job has no path filters, so docs-only PRs also report it.
- `code-reviewer` ran over the final diff and nothing it flagged as a blocker is unresolved.
- Any change to the Room `@Database` version ships with a migration, a migration test that runs on the JVM, and the exported schema JSON, all committed. CI fails if the version was bumped without them. Losing Fadli's favorites or playlists is the one failure that cannot be undone; treat it that way.
- UI changes have reviewed screenshots (engineer step 4).
- The status file lists honestly what was not verified on a device.

The reviewer is a subagent of the same session, so it is a second look, not an independent one. The real gate is CI and the tests. Fadli checks each release on his phone himself.

Master is protected by a ruleset requiring a pull request and the `ci` check, and blocking force pushes and deletion. Fadli's account is a bypass actor for pull requests only, so he can unblock a stuck pipeline.

## Hard rules

- Never force-push, never rewrite pushed history, never push to master. Master changes only through merged green PRs.
- Never commit secrets. Signing uses GitHub Actions secrets only; the keystore never enters the repo or a session.
- Room schema changes are migrations, never destructive. `minSdk 26`, `compileSdk`/`targetSdk 36`.
- Accent #FF2F6B is decorative only; text and icons use accentStrong #BE0038 (dark #FF5C85). 48dp touch targets. No `Modifier.clip` on torn shapes. Dispatcher injection for any `combine`/`flowOn`.
- No network calls in the app, except the opt-in "Online sources" feature (issues #116 and #117, MusicBrainz and Cover Art Archive only, off by default) the in-app updater (issue #133, the public `akusoo/Sonata-releases` repo on GitHub only, see `docs/PRD.md`) and the opt-in "Remote library" (issue #135, only the user's own Subsonic/Navidrome server URL from Settings, off by default). New dependencies are allowed when needed but must be stated in the PR and status file with the reason.
- No session has an emulator or device. Say so plainly for anything that needs one; do not claim it works.
- Do not change release behaviour (minification, shrinking, signing) without saying so in the PR and status file: the release build is the one that reaches the phone and no session can run it.
- Rollback: Android refuses to install an older versionCode over a newer one unless the app is uninstalled, and that deletes Fadli's data, so rolling back in Obtainium is NOT an option. If a release turns out broken, the fix is a new revert or fix PR (no history rewrite), released with a higher versionCode. It is top priority and ignores the Friday rule.

## Status file

`docs/status/<id>.md`, committed on the branch and merged with it. Statuses: in-progress, ready-for-merge, blocked, merged.
