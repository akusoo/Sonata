# Sonata - autonomous workflow (PM chat + Code sessions)

Two agents share this repo and never talk live. The repo is the handoff. This file is the contract; `CLAUDE.md` points here.

Changed 2026-10-18: code work moved from a local Claude Code loop on Fadli's Mac to Claude Code cloud sessions (one session per slice, cloned from GitHub). The PM chat still works on the Mac checkout through the Cowork device bridge. GitHub (`origin`, akusoo/Sonata) is now the meeting point, so anything either side commits only reaches the other after a push or fetch.

## Roles and who edits what

- PM chat (Claude in the Cowork desktop app, the "Sonata App" Project): owns `docs/ROADMAP.md`, `docs/PRD.md`, `docs/WORKFLOW.md`, `docs/handoffs/*`, and ticking ROADMAP boxes. Reviews every slice branch. Never edits application source. Commits to the Mac checkout's master; Fadli pushes them.
- Code session (a Claude Code cloud session, one per slice): owns application source, tests, and its own `docs/status/<slice>.md`. Works only on its slice branch `claude/<slice>-<worktree-name>` (e.g. `claude/3c-12-library-polish`, built from the handoff's `Worktree:` name; the old `worktree-<name>` branch name in older handoffs is ignored). Never edits `docs/ROADMAP.md` or `docs/handoffs/*`. Never pushes to master.
- Fadli: the gate. His look on a real device (and TalkBack for anything new and custom) decides what merges. He starts each cloud session, pushes/pulls on the Mac, and clicks Merge on GitHub. Nothing merges on a green build alone.

## What "merged" means

A slice is merged when its PR is merged into master on GitHub AND its box is ticked in `docs/ROADMAP.md` on master (`- [x] 3c-0 ...`). Only the PM chat ticks boxes, right after the merge. A session decides "is this dependency met" by reading `docs/ROADMAP.md` on `origin/master` (fetch first).

## Handoff files

`docs/handoffs/<slice>-<name>.md`, written by the PM chat, committed to master and pushed by Fadli. Each starts with a header block:

    Slice: 3c-0
    Worktree: screen-chrome        (branch name becomes claude/3c-0-screen-chrome)
    Depends on: none | 3c-0, 3c-D  (slice ids that must be ticked on master first)
    Parallel with: 3c-0m, 3c-D     (may run at the same time; files are disjoint)
    Gate: Fadli's look + TalkBack   (what he checks before merge)

then the full prompt for that slice. A slice is runnable when it is not yet started (no `claude/<slice>-*` branch on origin), every "Depends on" id is ticked on master, and no in-progress slice touches the same files.

Older handoffs say "Commit on worktree-<name> only" and "JAVA_HOME = Android Studio JBR". In a cloud session read those as "commit on your `claude/<slice>-<name>` branch" and "the environment's default JDK with `ANDROID_HOME` already set".

If the PM chat has a reply to a blocker or a revision request, it commits `docs/handoffs/<slice>-answers.md` to master (Fadli pushes). The session, or a new session for the same slice, reads it from `origin/master`.

## A cloud session's steps (standing prompt; Fadli pastes it with the slice id)

    You are a Sonata Code session for slice <SLICE>. Read docs/WORKFLOW.md and CLAUDE.md first.
    1. git fetch origin. Read docs/ROADMAP.md and docs/handoffs/ from origin/master.
       Confirm <SLICE> is runnable (dependencies ticked). If not, stop and say why.
    2. If origin already has claude/<SLICE>-<name>, check it out and continue it
       (read its docs/status/<SLICE>.md and any docs/handoffs/<SLICE>-answers.md on origin/master).
       Otherwise create claude/<SLICE>-<name> from origin/master.
    3. Run the CLAUDE.md pipeline: test-writer, then implementer, then code-reviewer over the whole diff.
       TDD for real logic. Run ./gradlew testDebugUnitTest and ./gradlew assembleDebug.
    4. Commit on the slice branch, including docs/status/<SLICE>.md with status ready-for-review,
       push the branch, and open a draft PR into master titled "<SLICE> <name>".
    5. If blocked, set status blocked with the exact question, commit, push, and stop.

One slice per session. Do not start a slice whose dependencies are not ticked on master.

## Status file

`docs/status/<slice>.md`, committed on the slice branch with the work (template: `docs/status/TEMPLATE.md`). Statuses: in-progress, ready-for-review, blocked. Every commit that changes the branch's behavior after "ready-for-review" must update the commit id in the file. The file merges to master with the slice and stays as the record.

## Review and merge (PM chat + Fadli)

1. Fadli fetches on the Mac (`git fetch origin`) and checks the branch out in Android Studio to run it on his phone.
2. The PM chat reads `origin/claude/<slice>-<name>` from the Mac checkout: `git --no-optional-locks show <branch>:docs/status/<slice>.md`, `git --no-optional-locks diff origin/master...<branch>`. It reports to Fadli; revisions go back through `docs/handoffs/<slice>-answers.md`.
3. After Fadli's look and the PM chat's OK, Fadli merges the PR on GitHub with a merge commit (keeps the test-first history), then `git checkout master && git pull` on the Mac.
4. The PM chat ticks the ROADMAP box with the landed details and commits on master; Fadli pushes. Merged `claude/*` branches can be deleted on GitHub.

## Hard rules

- Code sessions: push only your own `claude/<slice>-<name>` branch. Never push to or force-push master, never force-push any branch, never `git reset --hard`, `git clean`, or delete branches, never edit `docs/ROADMAP.md` or `docs/handoffs/`. Merging `origin/master` into your own branch to resolve a conflict is fine; rebasing a pushed branch is not.
- PM chat: never edits application source; uses `git --no-optional-locks` for read-only git through the device bridge; never pushes (it has no GitHub credentials on the device).
- Room schema changes are migrations, never resets. Accent #FF2F6B is decorative only; text and icons use accentStrong #CF003C. 48dp touch targets. No Modifier.clip on torn shapes. Dispatcher injection for any combine/flowOn.
- Cloud sessions have no emulator or device: say plainly what was not verified on a device. Items that need Fadli's eyes are not blockers; mark them for review and continue.
- Gradle in the cloud: if a build is killed for memory, lower `org.gradle.jvmargs` for that run with `-Dorg.gradle.jvmargs=...` rather than changing gradle.properties, and say so in the status file.
