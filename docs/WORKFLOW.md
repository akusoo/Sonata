# Sonata - autonomous workflow

This file is the contract for every Claude Code session working on this repo. `CLAUDE.md` points here.

Changed 2026-10-18: Sonata is now developed fully autonomously. Fadli is the user only: he uses the app and reports bugs and wishes. He does not review code, test builds by hand, merge, or push. Claude Code cloud sessions (started by a Routine or by Fadli with a one-line prompt) do everything else: plan, implement, verify, merge, release. The quality gate that used to be "Fadli's look on his phone" is now automated checks plus an independent review, described below.

## Roles

- Fadli (user): reports through GitHub Issues on akusoo/Sonata, in Indonesian or English, as loosely as he likes. Answers questions only when an issue is labelled `needs-fadli`. Receives releases on his phone through Obtainium.
- Worker session (Claude Code cloud session, environment "Sonata Android"): the PM and the engineer in one. Owns everything in the repo, including `docs/ROADMAP.md`, `docs/PRD.md`, `docs/handoffs/`, application source, tests, CI and this file. Uses the repo's subagents in `.claude/agents/` for the actual work.
- The Cowork "Sonata App" project chat: optional advisor for bigger discussions with Fadli. It cannot push, so it is not part of the delivery path.

## The queue (what to work on next)

1. Open issues on akusoo/Sonata without the `needs-fadli` or `wontfix` label, oldest first. Bugs before features.
2. Then unticked slices in `docs/ROADMAP.md` that have a handoff in `docs/handoffs/` and whose "Depends on" ids are ticked, in ROADMAP order.

Handoffs written before 2026-10-18 still say things like "Commit on worktree-<name> only", "do not merge, do not touch docs/ROADMAP.md", "JAVA_HOME = Android Studio JBR" and "Gate: Fadli's look". Read them through this file: branch `claude/<id>-<name>`, you merge and update ROADMAP yourself per the steps below, the environment's JDK and `ANDROID_HOME` are already set, and the gate is the automated one below. Their "needs Fadli's look" lists become the things you must cover with screenshots or tests, or state as unverified.

An item is in progress if a `claude/<id>-<name>` branch already exists on origin; continue it rather than starting a second one. One item per session. Never start an item that touches the same files as another open `claude/*` PR; pick the next one.

## A worker session's steps

1. `git fetch origin`. Pick the item (see The queue). For an issue, the id is `i<number>` (e.g. `i12`); for a slice, the slice id.
2. Understand it. For an issue: read it and its comments, reproduce from the code, and write a short plan (scope, files, what "done" means) as a comment on the issue. If it is genuinely ambiguous in a way that changes what gets built (not a detail you can decide sensibly), ask ONE clear question in an issue comment, add `needs-fadli`, and stop. Otherwise decide, and state the assumption in the plan. For a slice, the handoff is the plan.
3. Branch `claude/<id>-<short-name>` from origin/master. Work through the CLAUDE.md pipeline: `test-writer` first for real logic, then `ui-implementer` / `playback-engineer`, then `code-reviewer` over the whole diff. Fix what the reviewer finds.
4. Verify locally: `./gradlew testDebugUnitTest assembleDebug` and the screenshot tests (`./gradlew verifyRoborazziDebug`, or `recordRoborazziDebug` when a change is intended, then LOOK at the changed PNGs yourself and judge them against `concept-c` design rules in `docs/` and the issue). A UI change without a screenshot you have looked at is not done.
5. Write `docs/status/<id>.md` (template `docs/status/TEMPLATE.md`): what changed, assumptions, what was verified, what could not be verified without a device. In the same branch, tick or add the line in `docs/ROADMAP.md` (for issues, one line under "Autonomous changes" with the issue number and what landed). Bookkeeping travels inside the PR, so nothing is ever pushed to master directly.
6. Push the branch, open a PR into master (title `<id>: <summary>`, body `Closes #<n>` for issues), and wait for the `ci` check. If it fails, fix and push again.
7. When `ci` is green and the reviewer has no unresolved blocker, merge the PR with a merge commit (not squash; the test-first history is kept). The merge triggers the release workflow, which builds a signed APK and publishes a GitHub Release that Obtainium installs.
8. Wait for the release run. Comment on the issue in plain Indonesian with what changed and the release tag, then close it. If the release failed, open a `bug` issue for it (or `needs-fadli` if it needs a secret or setting).

If something is blocked by a missing secret, a GitHub setting, or a decision only Fadli can make, label the issue `needs-fadli` with a plain-language explanation of exactly what he needs to do, and move on.

## Automated quality gate (replaces Fadli's manual look)

A PR may merge only when ALL of these hold:
- `ci` is green on GitHub: unit tests, `assembleDebug`, `assembleRelease`, lint errors (not warnings) and the screenshot verification.
- `code-reviewer` ran over the final diff and nothing it flagged as a blocker is unresolved.
- Any Room schema change ships with a migration and a migration test, and the exported schema JSON is committed. Losing Fadli's favorites or playlists is the one failure that cannot be undone; treat it that way.
- UI changes have reviewed screenshots (step 4).
- The status file lists honestly what was not verified on a device.

Master is protected by a ruleset requiring a pull request and the `ci` check, and blocking force pushes and deletion.

## Hard rules

- Never force-push, never rewrite pushed history, never push to master. Master changes only through merged green PRs.
- Never commit secrets. Signing uses GitHub Actions secrets only; the keystore never enters the repo or a session.
- Room schema changes are migrations, never destructive. `minSdk 26`, `compileSdk`/`targetSdk 36`.
- Accent #FF2F6B is decorative only; text and icons use accentStrong #CF003C. 48dp touch targets. No `Modifier.clip` on torn shapes. Dispatcher injection for any `combine`/`flowOn`.
- No network calls in the app. New dependencies are allowed when needed but must be stated in the PR and status file with the reason.
- No session has an emulator or device. Say so plainly for anything that needs one; do not claim it works.
- If a release turns out broken, the fix is a new PR, not a revert of history. Fadli can roll back to an older release in Obtainium meanwhile.

## Status file

`docs/status/<id>.md`, committed on the branch and merged with it. Statuses: in-progress, ready-for-merge, blocked, merged.
